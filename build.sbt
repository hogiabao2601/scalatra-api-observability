ThisBuild / version := "0.1.0-SNAPSHOT"

ThisBuild / scalaVersion := "2.13.17"

// Dependency versions (centralized)
lazy val scalatraV  = "3.0.0-M5-jakarta"
lazy val logbackV   = "1.5.19"
lazy val prometheusV = "0.16.0"
lazy val tomcatV    = "11.0.11"
lazy val catsV      = "2.13.0"
lazy val catsEffectV= "3.6.3"
lazy val circeV     = "0.14.15"

//enablePlugins(TomcatPlugin)

lazy val root = (project in file("."))
  .settings(
    name := "scalatra-api-observability",
    description := "Scalatra API Observability",
    version := "0.1.0-SNAPSHOT",
    Compile / mainClass := Some("bao.ho.TomcatLauncher"),
    libraryDependencies ++= Seq(
      "org.scalatra" %% "scalatra" % scalatraV,
      // Circe JSON
      "io.circe" %% "circe-core" % circeV,
      "io.circe" %% "circe-generic" % circeV,
      "io.circe" %% "circe-parser" % circeV,
      "org.scalatra" %% "scalatra-scalatest" % scalatraV % "test",
      "ch.qos.logback" % "logback-classic" % logbackV % "runtime",
      "io.prometheus" % "simpleclient" % prometheusV,
      "io.prometheus" % "simpleclient_hotspot" % prometheusV,
      "io.prometheus" % "simpleclient_servlet_jakarta" % prometheusV,
      "io.prometheus" % "simpleclient_httpserver" % prometheusV,
      "org.apache.tomcat.embed" % "tomcat-embed-core" % tomcatV,
      "org.apache.tomcat.embed" % "tomcat-embed-jasper" % tomcatV,
      "org.typelevel" %% "cats-core" % catsV,
      "org.typelevel" %% "cats-effect" % catsEffectV
    )
  )
  .enablePlugins(SbtWar)
