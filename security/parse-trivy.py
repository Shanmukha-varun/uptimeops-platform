import json
import sys
from pathlib import Path


def build_summary(status, counts=None, error=None):
    payload = {
        "status": status,
        "counts": counts or {"CRITICAL": 0, "HIGH": 0, "MEDIUM": 0, "LOW": 0, "UNKNOWN": 0},
    }
    if error:
        payload["error"] = error
    return payload


def main():
    if len(sys.argv) < 2:
        print(json.dumps(build_summary("ERROR", error="Usage: parse-trivy.py <trivy-report.json>"), indent=2))
        sys.exit(2)

    report_path = Path(sys.argv[1])
    if not report_path.exists() or report_path.stat().st_size == 0:
        print(json.dumps(build_summary("ERROR", error=f"Missing or empty Trivy report: {report_path}"), indent=2))
        sys.exit(2)

    try:
        data = json.loads(report_path.read_text(encoding="utf-8"))
    except Exception as exc:
        print(json.dumps(build_summary("ERROR", error=f"Failed to parse Trivy JSON: {exc}"), indent=2))
        sys.exit(2)

    counts = {"CRITICAL": 0, "HIGH": 0, "MEDIUM": 0, "LOW": 0, "UNKNOWN": 0}
    for result in data.get("Results", []) or []:
        for vuln in result.get("Vulnerabilities", []) or []:
            sev = str(vuln.get("Severity", "UNKNOWN")).upper()
            counts[sev] = counts.get(sev, 0) + 1

    if counts["CRITICAL"] > 0:
        status, exit_code = "FAIL", 1
    elif counts["HIGH"] > 0:
        status, exit_code = "WARN", 0
    else:
        status, exit_code = "PASS", 0

    print(json.dumps(build_summary(status, counts=counts), indent=2))
    sys.exit(exit_code)


if __name__ == "__main__":
    main()
