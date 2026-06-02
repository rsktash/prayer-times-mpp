import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("multiplatform") version "2.0.21"
  id("com.android.library") version "8.8.0"
  kotlin("plugin.serialization") version "2.0.21"
  `maven-publish`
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

publishing {
  repositories {
    maven {
      name = "GitHubPackages"
      url = uri("https://maven.pkg.github.com/rsktash/prayer-times-mpp")
      credentials {
        username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GPR_USER")
        password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GPR_TOKEN")
      }
    }
  }
}
