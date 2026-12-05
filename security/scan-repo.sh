#!/usr/bin/env bash
set -e

TARGET_DIR="${1:-.}"
OUTPUT_FILE="${2:-trivy-fs-report.json}"

echo "[TRIVY] Scanning repository filesystem: $TARGET_DIR"
trivy fs --scanners vuln,misconfig --severity HIGH,CRITICAL --format json --output "$OUTPUT_FILE" "$TARGET_DIR"
echo "[TRIVY] Filesystem report saved to $OUTPUT_FILE"
