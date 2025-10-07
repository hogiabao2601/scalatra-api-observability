#!/usr/bin/env bash
set -euo pipefail

INPUT_JSON="${1:-}"
OUTPUT_MD="${2:-}"

if [[ -z "${INPUT_JSON}" || -z "${OUTPUT_MD}" ]]; then
  echo "Usage: $0 <k6_results.json> <report.md>" >&2
  exit 1
fi

if ! command -v jq >/dev/null 2>&1; then
  echo "ERROR: jq is required to generate the markdown report." >&2
  exit 1
fi

# Extract basic stats using jq from k6 NDJSON (-o json) output
# Use slurp (-s) to read all lines into an array, and access .data.value (object)
TOTAL_REQS=$(jq -s '[.[] | select(.type=="Point" and .metric=="http_reqs") | .data.value] | add // 0' "${INPUT_JSON}")

# http_req_failed is a Rate in k6; take the last observed value (0..1)
FAILED_RATE=$(jq -s '[.[] | select(.type=="Rate" and .metric=="http_req_failed") | .data.value] | last // 0' "${INPUT_JSON}" 2>/dev/null || echo 0)

# Latency percentiles derived from the stream of values (ms)
_DURS=$(jq -s '[.[] | select(.type=="Trend" and .metric=="http_req_duration") | .data.value] | sort' "${INPUT_JSON}")
P50=$(jq '.[length/2|floor] // 0' <<< "${_DURS}")
P90=$(jq '.[(length*0.90|floor)] // 0' <<< "${_DURS}")
P95=$(jq '.[(length*0.95|floor)] // 0' <<< "${_DURS}")
P99=$(jq '.[(length*0.99|floor)] // 0' <<< "${_DURS}")

# Status code breakdown from http_reqs points
STATUS_JSON=$(jq -s '[.[]
  | select(.type=="Point" and .metric=="http_reqs")
  | {status: (.tags.status // "unknown"), v: .data.value}
] | group_by(.status)
  | map({status: .[0].status, count: (map(.v)|add)})
  | sort_by(.count) | reverse' "${INPUT_JSON}")

# Top endpoints by request count (method+url)
TOP_ENDPOINTS_JSON=$(jq -s '[.[]
  | select(.type=="Point" and .metric=="http_reqs")
  | {m: (.tags.method // ""), u: (.tags.url // ""), v: .data.value}
] | group_by(.m, .u)
  | map({method: (.[0].m), url: (.[0].u), count: (map(.v)|add)})
  | sort_by(.count) | reverse | .[:10]' "${INPUT_JSON}")

# Checks pass rate (last)
CHECKS_RATE=$(jq -s '[.[] | select(.metric=="checks") | .data.value] | last // empty' "${INPUT_JSON}")

# Compose report metadata
SCENARIO_NAME=$(basename "${INPUT_JSON}" .json)
DATE_STR=$(date -r "${INPUT_JSON}" +"%Y-%m-%d %H:%M:%S" 2>/dev/null || date +"%Y-%m-%d %H:%M:%S")

cat > "${OUTPUT_MD}" <<EOF
# k6 Load Test Report

- Scenario file: ${SCENARIO_NAME}
- Generated: ${DATE_STR}

## Summary
- Total requests: ${TOTAL_REQS}
- Failed rate: ${FAILED_RATE}
- Latency (ms):
  - p50: ${P50}
  - p90: ${P90}
  - p95: ${P95}
  - p99: ${P99}

## Status code distribution

| Status | Count |
|--------|-------|
$(jq -r '.[] | "| " + (.status|tostring) + " | " + (.count|tostring) + " |"' <<< "${STATUS_JSON}")

## Top endpoints by requests

| Method | URL | Count |
|--------|-----|-------|
$(jq -r '.[] | "| " + .method + " | " + .url + " | " + (.count|tostring) + " |"' <<< "${TOP_ENDPOINTS_JSON}")

## Notes
- Thresholds: p(90)<500ms, p(99)<2000ms, error rate < 5%.
$(if [[ -n "${CHECKS_RATE}" ]]; then echo "- Checks rate (last observed): ${CHECKS_RATE}"; fi)
- See Grafana for live dashboards at http://localhost:3000/.
EOF

echo "Markdown report written to ${OUTPUT_MD}" >&2
