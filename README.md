# prayer-times-mpp

Pure prayer-time calculation as a Kotlin Multiplatform library — one implementation
shared across Android, JVM, iOS, and JS (browser + Node). Extracted from
`mt-mpp/common/algorithm`; contains the prayer-times math, the astronomical routines
it depends on, and a Hijri calendar (native/JVM only — see below).

- **Group / artifact:** `io.github.rsktash:prayer-times`
- **npm package:** `@rsktash/prayer-times`
- **Targets:** `android`, `jvm`, `js(IR)` (browser + nodejs), `iosX64`, `iosArm64`, `iosSimulatorArm64`
- **License:** MIT

## Distribution

Version tags publish the artifacts to **Maven Central** and **npmjs.com** (see
`.github/workflows/publish.yml`).

### Consume the Maven artifact (Android / JVM / iOS)

Add Maven Central to your repositories:

```kotlin
dependencyResolutionManagement {
  repositories {
    mavenCentral()
  }
}
```

Then add `implementation("io.github.rsktash:prayer-times:0.2.0")`.

### Consume the npm package (JS / Node / Bun)

Install the package:

```shell
npm install @rsktash/prayer-times
```

Use the zoned API so daylight-saving changes are resolved from an IANA time zone:

```typescript
import { prayertimes } from "@rsktash/prayer-times";

const zoneId = "Asia/Tashkent";
const config = new prayertimes.PrayerTimeConfigJsZoned(41.31, 69.24, zoneId);
const times = prayertimes.computePrayerTimesZoned(config, 2026, 7, 26);

const formatter = new Intl.DateTimeFormat("en-GB", {
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
  timeZone: zoneId,
});
console.log(formatter.format(new Date(times.fajr)));
```

The package carries `@js-joda/timezone` 2.23.0 transitively for named IANA zones. That version is
pinned for compatibility with the `@js-joda/core` version used by kotlinx-datetime 0.8.0.

### Deprecated fixed-offset JS API

`PrayerTimeConfigJs` and `computePrayerTimes` accept a fixed UTC offset, cannot model
daylight-saving transitions, and will be removed in 1.0:

```typescript
const config = new prayertimes.PrayerTimeConfigJs(41.31, 69.24, 5 * 60 * 60);
const clockHours = prayertimes.computePrayerTimes(config, 2026, 7, 26);
```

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
