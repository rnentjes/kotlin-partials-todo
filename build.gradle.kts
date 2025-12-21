import java.nio.file.Files
import java.nio.file.Paths
import java.util.*

plugins {
  kotlin("jvm") version "2.2.21"
  application
  `maven-publish`
}

group = "nl.astraeus"
version = "1.0.0-SNAPSHOT"

val REPO_NAME = "kotlin-partials-todo"

repositories {
    mavenCentral()
    maven {
        url = uri("https://gitea.astraeus.nl/api/packages/rnentjes/maven")
    }
    maven {
        url = uri("https://gitea.astraeus.nl:8443/api/packages/rnentjes/maven")
    }
  mavenLocal()
}

dependencies {
  testImplementation(kotlin("test"))

  implementation("nl.astraeus:kotlin-partials-jvm:1.4.3-SNAPSHOT")
}

tasks.register("generateVersionProperties") {
  doLast {
    val versionDir = layout.buildDirectory.dir("resources/main")
    val versionFile = versionDir.get().file("version.properties").asFile
    versionDir.get().asFile.mkdirs()

    val properties = Properties().apply {
      setProperty("group", project.group.toString())
      setProperty("name", project.name)
      setProperty("version", project.version.toString())
      setProperty("buildTime", Date().toString())
    }

    versionFile.writer().use { writer ->
      properties.store(writer, "Version information")
    }
  }
}

application {
  mainClass.set("nl.astraeus.template.MainKt")
}

tasks.test {
  useJUnitPlatform()
}

val javadocJar by tasks.registering(Jar::class) {
  archiveClassifier.set("javadoc")
}

publishing {
  // other settings of publication
  repositories {
    maven {
      name = "gitea"
      setUrl("https://gitea.astraeus.nl/api/packages/rnentjes/maven")

      credentials() {
        val giteaUsername: String? by project
        val giteaPassword: String? by project

        username = giteaUsername
        password = giteaPassword
      }

      /*
            authentication {
              create<HttpHeaderAuthentication>("header")
            }
      */
    }
  }

  publications {
    create<MavenPublication>("mavenJava") {
      from(components["java"])
      groupId = "nl.astraeus"
      artifactId = "${REPO_NAME}"
      version = project.version.toString()
    }
  }

  // Configure all publications
  publications.withType<MavenPublication> {
    // Stub javadoc.jar artifact
    artifact(javadocJar.get())

    // Provide artifacts information requited by Maven Central
    pom {
      name.set("${REPO_NAME}")
      description.set("${REPO_NAME}")
      url.set("https://gitea.astraeus.nl/rnentjes/${REPO_NAME}")

      licenses {
        license {
          name.set("MIT NonCommercial License")
          url.set("https://gitea.astraeus.nl/rnentjes/${REPO_NAME}/src/branch/master/LICENSE.txt")
        }
      }
      developers {
        developer {
          id.set("rnentjes")
          name.set("Rien Nentjes")
          email.set("info@nentjes.com")
        }
      }
      scm {
        url.set("https://gitea.astraeus.nl/rnentjes/${REPO_NAME}.git")
      }
    }
  }
}

var DEPLOY_DIRECTORY = "partials-todo.astraeus.nl"
var LINK_NAME = "todo"

/* Hardcoded deploy configuration */
tasks.register<Copy>("unzipDistribution") {
  mustRunAfter("removeSymbolicLink")
  val zipDir = layout.projectDirectory.dir("build/distributions")
  val zipFile = zipDir.file("${project.name}-${project.version}.zip")

  val outputDir = file("/home/rnentjes/www/${DEPLOY_DIRECTORY}")

  from(zipTree(zipFile))
  into(outputDir)
}

tasks.register("createSymbolicLink") {
  mustRunAfter("unzipDistribution")
  doLast {
    val targetDir =
      Paths.get("/home/rnentjes/www/${DEPLOY_DIRECTORY}/${project.name}-${project.version}") // Directory to link to
    val symlink =
      Paths.get("/home/rnentjes/www/${DEPLOY_DIRECTORY}/${LINK_NAME}") // Path for the symbolic link

    if (!Files.exists(targetDir)) {
      throw IllegalArgumentException("Target directory does not exist: $targetDir")
    }

    if (Files.exists(symlink)) {
      println("Symbolic link already exists: $symlink")
    } else {
      Files.createSymbolicLink(symlink, targetDir)
      println("Symbolic link created: $symlink -> $targetDir")
    }
  }
}

tasks.named<Task>("build") {
  dependsOn("generateVersionProperties")
}

tasks.register("removeSymbolicLink") {
  mustRunAfter("build")
  doLast {
    delete(layout.projectDirectory.file("/home/rnentjes/www/${DEPLOY_DIRECTORY}/${LINK_NAME}"))
  }
}

tasks.register("deploy") {
  dependsOn("clean")
  dependsOn("build")
  dependsOn("removeSymbolicLink")
  dependsOn("unzipDistribution")
  dependsOn("createSymbolicLink")
}
