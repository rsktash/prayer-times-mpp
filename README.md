# prayer-times-mpp

Pure prayer-time calculation as a Kotlin Multiplatform library — one implementation
shared across Android, JVM, iOS, and JS (browser + Node). Extracted from
`mt-mpp/common/algorithm`; contains the prayer-times math, the astronomical routines
it depends on, and a Hijri calendar (native/JVM only — see below).

- **Group / artifact:** `uz.rsteam.rsktash:prayer-times`
- **npm package:** `@rsktash/prayer-times`
- **Targets:** `android`, `jvm`, `js(IR)` (browser + nodejs), `iosX64`, `iosArm64`, `iosSimulatorArm64`
- **License:** MIT

## Distribution

Both artifacts are published to **GitHub Packages** on a `v*` git tag (see
`.github/workflows/publish.yml`).

> **Heads-up — GitHub Packages requires auth even to _install_.** Both the Maven and
> npm registries need a GitHub Personal Access Token (classic) with the `read:packages`
> scope. There is no anonymous read.

### Consume the Maven artifact (Android / JVM / iOS)

`settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
  repositories {
    maven("https://maven.pkg.github.com/rsktash/prayer-times-mpp") {
      credentials {
        username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GPR_USER")
        password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GPR_TOKEN")
      }
    }
  }
}
```

Then add `implementation("uz.rsteam.rsktash:prayer-times:0.1.0")`.

### Consume the npm package (JS / Node / Bun)

`.npmrc` (repo root):

```
@rsktash:registry=https://npm.pkg.github.com
//npm.pkg.github.com/:_authToken=${GITHUB_TOKEN}
```

Then `npm install @rsktash/prayer-times` (or `bun add`).

> **JS export status:** the published JS package currently exposes no `@JsExport`ed
> TypeScript surface — a thin JS facade over `PrayerTimeCalculator` (primitive in/out,
> avoiding `kotlinx-datetime` types at the boundary) is still required before the npm
> package is usable from TS. Tracked in the dhikr-d1x epic.

## Hijri on JS

The only `expect`/`actual` in the library is `HijriCalendar`. iOS uses `NSCalendar`,
JVM uses `java.time.HijrahChronology`; **JS has no implementation and throws
`NotImplementedError`**. Prayer-times + astro are pure and fully available on JS. A
pure-math Hijri path exists in `commonMain` (`HijriCalendar_`) as a future upgrade.

## Build & test

```bash
./gradlew build                       # all targets
./gradlew jvmTest jsNodeTest iosSimulatorArm64Test   # cross-target golden vector
./gradlew publishToMavenLocal         # publish locally to ~/.m2
```

The golden-vector test (`commonTest`) asserts identical prayer times across JVM, JS,
and iOS — the guard against cross-platform math divergence.
