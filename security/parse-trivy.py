import json
import sys

if len(sys.argv) < 2:
    print("Usage: python3 parse-trivy.py <trivy-report.json>")
    sys.exit(1)

report_path = sys.argv[1]
with open(report_path, "r", encoding="utf-8") as f:
    data = json.load(f)

critical = 0
high = 0

for result in data.get("Results", []):
    for vuln in result.get("Vulnerabilities") or []:
        sev = vuln.get("Severity", "").upper()
        if sev == "CRITICAL":
            critical += 1
        elif sev == "HIGH":
            high += 1

summary = {
    "trivyCritical": critical,
    "trivyHigh": high,
    "scanStatus": "WARN" if critical > 0 else "PASS",
}
print(json.dumps(summary, indent=2))
