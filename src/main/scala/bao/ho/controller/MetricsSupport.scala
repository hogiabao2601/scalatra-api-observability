package bao.ho.controller

import bao.ho.registry.MetricsRegistry
import io.prometheus.client.Histogram.Timer
import org.scalatra.ScalatraServlet
import scala.util.chaining._
import org.slf4j.LoggerFactory

/**
 * MetricsSupport auto-instruments all routes via Scalatra `before`/`after` filters.
 * Servlets can continue to use plain `get/post/put/patch/delete` without wrappers.
 *
 * Metrics labels:
 * - method: HTTP method from request
 * - path: servletPath + pathInfo (best-effort stable label)
 *
 * Collected metrics:
 * - api_requests_total{method, path}
 * - api_request_latency_seconds{method, path}
 * - api_requests_status_total{method, path, status}
 * - api_errors_total{method, path}
 */
trait MetricsSupport  { self: ScalatraServlet =>

  private val TimerKey = "__metrics_timer__"
  private val StartedAtKey = "__metrics_started_at__"
  private val log = LoggerFactory.getLogger(getClass)

  private def currentPath: String = {
    val servletPath = Option(request.getServletPath).getOrElse("")
    val pathInfo = Option(request.getPathInfo).getOrElse("")
    (servletPath + pathInfo).pipe(p => if (p.isEmpty) "/" else p)
  }

  before() {
    val method = request.getMethod
    val path = currentPath
    contentType = "application/json"
    MetricsRegistry.requestCounter.labels(method, path).inc()
    val timer: Timer = MetricsRegistry.requestLatency.labels(method, path).startTimer()
    request.setAttribute(TimerKey, timer)
    request.setAttribute(StartedAtKey, System.nanoTime())
    log.debug(s"REQ start method={} path={}", method, path)
  }

  after() {
    val method = request.getMethod
    val path = currentPath
    val status = response.getStatus
    MetricsRegistry.requestStatusCounter.labels(method, path, status.toString).inc()
    if (status >= 500) {
      MetricsRegistry.errorCounter.labels(method, path).inc()
    }
    Option(request.getAttribute(TimerKey).asInstanceOf[Timer]).foreach(_.observeDuration())
    val elapsedMs = Option(request.getAttribute(StartedAtKey).asInstanceOf[Long])
      .map(start => (System.nanoTime() - start) / 1e6)
      .getOrElse(-1.0)
    log.info(s"REQ end method={} path={} status={} elapsedMs={}", method, path, Int.box(status), Double.box(elapsedMs))
  }

  // Ensure exceptions produce a JSON body and get logged
  error {
    case t: Throwable =>
      val method = request.getMethod
      val path = currentPath
      log.error(s"Unhandled exception for method={} path={}", method, path, t)
      status = 500
      contentType = "application/json"
      s"""{"message":"internal-server-error","status":500}"""
  }
}
