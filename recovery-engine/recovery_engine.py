import json
import os
import subprocess
import time
from datetime import datetime, timezone
import requests

NAMESPACE = os.getenv("K8S_NAMESPACE", "default")
WEBHOOK_URL = os.getenv("UPTIMEOPS_WEBHOOK_URL", "")
LOG_FILE = os.getenv("RECOVERY_LOG_FILE", "recovery_events.jsonl")
POLL_INTERVAL = int(os.getenv("POLL_INTERVAL", "15"))
MAX_RESTARTS_BEFORE_ROLLBACK = int(os.getenv("MAX_RESTARTS_BEFORE_ROLLBACK", "3"))
MAX_RETRIES_PER_APP = int(os.getenv("MAX_RETRIES_PER_APP", "3"))

retry_tracker = {}


def run_cmd(cmd):
    result = subprocess.run(cmd, capture_output=True, text=True)
    return result.returncode, result.stdout.strip(), result.stderr.strip()


def log_recovery_event(app_name, trigger, action, details, outcome):
    payload = {
        "appName": app_name,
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
            requests.post(WEBHOOK_URL, json=payload, timeout=5)
        except Exception as exc:
            print(f"[WEBHOOK ERROR] {exc}", flush=True)


def discover_managed_apps():
    code, out, _ = run_cmd([
        "kubectl", "get", "deployments", "-n", NAMESPACE,
        "-l", "managed-by=uptimeops", "-o", "json"
    ])
    if code != 0:
        return []
    items = json.loads(out).get("items", [])
    return [d["metadata"]["name"] for d in items]


def verify_recovery(app_name, timeout=45):
    code, out, err = run_cmd([
        "kubectl", "rollout", "status", f"deployment/{app_name}",
        "-n", NAMESPACE, f"--timeout={timeout}s"
    ])
    return code == 0, out or err


def check_app(app_name):
    if retry_tracker.get(app_name, 0) >= MAX_RETRIES_PER_APP:
        print(f"[HALT] {app_name} reached max retries ({MAX_RETRIES_PER_APP}). Manual intervention required.", flush=True)
        return

    code, out, _ = run_cmd([
        "kubectl", "get", "pods", "-n", NAMESPACE, "-l", f"app={app_name}", "-o", "json"
    ])
    if code != 0:
        return

    pods = json.loads(out).get("items", [])
    for pod in pods:
        pod_name = pod["metadata"]["name"]
        for cs in pod.get("status", {}).get("containerStatuses", []):
            restarts = cs.get("restartCount", 0)
            reason = cs.get("state", {}).get("waiting", {}).get("reason", "")
            last_term = cs.get("lastState", {}).get("terminated", {}).get("reason", "")

            if restarts >= MAX_RESTARTS_BEFORE_ROLLBACK or reason in ("CrashLoopBackOff", "ImagePullBackOff", "ErrImagePull"):
                retry_tracker[app_name] = retry_tracker.get(app_name, 0) + 1
                run_cmd(["kubectl", "rollout", "undo", f"deployment/{app_name}", "-n", NAMESPACE])
                ok, msg = verify_recovery(app_name)
                if ok:
                    retry_tracker[app_name] = 0
                log_recovery_event(
                    app_name, f"{reason or 'HighRestarts'} (restarts={restarts})",
                    "kubectl rollout undo", f"Pod {pod_name} failed; rolled back.",
                    "verified_healthy" if ok else f"verification_failed: {msg}"
                )
                return

            if last_term == "OOMKilled" or (not cs.get("ready", False) and restarts > 0):
                retry_tracker[app_name] = retry_tracker.get(app_name, 0) + 1
                run_cmd(["kubectl", "delete", "pod", pod_name, "-n", NAMESPACE, "--grace-period=0"])
                ok, msg = verify_recovery(app_name)
                if ok:
                    retry_tracker[app_name] = 0
                log_recovery_event(
                    app_name, f"{last_term or 'NotReady'} (restarts={restarts})",
                    "pod_restart", f"Deleted unhealthy pod {pod_name}.",
                    "verified_healthy" if ok else f"verification_failed: {msg}"
                )
                return


if __name__ == "__main__":
    print(f"UptimeOps Auto-Discovery Recovery Engine started (namespace={NAMESPACE})...", flush=True)
    while True:
        apps = discover_managed_apps()
        for app in apps:
            check_app(app)
        time.sleep(POLL_INTERVAL)
