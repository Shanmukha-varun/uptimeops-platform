#!/usr/bin/env bash
set -e

IMAGE_TAG="${1:?Usage: ./scan-image.sh <image:tag> [output.json]}"
OUTPUT_FILE="${2:-trivy-image-report.json}"

export TMPDIR="$HOME/trivy-tmp"
mkdir -p "$TMPDIR"

echo "[TRIVY] Scanning container image: $IMAGE_TAG"
trivy image --scanners vuln --severity HIGH,CRITICAL --format json --output "$OUTPUT_FILE" "$IMAGE_TAG"
trivy image --scanners vuln --severity HIGH,CRITICAL --format table "$IMAGE_TAG" | head -n 30
rm -rf "$TMPDIR"
echo "[TRIVY] Image report saved to $OUTPUT_FILE"
