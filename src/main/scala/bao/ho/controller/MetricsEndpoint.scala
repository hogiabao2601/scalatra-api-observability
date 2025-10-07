package bao.ho.controller

import io.prometheus.client.servlet.jakarta.exporter.MetricsServlet
import org.scalatra.ScalatraServlet

class MetricsEndpoint extends ScalatraServlet {
  get("/") {
    (new MetricsServlet).service(request, response)
  }
}
