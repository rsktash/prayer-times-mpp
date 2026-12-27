# prayer-times-mpp

Pure prayer-time calculation as a Kotlin Multiplatform library — one implementation
shared across Android, JVM, iOS, and JS (browser + Node). Extracted from
`mt-mpp/common/algorithm`; contains the prayer-times math, the astronomical routines
it depends on, and a Hijri calendar.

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

Then add `implementation("io.github.rsktash:prayer-times:0.7.0")`.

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

## Hijri dates

The Hijri functions are pure and the same on every target. An authority's published month starts
come first; Umm al-Qura fills every month that has none.

| Kotlin and Swift | JavaScript | Answers |
| --- | --- | --- |
| `hijriDate(gregorian, monthStarts, shift)` | `hijriDate(year, month, day, monthStarts, shift)` | the Hijri date of a civil day |
| `hijriCorrection(today, monthStarts, authorityId, shift)` | `hijriCorrection(year, month, day, monthStarts, authorityId, shift)` | the correction a person makes today with -1 or +1; null for 0 |
| `hijriCorrectionToKeep(kept, olderShift, today, monthStarts, authorityId)` | `hijriCorrectionToKeep(kept, olderShift, year, month, day, monthStarts, authorityId)` | the correction to keep from now on |
| `hijriCorrectionHolds(correction, today, monthStarts, authorityId)` | `hijriCorrectionHolds(correction, year, month, day, monthStarts, authorityId)` | whether it still counts today |
| `correctedHijriDate(gregorian, monthStarts, correction)` | `correctedHijriDate(year, month, day, monthStarts, correction)` | the Hijri date of a civil day under it |
| `isHijriDateExpected(date, today, announcedMonths)` | the same | whether the authority has still to announce the date's month |

### The one-day correction

A correction belongs to one month of one authority and moves that month's first day by one day: +1 a
day earlier, -1 a day later. Every other month keeps its own first day, with its holy days. Keep the
correction's fields, and ask on every read, so that nothing has to run at midnight:

```kotlin
val kept = hijriCorrection(today, monthStarts, authorityId, shift = -1)
val counted = kept?.takeIf { hijriCorrectionHolds(it, today, monthStarts, authorityId) }
val date = correctedHijriDate(day, monthStarts, counted)
```

```typescript
const kept = prayertimes.hijriCorrection(2026, 7, 25, monthStarts, authorityId, -1);
const holds = kept != null && prayertimes.hijriCorrectionHolds(kept, 2026, 7, 25, monthStarts, authorityId);
const date = prayertimes.correctedHijriDate(2026, 7, 25, monthStarts, holds ? kept : null);
```

- **Which month.** The month of the day it is made on; `year` and `month` name it. -1 on the 1st makes
  that month begin tomorrow. At the end of a month the next month is corrected, and the correction
  lasts through it:
  - +1 on the last day: the next month has already begun today;
  - +1 on the 29th of 30 days: today is shown as the 30th and the next month begins tomorrow;
  - -1 on the 29th of 29 days: today stays the 29th, tomorrow is the 30th, and the next month begins
    the day after.
- **When it ends.** When another authority is followed, when its month is over, or when the month's
  first day is published since or is no longer the one corrected.
- **28 and 31 days.** No Hijri month has them: a 31st day is shown as a second 30th, and the last day
  of a month left with 28 days as the 29th.
- **Labels.** `confirmed` says that the authority published the month's first day; a correction does
  not change it, nor whether the date is `expected`.

#### What to keep

Call `hijriCorrectionToKeep` on every start and whenever the followed authority changes, chosen or
through another country. Write no rule beside it:

- Pass `monthStarts` = null until the table of authorities has loaded and the followed authority is
  known from it. The kept correction then stays.
- With `monthStarts`, a correction of another authority is dropped, so it does not come back when the
  first authority is followed again; and a -1 or +1 kept without a month (`olderShift`, else 0) becomes
  a correction of the month of that day. Store the result and delete the older shift at once, so that
  it is read only once.
- Never drop a correction because `hijriCorrectionHolds` answers false. It counts as 0, and that is all.

In JavaScript, `JSON.stringify(kept)` writes the fields; build the correction again from them with
`new prayertimes.HijriCorrectionJs(authorityId, year, month, shift, firstDay, published, madeOn)`.

The cases are in `src/commonTest/resources/hijri-month-start-samples.json`, which the tests of every
target read.

## Build & test

```bash
./gradlew build                       # all targets
./gradlew jvmTest jsNodeTest iosSimulatorArm64Test   # cross-target golden vector
./gradlew publishToMavenLocal         # publish locally to ~/.m2
```

The golden-vector test (`commonTest`) asserts identical prayer times across JVM, JS,
and iOS — the guard against cross-platform math divergence.
