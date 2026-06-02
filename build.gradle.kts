import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("multiplatform") version "2.0.21"
  id("com.android.library") version "8.8.0"
  kotlin("plugin.serialization") version "2.0.21"
  // 0.34.0 is the newest release compatible with Gradle 8.12 (0.35.0 needs 8.13).
  // It defaults to the Sonatype Central Portal and signs/wires KMP publications.
  id("com.vanniktech.maven.publish") version "0.34.0"
}

group = "uz.rsteam.rsktash"
version = "0.1.0"

kotlin {
  androidTarget {
    publishLibraryVariants("release")
    compilations.all {
      compileTaskProvider.configure {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
      }
    }
  }
  jvm()
  js(IR) {
    moduleName = "prayer-times"
    browser()
    nodejs()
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
        implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.7.3")
      }
    }
    val commonTest by getting {
      dependencies {
        implementation(kotlin("test"))
      }
    }
  }
}

android {
  namespace = "prayertimes"
  compileSdk = 35
  defaultConfig {
    minSdk = 24
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}

mavenPublishing {
  // Uploads to the Central Portal and auto-releases once validation passes.
  // Credentials + GPG key come from ORG_GRADLE_PROJECT_* env vars in CI (see publish.yml).
  publishToMavenCentral(automaticRelease = true)
  signAllPublications()

  coordinates("uz.rsteam.rsktash", "prayer-times", "0.1.0")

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
      connection.set("scm:git:git://github.com/rsktash/prayer-times-mpp.git")
      developerConnection.set("scm:git:ssh://git@github.com/rsktash/prayer-times-mpp.git")
    }
  }
}
