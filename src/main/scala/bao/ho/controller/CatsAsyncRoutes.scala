package bao.ho.controller

import org.scalatra.{RouteMatcher, ScalatraServlet}
import org.scalatra.ActionResult

import scala.concurrent.Future
import io.circe.Encoder

/**
  * CatsAsyncRoutes adds helpers to define routes whose bodies return F[A].
  * The effect is converted to a Scala Future via a polymorphic ToFuture typeclass
  * so Scalatra can handle it asynchronously.
  *
  * Mix this into a servlet that also extends `MetricsSupport` to get metrics automatically.
  */
trait CatsAsyncRoutes[F[_]] { self: ScalatraServlet =>

  protected implicit def toFutureInstance: ToFuture[F]
  protected implicit def functorF: cats.Functor[F]
  protected def toJson[A: Encoder](a: A): String

  private def toFuture[A](fa: F[A]): Future[A] = toFutureInstance.unsafeToFuture(fa)

  private def asJsonResult[A: Encoder](a: A): ActionResult =
    ActionResult(status = response.getStatus, body = toJson(a), headers = Map("Content-Type" -> "application/json"))

  private def asJsonResultWithStatus[A: Encoder](sa: (Int, A)): ActionResult =
    ActionResult(status = sa._1, body = toJson(sa._2), headers = Map("Content-Type" -> "application/json"))

  def getF[A: Encoder](path: RouteMatcher)(fa: => F[A]): Unit =
    get(path) { toFuture(functorF.map(fa)(asJsonResult[A])) }

  def postF[A: Encoder](path: RouteMatcher)(fa: => F[A]): Unit =
    post(path) { toFuture(functorF.map(fa)(asJsonResult[A])) }

  def putF[A: Encoder](path: RouteMatcher)(fa: => F[A]): Unit =
    put(path) { toFuture(functorF.map(fa)(asJsonResult[A])) }

  def patchF[A: Encoder](path: RouteMatcher)(fa: => F[A]): Unit =
    patch(path) { toFuture(functorF.map(fa)(asJsonResult[A])) }

  def deleteF[A: Encoder](path: RouteMatcher)(fa: => F[A]): Unit =
    delete(path) { toFuture(functorF.map(fa)(asJsonResult[A])) }

  // Variants that let the route set the HTTP status explicitly without mutating response later
  def getFS[A: Encoder](path: RouteMatcher)(fa: => F[(Int, A)]): Unit =
    get(path) { toFuture(functorF.map(fa)(asJsonResultWithStatus[A])) }

  def postFS[A: Encoder](path: RouteMatcher)(fa: => F[(Int, A)]): Unit =
    post(path) { toFuture(functorF.map(fa)(asJsonResultWithStatus[A])) }

  def putFS[A: Encoder](path: RouteMatcher)(fa: => F[(Int, A)]): Unit =
    put(path) { toFuture(functorF.map(fa)(asJsonResultWithStatus[A])) }

  def patchFS[A: Encoder](path: RouteMatcher)(fa: => F[(Int, A)]): Unit =
    patch(path) { toFuture(functorF.map(fa)(asJsonResultWithStatus[A])) }

  def deleteFS[A: Encoder](path: RouteMatcher)(fa: => F[(Int, A)]): Unit =
    delete(path) { toFuture(functorF.map(fa)(asJsonResultWithStatus[A])) }
}

trait ToFuture[F[_]] {
  def unsafeToFuture[A](fa: F[A]): Future[A]
}
