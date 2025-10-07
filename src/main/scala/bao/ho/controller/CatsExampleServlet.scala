package bao.ho.controller

import cats.effect.kernel.Async
import io.circe.generic.auto._
import cats.Functor
import cats.implicits.toFlatMapOps
import org.scalatra.ScalatraServlet

import scala.concurrent.duration.DurationInt

/**
  * Example servlet exposing F-based (cats-effect IO) endpoints using CatsAsyncRoutes and MetricsSupport.
  */
class CatsExampleServlet[F[_]](implicit val F: Async[F], protected val toFutureInstance: ToFuture[F])
    extends CatsAsyncServlet[F] with ScalatraServlet{

  // Provide Functor[F] for implicit JSON encoding in CatsAsyncRoutes
  override protected implicit val functorF: Functor[F] = F

  private def pickStatusWeighted(): Int = {
    val r = math.random() * 100.0
    if (r <= 90.0) 200
    else if (r > 90.0 && r <= 92.0) 400
    else if (r > 92.0 && r <= 97.0) 404
    else if (r > 97.0 && r <= 99.0) 500
    else 504
  }

  private case class ApiResponse(message: String, status: Int)

  // Simple IO-based routes
  getFS("/hello") {
    F.delay { val s = pickStatusWeighted()
      (s, ApiResponse("hello from F", s))
    }
  }

  postFS("/echo") {
    val len = request.contentLength
    F.delay { val s = pickStatusWeighted(); (s, ApiResponse(s"body-size=" + len, s)) }
  }

  putFS("/work") {
    // simulate async work then set a weighted status
    F.sleep(150.millis).flatMap(_ => F.delay { val s = pickStatusWeighted(); (s, ApiResponse("done", s)) })
  }

  deleteFS("/bye") {
    F.delay { val s = pickStatusWeighted(); (s, ApiResponse("bye", s)) }
  }
}
