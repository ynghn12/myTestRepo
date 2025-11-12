package com.example

import akka.actor.typed.scaladsl.Behaviors
import akka.actor.typed.{ActorSystem, Scheduler}
import akka.http.scaladsl.Http
import akka.http.scaladsl.model.StatusCodes
import akka.http.scaladsl.server.Directives._
import akka.http.scaladsl.server.Route
import akka.http.scaladsl.server.directives.DebuggingDirectives
import akka.http.scaladsl.server.directives.LoggingMagnet
import akka.stream.Materializer
import akka.event.Logging
import akka.http.scaladsl.marshallers.sprayjson.SprayJsonSupport._
import spray.json._

import scala.concurrent.duration.Duration
import scala.concurrent.{Await, ExecutionContext}
import scala.util.{Failure, Success}
import java.time.Instant

/**
 * Simple HTTP endpoint intended to run inside a Kubernetes environment.
 *
 * The service exposes a POST /api/payload route that accepts arbitrary JSON bodies.
 * The request body is echoed back together with a timestamp so that callers know
 * the request was processed.  The service listens on 0.0.0.0 by default so it can
 * be reached from other pods or services within the cluster.
 */
object KubernetesJsonEndpointApp extends App {

  private implicit val system: ActorSystem[Nothing] = ActorSystem(Behaviors.empty, "k8s-json-endpoint")
  private implicit val executionContext: ExecutionContext = system.executionContext
  private implicit val scheduler: Scheduler = system.scheduler
  private implicit val materializer: Materializer = Materializer(system)

  private val interface: String = sys.env.getOrElse("SERVICE_INTERFACE", "0.0.0.0")
  private val port: Int = sys.env.get("SERVICE_PORT").flatMap(_.toIntOption).getOrElse(8080)

  private val route: Route = DebuggingDirectives.logRequestResult(LoggingMagnet(_ => Logging.getLogger(system.classicSystem, "k8s-json-endpoint"))) {
    pathPrefix("api") {
      path("payload") {
        post {
          entity(as[JsValue]) { payload =>
            val response = JsObject(
              "status" -> JsString("ok"),
              "receivedAt" -> JsString(Instant.now().toString),
              "payload" -> payload
            )
            complete(StatusCodes.OK, response)
          }
        }
      }
    }
  }

  private val bindingFuture = Http().newServerAt(interface, port).bind(route)

  bindingFuture.onComplete {
    case Success(binding) =>
      val address = binding.localAddress
      system.log.info("HTTP server started at http://{}:{}/api/payload", address.getHostString, address.getPort)
    case Failure(exception) =>
      system.log.error("Failed to bind HTTP endpoint", exception)
      system.terminate()
  }

  sys.addShutdownHook {
    Await.result(bindingFuture.flatMap(_.unbind()), Duration.Inf)
    Await.result(system.terminate(), Duration.Inf)
  }

  Await.result(system.whenTerminated, Duration.Inf)
}
