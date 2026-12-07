
#!/usr/bin/env bash

set -euo pipefail

IMAGE_TAG="${1:?Usage: scan-image.sh <image:tag> [output.json]}"

OUTPUT_FILE="${2:-trivy-image-report.json}"

TMPDIR="$(mktemp -d)"

export TMPDIR

trap 'rm -rf "$TMPDIR"' EXIT

# Never reuse a report from a previous failed scan.
rm -f -- "$OUTPUT_FILE"

echo "[TRIVY] Scanning container image: $IMAGE_TAG"

trivy image \
    --timeout 60m \
    --db-repository ghcr.io/aquasecurity/trivy-db:2 \
    --java-db-repository public.ecr.aws/aquasecurity/trivy-java-db:1 \
    --scanners vuln \
    --exit-code 0 \
    --format json \
    --output "$OUTPUT_FILE" \
    "$IMAGE_TAG"

test -s "$OUTPUT_FILE"

echo "[TRIVY] Image report saved to $OUTPUT_FILE"

trivy convert \
    --format table \
    --severity HIGH,CRITICAL \
    "$OUTPUT_FILE"

echo "[TRIVY] Scan completed"
