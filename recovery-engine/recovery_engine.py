import json
import logging
import os
import subprocess
import time
import uuid
from datetime import datetime, timezone

import requests

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
)
logger = logging.getLogger("uptimeops-recovery")

NAMESPACE = os.getenv("UPTIMEOPS_NAMESPACE", "default")
LABEL_SELECTOR = os.getenv("UPTIMEOPS_LABEL_SELECTOR", "managed-by=uptimeops")
POLL_INTERVAL = int(os.getenv("UPTIMEOPS_POLL_INTERVAL", "15"))
MAX_RETRIES_PER_APP = int(os.getenv("MAX_RETRIES_PER_APP", "3"))
ROLLOUT_TIMEOUT = os.getenv("UPTIMEOPS_ROLLOUT_TIMEOUT", "120s")
HEALTH_PATH = os.getenv("UPTIMEOPS_HEALTH_PATH", "/actuator/health")
WEBHOOK_URL = os.getenv("UPTIMEOPS_WEBHOOK_URL", "").strip()
WEBHOOK_SECRET = os.getenv("UPTIMEOPS_WEBHOOK_SECRET", "").strip()
WEBHOOK_RETRIES = 3

retry_counts = {}
halted_apps = set()


def run_cmd(cmd, timeout=150):
    try:
        result = subprocess.run(
            cmd,
            capture_output=True,
            text=True,
            timeout=timeout,
        )
        return result.returncode, result.stdout.strip(), result.stderr.strip()
    except subprocess.TimeoutExpired:
        return 124, "", f"Command timed out after {timeout}s: {' '.join(cmd)}"
    except Exception as exc:
        return 1, "", str(exc)


def send_webhook(app_name, namespace, action, status, reason, attempt):
    payload = {
        "event_id": str(uuid.uuid4()),
        "timestamp": datetime.now(timezone.utc).isoformat(),
        "app_name": app_name,
        "namespace": namespace,
        "action": action,
        "status": status,
        "reason": reason,
        "attempt": attempt,
        "max_retries": MAX_RETRIES_PER_APP,
    }

    if not WEBHOOK_URL:
        logger.info("Webhook URL not configured. Event payload: %s", json.dumps(payload))
        return True

    headers = {"Content-Type": "application/json"}
    if WEBHOOK_SECRET:
        headers["X-UptimeOps-Token"] = WEBHOOK_SECRET

    for delivery_attempt in range(1, WEBHOOK_RETRIES + 1):
        try:
            resp = requests.post(WEBHOOK_URL, json=payload, headers=headers, timeout=10)
            if 200 <= resp.status_code < 300:
                logger.info(
                    "Webhook delivered (%s) for %s [event_id=%s]",
                    resp.status_code,
                    app_name,
                    payload["event_id"],
                )
                return True
            logger.warning(
                "Webhook returned HTTP %s (attempt %d/%d): %s",
                resp.status_code,
                delivery_attempt,
                WEBHOOK_RETRIES,
                resp.text[:200],
            )
        except requests.RequestException as exc:
            logger.warning(
                "Webhook request failed (attempt %d/%d): %s",
                delivery_attempt,
                WEBHOOK_RETRIES,
                exc,
            )
        time.sleep(2 * delivery_attempt)

    logger.error("Webhook delivery failed after %d attempts for event_id=%s", WEBHOOK_RETRIES, payload["event_id"])
    return False


def get_managed_deployments():
    rc, out, err = run_cmd(
        ["kubectl", "get", "deployments", "-n", NAMESPACE, "-l", LABEL_SELECTOR, "-o", "json"]
    )
    if rc != 0:
        logger.error("Failed to list deployments (rc=%d): %s", rc, err)
        return []
    try:
        return json.loads(out).get("items", [])
    except json.JSONDecodeError as exc:
        logger.error("Invalid JSON from kubectl get deployments: %s", exc)
        return []


def is_rollout_in_progress(deployment):
    meta = deployment.get("metadata", {})
    status = deployment.get("status", {})
    spec = deployment.get("spec", {})

    if status.get("observedGeneration", 0) < meta.get("generation", 0):
        return True

    desired = spec.get("replicas", 1)
    updated = status.get("updatedReplicas", 0)
    if updated < desired:
        return True

    for cond in status.get("conditions", []):
        if cond.get("type") == "Progressing" and cond.get("reason") in (
            "NewReplicaSetCreated",
            "ReplicaSetUpdated",
        ):
            return True
    return False


def check_deployment_pods_unhealthy(app_name):
    rc, out, err = run_cmd(
        ["kubectl", "get", "pods", "-n", NAMESPACE, "-l", f"app={app_name}", "-o", "json"]
    )
    if rc != 0:
        return True, f"Failed to query pods (rc={rc}): {err}"

    pods = json.loads(out).get("items", [])
    if not pods:
        return True, "No pods found for deployment"

    bad_reasons = {"CrashLoopBackOff", "ImagePullBackOff", "ErrImagePull", "CreateContainerConfigError"}
    for pod in pods:
        for cs in pod.get("status", {}).get("containerStatuses", []):
            waiting = cs.get("state", {}).get("waiting", {})
            if waiting.get("reason") in bad_reasons:
                return True, f"Pod {pod['metadata']['name']} in {waiting['reason']}"
    return False, "Pods look healthy"


def verify_app_http_health(app_name):
    rc, out, err = run_cmd(
        ["kubectl", "get", "svc", "-n", NAMESPACE, "-l", f"app={app_name}", "-o", "json"]
    )
    if rc != 0:
        return False, f"Service lookup failed (rc={rc}): {err}"

    items = json.loads(out).get("items", [])
    if not items:
        return False, f"No service found with label app={app_name}"
    svc = items[0]
    ports = svc.get("spec", {}).get("ports", [])
    if not ports:
        return False, "No ports defined on service"

    node_port = ports[0].get("nodePort")
    cluster_ip = svc.get("spec", {}).get("clusterIP")
    port = ports[0].get("port", 8080)
    url = f"http://127.0.0.1:{node_port}{HEALTH_PATH}" if node_port else f"http://{cluster_ip}:{port}{HEALTH_PATH}"

    try:
        resp = requests.get(url, timeout=10)
        if resp.status_code == 200 and "UP" in resp.text.upper():
            return True, f"HTTP 200 UP from {url}"
        return False, f"Unhealthy HTTP response {resp.status_code} from {url}"
    except requests.RequestException as exc:
        return False, f"Health endpoint unreachable at {url}: {exc}"


def recover_deployment(app_name, reason):
    if app_name in halted_apps:
        logger.warning("Skipping %s: recovery halted after reaching MAX_RETRIES_PER_APP=%d", app_name, MAX_RETRIES_PER_APP)
        return

    attempt = retry_counts.get(app_name, 0) + 1
    retry_counts[app_name] = attempt

    if attempt > MAX_RETRIES_PER_APP:
        halted_apps.add(app_name)
        logger.error("Halting recovery for %s after %d failed attempts", app_name, MAX_RETRIES_PER_APP)
        send_webhook(app_name, NAMESPACE, "halt", "HALTED", f"Exceeded max retries ({MAX_RETRIES_PER_APP}): {reason}", attempt)
        return

    logger.warning("Triggering rollback for %s (attempt %d/%d): %s", app_name, attempt, MAX_RETRIES_PER_APP, reason)

    rc_undo, _, err_undo = run_cmd(["kubectl", "rollout", "undo", f"deployment/{app_name}", "-n", NAMESPACE])
    if rc_undo != 0:
        msg = f"kubectl rollout undo failed (rc={rc_undo}): {err_undo}"
        logger.error(msg)
        send_webhook(app_name, NAMESPACE, "rollback", "FAILED", msg, attempt)
        return

    rc_status, _, err_status = run_cmd(
        ["kubectl", "rollout", "status", f"deployment/{app_name}", "-n", NAMESPACE, f"--timeout={ROLLOUT_TIMEOUT}"]
    )
    if rc_status != 0:
        msg = f"Rollout verification failed (rc={rc_status}): {err_status}"
        logger.error(msg)
        send_webhook(app_name, NAMESPACE, "rollback", "FAILED", msg, attempt)
        return

    healthy, health_msg = verify_app_http_health(app_name)
    if healthy:
        logger.info("Recovery verified for %s: %s", app_name, health_msg)
        retry_counts[app_name] = 0
        send_webhook(app_name, NAMESPACE, "rollback", "RECOVERED", f"{reason} -> {health_msg}", attempt)
    else:
        logger.error("Post-recovery health check failed for %s: %s", app_name, health_msg)
        send_webhook(app_name, NAMESPACE, "rollback", "FAILED", health_msg, attempt)


def main():
    logger.info(
        "UptimeOps Recovery Engine started (namespace=%s, selector=%s, max_retries=%d)",
        NAMESPACE,
        LABEL_SELECTOR,
        MAX_RETRIES_PER_APP,
    )
    while True:
        for dep in get_managed_deployments():
            app_name = dep["metadata"]["name"]

            unhealthy, reason = check_deployment_pods_unhealthy(app_name)
            if unhealthy:
                recover_deployment(app_name, reason)
            elif is_rollout_in_progress(dep):
                logger.info("Rollout in progress for %s (no hard pod errors); skipping to avoid Jenkins conflict.", app_name)
                continue
            else:
                if retry_counts.get(app_name, 0) > 0 or app_name in halted_apps:
                    logger.info("%s is healthy again; resetting retry counter.", app_name)
                    retry_counts[app_name] = 0
                    halted_apps.discard(app_name)

        time.sleep(POLL_INTERVAL)


if __name__ == "__main__":
    main()
