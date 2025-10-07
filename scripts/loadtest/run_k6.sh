#!/usr/bin/env bash
set -euo pipefail

# Simple wrapper to run k6 scenarios and generate a markdown report
# Requirements: docker, jq
# Usage examples:
#   scripts/loadtest/run_k6.sh smoke
#   BASE_URL=http://scalatra:8080 scripts/loadtest/run_k6.sh stress
#   SCENARIO=spike VUS_HIGH=200 scripts/loadtest/run_k6.sh

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
SCENARIO="${1:-${SCENARIO:-smoke}}"
BASE_URL_DEFAULT="http://localhost:8080"
BASE_URL="${BASE_URL:-$BASE_URL_DEFAULT}"
TIMESTAMP="$(date +%Y%m%d-%H%M%S)"
REPORT_DIR="${REPO_ROOT}/reports"
mkdir -p "${REPORT_DIR}"
SUMMARY_JSON="${REPORT_DIR}/k6-${SCENARIO}-${TIMESTAMP}.json"
REPORT_MD="${REPORT_DIR}/k6-${SCENARIO}-${TIMESTAMP}.md"

# Pass-through optional envs
ENV_ARGS=(
  "-e" "SCENARIO=${SCENARIO}"
  "-e" "BASE_URL=${BASE_URL}"
)

# Optional: attach k6 container to a specific Docker network (e.g., <repo>_default)
# So service names like "scalatra" resolve inside the container
NETWORK_ARGS=()
if [[ -n "${COMPOSE_NETWORK:-}" ]]; then
  NETWORK_ARGS=("--network" "${COMPOSE_NETWORK}")
fi

for var in DUR_SHORT DUR_MED DUR_LONG VUS_LOW VUS_MED VUS_HIGH; do
  if [[ -n "${!var-}" ]]; then
    ENV_ARGS+=("-e" "${var}=${!var}")
  fi
done

# Run k6 in Docker attached to the default bridge network. When testing docker-compose services,
# set BASE_URL to http://scalatra:8080 so the container can reach the service by name.

docker run --rm \
  ${NETWORK_ARGS[@]:-} \
  -v "${REPO_ROOT}/scripts/loadtest:/scripts" \
  -w /scripts \
  "-e" "K6_SUMMARY_EXPORT=/tmp/summary.json" \
  "${ENV_ARGS[@]}" \
  grafana/k6:latest run /scripts/scenarios.js || true

# Fetch summary file from container is not possible after exit, so we rerun to capture stdout JSON
# Alternative approach: Use -o json to write results to a mounted file

docker run --rm \
  ${NETWORK_ARGS[@]:-} \
  -v "${REPO_ROOT}/scripts/loadtest:/scripts" \
  -v "${REPORT_DIR}:/out" \
  -w /scripts \
  "${ENV_ARGS[@]}" \
  grafana/k6:latest run -o json=/out/tmp_results.json /scripts/scenarios.js || true

if [[ -f "${REPORT_DIR}/tmp_results.json" ]]; then
  mv "${REPORT_DIR}/tmp_results.json" "${SUMMARY_JSON}"
else
  echo "WARN: k6 did not produce JSON output. Creating a minimal placeholder." >&2
  echo '{}' > "${SUMMARY_JSON}"
fi

# Generate markdown report
"${SCRIPT_DIR}/to_markdown.sh" "${SUMMARY_JSON}" "${REPORT_MD}"

echo "Summary JSON: ${SUMMARY_JSON}"
echo "Report MD:     ${REPORT_MD}"
