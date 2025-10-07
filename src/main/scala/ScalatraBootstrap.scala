import bao.ho.controller.{MetricsEndpoint, MyScalatraServlet}
import jakarta.servlet.ServletContext
import org.scalatra._
import bao.ho.controller.{CatsExampleServlet, ToFuture}
import cats.effect.IO
import cats.effect.unsafe.implicits.global

class ScalatraBootstrap extends LifeCycle {
  override def init(context: ServletContext): Unit = {
    context.mount(new MetricsEndpoint, "/metrics/*")
    context.mount(new MyScalatraServlet, "/*")
    // Provide ToFuture instance for IO so CatsExampleServlet[IO] can be constructed
    implicit val toFutureIO: ToFuture[IO] = new ToFuture[IO] {
      def unsafeToFuture[A](fa: IO[A]): scala.concurrent.Future[A] = fa.unsafeToFuture()
    }
    context.mount(new CatsExampleServlet[IO], "/cats/*")
  }
}
