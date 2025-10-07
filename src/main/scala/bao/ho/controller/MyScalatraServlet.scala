package bao.ho.controller

// Uses local MetricsSupport (in this package) which extends ScalatraServlet and auto-instruments routes

class MyScalatraServlet extends MetricsSupport {
  get("/expensive-call") {
    Thread.sleep(200) // simulate work
    "Heavy API result"
  }

  post("/items") {
    if (math.random() > 0.5) throw new RuntimeException("DB error!")
    "Item created"
  }
}
