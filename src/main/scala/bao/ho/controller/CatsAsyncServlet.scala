package bao.ho.controller

import org.scalatra.ScalatraServlet
import org.scalatra.FutureSupport
import io.circe.syntax._
import io.circe.Encoder
import scala.concurrent.ExecutionContext

/**
  * Base servlet to support F[_] async routes.
  * - Extends `MetricsSupport` to auto-instrument all routes.
  * - Mixes in `CatsAsyncRoutes[F]` to expose getF/postF/putF/patchF/deleteF helpers.
  */
abstract class CatsAsyncServlet[F[_]]
    extends MetricsSupport
    with CatsAsyncRoutes[F]
    with ScalatraServlet
    with FutureSupport {

  // ExecutionContext required by FutureSupport to complete Futures returned by actions
  protected implicit def executor: ExecutionContext = ExecutionContext.global

  // Circe helper to render any encodable value as compact JSON
  protected final def toJson[A: Encoder](a: A): String = a.asJson.noSpaces

  // Provide Functor[F] for mapping F[A] to F[String] during JSON encoding in CatsAsyncRoutes
  protected implicit def functorF: cats.Functor[F]
}
