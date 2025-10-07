package bao.ho.registry

import io.prometheus.client.{Counter, Histogram}
import io.prometheus.client.hotspot.DefaultExports

object MetricsRegistry {
  // Register JVM (hotspot) default collectors: memory, GC, threads, classloading, CPU, etc.
  // Safe to call multiple times; Prometheus client ignores duplicate registrations.
  DefaultExports.initialize()

  val requestCounter: Counter = Counter.build()
    .name("api_requests_total")
    .help("Total API requests")
    .labelNames("method", "path")
    .register()

  val errorCounter: Counter = Counter.build()
    .name("api_errors_total")
    .help("Total API errors")
    .labelNames("method", "path")
    .register()

  val requestStatusCounter: Counter = Counter.build()
    .name("api_requests_status_total")
    .help("Total API requests by HTTP status")
    .labelNames("method", "path", "status")
    .register()

  val requestLatency: Histogram = Histogram.build()
    .name("api_request_latency_seconds")
    .help("API request latency in seconds")
    .labelNames("method", "path")
    .buckets(0.01, 0.05, 0.1, 0.25, 0.5, 1, 2, 5)
    .register()
}
