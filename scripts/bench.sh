#!/usr/bin/env bash
# Warm-up + N sequential broad searches against a running API; prints p50/p95/max in ms.
# Usage: scripts/bench.sh [base-url] [runs]
set -euo pipefail
BASE="${1:-http://localhost:8080}"
RUNS="${2:-60}"
URLS=(
  "/api/products/search?q=&page=0&size=20"
  "/api/products/search?q=item&page=0&size=100"
  "/api/products/search?q=item&category=TOOLS&page=500&size=20"
  "/api/products/search?q=alpha&page=0&size=20"
)
for _ in 1 2 3 4 5 6 7 8 9 10; do curl -sf -o /dev/null "$BASE${URLS[0]}"; done
for ((i = 0; i < RUNS; i++)); do
  curl -sf -o /dev/null -w '%{time_total}\n' "$BASE${URLS[i % ${#URLS[@]}]}"
done | sort -n | awk '{ t[NR] = $1 * 1000 } END {
  p50 = t[int((NR - 1) * 0.50) + 1]; p95 = t[int((NR - 1) * 0.95) + 1]
  printf "runs=%d p50=%.1fms p95=%.1fms max=%.1fms\n", NR, p50, p95, t[NR]
}'
