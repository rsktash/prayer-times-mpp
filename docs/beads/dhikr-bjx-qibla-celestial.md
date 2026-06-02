# dhikr-bjx — Qibla & celestial module

**Snapshot:** 2026-06-02 · extracted from the dhikr-mpp bd (beads) tracker.
**Status:** implemented in `src/commonMain/kotlin/prayertimes/celestial/` (this repo).

The qibla + sun/moon-position module (compass-less qibla via celestial bodies). Pure
`commonMain` math, runs identically on android/jvm/js/ios. Epic followed by all 7 task
beads in order, each carrying its Acceptance Gate and Drift Detectors. Each bead is
reproduced verbatim from the tracker.

---

## `dhikr-bjx` — Qibla & celestial module (qibla + sun/moon position, compass-less qibla)

````text
dhikr-bjx  [closed] epic p1 Qibla & celestial module (qibla + sun/moon position, compass-less qibla)
created:  2026-06-02 02:18:19
updated:  2026-06-02 02:55:56
closed:   2026-06-02 02:55:56 (auto: all children closed (Done — @JsExport AzAltJs/MoonStateJs/UsableBodiesJs + qiblaBearing/sunPosition/moonPosition/usableBodies (epochMillis primitives); d.ts exports all 7; TS tarball e2e qibla=118.987 EXIT=0; jvm/js/ios/jsBrowserProductionLibraryDistribution green (gate verified by orchestrator)))

# Qibla & celestial module (prayertimes.celestial)

A new pure-Kotlin `commonMain` package in the **prayer-times-mpp** library that computes
qibla direction and sun/moon position, powering a qibla compass — including sun/moon-
calibrated qibla and **compass-less** (sensor-free) qibla finding via celestial bodies.

Runs identically on Android / JVM / iOS / JS with **no platform APIs**. Reuses the lib's
existing solar math; the one genuinely new algorithm is a compact lunar-position model with
topocentric parallax.

## Why

On devices **without a magnetometer** (cheap Android, many tablets, WiFi iPads) absolute
heading is otherwise impossible — accelerometer gives only tilt, gyroscope only relative
rotation, GPS a heading only while moving. The **sun and moon supply the missing absolute
reference** (their true azimuth is computable from lat/lng/time), so celestial math is the
*only* way to find qibla on such devices, and also enables sun/moon-calibrated qibla and a
shadow method on any device. mt-mpp already shows sun heading + has sun-fix calibration
plumbing but has **no moon heading and no compass-less mode**; this module provides the
shared math for both, cross-platform.

## Scope boundary (LOCKED)

**In scope (this lib — pure math only):**
- Platform-agnostic stateless functions + small value types. NO sensors, NO expect/actual,
  NO UI, NO state machine. Pure & JS-safe.

**Out of scope (app-side — dhikr / mt-mpp compass controllers):**
- Magnetometer / accelerometer / gyroscope access, sensor fusion, gyro rotation tracking.
- Magnetic declination / true-heading reconciliation.
- Calibration state machine, compass UI/rendering, camera/AR.

## Conventions

- Angles in **degrees**, **compass convention**: azimuth 0°=N, 90°=E, clockwise; altitude
  in degrees above horizon.
- Inputs: `latitude`, `longitude` (degrees), and time as a `kotlinx.datetime.Instant`
  (or epoch-millis overload). Kaaba = **21.4225°N, 39.8262°E**.

## Value types

```kotlin
data class AzAlt(val azimuth: Double, val altitude: Double)
data class MoonState(
  val azimuth: Double,
  val altitude: Double,
  val distanceKm: Double,
  val illumination: Double, // 0..1 lit fraction
)
data class UsableBodies(val sun: Boolean, val moon: Boolean)
```

## Components

### 1. Sun position (reuse existing solar math)
The solar declination + equation-of-time currently live privately in
`PrayerTimeCalculator`. **Extract them into a shared internal `SolarPosition`** (commonMain)
that both the prayer calculator and this module call (DRY). `sunPosition(lat, lng, t): AzAlt`
= declination + hour-angle through a generic horizontal transform (~10 lines). Accuracy
~0.01°. The prayer-times golden-vector test guards the extraction refactor.

### 2. Moon position (compact model + parallax)
`moonPosition(lat, lng, t): MoonState`:
- Meeus "Astronomical Algorithms" ch. 47 **low-accuracy** ecliptic longitude/latitude/
  distance (~25 periodic terms), ~70 lines.
- Ecliptic → equatorial (mean obliquity).
- **Topocentric parallax correction** (observer lat/lng + lunar distance) — MANDATORY; the
  moon's parallax is up to ~1° and a naive geocentric value would be wrong by that much.
- Horizontal az/alt.
- **Illumination fraction** from sun–moon elongation (~5 lines), for the usability gate.
- Accuracy: geocentric ~0.1–0.3°, topocentric residual ~arc-minutes — ~10× better than the
  ~1–2° phone-aiming error.

### 3. Qibla + derived helpers (calibration & compass-less math)
```kotlin
fun qiblaBearing(lat, lng): Double                       // great-circle initial bearing to Kaaba
fun shadowAzimuth(sunAzimuth): Double                    // sunAzimuth + 180 (mod 360)
fun qiblaOffset(qiblaBearing, referenceAzimuth): Double  // signed degrees to turn from a known body/shadow
fun usableBodies(lat, lng, t): UsableBodies              // sun.alt>0 ; moon.alt>~5 && illumination>~0.1
```
These are the math for: showing sun/moon on the compass, sun/moon-calibrated qibla
(offset = qibla − bodyAzimuth), and compass-less finding (shadow method + which body is
usable now). Sensor/gyro logic stays app-side.

### 4. JS/TS facade
Add `@JsExport` wrappers in `jsMain` (mirroring the prayer/Hijri facade), exposing
`qiblaBearing`, `sunPosition`, `moonPosition`, `usableBodies` with primitive in/out so
dhikr's TS api + web consume them.

## Testing

- **Reference oracle (jvmTest)**: sun & moon az/alt for a set of (place, time) vs published
  references — NOAA Solar Calculator for the sun; a moon ephemeris table (e.g. derived from
  Skyfield/JPL) for the moon. Tolerance ~0.05° (sun), ~0.3° (moon).
- **Qibla bearing** vs known city→Mecca bearings (e.g. London ≈ 119°, Jakarta ≈ 295°,
  Tashkent ≈ 250°-ish — compute exact references at test-authoring time).
- **Parallax sanity**: topocentric vs geocentric moon differs by up to ~1° for a low moon.
- **Cross-platform golden vectors** asserted in `commonTest`, run on JVM/JS/iOS — identical
  output across platforms (same pattern as the prayer-times + Umm al-Qura tests).

## Task boundaries (for writing-plans Drift Detectors)

| Task | Owns | Must NOT touch |
|---|---|---|
| A: Solar extraction + sun az/alt | shared `SolarPosition`, horizontal transform | moon, qibla, facade |
| B: Compact moon + parallax + illumination | `moonPosition`, ecliptic/equatorial transforms | sun internals, facade |
| C: Qibla + derived helpers | `qiblaBearing`, shadow/offset/usableBodies | position internals |
| D: JS facade exports | `@JsExport` wrappers | core math |
| E: Reference + cross-platform tests | oracles, golden vectors | production code |

## References

- Meeus, *Astronomical Algorithms* 2nd ed., ch. 25 (sun), ch. 47 (moon low-accuracy),
  ch. 13 (coordinate transforms), ch. 48 (illuminated fraction).
- The deleted high-precision astro (`LunarPosition`, `AzimuthZenithAngle`, `Horizontal`,
  `Equatorial`) remains in `../mt-mpp/common/algorithm/astro/` as a cross-check reference if
  needed — but is intentionally NOT reused (overkill precision for a compass).

## Constraints inherited from the lib

- Pure `commonMain`, Int/Double math only, Kotlin/JS-safe (no Long/BigInt requirements at
  the JS boundary; primitives across the facade).
- MIT-licensed; any referenced algorithm/coefficients must be free to use (Meeus algorithms
  are publishable; do not copy GPL implementations verbatim).
- Build pins per the lib (Kotlin 2.0.21, kotlinx-datetime 0.6.1).

## Attention Map

| Task | Primary Concern | Consumes From | NOT Your Concern |
|------|----------------|---------------|------------------|
| 1: Types + transform | `AzAlt`/`MoonState`/`UsableBodies`, equatorial→horizontal, sidereal/obliquity | — | Do NOT compute sun (3) / moon (4,5) / qibla (6) |
| 2: Solar extraction | shared `SolarPosition` source of truth, `PrayerTimeCalculator` delegates | — | Do NOT add az/alt (3); do NOT change formula constants (golden test guards) |
| 3: Sun az/alt | `sunPosition(lat,lng,t)` | Task 1 transform + Task 2 solar | Do NOT compute moon (4,5) or qibla (6); do NOT reimplement solar |
| 4: Moon ecliptic | `moonEcliptic(jd)` geocentric lon/lat/dist (Meeus 47.a) | — | Do NOT do az/alt/parallax/illum (5); do NOT reuse mt-mpp high-precision astro |
| 5: Moon topocentric | `moonPosition(lat,lng,t)` az/alt + parallax + illumination | Task 1 transform + Task 4 ecliptic | Do NOT change `moonEcliptic` (4); do NOT add qibla (6) |
| 6: Qibla + helpers | `qiblaBearing`, `shadowAzimuth`, `qiblaOffset`, `usableBodies` | Task 3 sun + Task 5 moon | Do NOT add sensor/gyro/declination (app-side); do NOT reimplement positions |
| 7: JS facade | `@JsExport` celestial wrappers + TS e2e | Tasks 3,5,6 | Do NOT change core math (1–6); do NOT cross `Instant` over the JS boundary |

**Housing note:** all work lands in `dhikr-mpp/prayer-times-mpp/` (git-excluded, uncommitted). Per the housing convention, the per-task "commit" steps are DEFERRED until the lib is relocated to its own GitHub repo; track progress via bd, not git.


dependencies:
  -> related dhikr-d1x
  <- parent-child dhikr-bjx.1
  <- parent-child dhikr-bjx.2
  <- parent-child dhikr-bjx.3
  <- parent-child dhikr-bjx.4
  <- parent-child dhikr-bjx.5
  <- parent-child dhikr-bjx.6
  <- parent-child dhikr-bjx.7

````

---

## `dhikr-bjx.1` — Task 1: Value types + horizontal-coordinate transform

````text
dhikr-bjx.1  [closed] task p1 Task 1: Value types + horizontal-coordinate transform
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:38
updated:  2026-06-02 02:38:11
closed:   2026-06-02 02:38:11 (Done — Types.kt + HorizontalCoords.kt + test added; meridian/westward asserts pass; jvmTest jsNodeTest iosSimulatorArm64Test all green; only celestial files touched (gate verified by orchestrator))

### Task 1: Value types + horizontal-coordinate transform

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position, pure Kotlin, all platforms.
This task: the shared primitives every later task builds on — the public value types and the
generic equatorial→horizontal (az/alt) transform + sidereal-time/obliquity helpers. Sun
(Task 3) and Moon (Task 5) both convert through this.
Depends on: — (first task)

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `prayertimes/celestial/Types.kt` defines `AzAlt(azimuth, altitude)`, `MoonState(azimuth, altitude, distanceKm, illumination)`, `UsableBodies(sun, moon)` — all `Double`/`Boolean` fields.
- [ ] `prayertimes/celestial/HorizontalCoords.kt` defines `equatorialToHorizontal(declinationDeg, hourAngleDeg, latitudeDeg): AzAlt`, `greenwichMeanSiderealTimeDeg(julianDay): Double`, `meanObliquityDeg(julianCentury): Double` (all internal or public, pure).
- [ ] Test: object on the meridian (hourAngle 0) at the observer's latitude returns azimuth 180.0 (±1e-6) for a northern observer; altitude = 90 − |lat − dec| (±1e-6).
- [ ] Test: hourAngle +90° (object due west of meridian) yields azimuth in (180, 360).
- [ ] `./gradlew jvmTest jsNodeTest iosSimulatorArm64Test` all green (tests live in commonTest → run on every platform).
- [ ] Only the two new files + the new commonTest file were added.

**Drift Detectors:**
- DO NOT compute sun or moon positions here — that is Task 3 / Task 5.
- DO NOT add qibla bearing or `usableBodies` — that is Task 6.
- DO NOT touch `PrayerTimeCalculator` — the solar extraction is Task 2.
- If you edit files outside `celestial/`, STOP and re-read this section.

**Files:**
- Create: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Types.kt`
- Create: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/HorizontalCoords.kt`
- Test: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/celestial/HorizontalCoordsTest.kt`

**Before you start:**
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/prayertimes/PrayerTimeCalculator.kt` (companion trig helpers `dsin`/`dcos`/`fixAngle`/`fixHour`) — match the degree-based style; the lib works in degrees, not radians, at the boundary.
- Read: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/PrayerTimesGoldenTest.kt` — the commonTest style (kotlin.test, assertEquals with tolerance) to mirror.
- Convention: azimuth degrees, 0°=N, 90°=E, clockwise; altitude degrees above horizon.

- [ ] **Step 1: Write `Types.kt`** → gate: types defined.

```kotlin
package prayertimes.celestial

data class AzAlt(val azimuth: Double, val altitude: Double)
data class MoonState(
  val azimuth: Double,
  val altitude: Double,
  val distanceKm: Double,
  val illumination: Double, // lit fraction 0..1
)
data class UsableBodies(val sun: Boolean, val moon: Boolean)
```

- [ ] **Step 2: Write the failing transform test** → gate: meridian azimuth=180 / altitude formula.

```kotlin
package prayertimes.celestial
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HorizontalCoordsTest {
  @Test fun meridianObjectFacesSouthAtCorrectAltitude() {
    val lat = 41.0; val dec = 10.0
    val r = equatorialToHorizontal(declinationDeg = dec, hourAngleDeg = 0.0, latitudeDeg = lat)
    assertEquals(180.0, r.azimuth, 1e-6, "meridian object is due south")
    assertEquals(90.0 - (lat - dec), r.altitude, 1e-6, "altitude at transit")
  }
  @Test fun westwardObjectAzimuthPastSouth() {
    val r = equatorialToHorizontal(10.0, 90.0, 41.0)
    assertTrue(r.azimuth in 180.0..360.0, "HA>0 (west of meridian) => azimuth past south")
  }
}
```

- [ ] **Step 3: Run it, confirm FAIL** → gate: same. `./gradlew jvmTest` → unresolved `equatorialToHorizontal`.

- [ ] **Step 4: Implement `HorizontalCoords.kt`** → gate: transform + helpers.

```kotlin
package prayertimes.celestial
import kotlin.math.*

private fun rad(d: Double) = d * PI / 180.0
private fun deg(r: Double) = r * 180.0 / PI

/** (dec, hourAngle, latitude) in degrees -> az (0=N, clockwise) / alt in degrees. */
fun equatorialToHorizontal(declinationDeg: Double, hourAngleDeg: Double, latitudeDeg: Double): AzAlt {
  val d = rad(declinationDeg); val h = rad(hourAngleDeg); val phi = rad(latitudeDeg)
  val alt = asin(sin(phi) * sin(d) + cos(phi) * cos(d) * cos(h))
  // Meeus: azimuth measured from South, positive West; convert to from-North clockwise.
  val aSouth = atan2(sin(h), cos(h) * sin(phi) - tan(d) * cos(phi))
  val az = (deg(aSouth) + 180.0).mod(360.0)
  return AzAlt(azimuth = az, altitude = deg(alt))
}

/** Greenwich Mean Sidereal Time in degrees (Meeus 12.4). */
fun greenwichMeanSiderealTimeDeg(julianDay: Double): Double {
  val t = (julianDay - 2451545.0) / 36525.0
  val gmst = 280.46061837 + 360.98564736629 * (julianDay - 2451545.0) +
    0.000387933 * t * t - t * t * t / 38710000.0
  return gmst.mod(360.0)
}

/** Mean obliquity of the ecliptic in degrees (Meeus 22.2), julianCentury = (JD-2451545)/36525. */
fun meanObliquityDeg(julianCentury: Double): Double {
  val t = julianCentury
  return 23.43929111 - (46.8150 * t + 0.00059 * t * t - 0.001813 * t * t * t) / 3600.0
}
```

- [ ] **Step 5: Run all three targets, confirm PASS** → gate: cross-platform green.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test`
Expected: PASS on all three.

- [ ] **Step 6: Stage (commit DEFERRED per housing convention — work stays uncommitted in dhikr-mpp/prayer-times-mpp/ until relocation; track via bd).**


dependencies:
  -> parent-child dhikr-bjx
  <- blocks dhikr-bjx.3
  <- blocks dhikr-bjx.5

````

---

## `dhikr-bjx.2` — Task 2: Extract shared SolarPosition (refactor)

````text
dhikr-bjx.2  [closed] task p1 Task 2: Extract shared SolarPosition (refactor)
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:40
updated:  2026-06-02 02:40:15
closed:   2026-06-02 02:40:15 (Done — SolarPosition object extracted (verbatim formula), PrayerTimeCalculator.sunPosition delegates; golden test unchanged & green on 3 targets; only 3 files touched (gate verified by orchestrator))

### Task 2: Extract shared SolarPosition (refactor)

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position.
This task: make the sun's declination + equation-of-time a single shared source of truth so
the celestial sun (Task 3) reuses the SAME formula the prayer calculator already uses (DRY,
cross-layer consistency). Pure refactor — no behavior change.
Depends on: — (independent of Task 1)

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `prayertimes/celestial/SolarPosition.kt` defines `object SolarPosition { fun declinationAndEqT(julianDay: Double): DoubleArray /* [declinationDeg, eqTHours] */ }`, self-contained (its own private degree-trig helpers), with the formula copied verbatim from `PrayerTimeCalculator.sunPosition`.
- [ ] `PrayerTimeCalculator.sunPosition(jd)` now delegates: its body is `return SolarPosition.declinationAndEqT(jd)` (no other change to the calculator).
- [ ] `PrayerTimesGoldenTest` STILL passes unchanged on `jvmTest jsNodeTest iosSimulatorArm64Test` — this is the guard that the refactor preserved behavior (a single wrong constant fails the golden vector for all 5 prayer times).
- [ ] A test asserts `SolarPosition.declinationAndEqT(2451545.0)` (J2000) returns declination ≈ −23.0..−22.9 and a finite EqT (sanity that the extracted formula computes).
- [ ] Only `SolarPosition.kt`, `PrayerTimeCalculator.kt` (one-line body), and the new test were touched.

**Drift Detectors:**
- DO NOT add azimuth/altitude here — that is Task 3.
- DO NOT change any numeric constant in the formula — copy it verbatim; this is a representation-preserving extraction, proven by the unchanged golden test.
- DO NOT move `PrayerTimeCalculator`'s companion trig helpers (dsin/dcos/etc.) — they serve its other methods; give `SolarPosition` its own small copies.
- DO NOT touch the horizontal transform (Task 1) or moon (Tasks 4/5).

**Files:**
- Create: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/SolarPosition.kt`
- Modify: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/prayertimes/PrayerTimeCalculator.kt` (only the `sunPosition` body at line ~80)
- Test: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/celestial/SolarPositionTest.kt`

**Before you start:**
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/prayertimes/PrayerTimeCalculator.kt` lines 80–96 (`sunPosition` body) and the companion helpers `dsin`(428), `dcos`(433), `darcsin`/`darctan2`, `fixAngle`(478), `fixHour`(486) — copy the exact formula + the helpers it needs into SolarPosition.
- Read: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/PrayerTimesGoldenTest.kt` — the golden test that must stay green.

**Cross-layer consistency:** after this task, the solar declination/EqT formula exists in
exactly ONE place (`SolarPosition`); `PrayerTimeCalculator` and the celestial sun both call
it. The unchanged golden test is the drift-detection signal.

- [ ] **Step 1: Create `SolarPosition.kt`** → gate: object defined / verbatim formula.

Copy the `sunPosition` body verbatim into `declinationAndEqT(julianDay)`, returning `doubleArrayOf(d, EqT)`; add private `dsin/dcos/darcsin/darctan2/fixAngle/fixHour/dtr/rtd` (copied from the companion).

- [ ] **Step 2: Write the sanity test, run, confirm it passes against the new object** → gate: J2000 declination sanity.

```kotlin
package prayertimes.celestial
import kotlin.test.Test
import kotlin.test.assertTrue
class SolarPositionTest {
  @Test fun j2000DeclinationIsNearSouthernSolstice() {
    val r = SolarPosition.declinationAndEqT(2451545.0)
    assertTrue(r[0] in -23.2..-22.8, "J2000 (2000-01-01.5) sun declination ~ -23.0, got ${r[0]}")
    assertTrue(r[1].isFinite(), "EqT finite")
  }
}
```

- [ ] **Step 3: Change `PrayerTimeCalculator.sunPosition` to delegate** → gate: delegation + golden test green.

Replace the body with `return SolarPosition.declinationAndEqT(jd)`.

- [ ] **Step 4: Run the golden + sanity tests on all targets, confirm PASS** → gate: golden test still green.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test`
Expected: PASS — `PrayerTimesGoldenTest` unchanged (proves no behavior drift) + `SolarPositionTest` green.

- [ ] **Step 5: Stage (commit DEFERRED per housing convention).**


dependencies:
  -> parent-child dhikr-bjx
  <- blocks dhikr-bjx.3

````

---

## `dhikr-bjx.3` — Task 3: Sun azimuth/altitude

````text
dhikr-bjx.3  [closed] task p1 Task 3: Sun azimuth/altitude
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:41
updated:  2026-06-02 02:43:38
closed:   2026-06-02 02:43:38 (Done — sunPosition(lat,lng,instant) added; sunrise/sunset altitude≈0 (±1°), dhuhr azimuth∈175..190; 3 targets green; only Sun.kt+SunTest.kt added (gate verified by orchestrator))

### Task 3: Sun azimuth/altitude

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position.
This task: `sunPosition(lat, lng, instant): AzAlt` — the sun marker on the compass and the
basis of sun-calibrated qibla. Reuses the shared solar formula (Task 2) + the horizontal
transform (Task 1).
Depends on: Task 1 (#dhikr-bjx... transform) + Task 2 (#dhikr-bjx... SolarPosition).

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `prayertimes/celestial/Sun.kt` defines `fun sunPosition(latitude: Double, longitude: Double, instant: Instant): AzAlt`.
- [ ] Self-consistency vs the already-validated prayer times (Tashkent 41.31,69.24, GMT+5, 2024-06-01): at the calculator's **sunrise** instant `altitude ≈ 0` (±1.0°), at **sunset** `altitude ≈ 0` (±1.0°). (Strong oracle — sun is on the horizon at sunrise/sunset by definition.)
- [ ] At **dhuhr** (≈ solar noon, N hemisphere) `azimuth ∈ 175..190` (sun near due south). Each of the three instants is asserted separately, so a sign/convention error in either az or alt fails.
- [ ] `./gradlew jvmTest jsNodeTest iosSimulatorArm64Test` green.
- [ ] Only `Sun.kt` + its commonTest were added.

**Drift Detectors:**
- DO NOT compute the moon — that is Tasks 4/5.
- DO NOT add qibla/usableBodies — Task 6.
- DO NOT reimplement the solar declination/EqT — call `SolarPosition.declinationAndEqT` (Task 2).
- DO NOT add the JS facade export — Task 7.

**Files:**
- Create: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Sun.kt`
- Test: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/celestial/SunTest.kt`

**Before you start:**
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/SolarPosition.kt` (Task 2) — `declinationAndEqT(jd)` returns `[declinationDeg, eqTHours]`.
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/HorizontalCoords.kt` (Task 1) — `equatorialToHorizontal`.
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/prayertimes/PrayerTimes.kt` (`RawPrayerTimes.sunrise/sunset/dhuhr` are Double local hours) and `PrayerTimeCalculator.calcPrayerTimes(date, timeZone)` — used to build the test oracle.

- [ ] **Step 1: Write the failing self-consistency test** → gate: sunrise/sunset altitude≈0, dhuhr azimuth≈south.

```kotlin
package prayertimes.celestial
import kotlinx.datetime.*
import prayertimes.prayertimes.PrayerTimeCalculator
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SunTest {
  private val tz = TimeZone.of("UTC+05:00")
  private fun instantAt(localHours: Double): Instant {
    val h = floor(localHours).toInt(); val m = floor((localHours - h) * 60).toInt()
    return LocalDateTime(2024, 6, 1, h, m).toInstant(tz)
  }
  @Test fun altitudeNearZeroAtSunriseAndSunset() {
    val raw = PrayerTimeCalculator {
      latitude = 41.31; longitude = 69.24; timeZoneOffset = 5 * 3600
    }.calcPrayerTimes(LocalDateTime(2024, 6, 1, 0, 0).toInstant(tz), tz)
    assertEquals(0.0, sunPosition(41.31, 69.24, instantAt(raw.sunrise)).altitude, 1.0, "sunrise altitude")
    assertEquals(0.0, sunPosition(41.31, 69.24, instantAt(raw.sunset)).altitude, 1.0, "sunset altitude")
    assertTrue(sunPosition(41.31, 69.24, instantAt(raw.dhuhr)).azimuth in 175.0..190.0, "dhuhr azimuth ~ south")
  }
}
```

- [ ] **Step 2: Run, confirm FAIL** → gate: same. Unresolved `sunPosition`.

- [ ] **Step 3: Implement `Sun.kt`** → gate: same.

```kotlin
package prayertimes.celestial
import kotlinx.datetime.Instant

private const val JD_UNIX_EPOCH = 2440587.5

fun sunPosition(latitude: Double, longitude: Double, instant: Instant): AzAlt {
  val millis = instant.toEpochMilliseconds()
  val jd = millis / 86_400_000.0 + JD_UNIX_EPOCH
  val (declination, eqT) = SolarPosition.declinationAndEqT(jd).let { it[0] to it[1] }
  val utcHours = (millis.mod(86_400_000L)) / 3_600_000.0
  val localApparentSolarTime = utcHours + longitude / 15.0 + eqT
  val hourAngle = 15.0 * (localApparentSolarTime - 12.0)
  return equatorialToHorizontal(declination, hourAngle, latitude)
}
```

- [ ] **Step 4: Run all targets, confirm PASS** → gate: cross-platform green.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test`

- [ ] **Step 5: Stage (commit DEFERRED per housing convention).**


dependencies:
  -> parent-child dhikr-bjx
  -> blocks dhikr-bjx.1
  -> blocks dhikr-bjx.2
  <- blocks dhikr-bjx.6

--- comments ---
  [2026-06-02 02:43] rustam: Test-harness adaptation (not a math change): SunTest.instantAt rounds local-hours to nearest minute (roundToInt, was floor) because prayer-times sunrise/sunset already bake in a 0.833° atmospheric-refraction offset; flooring truncated the instant enough that sunrise altitude landed at -1.02°, just outside ±1.0°. Rounding keeps it within ~30s of the true solar event. The three gate assertions are unchanged; sunPosition math untouched.

````

---

## `dhikr-bjx.4` — Task 4: Moon ecliptic position (compact Meeus)

````text
dhikr-bjx.4  [closed] task p1 Task 4: Moon ecliptic position (compact Meeus)
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:42
updated:  2026-06-02 02:48:43
closed:   2026-06-02 02:48:43 (Done — moonEcliptic (Meeus 47 compact, data-driven 47.A/47.B tables + additive terms); Example 47.a within ±0.30°/±600km, J2000 within physical bounds; 3 targets green; only Moon.kt+MoonEclipticTest.kt added (gate verified by orchestrator))

### Task 4: Moon ecliptic position (compact Meeus)

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position.
This task: `moonEcliptic(julianDay): Triple<lonDeg, latDeg, distanceKm>` — the geocentric
lunar position that Task 5 turns into topocentric az/alt. The one genuinely new algorithm in
the module: a compact Meeus low-precision lunar theory.
Depends on: Task 1 (uses `meanObliquityDeg` later, but this task is ecliptic-only) — no hard dep; can start anytime.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `prayertimes/celestial/Moon.kt` defines `internal fun moonEcliptic(julianDay: Double): DoubleArray /* [lonDeg, latDeg, distanceKm] */`.
- [ ] **Reference test (Meeus Example 47.a, 1992-04-12.0 TD, JD 2448724.5):** `lon ≈ 133.1627` within **0.30°**, `lat ≈ −3.2291` within **0.30°**, `distance ≈ 368409.7 km` within **600 km**. (These are the published Meeus full-theory values; the compact term set must land within the stated low-precision tolerance — a wrong fundamental-argument coefficient or dropped major term fails this.)
- [ ] Invariant test: for JD 2451545.0 (J2000), distance ∈ 356500..406700 km (physical perigee/apogee bounds) and lon ∈ 0..360.
- [ ] `./gradlew jvmTest jsNodeTest iosSimulatorArm64Test` green.
- [ ] Only `Moon.kt` + its commonTest were added (no parallax/az-alt yet).

**Drift Detectors:**
- DO NOT compute azimuth/altitude or topocentric parallax — that is Task 5. This task is GEOCENTRIC ECLIPTIC only.
- DO NOT add illumination here — Task 5.
- DO NOT pull in mt-mpp's high-precision `LunarPosition`/`AstroLib` — write the compact terms (the high-precision version is overkill and was deliberately removed).
- DO NOT add the JS facade — Task 7.

**Files:**
- Create: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Moon.kt`
- Test: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/celestial/MoonEclipticTest.kt`

**Before you start:**
- Reference: Meeus, *Astronomical Algorithms* 2nd ed., **ch. 47** — fundamental arguments
  (47.1–47.6), periodic-term Tables **47.A** (Σl, Σr) and **47.B** (Σb), and worked
  **Example 47.a**. Transcribe the largest ~20–25 terms of each table (low-precision subset);
  the Example-47.a test is the correctness gate for the transcription.
- The fundamental arguments below are exact (Meeus 47.1–47.6); the periodic terms are what you
  transcribe from Tables 47.A/47.B.

- [ ] **Step 1: Write the reference + invariant test (failing)** → gate: Meeus 47.a + physical bounds.

```kotlin
package prayertimes.celestial
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class MoonEclipticTest {
  @Test fun matchesMeeusExample47a() {
    val r = moonEcliptic(2448724.5) // 1992-04-12.0 TD
    assertEquals(133.1627, r[0], 0.30, "lon (Meeus 47.a)")
    assertEquals(-3.2291, r[1], 0.30, "lat (Meeus 47.a)")
    assertEquals(368409.7, r[2], 600.0, "distance km (Meeus 47.a)")
  }
  @Test fun distanceWithinPhysicalBounds() {
    val r = moonEcliptic(2451545.0)
    assertTrue(r[2] in 356500.0..406700.0, "lunar distance bounds, got ${r[2]}")
    assertTrue(r[0] in 0.0..360.0)
  }
}
```

- [ ] **Step 2: Run, confirm FAIL** → gate: same.

- [ ] **Step 3: Implement the fundamental arguments (exact, Meeus 47.1–47.6)** → gate: same.

```kotlin
package prayertimes.celestial
import kotlin.math.*

internal fun moonEcliptic(julianDay: Double): DoubleArray {
  val t = (julianDay - 2451545.0) / 36525.0
  fun norm(x: Double) = x.mod(360.0)
  val Lp = norm(218.3164477 + 481267.88123421*t - 0.0015786*t*t + t*t*t/538841.0 - t*t*t*t/65194000.0)
  val D  = norm(297.8501921 + 445267.1114034*t - 0.0018819*t*t + t*t*t/545868.0 - t*t*t*t/113065000.0)
  val M  = norm(357.5291092 + 35999.0502909*t - 0.0001536*t*t + t*t*t/24490000.0)
  val Mp = norm(134.9633964 + 477198.8675055*t + 0.0087414*t*t + t*t*t/69699.0 - t*t*t*t/14712000.0)
  val F  = norm(93.2720950 + 483202.0175233*t - 0.0036539*t*t - t*t*t/3526000.0 + t*t*t*t/863310000.0)
  val E  = 1.0 - 0.002516*t - 0.0000074*t*t
  fun s(x: Double) = sin(x * PI/180.0); fun c(x: Double) = cos(x * PI/180.0)
  // Σl, Σr from Meeus Table 47.A; Σb from Table 47.B. Each term: coeff * E^|m| * sin/cos(d*D + m*M + mp*Mp + f*F).
  // Transcribe the largest ~20-25 terms of each. Principal terms shown; add the rest from the table.
  var sumL = 6288774.0*s(Mp) + 1274027.0*s(2*D - Mp) + 658314.0*s(2*D) + 213618.0*s(2*Mp)
  sumL += -185116.0*E*s(M) - 114332.0*s(2*F) /* + remaining 47.A Σl terms */
  var sumR = -20905355.0*c(Mp) - 3699111.0*c(2*D - Mp) - 2955968.0*c(2*D) - 569925.0*c(2*Mp)
  sumR += 48888.0*E*c(M) - 3149.0*c(2*F) /* + remaining 47.A Σr terms */
  var sumB = 5128122.0*s(F) + 280602.0*s(Mp + F) + 277693.0*s(Mp - F) + 173237.0*s(2*D - F)
  sumB += 55413.0*s(2*D - Mp + F) + 46271.0*s(2*D - Mp - F) /* + remaining 47.B Σb terms */
  val lon = norm(Lp + sumL/1_000_000.0)
  val lat = sumB/1_000_000.0
  val dist = 385000.56 + sumR/1000.0
  return doubleArrayOf(lon, lat, dist)
}
```
(Add the remaining Table 47.A/47.B terms until the Example-47.a test passes within tolerance — do not stop at the principal terms shown; the test enforces sufficient coverage.)

- [ ] **Step 4: Run all targets, confirm PASS** → gate: cross-platform green + Meeus 47.a within tolerance.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test`

- [ ] **Step 5: Stage (commit DEFERRED per housing convention).**


dependencies:
  -> parent-child dhikr-bjx
  <- blocks dhikr-bjx.5

````

---

## `dhikr-bjx.5` — Task 5: Moon topocentric az/alt + illumination

````text
dhikr-bjx.5  [closed] task p1 Task 5: Moon topocentric az/alt + illumination
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:43
updated:  2026-06-02 02:51:34
closed:   2026-06-02 02:51:34 (Done — moonPosition (topocentric az/alt + parallax + illumination) added to Moon.kt; parallax delta∈0.05..1.1, Meeus 48.a illumination≈0.6786±0.02, distance passthrough; 3 targets green; only Moon.kt+MoonPositionTest.kt touched (gate verified by orchestrator))

### Task 5: Moon topocentric az/alt + illumination

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position.
This task: `moonPosition(lat, lng, instant): MoonState` — the moon marker + the basis of
moon-calibrated qibla. Turns Task 4's geocentric ecliptic position into **topocentric** az/alt
(parallax is mandatory — up to ~1°) and adds illumination for the usability gate.
Depends on: Task 1 (`equatorialToHorizontal`, `greenwichMeanSiderealTimeDeg`, `meanObliquityDeg`) + Task 4 (`moonEcliptic`).

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `moonPosition(latitude, longitude, instant): MoonState` added to `Moon.kt` (azimuth/altitude/distanceKm/illumination).
- [ ] **Parallax is applied and material:** a test computes the moon's geocentric vs topocentric az/alt for a low-altitude moon and asserts the difference is `> 0.05°` and `< 1.1°` (proves parallax is on and bounded). A test that omitted parallax would fail the `> 0.05°` bound.
- [ ] **Illumination reference (Meeus Example 48.a, JD 2448724.5):** `illumination ≈ 0.6786` within **0.02**; and `illumination ∈ 0.0..1.0` for J2000.
- [ ] `distanceKm` equals `moonEcliptic(jd)[2]` (passes the distance through).
- [ ] `./gradlew jvmTest jsNodeTest iosSimulatorArm64Test` green.
- [ ] Only `Moon.kt` (additions) + commonTest were touched.

**Drift Detectors:**
- DO NOT change `moonEcliptic` (Task 4) — consume it.
- DO NOT add qibla/usableBodies — Task 6 (usableBodies will CALL moonPosition).
- DO NOT add the JS facade — Task 7.
- DO NOT skip the topocentric correction "because geocentric is close" — for the SOLE-reference
  compass-less use case a ~1° parallax error is the whole point of this task.

**Files:**
- Modify: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Moon.kt` (add `moonPosition` + helpers below `moonEcliptic`)
- Test: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/celestial/MoonPositionTest.kt`

**Before you start:**
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/HorizontalCoords.kt` (Task 1) — `equatorialToHorizontal`, `greenwichMeanSiderealTimeDeg`, `meanObliquityDeg`.
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Moon.kt` (Task 4) — `moonEcliptic` returns `[lonDeg, latDeg, distanceKm]`.
- Reference: Meeus ch. 13 (ecliptic→equatorial 13.3/13.4), ch. 40 (topocentric/parallax 40.6/40.7), ch. 48 (illuminated fraction 48.a). Earth equatorial radius 6378.14 km; 1 AU 149597871 km.

- [ ] **Step 1: Write the failing tests** → gate: parallax materiality + Meeus 48.a illumination.

```kotlin
package prayertimes.celestial
import kotlinx.datetime.*
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class MoonPositionTest {
  @Test fun illuminationMatchesMeeus48a() {
    // JD 2448724.5 = 1992-04-12T00:00:00Z
    val t = Instant.fromEpochMilliseconds(((2448724.5 - 2440587.5) * 86_400_000.0).toLong())
    assertEquals(0.6786, moonPosition(0.0, 0.0, t).illumination, 0.02, "Meeus 48.a illuminated fraction")
  }
  @Test fun parallaxIsAppliedAndBounded() {
    val t = Instant.parse("2024-06-01T18:00:00Z")
    val geo = moonGeocentricAzAltForTest(40.0, 0.0, t) // expose an internal geocentric az/alt for the test
    val topo = moonPosition(40.0, 0.0, t)
    val d = abs(geo.azimuth - topo.azimuth) + abs(geo.altitude - topo.altitude)
    assertTrue(d in 0.05..1.1, "parallax shift magnitude, got $d")
  }
  @Test fun illuminationInRange() {
    assertTrue(moonPosition(0.0,0.0, Instant.parse("2000-01-01T00:00:00Z")).illumination in 0.0..1.0)
  }
}
```

- [ ] **Step 2: Run, confirm FAIL** → gate: same.

- [ ] **Step 3: Implement `moonPosition` + helpers** → gate: same.

```kotlin
// in Moon.kt, below moonEcliptic
import kotlinx.datetime.Instant
import kotlin.math.*

private const val JD_UNIX = 2440587.5
private const val EARTH_RADIUS_KM = 6378.14
private const val AU_KM = 149_597_871.0
private fun rad(d: Double) = d * PI / 180.0
private fun deg(r: Double) = r * 180.0 / PI

private fun sunEclipticLongitudeDeg(t: Double): Double { // Meeus 25, compact
  val L0 = (280.46646 + 36000.76983 * t).mod(360.0)
  val M = rad(357.52911 + 35999.05029 * t)
  val c = 1.914602 * sin(M) + 0.019993 * sin(2*M) + 0.000289 * sin(3*M)
  return (L0 + c).mod(360.0)
}

/** geocentric apparent az/alt — internal, also used by the parallax test. */
internal fun moonGeocentricAzAltForTest(latitude: Double, longitude: Double, instant: Instant): AzAlt {
  val jd = instant.toEpochMilliseconds() / 86_400_000.0 + JD_UNIX
  val (alpha, delta) = moonEquatorial(jd)
  val h = (greenwichMeanSiderealTimeDeg(jd) + longitude - alpha)
  return equatorialToHorizontal(delta, h, latitude)
}

private fun moonEquatorial(jd: Double): Pair<Double, Double> { // [RA deg, dec deg]
  val (lon, lat, _) = Triple(moonEcliptic(jd)[0], moonEcliptic(jd)[1], 0.0)
  val eps = rad(meanObliquityDeg((jd - 2451545.0) / 36525.0))
  val l = rad(lon); val b = rad(lat)
  val alpha = deg(atan2(sin(l) * cos(eps) - tan(b) * sin(eps), cos(l))).mod(360.0)
  val delta = deg(asin(sin(b) * cos(eps) + cos(b) * sin(eps) * sin(l)))
  return alpha to delta
}

fun moonPosition(latitude: Double, longitude: Double, instant: Instant): MoonState {
  val jd = instant.toEpochMilliseconds() / 86_400_000.0 + JD_UNIX
  val ec = moonEcliptic(jd); val dist = ec[2]
  val (alpha, delta) = moonEquatorial(jd)
  val H = (greenwichMeanSiderealTimeDeg(jd) + longitude - alpha).mod(360.0)
  // Topocentric correction (Meeus 40.6/40.7), sea level.
  val sinPi = EARTH_RADIUS_KM / dist
  val u = atan(0.99664719 * tan(rad(latitude)))
  val rhoSin = 0.99664719 * sin(u); val rhoCos = cos(u)
  val Hr = rad(H); val dr = rad(delta)
  val dAlpha = atan2(-rhoCos * sinPi * sin(Hr), cos(dr) - rhoCos * sinPi * cos(Hr))
  val deltaPrime = atan2((sin(dr) - rhoSin * sinPi) * cos(dAlpha), cos(dr) - rhoCos * sinPi * cos(Hr))
  val Hprime = H - deg(dAlpha)
  val azAlt = equatorialToHorizontal(deg(deltaPrime), Hprime, latitude)
  // Illumination (Meeus 48): phase angle from elongation.
  val t = (jd - 2451545.0) / 36525.0
  val lambdaSun = sunEclipticLongitudeDeg(t)
  val psi = acos(cos(rad(ec[1])) * cos(rad(ec[0] - lambdaSun)))
  val i = atan2(AU_KM * sin(psi), dist - AU_KM * cos(psi))
  val k = (1.0 + cos(i)) / 2.0
  return MoonState(azimuth = azAlt.azimuth, altitude = azAlt.altitude, distanceKm = dist, illumination = k)
}
```

- [ ] **Step 4: Run all targets, confirm PASS** → gate: cross-platform green + Meeus 48.a + parallax bounds.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test`

- [ ] **Step 5: Stage (commit DEFERRED per housing convention).**


dependencies:
  -> parent-child dhikr-bjx
  -> blocks dhikr-bjx.1
  -> blocks dhikr-bjx.4
  <- blocks dhikr-bjx.6

````

---

## `dhikr-bjx.6` — Task 6: Qibla bearing + derived helpers

````text
dhikr-bjx.6  [closed] task p1 Task 6: Qibla bearing + derived helpers
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:44
updated:  2026-06-02 02:53:21
closed:   2026-06-02 02:53:21 (Done — Qibla.kt: qiblaBearing (5 city refs ±0.05°), shadowAzimuth, qiblaOffset (signed), usableBodies; 3 targets green; only Qibla.kt+QiblaTest.kt added (gate verified by orchestrator))

### Task 6: Qibla bearing + derived helpers

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position.
This task: the qibla direction itself plus the small pure helpers that turn celestial
positions into calibration / compass-less guidance math — `qiblaBearing`, `shadowAzimuth`,
`qiblaOffset`, `usableBodies`. The app layer consumes these; the sensor/gyro logic is NOT here.
Depends on: Task 3 (`sunPosition`) + Task 5 (`moonPosition`) — `usableBodies` calls both.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `prayertimes/celestial/Qibla.kt` defines `qiblaBearing(latitude, longitude): Double`, `shadowAzimuth(sunAzimuth): Double`, `qiblaOffset(qiblaBearing, referenceAzimuth): Double`, `usableBodies(latitude, longitude, instant): UsableBodies`.
- [ ] `qiblaBearing` matches known references within **0.05°**, EACH asserted separately: London(51.5074,-0.1278)=118.99, Jakarta(-6.2088,106.8456)=295.15, Tashkent(41.3111,69.2797)=240.33, New York(40.7128,-74.0060)=58.48, Cairo(30.0444,31.2357)=136.14.
- [ ] `shadowAzimuth(x) == (x + 180).mod(360)` (test 90→270 and 200→20).
- [ ] `qiblaOffset` returns a SIGNED value in −180..180 (test: qibla 119, ref 100 → +19; qibla 10, ref 350 → +20; qibla 350, ref 10 → −20).
- [ ] `usableBodies`: at a (place, instant) with the sun up returns `sun=true`; sun below horizon → `sun=false`; moon gate is `altitude>5 && illumination>0.1`. Assert one sun-up and one sun-down case.
- [ ] `./gradlew jvmTest jsNodeTest iosSimulatorArm64Test` green.
- [ ] Only `Qibla.kt` + commonTest added.

**Drift Detectors:**
- DO NOT reimplement sun/moon position — call `sunPosition` (Task 3) / `moonPosition` (Task 5).
- DO NOT add sensor/gyro/magnetic-declination logic — that is app-side, explicitly out of scope (see spec scope boundary).
- DO NOT add the JS facade — Task 7.

**Files:**
- Create: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Qibla.kt`
- Test: `prayer-times-mpp/src/commonTest/kotlin/prayertimes/celestial/QiblaTest.kt`

**Before you start:**
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Sun.kt` + `Moon.kt` — `sunPosition`/`moonPosition` signatures (`(lat, lng, Instant) -> AzAlt / MoonState`).
- Read: `prayer-times-mpp/src/commonMain/kotlin/prayertimes/celestial/Types.kt` — `UsableBodies`.
- Kaaba: 21.4225°N, 39.8262°E (already used in `dhikr-bjx` spec).

- [ ] **Step 1: Write the failing tests** → gate: qibla refs / shadow / offset / usableBodies.

```kotlin
package prayertimes.celestial
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class QiblaTest {
  @Test fun knownQiblaBearings() {
    assertEquals(118.99, qiblaBearing(51.5074, -0.1278), 0.05, "London")
    assertEquals(295.15, qiblaBearing(-6.2088, 106.8456), 0.05, "Jakarta")
    assertEquals(240.33, qiblaBearing(41.3111, 69.2797), 0.05, "Tashkent")
    assertEquals(58.48, qiblaBearing(40.7128, -74.0060), 0.05, "New York")
    assertEquals(136.14, qiblaBearing(30.0444, 31.2357), 0.05, "Cairo")
  }
  @Test fun shadowIsOppositeSun() {
    assertEquals(270.0, shadowAzimuth(90.0), 1e-9); assertEquals(20.0, shadowAzimuth(200.0), 1e-9)
  }
  @Test fun offsetIsSignedShortestTurn() {
    assertEquals(19.0, qiblaOffset(119.0, 100.0), 1e-9)
    assertEquals(20.0, qiblaOffset(10.0, 350.0), 1e-9)
    assertEquals(-20.0, qiblaOffset(350.0, 10.0), 1e-9)
  }
  @Test fun usableBodiesGatesOnAltitude() {
    val noonTashkent = Instant.parse("2024-06-01T07:00:00Z") // ~midday local (GMT+5)
    assertTrue(usableBodies(41.31, 69.24, noonTashkent).sun, "sun up at local midday")
    val midnight = Instant.parse("2024-06-01T19:00:00Z") // ~midnight local
    assertTrue(!usableBodies(41.31, 69.24, midnight).sun, "sun down at local midnight")
  }
}
```

- [ ] **Step 2: Run, confirm FAIL** → gate: same.

- [ ] **Step 3: Implement `Qibla.kt`** → gate: same.

```kotlin
package prayertimes.celestial
import kotlinx.datetime.Instant
import kotlin.math.*

private const val KAABA_LAT = 21.4225
private const val KAABA_LNG = 39.8262
private fun rad(d: Double) = d * PI / 180.0
private fun deg(r: Double) = r * 180.0 / PI

fun qiblaBearing(latitude: Double, longitude: Double): Double {
  val phi1 = rad(latitude); val phi2 = rad(KAABA_LAT); val dl = rad(KAABA_LNG - longitude)
  val y = sin(dl) * cos(phi2)
  val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dl)
  return deg(atan2(y, x)).mod(360.0)
}

fun shadowAzimuth(sunAzimuth: Double): Double = (sunAzimuth + 180.0).mod(360.0)

/** Signed degrees (−180..180) to turn from [referenceAzimuth] to face qibla. */
fun qiblaOffset(qiblaBearing: Double, referenceAzimuth: Double): Double {
  val d = (qiblaBearing - referenceAzimuth + 540.0).mod(360.0) - 180.0
  return d
}

fun usableBodies(latitude: Double, longitude: Double, instant: Instant): UsableBodies {
  val sun = sunPosition(latitude, longitude, instant)
  val moon = moonPosition(latitude, longitude, instant)
  return UsableBodies(
    sun = sun.altitude > 0.0,
    moon = moon.altitude > 5.0 && moon.illumination > 0.1,
  )
}
```

- [ ] **Step 4: Run all targets, confirm PASS** → gate: cross-platform green.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test`

- [ ] **Step 5: Stage (commit DEFERRED per housing convention).**


dependencies:
  -> parent-child dhikr-bjx
  -> blocks dhikr-bjx.3
  -> blocks dhikr-bjx.5
  <- blocks dhikr-bjx.7

````

---

## `dhikr-bjx.7` — Task 7: JS/TS facade for celestial

````text
dhikr-bjx.7  [closed] task p1 Task 7: JS/TS facade for celestial
assignee: Rustam / Claude Sonnet 4.6
created:  2026-06-02 02:29:45
updated:  2026-06-02 02:55:55
closed:   2026-06-02 02:55:55 (Done — @JsExport AzAltJs/MoonStateJs/UsableBodiesJs + qiblaBearing/sunPosition/moonPosition/usableBodies (epochMillis primitives); d.ts exports all 7; TS tarball e2e qibla=118.987 EXIT=0; jvm/js/ios/jsBrowserProductionLibraryDistribution green (gate verified by orchestrator))

### Task 7: JS/TS facade for celestial

**Context Anchor:**
Parent: #dhikr-bjx — qibla + sun/moon position.
This task: expose the celestial math to TypeScript so dhikr's Bun api + web get qibla, sun,
moon, and usable-bodies — mirroring the existing prayer/Hijri `@JsExport` facade. Last task.
Depends on: Task 3 (`sunPosition`) + Task 5 (`moonPosition`) + Task 6 (`qiblaBearing`, `usableBodies`).

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] In `jsMain` `PrayerTimesJs.kt`: `@JsExport` classes `AzAltJs(azimuth, altitude)`, `MoonStateJs(azimuth, altitude, distanceKm, illumination)`, `UsableBodiesJs(sun, moon)` and `@JsExport` functions `qiblaBearing(lat, lng): Double`, `sunPosition(lat, lng, epochMillis): AzAltJs`, `moonPosition(lat, lng, epochMillis): MoonStateJs`, `usableBodies(lat, lng, epochMillis): UsableBodiesJs` — all primitive in/out (epoch-millis as Double, no kotlinx-datetime across the boundary).
- [ ] `build/dist/js/productionLibrary/prayer-times.d.ts` exports all four functions + the three classes (grep confirms).
- [ ] TS e2e via packed tarball: `prayertimes.qiblaBearing(51.5074,-0.1278)` ≈ 118.99 (±0.05); `moonPosition(...).illumination` ∈ [0,1]; `sunPosition(...).altitude` is a finite number. Asserted in a Bun script that exits non-zero on mismatch.
- [ ] `./gradlew jvmTest jsNodeTest iosSimulatorArm64Test jsBrowserProductionLibraryDistribution` green.
- [ ] Only `PrayerTimesJs.kt` (additions) + a jsTest were touched.

**Drift Detectors:**
- DO NOT change the core celestial math (Tasks 1–6) — the facade only adapts types.
- DO NOT expose `kotlinx.datetime.Instant` across the JS boundary — take `epochMillis: Double` and convert internally (matches the prayer facade convention).
- DO NOT modify the prayer/Hijri facade exports already in the file.

**Files:**
- Modify: `prayer-times-mpp/src/jsMain/kotlin/prayertimes/PrayerTimesJs.kt` (append celestial exports)
- Test: `prayer-times-mpp/src/jsTest/kotlin/prayertimes/CelestialJsTest.kt`

**Before you start:**
- Read: `prayer-times-mpp/src/jsMain/kotlin/prayertimes/PrayerTimesJs.kt` — the existing
  `@file:OptIn(ExperimentalJsExport::class)` header + `@JsExport` pattern (`gregorianToHijri`,
  `PrayerTimesJs`) to mirror; import the celestial functions from `prayertimes.celestial`.
- Read: `prayer-times-mpp/src/jsTest/kotlin/prayertimes/PrayerTimesJsTest.kt` — jsTest style.
- Note: the lib's `generateTypeScriptDefinitions()` is already enabled, so the `.d.ts` will
  include these automatically.

- [ ] **Step 1: Append the facade exports** → gate: classes + functions exist.

```kotlin
import prayertimes.celestial.moonPosition as moonPositionCore
import prayertimes.celestial.sunPosition as sunPositionCore
import prayertimes.celestial.qiblaBearing as qiblaBearingCore
import prayertimes.celestial.usableBodies as usableBodiesCore
import kotlinx.datetime.Instant

@JsExport class AzAltJs(val azimuth: Double, val altitude: Double)
@JsExport class MoonStateJs(val azimuth: Double, val altitude: Double, val distanceKm: Double, val illumination: Double)
@JsExport class UsableBodiesJs(val sun: Boolean, val moon: Boolean)

@JsExport fun qiblaBearing(latitude: Double, longitude: Double): Double =
  qiblaBearingCore(latitude, longitude)

@JsExport fun sunPosition(latitude: Double, longitude: Double, epochMillis: Double): AzAltJs {
  val p = sunPositionCore(latitude, longitude, Instant.fromEpochMilliseconds(epochMillis.toLong()))
  return AzAltJs(p.azimuth, p.altitude)
}
@JsExport fun moonPosition(latitude: Double, longitude: Double, epochMillis: Double): MoonStateJs {
  val m = moonPositionCore(latitude, longitude, Instant.fromEpochMilliseconds(epochMillis.toLong()))
  return MoonStateJs(m.azimuth, m.altitude, m.distanceKm, m.illumination)
}
@JsExport fun usableBodies(latitude: Double, longitude: Double, epochMillis: Double): UsableBodiesJs {
  val u = usableBodiesCore(latitude, longitude, Instant.fromEpochMilliseconds(epochMillis.toLong()))
  return UsableBodiesJs(u.sun, u.moon)
}
```

- [ ] **Step 2: Write the jsTest** → gate: qibla via facade.

```kotlin
package prayertimes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class CelestialJsTest {
  @Test fun qiblaAndMoonViaFacade() {
    assertEquals(118.99, qiblaBearing(51.5074, -0.1278), 0.05)
    assertTrue(moonPosition(0.0, 0.0, 9.466848e11).illumination in 0.0..1.0)
  }
}
```

- [ ] **Step 3: Build lib + run tests** → gate: cross-platform + .d.ts exports.

Run: `cd prayer-times-mpp && ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew jvmTest jsNodeTest iosSimulatorArm64Test jsBrowserProductionLibraryDistribution`
Then: `grep -E "qiblaBearing|sunPosition|moonPosition|usableBodies|AzAltJs|MoonStateJs" build/dist/js/productionLibrary/prayer-times.d.ts`
Expected: all present.

- [ ] **Step 4: TS e2e via packed tarball** → gate: TS call matches.

```bash
cd build/dist/js/productionLibrary && TGZ=$(npm pack --silent | tail -1)
C=/tmp/celestial-ts; rm -rf "$C"; mkdir -p "$C"; mv "$TGZ" "$C/"; cd "$C"
echo '{"name":"c","type":"module","private":true}' > package.json; bun add "./$TGZ" >/dev/null
cat > c.ts <<'EOF'
import { prayertimes } from "prayer-times";
const q = prayertimes.qiblaBearing(51.5074, -0.1278);
const m = prayertimes.moonPosition(0, 0, Date.UTC(2024,5,1,18,0,0));
console.log("qibla London:", q, "moon illum:", m.illumination);
process.exit(Math.abs(q - 118.99) < 0.05 && m.illumination >= 0 && m.illumination <= 1 ? 0 : 1);
EOF
bun run c.ts; rm -rf "$C"
```
Expected: prints qibla ≈ 118.99 and exits 0.

- [ ] **Step 5: Stage (commit DEFERRED per housing convention).**


dependencies:
  -> parent-child dhikr-bjx
  -> blocks dhikr-bjx.6

````
