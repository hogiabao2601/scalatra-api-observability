package bao.ho

import org.apache.catalina.startup.Tomcat
import org.apache.catalina.Context
import java.io.File

object TomcatLauncher extends App {
  // Configurable port via env, default 8080
  private val port: Int = sys.env.get("PORT").flatMap(p => scala.util.Try(p.toInt).toOption).getOrElse(8080)

  val baseDir = new File("target/tomcat").getAbsolutePath
  val webappDir = new File("src/main/webapp").getAbsolutePath

  val tomcat = new Tomcat()
  tomcat.setBaseDir(baseDir)
  tomcat.setPort(port)
  tomcat.getConnector // trigger default connector creation

  // Deploy webapp at root
  val ctx: Context = tomcat.addWebapp("", webappDir)
  // Ensure ScalatraBootstrap is discovered
  ctx.addApplicationListener("org.scalatra.servlet.ScalatraListener")

  // Add compiled classes to the webapp classloader
  val classesDir = new File("target/scala-2.13/classes").getAbsolutePath
  val webInfClasses = new File(webappDir, "WEB-INF/classes")
  webInfClasses.mkdirs()

  // Start server
  tomcat.start()
  tomcat.getServer.await()
}
