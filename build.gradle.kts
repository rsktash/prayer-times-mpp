import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.kotlin.serialization)
  // Central Portal publishing + KMP signing/wiring; version pinned in libs.versions.toml.
  alias(libs.plugins.vanniktech.publish)
}

group = "io.github.rsktash"
version = "0.8.0"

// The Hijri sample's lines as a Kotlin source: tests in a browser or on an iOS simulator cannot open a file of this checkout.
val hijriSampleSource by tasks.registering {
  val sample = layout.projectDirectory.file("src/commonTest/resources/hijri-month-start-samples.json").asFile
  val sourceDir = layout.buildDirectory.dir("generated/hijriSample/commonTest/kotlin")
  inputs.file(sample)
  outputs.dir(sourceDir)
  doLast {
    val lines = sample.readLines().joinToString("") { line ->
      val literal = line.trim().replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
      "  \"$literal\",\n"
    }
    sourceDir.get().asFile.resolve("HijriSampleLines.kt").writeText(
      "package prayertimes\n\n/** The lines of hijri-month-start-samples.json, trimmed. */\ninternal val HIJRI_SAMPLE_LINES = listOf(\n$lines)\n"
    )
  }
}

kotlin {
  androidLibrary {
    namespace = "prayertimes"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
    withHostTestBuilder {}.configure {}
    compilations.configureEach {
      compileTaskProvider.configure {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
      }
    }
  }
  jvm()
  js(IR) {
    outputModuleName.set("prayer-times")
    browser()
    nodejs {
      testTask {
        useMocha { timeout = "10s" }
      }
    }
    binaries.library()
    generateTypeScriptDefinitions()
  }
  iosX64()
  iosArm64()
  iosSimulatorArm64()

  applyDefaultHierarchyTemplate()

  sourceSets {
    val commonMain by getting {
      dependencies {
        // api: datetime types (Instant, LocalDateTime, TimeZone) appear in the public
        // API, so consumers must get it transitively on their compile classpath.
        api(libs.kotlinx.datetime)
        implementation(libs.kotlinx.serialization.core)
      }
    }
    val commonTest by getting {
      kotlin.srcDir(hijriSampleSource)
      dependencies {
        implementation(kotlin("test"))
      }
    }
    val jsMain by getting {
      dependencies {
        // Do not bump to 2.24.0+: it requires @js-joda/core >=5.7.0, but
        // kotlinx-datetime 0.8.0 pins 3.2.0; Yarn warns while npm consumers fail ERESOLVE.
        implementation(npm("@js-joda/timezone", "2.23.0"))
      }
    }
  }
}

// A failing jvmTest names its assertion in full in the run log, which is where CI's failures are read.
tasks.named<Test>("jvmTest") {
  testLogging { exceptionFormat = TestExceptionFormat.FULL }
}

mavenPublishing {
  // Uploads to the Central Portal and auto-releases once validation passes.
  // Credentials + GPG key come from ORG_GRADLE_PROJECT_* env vars in CI (see publish.yml).
  publishToMavenCentral(automaticRelease = true)
  signAllPublications()

  // The version MUST come from the `version` property above — never a literal here. A hardcoded
  // third argument silently overrides it, so the build publishes the OLD version while every other
  // signal (CHANGELOG, README, git tag) says the new one. That is exactly how the v0.2.0 tag failed
  // Central validation with "pkg:maven/io.github.rsktash/prayer-times@0.1.0 already exists".
  coordinates("io.github.rsktash", "prayer-times", version.toString())

  pom {
    name.set("prayer-times")
    description.set(
      "Kotlin Multiplatform prayer-times calculation library: astronomical prayer " +
        "time computation plus Hijri calendar conversion (android, jvm, js, ios)."
    )
    inceptionYear.set("2026")
    url.set("https://github.com/rsktash/prayer-times-mpp")
    licenses {
      license {
        name.set("MIT License")
        url.set("https://opensource.org/licenses/MIT")
        distribution.set("https://opensource.org/licenses/MIT")
      }
    }
    developers {
      developer {
        id.set("rsktash")
        name.set("Rustam")
        url.set("https://github.com/rsktash")
      }
    }
    scm {
      url.set("https://github.com/rsktash/prayer-times-mpp")
      connection.set("scm:git:https://github.com/rsktash/prayer-times-mpp.git")
      developerConnection.set("scm:git:ssh://git@github.com/rsktash/prayer-times-mpp.git")
    }
  }
}
