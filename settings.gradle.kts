pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositories {
    google()
    mavenCentral()
  }
}

// Artifact base name — published as uz.rsteam.rsktash:prayer-times (the repo dir is
// prayer-times-mpp, but the published library is "prayer-times").
rootProject.name = "prayer-times"
