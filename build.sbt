scalaVersion := "3.9.0"
scalacOptions ++= Seq("-deprecation", "-Werror")

// The shim is called through the foreign function API, which needs a forked JVM.
fork := true
javaOptions += "--enable-native-access=ALL-UNNAMED"

lazy val catsGpui = (project in file("."))
  .settings(
    name := "cats-gpui",
    libraryDependencies ++= Seq(
      "org.typelevel" %% "cats-effect" % "3.7.1",
      "co.fs2"        %% "fs2-core"    % "3.16.0",
      // Only for the GPUI shared library inside the jar; its Scala classes and dependencies (Kyo) are not used.
      // The C functions it exports are not a documented API, so the version is pinned.
      ("com.jamesward" %% "kyo-gpui" % "0.0.3").intransitive(),
      "org.typelevel" %% "munit-cats-effect" % "2.2.1" % Test,
    ),
  )

lazy val examples = (project in file("examples"))
  .dependsOn(catsGpui)
  .settings(name := "cats-gpui-examples")
