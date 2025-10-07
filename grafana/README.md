# Grafana Provisioning and Dashboards

This folder contains auto-provisioning for Grafana and a pre-built dashboard to visualize the API RED metrics (Requests, Errors, Duration) and HTTP status breakdown.

## Structure
- `provisioning/datasources/datasource.yml`
  - Defines a Prometheus datasource at `http://prometheus:9090`.
  - Marked as default and loaded on Grafana startup.
- `provisioning/dashboards/dashboards.yml`
  - Registers a file-based dashboard provider that loads JSON dashboards from the same directory.
- `provisioning/dashboards/scalatra-red.json`
  - A RED-style dashboard with panels for:
    - Requests per second
    - Error rate
    - Requests by HTTP status
    - Request latency p90/p99 (ms)
    - Errors per second

## How it works (auto-provisioning)
- `docker-compose.yml` mounts `./grafana/provisioning` into the Grafana container at `/etc/grafana/provisioning`.
- On startup, Grafana reads `datasource.yml` and `dashboards.yml` and loads the Prometheus datasource and dashboards.
- Any updates to the JSON file are picked up periodically (`updateIntervalSeconds`), or you can restart Grafana to reload immediately.

## Metrics queried (Prometheus)
Exposed by the app via `/metrics` using Prometheus Java client:
- `api_requests_total{method, path}`
- `api_errors_total{method, path}`
- `api_requests_status_total{method, path, status}`
- `api_request_latency_seconds_bucket{le, method, path}` (+ `_sum`, `_count`)

Key PromQL used in panels:
- Requests per second:
  - `sum(rate(api_requests_total[1m])) by (path)`
- Error rate:
  - `sum(rate(api_errors_total[1m])) / sum(rate(api_requests_total[1m]))`
- Requests by HTTP status (last 5m):
  - `sum(increase(api_requests_status_total[5m])) by (status)`
- Latency quantiles (ms):
  - `histogram_quantile(0.90, sum by (le) (rate(api_request_latency_seconds_bucket[1m]))) * 1000`
  - `histogram_quantile(0.99, sum by (le) (rate(api_request_latency_seconds_bucket[1m]))) * 1000`

## How to customize
- Add new dashboards:
  - Drop additional `*.json` files into `provisioning/dashboards/`.
  - They will be auto-loaded per `dashboards.yml`.
- Change datasource:
  - Edit `provisioning/datasources/datasource.yml` (e.g., URL, authentication).
- Change refresh interval / time range:
  - Edit `scalatra-red.json` (fields: `refresh`, `time`).
- Add variables:
  - Modify the `templating` section in the dashboard JSON to add label filters.

## Troubleshooting
- Dashboard not visible:
  - Ensure Grafana container mounts `./grafana/provisioning` as `/etc/grafana/provisioning` (see `docker-compose.yml`).
  - Check Grafana logs for provisioning errors: `docker compose logs -f grafana`.
- No data:
  - Confirm Prometheus target is UP: http://localhost:9090/targets
  - Ensure the API is being hit (e.g., run load tests).

## References
- Grafana provisioning docs: https://grafana.com/docs/grafana/latest/administration/provisioning/
- Prometheus query language (PromQL): https://prometheus.io/docs/prometheus/latest/querying/basics/
- Prometheus Java client: https://github.com/prometheus/client_java
