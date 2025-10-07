# Scalatra API Observability

This project is a Scalatra 3 (Jakarta) sample API with Prometheus metrics and a Dockerized stack (Tomcat 11 + Prometheus + Grafana).

## Prerequisites
- Docker and Docker Compose

## Run with Docker Compose

1) Build the app image and start all services:
```bash
docker compose up --build
```
This performs a multi-stage build that compiles the Scala project with sbt inside the builder image and produces a WAR, which is then deployed on Tomcat 11.

2) Services
- API (Tomcat): http://localhost:8080/
  - Example route: http://localhost:8080/expensive-call
  - Metrics: http://localhost:8080/metrics/
- Prometheus: http://localhost:9090/
- Grafana: http://localhost:3000/
  - Credentials: admin / admin (from `docker-compose.yml`)

## Run entire stack and execute load testing from local

1) Start the full stack (API + Prometheus + Grafana):
```bash
docker compose up --build
```

2) Sanity-check the API from your host:
```bash
curl -i http://localhost:8080/expensive-call
```

3) Run load tests from your host using the provided k6 wrapper (results saved to `reports/`):
```bash
# Smoke test against local API
scripts/loadtest/run_k6.sh smoke

# Stress or spike scenarios
scripts/loadtest/run_k6.sh stress
scripts/loadtest/run_k6.sh spike

# Customize base URL and concurrency
BASE_URL=http://localhost:8080 VUS_HIGH=200 scripts/loadtest/run_k6.sh spike
```

4) Observe metrics and dashboards:
- Prometheus targets: http://localhost:9090/targets
- Grafana UI: http://localhost:3000/ (admin / admin)

More scenarios, options, and report details are documented in `docs/LOADTEST.md`.

3) Logs
```bash
docker compose logs -f scalatra
```

4) Rebuild after code changes
```bash
docker compose build scalatra
# or force full rebuild without cache
DOCKER_BUILDKIT=1 docker compose build --no-cache scalatra
```

## Project layout
- `src/main/scala/ScalatraBootstrap.scala`: mounts servlets (`/metrics/*` and `/*`).
- `src/main/scala/bao/ho/controller/`: routes and metrics endpoint.
- `src/main/scala/bao/ho/registry/MetricsRegistry.scala`: Prometheus counters/histograms.
- `src/main/scala/bao/ho/TomcatLauncher.scala`: embedded Tomcat launcher for local dev (optional).
- `src/main/webapp/WEB-INF/web.xml`: Jakarta web descriptor with `ScalatraListener`.
- `Dockerfile`: multi-stage build (sbt -> WAR -> Tomcat 11 runtime).
- `docker-compose.yml`: runs API + Prometheus + Grafana.
- `prometheus.yml`: Prometheus scrape config.
- `grafana/provisioning/`: example provisioning.

## Local run without Docker (optional)
You can start the embedded Tomcat launcher directly:
```bash
sbt run
# or override port
PORT=9090 sbt run
```
Then visit:
- API: http://localhost:9090/
- Metrics: http://localhost:9090/metrics/

## Troubleshooting
- If the API is not reachable, check container logs:
```bash
docker compose logs -f scalatra
```
- If Grafana shows no dashboards, ensure provisioning files are mounted via `docker-compose.yml` and refresh the browser.
- If the build fails during the sbt stage, ensure your network can reach `repo.scala-sbt.org`. Re-run with `--no-cache` to retry dependency resolution.

