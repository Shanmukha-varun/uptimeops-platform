import json
import os
import subprocess
import time
from datetime import datetime, timezone
import requests

APP_NAME = os.getenv("APP_NAME", "uptimeops-sample")
NAMESPACE = os.getenv("K8S_NAMESPACE", "default")
WEBHOOK_URL = os.getenv("UPTIMEOPS_WEBHOOK_URL", "")
LOG_FILE = os.getenv("RECOVERY_LOG_FILE", "recovery_events.jsonl")
POLL_INTERVAL = int(os.getenv("POLL_INTERVAL", "15"))
MAX_RESTARTS_BEFORE_ROLLBACK = int(os.getenv("MAX_RESTARTS_BEFORE_ROLLBACK", "3"))


def run_cmd(cmd):
    result = subprocess.run(cmd, capture_output=True, text=True)
    return result.returncode, result.stdout.strip(), result.stderr.strip()


def log_recovery_event(trigger, action, details, outcome):
    payload = {
        "appName": APP_NAME,
        "trigger": trigger,
        "action": action,
        "details": details,
        "outcome": outcome,
        "recoveredAt": datetime.now(timezone.utc).isoformat(),
    }
    print(f"[RECOVERY] {json.dumps(payload)}", flush=True)

    with open(LOG_FILE, "a", encoding="utf-8") as f:
        f.write(json.dumps(payload) + "\n")

    if WEBHOOK_URL:
        try:
            resp = requests.post(WEBHOOK_URL, json=payload, timeout=5)
            print(f"[WEBHOOK] Sent to {WEBHOOK_URL} -> HTTP {resp.status_code}", flush=True)
        except Exception as exc:
            print(f"[WEBHOOK ERROR] {exc}", flush=True)


def get_pods():
    code, out, err = run_cmd([
        "kubectl", "get", "pods",
        "-n", NAMESPACE,
        "-l", f"app={APP_NAME}",
        "-o", "json"
    ])
    if code != 0:
        print(f"[ERROR] kubectl get pods failed: {err}", flush=True)
        return []
    return json.loads(out).get("items", [])


def check_and_recover():
    pods = get_pods()
    if not pods:
        print(f"[WARN] No pods found for app={APP_NAME}", flush=True)
        return

    for pod in pods:
        pod_name = pod["metadata"]["name"]
        statuses = pod.get("status", {}).get("containerStatuses", [])
        for cs in statuses:
            restarts = cs.get("restartCount", 0)
            waiting = cs.get("state", {}).get("waiting", {})
            reason = waiting.get("reason", "")
            last_terminated = cs.get("lastState", {}).get("terminated", {}).get("reason", "")

            # Tier 3: Repeated crashes -> automated rollback
            if restarts >= MAX_RESTARTS_BEFORE_ROLLBACK or reason in ("CrashLoopBackOff", "ImagePullBackOff"):
                code, out, err = run_cmd([
                    "kubectl", "rollout", "undo", f"deployment/{APP_NAME}", "-n", NAMESPACE
                ])
                outcome = "rolled_back" if code == 0 else f"rollback_failed: {err}"
                log_recovery_event(
                    trigger=f"{reason or 'HighRestarts'} (restarts={restarts})",
                    action="kubectl rollout undo",
                    details=f"Pod {pod_name} exceeded threshold; triggered deployment rollback.",
                    outcome=outcome,
                )
                return

            # Tier 1 & 2: OOMKilled or single failure -> restart pod and ensure replicas >= 2
            if last_terminated == "OOMKilled" or (not cs.get("ready", False) and restarts > 0):
                run_cmd(["kubectl", "delete", "pod", pod_name, "-n", NAMESPACE, "--grace-period=0"])
                code, out, err = run_cmd([
                    "kubectl", "scale", f"deployment/{APP_NAME}", "--replicas=2", "-n", NAMESPACE
                ])
                outcome = "restarted_and_scaled" if code == 0 else f"scale_failed: {err}"
                log_recovery_event(
                    trigger=f"{last_terminated or 'NotReady'} (restarts={restarts})",
                    action="pod_restart_and_scale_up",
                    details=f"Deleted unhealthy pod {pod_name} and scaled {APP_NAME} to 2 replicas.",
                    outcome=outcome,
                )
                return


if __name__ == "__main__":
    print(f"UptimeOps Recovery Engine watching app={APP_NAME} (namespace={NAMESPACE}) every {POLL_INTERVAL}s...", flush=True)
    while True:
        check_and_recover()
        time.sleep(POLL_INTERVAL)
