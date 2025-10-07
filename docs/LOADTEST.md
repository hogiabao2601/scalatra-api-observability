# Load Testing Guide (k6 + Prometheus + Grafana)

This guide explains how to generate load against the Scalatra API using k6, visualize metrics in Grafana, and export a markdown report.

## Scenarios covered
- **smoke**: Quick sanity check at low VUs for ~30s.
- **load**: Sustained normal traffic (default 5 minutes).
- **stress**: Gradual ramp-up to higher VUs, then ramp down.
- **spike**: Sudden jump to high VUs to test resilience.
- **soak**: Long steady moderate load to detect leaks.
- **breakpoint**: Increase load stepwise to identify failure thresholds.

Backed by `scripts/loadtest/scenarios.js`. Thresholds:
- Error rate < 5%.
- http_req_duration p90 < 500ms, p99 < 2000ms.

## Prerequisites
- Docker (for k6 container)
- Docker Compose stack running: `docker compose up --build`
  - API: http://localhost:8080
  - Prometheus: http://localhost:9090
  - Grafana: http://localhost:3000

## Running k6
Use the wrapper script to run any scenario and export a JSON summary + Markdown report.

### All options (env vars)
- **SCENARIO**: `smoke|load|stress|spike|soak|breakpoint` (default: `smoke` if not passed as arg)
- **BASE_URL**: Target, default `http://localhost:8080`
  - Docker Compose service DNS: `http://scalatra:8080`
  - Host port from container: `http://host.docker.internal:8080`
- **COMPOSE_NETWORK**: Docker network to attach k6 container to (so service DNS resolves)
  - Example: `scalatra-api-observability_default`
- **DUR_SHORT, DUR_MED, DUR_LONG**: Durations used by scenarios (e.g., `30s`, `5m`, `30m`)
- **VUS_LOW, VUS_MED, VUS_HIGH**: VU levels used by scenarios (integers)

The script also writes outputs to `reports/`:
- JSON: `k6-<scenario>-<timestamp>.json`
- Markdown: `k6-<scenario>-<timestamp>.md`

### Examples
```bash
# Smoke test against host (when API is listening on localhost:8080)
scripts/loadtest/run_k6.sh smoke

# Stress test inside compose network (service DNS)
COMPOSE_NETWORK=scalatra-api-observability_default \
BASE_URL=http://scalatra:8080 \
scripts/loadtest/run_k6.sh stress

# Spike with higher VUs and custom duration
SCENARIO=spike VUS_HIGH=200 DUR_MED=10m scripts/loadtest/run_k6.sh

# From container to host-published port
BASE_URL=http://host.docker.internal:8080 scripts/loadtest/run_k6.sh smoke
```

### Generate Markdown from an existing JSON
```bash
scripts/loadtest/to_markdown.sh reports/k6-...json reports/my-report.md
```
Notes:
- `to_markdown.sh` expects k6 NDJSON produced by `-o json=...` (the wrapper already does this).
- Requires `jq` installed on your host.

## Viewing metrics in Grafana
- Open Grafana: http://localhost:3000 (admin / admin by default)
- Dashboards (auto-provisioned):
  - `API Overview`
  - `Scalatra RED (Requests, Errors, Duration)`
  - `JVM Overview`
- Use Explore to test Prometheus queries if panels look empty.

## Prometheus scraping
`prometheus.yml` scrapes the app at `scalatra:8080/metrics` every 5s. Confirm target is UP in Prometheus (http://localhost:9090/targets).

## Customizing scenarios
Environment variables read by `scripts/loadtest/scenarios.js`:
- `BASE_URL`
- `SCENARIO`
- `DUR_SHORT`, `DUR_MED`, `DUR_LONG`
- `VUS_LOW`, `VUS_MED`, `VUS_HIGH`

## Report generation
The wrapper:
- Runs k6 in Docker and writes a JSON stream via `-o json` to `reports/`.
- Converts key stats to Markdown using `scripts/loadtest/to_markdown.sh`.

## Troubleshooting
- **Connection refused to localhost:8080** from k6 container: use `BASE_URL=http://scalatra:8080` and set `COMPOSE_NETWORK=<repo>_default`, or use `BASE_URL=http://host.docker.internal:8080`.
- **No data in Grafana**: ensure traffic generated; check Prometheus targets UP; verify datasource UID is `prometheus`.
- **Markdown report not generated**: ensure `jq` is installed; see script output for JSON/MD paths.

## Tips
- While testing via docker-compose from the host, use `BASE_URL=http://localhost:8080`.
- While running k6 inside Docker (as this guide), to hit the service container-to-container, use `BASE_URL=http://scalatra:8080`.
- Tweak `prometheus.yml` scrape_interval if you need higher resolution.
