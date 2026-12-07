
import json
import sys
from pathlib import Path


SEVERITIES = (
    "CRITICAL",
    "HIGH",
    "MEDIUM",
    "LOW",
    "UNKNOWN"
)


def fail(message):

    print(json.dumps({
        "status": "ERROR",
        "counts": {
            severity: None
            for severity in SEVERITIES
        },
        "error": message
    }, indent=2))

    sys.exit(2)


def main():

    if len(sys.argv) != 2:
        fail("Usage: parse-trivy.py <report.json>")

    report_path = Path(sys.argv[1])

    if not report_path.is_file():
        fail("Trivy report does not exist")

    try:
        data = json.loads(
            report_path.read_text(encoding="utf-8")
        )

    except Exception as exc:
        fail(f"Invalid Trivy JSON: {exc}")

    if not isinstance(data, dict):
        fail("Invalid Trivy report structure")

    if not data.get("ArtifactName"):
        fail("Missing scanned artifact identity")

    results = data.get("Results")

    if not isinstance(results, list) or not results:
        fail("Missing vulnerability scan results")

    counts = {
        severity: 0
        for severity in SEVERITIES
    }

    for result in results:

        if not isinstance(result, dict):
            fail("Invalid scan result")

        vulnerabilities = result.get(
            "Vulnerabilities"
        )

        if vulnerabilities is None:
            vulnerabilities = []

        if not isinstance(vulnerabilities, list):
            fail("Invalid vulnerability list")

        for vulnerability in vulnerabilities:

            if not isinstance(vulnerability, dict):
                fail("Invalid vulnerability record")

            severity = str(
                vulnerability.get(
                    "Severity", "UNKNOWN"
                )
            ).upper()

            if severity not in counts:
                severity = "UNKNOWN"

            counts[severity] += 1

    if counts["CRITICAL"] > 0:

        status = "FAIL"
        exit_code = 1

    elif counts["HIGH"] > 0:

        status = "WARN"
        exit_code = 0

    else:

        status = "PASS"
        exit_code = 0

    print(json.dumps({
        "status": status,
        "counts": counts
    }, indent=2))

    sys.exit(exit_code)


if __name__ == "__main__":
    main()
