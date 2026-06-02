# dhikr-d1x — Extract shared prayer-times KMP lib + publish

**Snapshot:** 2026-06-02 · extracted from the dhikr-mpp bd (beads) tracker.
**Repo:** this one (`rsktash/prayer-times-mpp`).

> **⚠️ Published coordinates differ from this plan.** The bead bodies below describe a
> **GitHub Packages** plan (`uz.rsteam.rsktash:prayer-times`, npm via GitHub Packages with a
> PAT). At publish time this changed to **public registries** — strictly better, consumers
> need no auth. The shipped `v0.1.0` is:
> - **Maven Central** — `io.github.rsktash:prayer-times:0.1.0` (vanniktech + Sonatype Central
>   Portal, GPG-signed). Consume with `mavenCentral()` + `implementation("io.github.rsktash:prayer-times:0.1.0")`.
> - **npm** — `@rsktash/prayer-times@0.1.0` on public npmjs (`bun add @rsktash/prayer-times`).
>
> Treat the GitHub Packages / `uz.rsteam.rsktash` references below as historical.

This document is the spec/plan of record for standing up and publishing this library:
extracting the pure prayer-time math from mt-mpp, adding the JS target, and dual-channel
publishing (Maven + npm). Epic followed by all task beads in order, including live progress
comments. Each bead is reproduced verbatim from the tracker.

---

## `dhikr-d1x` — Extract shared prayer-times KMP lib (android+jvm+js+ios) + publish

````text
dhikr-d1x  [open] epic p1 Extract shared prayer-times KMP lib (android+jvm+js+ios) + publish
created:  2026-06-01 01:19:21
updated:  2026-06-02 00:29:08

# Extract shared prayer-times KMP lib + publish (prayer-times-mpp)

Pure prayer-time calculation lives in a single library, consumed by every project
that needs it: mt-mpp (existing dedicated prayer-times KMP app), dhikr-mpp
(mobile + api), and future dhikr web-ui. Avoids three-way divergence between iOS
math, Android math, and a TS/Aladhan proxy on the server.

## Source

`mt-mpp/common/algorithm/` is a near-clean KMP module — pure math in `commonMain`,
source sets for `androidMain` / `iosMain` / `jvmCommonMain`, package
`mt.algorithm.*`. Extract the `prayertimes/`, `astro/`, and `hijri/`
packages. The messy state code (`AppUser`, MVI/state types) in `core/` is **NOT**
in scope — but see "Dependency decoupling" below: prayertimes does reference a
small subset of `core` value types that must be vendored.

## Locked decisions (finalized 2026-06-02 via brainstorming)

- **Repo:** `git@github.com:rsktash/prayer-times-mpp.git` (single-module repo, no
  `common/` nesting — `prayertimes` is the whole artifact).
- **Scope:** include `prayertimes` + `astro` + `hijri`. JS target ships
  prayer-times only; **Hijri on JS = NotImplemented stub** (see below).
- **Package rename:** `mt.algorithm` → `prayertimes`.
- **Targets:** `android`, `jvm`, `js(IR){ browser(); nodejs() }`, `iosX64`,
  `iosArm64`, `iosSimulatorArm64`.
- **Distribution (dual-channel, GitHub Packages):**
  - Maven (`maven-publish`) → `uz.rsteam.rsktash:prayer-times` — consumed by
    mt-mpp, kmp-ui.
  - npm (Kotlin/JS) → `@rsktash/prayer-times` — consumed by dhikr api + future
    web-ui.
- **dhikr api consumption:** Kotlin/JS npm package imported directly in TS — no
  JVM runtime in the Bun service. Same path future web-ui uses. **JS target is on
  the critical path.**
- **Versioning:** semver from `0.1.0`.
- **License:** MIT (open lib, no business logic).

## Dependency decoupling (the real extraction work)

The "pure math" claim is *almost* true. `PrayerTimeCalculator` /
`PrayerTimesExtended` import `mt.core` value types. To cut the
`:common:core` umbilical:

- **Vendor a trimmed, immutable subset** of `mt.core` into
  `prayertimes.model`: `TimeName`, `TimeDiff`, `HighLatitudeMethod`, `MosqueTime`,
  `SilentMode`, `PrayerAdjustments`, `TimeUtils`. Copy only what prayertimes
  references — leave `AppUser` and MVI/state types behind.
- **Keep public signatures byte-identical** so mt-mpp call sites don't change —
  including keeping `PrayerAdjustments` in the calculator signature, sourced from
  the vendored copy. (Reworking the API to drop `PrayerAdjustments` was
  considered and rejected to keep the mt-mpp swap clean.)
- **Drop `napier`** (declared in build.gradle, unused in algorithm sources).
- **Drop `ktor`** (only in `jvmCommonMain`, not used by the math).
- **Keep `kotlinx-datetime`** — it has a JS target, so it is JS-compatible.

## JS Hijri stub

`expect class HijriCalendar` (in `hijri/IslamCalendar.kt`) needs an `actual` per
target. The only `expect`/`actual` in the whole module.

- `iosMain` actual: `NSCalendar` (Foundation) — unchanged.
- `jvmCommonMain` actual: `java.time.HijrahChronology` — unchanged.
- `jsMain` actual: **NEW stub** that throws
  `NotImplementedError("Hijri not available on JS")`. Prayer-times + astro
  compile to JS cleanly (zero platform imports) — verified: no non-kotlin/kotlinx
  imports in `prayertimes/` or `astro/`.
- The orphaned pure-math `HijriCalendar_` (astronomical moon-phase computation)
  stays in `commonMain` as the documented future upgrade path to real JS Hijri —
  out of scope for this epic.

## GitHub Packages npm friction (known cost)

GitHub Packages npm registry requires a PAT in `.npmrc` even to *install* a
package. dhikr api and web-ui CI need a read token configured. Accepted as the
cost of "one auth model, one CI, both registries in one place." (Public npmjs was
considered to avoid this and rejected.)

## Sub-tasks

| # | Sub-task | Intent | Anti-drift |
|---|---------|--------|-----------|
| 1 | New repo + extract module | Create `github.com/rsktash/prayer-times-mpp`, copy `prayertimes/`+`astro/`+`hijri/`, rename package → `prayertimes`, **vendor trimmed core value types**, drop napier/ktor, Gradle build for android+jvm+iosX64+iosArm64+iosSimulatorArm64. | DO NOT pull `AppUser`/MVI/state from `core`. DO NOT change public signatures. DO NOT add Decompose/MVIKotlin deps. |
| 2 | Add JS target + jsMain Hijri stub | Enable `js(IR){ browser(); nodejs() }`. Verify pure-math compiles to JS. Add `jsMain` `HijriCalendar` stub that throws `NotImplementedError`. | DO NOT use JVM-only kotlinx APIs. DO NOT wire real JS Hijri (deferred — `HijriCalendar_` upgrade path). |
| 3 | Publish to GitHub Packages | Configure `maven-publish` + Kotlin/JS npm publish; GHA workflow publishes **both Maven and npm** on git tag. First version `0.1.0`. MIT LICENSE file. | DO NOT publish to Maven Central yet. DO NOT bake credentials in repo. |
| 4 | Consume in mt-mpp | Replace `mt-mpp/common/algorithm/` with the published Maven dep. Run mt-mpp end-to-end smoke. Validates Maven + JVM + iOS native targets. | DO NOT delete the old module until mt-mpp tip green. Keep API surface identical so call sites don't change. |
| 5 | Consume in dhikr-mpp (kmp-ui + api) | kmp-ui adds the android/Maven dep; **dhikr api adds `@rsktash/prayer-times` via npm** and calls the Kotlin/JS exports from TS. Validates the JS/npm path. | DO NOT vendor the jar. DO NOT add `adhan-js` or proxy aladhan.com. |

## Testing

Port existing algorithm tests if any. Add a **golden-vector test** (known
lat/long/date → known prayer times) in `commonTest` so it runs across **all**
targets — the cross-platform divergence guard. It specifically proves JS output
matches JVM/iOS, which is the whole point of the shared lib.

## Cross-epic links

- **Blocks `dhikr-dj5.10`** — dhikr backend prayer-times endpoints can't ship
  until the lib is published and the `@rsktash/prayer-times` npm package is
  consumable from the api (sub-task 5).
- Touches `mt-mpp` repo — coordinate release window so mt-mpp's tip stays green
  during the swap (sub-task 4).

## Attention Map

| Task | Primary Concern | Consumes From | NOT Your Concern |
|------|----------------|---------------|------------------|
| 1 (.1): Extract | Stand up `prayer-times-mpp` repo; copy prayertimes/astro/hijri, rename pkg, vendor 7 core types; native targets compile | mt-mpp `common/algorithm` source | Do NOT add JS (Task 2), publishing (Task 3), or touch mt-mpp (Task 4) |
| 2 (.2): JS target | `js(IR)` target + jsMain Hijri throwing stub + cross-target golden test | Task 1 compiling module | Do NOT wire real JS Hijri (deferred); do NOT publish (Task 3) |
| 3 (.3): Publish | GHA: Maven + npm to GitHub Packages on tag, v0.1.0, MIT | Task 2 all-targets-green | Do NOT modify any consumer repo (Tasks 4/5); do NOT use Maven Central or public npmjs |
| 4 (.4): mt-mpp consume | Swap mt-mpp to published Maven dep, identical call sites, tip green | Task 3 Maven artifact | Do NOT touch dhikr (Task 5); do NOT refactor the math; do NOT delete old module until green |
| 5.1: kmp-ui consume | Maven repo + dep in kmp-ui; smoke test in `:core:domain` | Task 3 Maven artifact | Do NOT touch `api/` (5.2); do NOT build a prayer feature/module (dhikr-dj5.10) |
| 5.2: api consume | npm auth + dep in api; bun-test smoke; unblocks dhikr-dj5.10 | Task 3 npm package | Do NOT touch `kmp-ui/` (5.1); do NOT build endpoints/zod/OpenAPI (dhikr-dj5.10); do NOT port math to TS |


dependencies:
  <- blocks dhikr-dj5.10
  <- parent-child dhikr-d1x.1
  <- parent-child dhikr-d1x.2
  <- parent-child dhikr-d1x.3
  <- parent-child dhikr-d1x.4
  <- parent-child dhikr-d1x.5
  <- parent-child dhikr-d1x.6
  <- parent-child dhikr-d1x.7
  <- related dhikr-bjx

--- comments ---
  [2026-06-02 00:33] rustam: EXECUTION HOUSING (temporary, 2026-06-02):
- prayer-times-mpp is developed in-place at dhikr-mpp/prayer-times-mpp/ and RELOCATED to its own repo when tasks .1-.3 are done.
- Excluded from dhikr-mpp git via .git/info/exclude — it is NEVER tracked or committed in dhikr-mpp.
- NO git init / NO commits inside the subfolder until it is moved out. The per-task 'git commit' steps in .1/.2/.3 are DEFERRED: accumulate files now, then git init + commit + push to git@github.com:rsktash/prayer-times-mpp.git AFTER relocation. Track progress via bd, not git, until then.
- PATH OFFSET while housed here: mt-mpp source is at ../../mt-mpp (not ../mt-mpp) when cwd is the subfolder. Task bodies cite ../mt-mpp relative to dhikr-mpp root — add one ../ when inside prayer-times-mpp/.
  [2026-06-02 00:57] rustam: OPTIMIZATION PASS (2026-06-02, pre-relocation, user-approved Tier 1+2):
Tier 1 (dead private code in PrayerTimeCalculator): removed adjustShuruqTime, findNearestNormalLatitude (had commented-out body), computeDayTimesWithoutAdjustment (only ref was that comment), twoDigitsFormat, calcJD, detectDaylightSaving + baseTimeZone/getTimeZone chain, + orphaned J1970 const. 636->570 lines.
Tier 2 (trimmed separable mosque/silent island — APP feature logic, not prayer math; core never referenced it): deleted PrayerTimesExtended.kt + model/MosqueTime.kt (MosqueTime/SilentMode/TimeDiff); trimmed Utils.kt 105->27 (kept only TimeZone.offset() [used by core] + PrayerTimesDate.getTime()).
Vendored model set now exactly 5 math-only types: TimeName, HighLatitudeMethod, PrayerAdjustments, TimeUtils, MathExt(middleOfDay/toRadians). ~278 lines of non-core code removed. All 6 targets compile; golden vector still green on JVM/JS/iOS.
  [2026-06-02 01:09] rustam: JS BUNDLE SIZE (measured 2026-06-02, productionLibrary output): ~14 KB gzipped TOTAL incl. Kotlin runtime — prayer-times.js 6.3K gz (our math + full astro), kotlin-stdlib 3.9K, kotlinx-datetime 3.1K, serialization-core 0.6K, dom-compat 0.3K. Raw ~68K JS; the 128K dir is mostly dev-only .map files. Not oversized: Kotlin 2.x IR emits a slim per-module tree-shakeable stdlib (18K, not the legacy ~1MB), and binaries.library() output tree-shakes in the consumer bundler. Negligible for the Bun api (server-side); fine for web-ui (smaller than most utility npm deps). kotlinx-datetime is the only notable extra (core uses Instant/TimeZone for julian math; facade boundary is primitives).
  [2026-06-02 01:23] rustam: OPTIMIZATION follow-up: also dropped PrayerPlace.kt (unused location DTO, nothing in lib referenced it) — missed in the first Tier-1 sweep, removed during the JS-facade work (#dhikr-d1x.6).
  [2026-06-02 02:02] rustam: HIJRI REPLACEMENT (dhikr-d1x.7): replaced 3 divergent platform Hijri impls (java.time Umm al-Qura on Android/JVM, NSCalendar islamic-CIVIL on iOS — a DIFFERENT calendar, JS stub) with ONE pure-Kotlin Umm al-Qura (official Saudi). Data generated from JDK HijrahChronology, validated exhaustively vs java.time (106,282 days, 1300-1599 AH all match). Now identical on all 4 platforms; iOS shifts from tabular-civil to real Umm al-Qura (the intended accuracy gain). astro/ + moon code deleted. JS bundle ~22KB gz (astro was already DCE-stripped, so no shrink; +8KB from new exported Hijri table + facade). Returns CIVIL date; declared Ramadan/Eid may differ ±1 day by sighting.

````

---

## `dhikr-d1x.1` — New repo + extract prayertimes/astro/hijri, rename pkg, vendor core types

````text
dhikr-d1x.1  [closed] task p1 New repo + extract prayertimes/astro/hijri, rename pkg, vendor core types
assignee: Rustam / Claude Opus 4.8
created:  2026-06-02 00:14:10
updated:  2026-06-02 00:42:37
closed:   2026-06-02 00:42:37 (Done — prayertimes/astro/hijri extracted to prayer-times-mpp, pkg renamed mt.algorithm->prayertimes, 7 core types + 2 pure helpers vendored, napier/ktor dropped, kotlinx-datetime retained. All native targets (jvm+android+iosArm64+iosX64+iosSimulatorArm64) compile green. PrayerTimeCalculator/PrayerTimesExtended signatures byte-identical. Commit deferred per housing convention.)

### Task 1: New repo + extract prayertimes/astro/hijri (android+jvm+ios)

**Context Anchor:**
Parent: #dhikr-d1x — extract prayer-time math into a standalone KMP lib so mt-mpp, dhikr (mobile + api), and future web all share one implementation.
This task: stand up the `prayer-times-mpp` repo and land a compiling, native-target KMP module — the foundation every later task builds on. JS comes in Task 2, publishing in Task 3.
Depends on: — (first task)

> **Altitude note:** This task executes in the EXTERNAL repo `git@github.com:rsktash/prayer-times-mpp.git`, which does not exist yet. Destination paths below are NEW (greenfield) and therefore cannot be path-verified from this workspace. SOURCE paths under `../mt-mpp/common/algorithm/` are verified (read during brainstorming). Detailed micro-steps belong to a session inside the new repo; this bead is the milestone contract.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `github.com/rsktash/prayer-times-mpp` exists with a single-module Gradle KMP build (no `common/` nesting).
- [ ] Targets configured and compiling: `android`, `jvm`, `iosX64`, `iosArm64`, `iosSimulatorArm64` (JS deliberately absent — Task 2).
- [ ] Packages `prayertimes`, `prayertimes.astro`, `prayertimes.hijri` present; ZERO references to `mt.algorithm` remain (`grep -rn mt.algorithm src` → empty).
- [ ] `prayertimes.model` contains vendored copies of exactly: `TimeName`, `TimeDiff`, `HighLatitudeMethod`, `MosqueTime`, `SilentMode`, `PrayerAdjustments`, `TimeUtils` — and nothing else from core (`grep -rn "mt.core" src` → empty).
- [ ] No `napier` and no `ktor` in `build.gradle.kts`; `kotlinx-datetime` retained.
- [ ] `./gradlew compileKotlinJvm compileKotlinIosArm64` (and android/iosX64/iosSimulatorArm64 variants) succeed.
- [ ] Public signatures of `PrayerTimeCalculator` / `PrayerTimesExtended` are byte-identical to the mt-mpp originals (diff of method signatures empty) — verified against `../mt-mpp/common/algorithm/src/commonMain/kotlin/mt/algorithm/prayertimes/PrayerTimeCalculator.kt`.

**Drift Detectors:**
- DO NOT add the JS target or a jsMain Hijri stub — that is Task 2's job.
- DO NOT configure `maven-publish`, npm publish, or any GHA workflow — that is Task 3's job.
- DO NOT touch the `mt-mpp` repo or delete `mt-mpp/common/algorithm` — that is Task 4's job.
- DO NOT pull `AppUser`, `PrayerPlace` state, MVIKotlin, Decompose, or any `core/` type beyond the seven vendored value types.
- DO NOT "improve" or refactor the math while copying — a byte-identical port is the goal; correctness is proven by the golden-vector test (Task 2/within-repo), not by rewrites.

**Files:**
- Create (NEW repo, unverifiable destinations):
  - `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `gradle/wrapper/*`
  - `src/commonMain/kotlin/prayertimes/**` ← from `../mt-mpp/common/algorithm/src/commonMain/kotlin/mt/algorithm/{prayertimes,astro,hijri}/**`
  - `src/commonMain/kotlin/prayertimes/model/**` ← vendored subset of `mt.core`
  - `src/iosMain/kotlin/prayertimes/hijri/HijriCalendar.kt` ← from `../mt-mpp/common/algorithm/src/iosMain/kotlin/mt/algorithm/hijri/HijriCalendar.kt`
  - `src/jvmCommonMain/kotlin/prayertimes/hijri/HijriCalendar.kt` ← from `../mt-mpp/common/algorithm/src/jvmCommonMain/kotlin/mt/algorithm/hijri/HijriCalendar.kt`

**Before you start:**
- Read: `../mt-mpp/common/algorithm/build.gradle.kts` — current plugins/deps/source-set wiring to strip down (drop napier, ktor, `:common:core`, the mt convention plugins `rs.tm.*`).
- Read: `../mt-mpp/common/algorithm/src/commonMain/kotlin/mt/algorithm/prayertimes/*.kt` — confirm exactly which `mt.core` symbols are referenced before vendoring (`TimeName`, `TimeDiff`, `HighLatitudeMethod`, `MosqueTime`, `SilentMode`, `PrayerAdjustments`, `TimeUtils`).
- Read: `../mt-mpp/common/algorithm/src/commonMain/kotlin/mt/algorithm/hijri/IslamCalendar.kt` — the single `expect class HijriCalendar` declaration that the iOS/JVM actuals satisfy.
- Locate the seven core types in the mt-mpp source tree (they live under `mt-mpp/common/core`) and copy clean, immutable versions; drop any methods that reference out-of-scope state.

**Milestone steps (expand into bite-sized steps inside the new repo):**
- [ ] **Step 1: Init repo + Gradle KMP skeleton** → gate: repo exists / targets compile. `git init`, push to `git@github.com:rsktash/prayer-times-mpp.git`, author `rsktash`. Add wrapper, `settings.gradle.kts`, root `build.gradle.kts` with the KMP plugin and the five native targets. MIT `LICENSE` may be added here or in Task 3 (Task 3 gate owns it).
- [ ] **Step 2: Copy prayertimes + astro packages, rename** → gate: no `mt.algorithm` refs. Copy sources, rewrite package declarations `mt.algorithm` → `prayertimes`, fix imports.
- [ ] **Step 3: Vendor the seven core value types into `prayertimes.model`** → gate: no `mt.core` refs / exactly seven types. Copy trimmed immutable versions; repoint imports.
- [ ] **Step 4: Copy hijri package + iOS/JVM actuals** → gate: packages present. Keep `expect class HijriCalendar` + iosMain/jvmCommonMain actuals; leave the orphaned pure-math `HijriCalendar_` in commonMain (documented future JS path).
- [ ] **Step 5: Compile all native targets** → gate: gradle compiles. Run `./gradlew compileKotlinJvm compileKotlinIosArm64 compileKotlinIosX64 compileKotlinIosSimulatorArm64` and assembleDebug for android.
- [ ] **Step 6: Verify signature parity + commit** → gate: signatures byte-identical. Diff public signatures vs mt-mpp originals; commit `feat: extract prayertimes/astro/hijri from mt-mpp (dhikr-d1x.1)`.


dependencies:
  -> parent-child dhikr-d1x
  <- blocks dhikr-d1x.2

--- comments ---
  [2026-06-02 00:42] rustam: DEVIATION (vendoring closure): gate said vendor 'exactly seven' core types. Compilation proved the algorithm also references two PURE extension helpers from core Utils.kt — Instant.middleOfDay(TimeZone) and Float/Double.toRadians(). Vendored both into prayertimes/model/MathExt.kt (kotlinx-datetime + math only, no state). Final vendored set: TimeName(+PrayerType), HighLatitudeMethod(+defaultHighLatitudeMethod), PrayerAdjustments, TimeUtils, TimeDiff, MosqueTime, SilentMode, + middleOfDay/toRadians. TimeDiff/MosqueTime/SilentMode were surgically extracted from the out-of-scope AppUser.kt.

BUILD NOTE: kotlinx-serialization-core pinned to 1.7.3 (not mt-mpp's 1.8.0) — 1.8.0's klib was built by Kotlin 2.1.0 and fails the iOS Native ABI check under our Kotlin 2.0.21. JVM tolerated 1.8.0; Native did not.

Per housing convention: work is on disk at dhikr-mpp/prayer-times-mpp/, UNCOMMITTED (git deferred until relocation). Step 6 'git init/commit' intentionally skipped.

````

---

## `dhikr-d1x.2` — Add JS target (browser+nodejs) + jsMain Hijri NotImplemented stub

````text
dhikr-d1x.2  [closed] task p1 Add JS target (browser+nodejs) + jsMain Hijri NotImplemented stub
assignee: Rustam / Claude Opus 4.8
created:  2026-06-02 00:14:25
updated:  2026-06-02 00:46:58
closed:   2026-06-02 00:46:58 (Done — js(IR){browser;nodejs} target added; jsMain HijriCalendar stub throws NotImplementedError('Hijri not available on JS'). Cross-target golden vector (Tashkent 2024-06-01 GMT+5) added in commonTest, asserts all 5 prayer times individually (tol 1e-6). Passes on jvmTest, jsNodeTest, iosSimulatorArm64Test (1 test, 0 failures each) — proves JS math == JVM == iOS. All 6 targets compile. Commit deferred per housing convention.)

### Task 2: Add JS target + jsMain Hijri NotImplemented stub

**Context Anchor:**
Parent: #dhikr-d1x — one shared prayer-time implementation across native AND the web/server (Kotlin/JS).
This task: enable the `js(IR)` target so the dhikr api (and future web-ui) can consume the math, and satisfy the KMP compiler's "every target needs an actual" rule for `HijriCalendar` with a stub. JS is on the critical path because Task 5's api consumption is npm-based.
Depends on: Task 1 (#dhikr-d1x.1) — the compiling native module with `expect class HijriCalendar`.

> **Altitude note:** Executes in the EXTERNAL `prayer-times-mpp` repo. Destination paths NEW/unverifiable.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `build.gradle.kts` declares `js(IR) { browser(); nodejs(); binaries.executable() /* or library */ }`.
- [ ] `./gradlew compileKotlinJs` succeeds — prayertimes + astro compile to JS (they have zero platform imports, verified in source).
- [ ] `src/jsMain/kotlin/prayertimes/hijri/HijriCalendar.kt` exists: `actual class HijriCalendar` whose `getHijriDate()` throws `NotImplementedError("Hijri not available on JS")`.
- [ ] A golden-vector test in `commonTest` (known lat/long/date → known prayer times, e.g. Tashkent 41.31,69.24) PASSES on `jvmTest`, `jsTest` (node), and an ios simulator test — proving JS output matches native. The test asserts each of the five prayer times (fajr/dhuhr/asr/maghrib/isha) individually, so a drift in any single time fails it.
- [ ] `./gradlew jsNodeTest` (or `jsTest`) is green.

**Drift Detectors:**
- DO NOT wire the real pure-math `HijriCalendar_` as the JS actual — full JS Hijri is explicitly deferred (out of scope for #dhikr-d1x). The stub THROWS; that is the chosen behavior.
- DO NOT add `maven-publish`/npm-publish/GHA — that is Task 3's job.
- DO NOT change `prayertimes`/`astro` source to "make JS happy" beyond import fixes — if something genuinely needs a JVM-only API, flag it; the brainstorming verification found none.

**Files:**
- Modify (NEW repo): `build.gradle.kts` — add `js(IR)` target + source set.
- Create (NEW repo): `src/jsMain/kotlin/prayertimes/hijri/HijriCalendar.kt` — stub actual.
- Create (NEW repo): `src/commonTest/kotlin/prayertimes/PrayerTimesGoldenTest.kt` — cross-target golden-vector test.

**Before you start:**
- Read (in new repo): `src/commonMain/kotlin/prayertimes/hijri/IslamCalendar.kt` — the `expect class HijriCalendar(date, timezone, sunset, adjustment)` constructor signature the stub must match.
- Read (in new repo): `src/commonMain/kotlin/prayertimes/prayertimes/PrayerTimeCalculator.kt` — the entry point the golden test calls.

**Milestone steps:**
- [ ] **Step 1: Write the failing golden-vector test in commonTest** → gate: golden test passes on all targets. Hard-code a known location/date and the expected five times (capture expected values from a JVM run first).
- [ ] **Step 2: Run `./gradlew jvmTest` — confirm it passes on JVM** → gate: same. Establishes the baseline expected values.
- [ ] **Step 3: Add `js(IR){browser();nodejs()}` to build** → gate: compileKotlinJs succeeds. Run `./gradlew compileKotlinJs` — expect failure: missing `actual` for `HijriCalendar`.
- [ ] **Step 4: Add jsMain `HijriCalendar` stub that throws** → gate: stub exists / compiles. Matches the expect constructor; `getHijriDate()` → `throw NotImplementedError("Hijri not available on JS")`.
- [ ] **Step 5: Run `./gradlew jsNodeTest`** → gate: jsTest green. Golden test passes on JS → proves JS math == JVM math.
- [ ] **Step 6: Commit** → `feat: add js target + jsMain Hijri stub + cross-target golden test (dhikr-d1x.2)`.


dependencies:
  -> parent-child dhikr-d1x
  -> blocks dhikr-d1x.1
  <- blocks dhikr-d1x.3

````

---

## `dhikr-d1x.3` — GHA publish: Maven + npm to GitHub Packages on tag, v0.1.0, MIT license

````text
dhikr-d1x.3  [in_progress] task p1 GHA publish: Maven + npm to GitHub Packages on tag, v0.1.0, MIT license
assignee: Rustam / Claude Opus 4.8
created:  2026-06-02 00:14:26
updated:  2026-06-02 00:50:55

### Task 3: Publish Maven + npm to GitHub Packages on tag (v0.1.0, MIT)

**Context Anchor:**
Parent: #dhikr-d1x — consumers need a published, versioned artifact, not a vendored copy.
This task: make the lib installable through TWO channels so each consumer uses its native package manager — Maven (`uz.rsteam.rsktash:prayer-times`) for mt-mpp/kmp-ui, npm (`@rsktash/prayer-times`) for the Bun api/web-ui. A single GHA workflow publishes both on git tag.
Depends on: Task 2 (#dhikr-d1x.2) — all six targets (incl. JS) must compile, since the npm artifact IS the JS target.

> **Altitude note:** Executes in the EXTERNAL `prayer-times-mpp` repo. Destination paths NEW/unverifiable. Rollout-sensitive: this task makes an external dependency that Tasks 4 & 5 install.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `maven-publish` configured; `./gradlew publishToMavenLocal` produces `uz.rsteam.rsktash:prayer-times:0.1.0` with android/jvm/ios variants.
- [ ] Kotlin/JS npm packaging produces `@rsktash/prayer-times` (scope `@rsktash`); `package.json` name + version `0.1.0` correct.
- [ ] `.github/workflows/publish.yml` triggers on tag `v*`, builds all targets, publishes Maven AND npm to GitHub Packages using `GITHUB_TOKEN`/PAT from secrets (no credentials in the repo — `grep -rn` for tokens is empty).
- [ ] `LICENSE` file present and is MIT; `build.gradle.kts` `version = "0.1.0"`, `group = "uz.rsteam.rsktash"`.
- [ ] Tagging `v0.1.0` runs the workflow green and both packages appear under the repo's GitHub Packages.
- [ ] `README.md` documents consumer setup INCLUDING the GitHub Packages npm PAT requirement (the `.npmrc` token needed even to install).

**Drift Detectors:**
- DO NOT publish to Maven Central — paperwork deferred; GitHub Packages only.
- DO NOT publish to public npmjs.org — the locked decision is GitHub Packages npm (one auth model).
- DO NOT modify any consumer repo (mt-mpp / dhikr) here — Tasks 4 & 5 own consumption.
- DO NOT commit a PAT, `GITHUB_TOKEN`, or `.npmrc` with a real token.

**Rollout constraints:**
- Precondition: Task 2 green on ALL targets (a broken JS target = broken npm artifact).
- Activation gate: pushing the `v0.1.0` git tag. The old behavior (consumers using mt-mpp's in-tree module) is untouched until Task 4/5 flip them.
- Intermediate-state safety: `0.1.0` is immutable once published; bump to `0.1.1` for any fix rather than re-pushing a tag.
- Rollback: a bad release is abandoned by publishing a higher patch version; consumers pin the known-good version. No data loss.

**Files:**
- Create/Modify (NEW repo): `build.gradle.kts` (publishing block, group, version), `.github/workflows/publish.yml`, `LICENSE`, `README.md`, `gradle.properties` (publish repo URL).

**Before you start:**
- Read (in new repo): `build.gradle.kts` — current target/plugin setup to attach `maven-publish` and JS npm packaging to.
- Reference: GitHub Packages Maven + npm publishing docs; mirror the family convention if a sibling repo (rabotix/yuklar) already publishes to GitHub Packages.

**Milestone steps:**
- [ ] **Step 1: Add MIT LICENSE + set group/version** → gate: LICENSE present, coords correct.
- [ ] **Step 2: Configure `maven-publish` → GitHub Packages** → gate: publishToMavenLocal works. Verify variants locally.
- [ ] **Step 3: Configure Kotlin/JS npm packaging (`@rsktash/prayer-times`)** → gate: npm artifact name/version correct.
- [ ] **Step 4: Write `.github/workflows/publish.yml` (tag-triggered, both registries)** → gate: workflow publishes both. Use `secrets.GITHUB_TOKEN`/PAT.
- [ ] **Step 5: Write README consumer setup incl. npm PAT `.npmrc`** → gate: README documents PAT.
- [ ] **Step 6: Tag `v0.1.0`, confirm green + packages visible** → gate: both packages published. Commit/tag.


dependencies:
  -> parent-child dhikr-d1x
  -> blocks dhikr-d1x.2
  <- blocks dhikr-d1x.4
  <- blocks dhikr-d1x.5
  <- blocks dhikr-d1x.5.1
  <- blocks dhikr-d1x.5.2

--- comments ---
  [2026-06-02 01:01] rustam: LOCAL PARTS DONE + VERIFIED (commit deferred per housing convention):
- maven-publish -> GitHub Packages repo configured; ./gradlew publishToMavenLocal produces uz.rsteam.rsktash:prayer-times:0.1.0 (+ android/jvm/js/iosArm64/iosX64/iosSimulatorArm64 variants). Verified.
- Kotlin/JS library output (binaries.library(), moduleName=prayer-times) builds build/dist/js/productionLibrary/package.json {name:prayer-times, version:0.1.0, main, types}.
- .github/workflows/publish.yml: on tag v*, macos-14 runner, publishes Maven (publishAllPublicationsToGitHubPackagesRepository — task name validated via --dry-run) + scopes npm name to @rsktash/prayer-times and npm publish. Uses auto GITHUB_TOKEN + packages:write (no extra secret needed).
- LICENSE (MIT), README (consumer setup incl. PAT requirement).
PENDING (needs user): relocate repo out of dhikr-mpp, create github.com/rsktash/prayer-times-mpp, push, tag v0.1.0 to activate. Gate items 'tag runs workflow green' + 'packages appear' verifiable only after that.
  [2026-06-02 03:04] rustam: Relocation + local git done (orchestrated 2026-06-02): moved prayer-times-mpp out of dhikr-mpp tree to sibling ~/Projects/prayer-times-mpp; added .gitignore (excludes build/.gradle/.kotlin/local.properties; keeps kotlin-js-store); git init -b main; committed 48 files as 'prayer-times-mpp v0.1.0' (08f9b7c) — INCLUDES the dhikr-bjx qibla/celestial module (6 src + 6 test). Verified jvm/js/ios tests + publishToMavenLocal green from new location. REMAINING (user, needs GitHub auth): gh repo create rsktash/prayer-times-mpp, push main, tag v0.1.0 to fire publish.yml. Housing convention now resolved — bjx commits absorbed into this repo's initial commit.

````

---

## `dhikr-d1x.4` — Consume in mt-mpp via Maven (validates JVM+iOS), keep old module until green

````text
dhikr-d1x.4  [open] task p1 Consume in mt-mpp via Maven (validates JVM+iOS), keep old module until green
created:  2026-06-02 00:14:27
updated:  2026-06-02 00:28:11

### Task 4: Consume in mt-mpp via Maven (validates JVM+iOS)

**Context Anchor:**
Parent: #dhikr-d1x — the extraction only pays off when the origin app (mt-mpp) consumes the published lib instead of its in-tree copy, proving the Maven artifact and native targets are real.
This task: swap `mt-mpp/common/algorithm` for the published `uz.rsteam.rsktash:prayer-times:0.1.0` dependency, with call sites unchanged, and keep mt-mpp's tip green. This is the regression net for the whole extraction.
Depends on: Task 3 (#dhikr-d1x.3) — the Maven artifact must be published.

> **Altitude note:** Executes in the SIBLING repo `../mt-mpp` (present, verifiable) — but its detailed module wiring should be confirmed in an mt-mpp session. Coordinate the release window so mt-mpp's tip stays green during the swap.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] mt-mpp's GitHub Packages Maven repo + the `uz.rsteam.rsktash:prayer-times:0.1.0` dependency are declared; every module that depended on `:common:algorithm` now depends on the published artifact.
- [ ] ZERO call-site changes: imports update `mt.algorithm.*` → `prayertimes.*`, but no method signatures at call sites change (the byte-identical-API guarantee from Task 1).
- [ ] mt-mpp builds green on all its targets and an end-to-end smoke (compute prayer times for a known place) matches pre-swap output.
- [ ] `mt-mpp/common/algorithm` module is removed from `settings.gradle.kts` ONLY after the above is green.

**Drift Detectors:**
- DO NOT delete `mt-mpp/common/algorithm` until mt-mpp's tip is green on the new dependency — keep it as the fallback during the swap.
- DO NOT touch the dhikr repo — Task 5 owns dhikr consumption.
- DO NOT "fix" or refactor the prayer math in mt-mpp; if output differs, the bug is in the extraction (Task 1) — file it back, don't patch locally.
- DO NOT bump the published lib version here; consume `0.1.0` as-is.

**Files:**
- Modify (`../mt-mpp`): `settings.gradle.kts` (add Maven repo, remove `:common:algorithm` include last), `gradle/libs.versions.toml` (add coordinate), each consuming module's `build.gradle.kts`, and import statements at call sites.
- Delete (`../mt-mpp`, last): `common/algorithm/` once green.

**Before you start:**
- Read: `../mt-mpp/settings.gradle.kts` — find the `:common:algorithm` include and the repositories block.
- Run: `grep -rln "mt.algorithm" ../mt-mpp --include=*.kt` — enumerate every call site whose imports must be repointed.
- Read: `../mt-mpp/common/algorithm/build.gradle.kts` — confirm which modules depend on it.

**Milestone steps:**
- [ ] **Step 1: Add Maven repo + dependency coordinate** → gate: dependency declared. GitHub Packages repo with PAT in `settings.gradle.kts` repositories.
- [ ] **Step 2: Repoint imports `mt.algorithm` → `prayertimes` at all call sites** → gate: zero call-site signature changes. Imports only.
- [ ] **Step 3: Build all targets + run e2e prayer-times smoke** → gate: green + output matches. Compare against pre-swap values.
- [ ] **Step 4: Remove `:common:algorithm` include + delete module** → gate: module removed after green. Final cleanup.
- [ ] **Step 5: Commit in mt-mpp** → `refactor: consume published prayer-times lib, drop in-tree algorithm (dhikr-d1x.4)`.


dependencies:
  -> parent-child dhikr-d1x
  -> blocks dhikr-d1x.3

--- comments ---
  [2026-06-02 00:57] rustam: API CHANGE from optimization pass: the lib NO LONGER exports the mosque/silent surface (SilentMode, MosqueTime, TimeDiff, PrayerTimesExtended, SilentMode.getDelayDuration, MosqueTime.getTime, TimeDiff.BeforeNext.getNextPrayer). These were app feature logic, not prayer math. When swapping mt-mpp to the published lib, mt-mpp must KEEP these types + extensions LOCALLY (they likely still live in mt-mpp core anyway). Only the pure prayer-times/astro/hijri math + PrayerAdjustments/TimeName/HighLatitudeMethod + offset()/getTime() come from the lib now. So 'byte-identical API' holds for the CORE calculator surface only.

````

---

## `dhikr-d1x.5` — Consume in dhikr: kmp-ui via Maven + api via @rsktash/prayer-times npm

````text
dhikr-d1x.5  [open] task p1 Consume in dhikr: kmp-ui via Maven + api via @rsktash/prayer-times npm
created:  2026-06-02 00:14:28
updated:  2026-06-02 00:28:11

### Task 5: Consume the published lib in dhikr (milestone)

**Context Anchor:**
Parent: #dhikr-d1x — prove the published lib is consumable from BOTH dhikr surfaces with their native package managers, closing the loop that unblocks prayer-times features.
This task: a thin milestone over two independent consumption proofs, split by toolchain because they share no state and use different package managers:
- #dhikr-d1x.5.1 — kmp-ui consumes `uz.rsteam.rsktash:prayer-times` via Maven/Gradle.
- #dhikr-d1x.5.2 — dhikr api consumes `@rsktash/prayer-times` via npm. **Unblocks #dhikr-dj5.10.**
Depends on: Task 3 (#dhikr-d1x.3) — both packages must be published.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] Both children (#dhikr-d1x.5.1 and #dhikr-d1x.5.2) are closed green.

**Drift Detectors:**
- DO NOT build the actual prayer-times REST endpoints or the kmp prayer feature here — these are consumption SMOKE proofs only. Endpoint logic is #dhikr-dj5.10's job.
- This is a grouping bead; do all work in the two children.

**Note:** Scope is intentionally "make consumable + one passing smoke that computes a known value," not feature work. See the two child beads.


dependencies:
  -> parent-child dhikr-d1x
  -> blocks dhikr-d1x.3
  <- blocks dhikr-dj5.10
  <- parent-child dhikr-d1x.5.1
  <- parent-child dhikr-d1x.5.2

````

---

## `dhikr-d1x.5.1` — Task 5.1: kmp-ui consumes prayer-times via Maven (smoke)

````text
dhikr-d1x.5.1  [open] task p1 Task 5.1: kmp-ui consumes prayer-times via Maven (smoke)
created:  2026-06-02 00:28:17
updated:  2026-06-02 00:28:17

### Task 5.1: kmp-ui consumes prayer-times via Maven (smoke)

**Context Anchor:**
Parent: #dhikr-d1x — the Android/mobile side must resolve and run the published lib before any prayer feature is built on it.
This task: add the GitHub Packages Maven repo + the `uz.rsteam.rsktash:prayer-times:0.1.0` dependency to kmp-ui, and prove it resolves AND computes a known value via a `commonTest` smoke in `:core:domain`. This validates the Maven artifact + Android target end-to-end from a real consumer.
Depends on: Task 3 (#dhikr-d1x.3) — the Maven artifact `0.1.0` must be published to GitHub Packages.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `kmp-ui/settings.gradle.kts` `dependencyResolutionManagement.repositories` includes the GitHub Packages Maven repo for `rsktash/prayer-times-mpp`, with credentials read from env/`local.properties` (no token committed — `git grep` for a PAT is empty).
- [ ] `kmp-ui/gradle/libs.versions.toml` defines the version (`prayer-times = "0.1.0"`) and the library coordinate (`prayer-times = { group = "uz.rsteam.rsktash", name = "prayer-times", version.ref = "prayer-times" }`).
- [ ] `:core:domain` `commonMain` declares `implementation(libs.prayer.times)`.
- [ ] `kmp-ui/core/domain/src/commonTest/kotlin/.../PrayerTimesSmokeTest.kt` exists and calls `prayertimes.prayertimes.PrayerTimeCalculator` with a known lat/long/date, asserting all five prayer times match expected values (each time asserted individually — a single wrong time fails the test).
- [ ] `./gradlew :core:domain:testDebugUnitTest` (or the module's commonTest task) is green.

**Drift Detectors:**
- DO NOT add the npm dependency or touch `api/` — that is #dhikr-d1x.5.2's job.
- DO NOT create a prayer-times feature module, screen, MVI store, or domain model — that is #dhikr-dj5.10's job. This is a resolution+compute smoke only.
- DO NOT vendor the jar or copy lib sources into kmp-ui — consume the published Maven artifact.
- If you find yourself editing files outside `settings.gradle.kts`, `libs.versions.toml`, and `core/domain/`, STOP and re-read this section.

**Files:**
- Modify: `kmp-ui/settings.gradle.kts:16-22` — add the GitHub Packages Maven repo to `dependencyResolutionManagement.repositories`.
- Modify: `kmp-ui/gradle/libs.versions.toml` — add `[versions]` + `[libraries]` entries.
- Modify: `kmp-ui/core/domain/build.gradle.kts:7` — add `implementation(libs.prayer.times)` to the existing `commonMain.dependencies { ... }` block.
- Create: `kmp-ui/core/domain/src/commonTest/kotlin/com/dhikrpro/core/domain/PrayerTimesSmokeTest.kt`.

**Before you start:**
- Read: `kmp-ui/settings.gradle.kts` — the `dependencyResolutionManagement.repositories` block (lines ~16-22) where `google()`, `mavenCentral()`, jitpack, and compose-dev are declared; add the GitHub Packages repo alongside them.
- Read: `kmp-ui/core/domain/build.gradle.kts` — confirms the `config.multiplatform` plugin and the `commonMain.dependencies { implementation(libs.kotlinx.serialization.json) }` line to extend; note there is no `commonTest` source set yet (you create it).
- Read: `kmp-ui/gradle/libs.versions.toml` — match the existing `[versions]`/`[libraries]` formatting (e.g. how `decompose`/`mvikotlin` are declared).
- Rules: `kmp-ui/ARCHITECTURE.md` — `:core:domain` is the lowest layer; confirm a third-party math dep belongs here (it does — pure domain logic).
- Note: kmp-ui uses `config.multiplatform`; commonTest needs a kotlin-test dep. Check how another module (e.g. a `:feature:*:logic`) declares `commonTest.dependencies { implementation(kotlin("test")) }` and mirror it.

- [ ] **Step 1: Add GitHub Packages Maven repo + dependency coordinate** → gate: repo + catalog entries present.

Add to `kmp-ui/settings.gradle.kts` `dependencyResolutionManagement.repositories`:
```kotlin
maven("https://maven.pkg.github.com/rsktash/prayer-times-mpp") {
    credentials {
        username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GPR_USER")
        password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GPR_TOKEN")
    }
}
```
Add to `kmp-ui/gradle/libs.versions.toml`:
```toml
# [versions]
prayer-times = "0.1.0"
# [libraries]
prayer-times = { group = "uz.rsteam.rsktash", name = "prayer-times", version.ref = "prayer-times" }
```

- [ ] **Step 2: Write the failing smoke test** → gate: smoke test exists + asserts all five times.

Create `kmp-ui/core/domain/src/commonTest/kotlin/com/dhikrpro/core/domain/PrayerTimesSmokeTest.kt`. Use the SAME known location/date and expected five values as the lib's own golden test (#dhikr-d1x.2), so consumer and lib agree:
```kotlin
package com.dhikrpro.core.domain

import prayertimes.prayertimes.PrayerTimeCalculator
import kotlin.test.Test
import kotlin.test.assertEquals

class PrayerTimesSmokeTest {
    @Test
    fun computesKnownPrayerTimes() {
        // Tashkent 41.31, 69.24 — replace expected values with the lib's published golden vector
        val times = PrayerTimeCalculator(/* args per published API */).calculate(/* known date */)
        assertEquals(EXPECTED_FAJR, times.fajr)
        assertEquals(EXPECTED_DHUHR, times.dhuhr)
        assertEquals(EXPECTED_ASR, times.asr)
        assertEquals(EXPECTED_MAGHRIB, times.maghrib)
        assertEquals(EXPECTED_ISHA, times.isha)
    }
}
```
(Fill the constructor/`calculate` call and expected constants from the published API surface — read the artifact's `PrayerTimeCalculator` signature first.)

- [ ] **Step 3: Wire `commonTest` deps + the lib dependency** → gate: `:core:domain` declares `implementation(libs.prayer.times)`.

In `kmp-ui/core/domain/build.gradle.kts`:
```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.prayer.times)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
```

- [ ] **Step 4: Run the smoke test** → gate: test green.

Run: `cd kmp-ui && ./gradlew :core:domain:testDebugUnitTest`
Expected: PASS — Maven artifact resolved from GitHub Packages, Android target runs the math, all five times match.

- [ ] **Step 5: Commit**

```bash
git add kmp-ui/settings.gradle.kts kmp-ui/gradle/libs.versions.toml kmp-ui/core/domain/build.gradle.kts kmp-ui/core/domain/src/commonTest
git commit -m "feat(kmp): consume prayer-times lib via Maven + smoke test (dhikr-d1x.5.1)"
```


dependencies:
  -> parent-child dhikr-d1x.5
  -> blocks dhikr-d1x.3

````

---

## `dhikr-d1x.5.2` — Task 5.2: dhikr api consumes @rsktash/prayer-times via npm (smoke)

````text
dhikr-d1x.5.2  [open] task p1 Task 5.2: dhikr api consumes @rsktash/prayer-times via npm (smoke)
created:  2026-06-02 00:28:30
updated:  2026-06-02 00:28:30

### Task 5.2: dhikr api consumes @rsktash/prayer-times via npm (smoke)

**Context Anchor:**
Parent: #dhikr-d1x — the Bun api must compute prayer times from the SAME Kotlin/JS math the mobile/native apps use, not a divergent TS reimplementation. This is the whole reason the lib has a JS target.
This task: configure GitHub Packages npm auth, install `@rsktash/prayer-times@0.1.0` into the api workspace, and prove the Kotlin/JS exports are callable from TS via a `bun test` smoke that computes a known value. **Unblocks #dhikr-dj5.10** (the prayer-times endpoints, which import this lib).
Depends on: Task 3 (#dhikr-d1x.3) — the npm package `0.1.0` must be published to GitHub Packages.

**Acceptance Gate — this task is DONE when ALL pass:**
- [ ] `.npmrc` (repo root) maps `@rsktash` scope to `https://npm.pkg.github.com` and reads the token from env (`${GITHUB_TOKEN}` / `${NODE_AUTH_TOKEN}`) — no literal token committed (`git grep` for the token value is empty).
- [ ] `api/package.json` `dependencies` includes `"@rsktash/prayer-times": "0.1.0"`; `bun install` resolves it.
- [ ] `api/src/lib/prayer-times.test.ts` imports the lib and asserts all five prayer times for a known lat/long/date match the published golden vector (each asserted individually).
- [ ] `cd api && bun test src/lib/prayer-times.test.ts` is green.
- [ ] README/CONTRIBUTING (or `api/README`) notes the GitHub Packages npm PAT requirement for local `bun install`.

**Drift Detectors:**
- DO NOT build the prayer-times REST routes, zod schemas, or OpenAPI paths — that is #dhikr-dj5.10's job. This is an import+compute smoke only.
- DO NOT add the Maven dependency or touch `kmp-ui/` — that is #dhikr-d1x.5.1's job.
- DO NOT add `adhan-js`, call aladhan.com, or hand-port the math to TS — consume the published Kotlin/JS package (this is the locked anti-divergence decision).
- If editing files outside `.npmrc`, `api/package.json`, and `api/src/lib/`, STOP and re-read this section.

**Files:**
- Create: `.npmrc` (repo root — monorepo uses bun workspaces with `api` as a member; root is the right scope).
- Modify: `api/package.json` — add `@rsktash/prayer-times` to `dependencies`.
- Create: `api/src/lib/prayer-times.test.ts` — bun-test smoke (mirrors the existing `api/src/lib/errors.test.ts` pattern).

**Before you start:**
- Read: `api/package.json` — current `dependencies` block (hono, zod, prisma…) and `"test": "bun test"`; add the new dep alongside.
- Read: `api/src/lib/errors.test.ts` — the existing `bun test` style (`import { test, expect } from "bun:test"`) to mirror.
- Read: `package.json` (root) — confirms bun `workspaces: ["api","web-ui","shared"]` and `"test": "bun run --filter '*' test"`, so a root `.npmrc` governs the api workspace.
- Reference: the published package's exported entry — read the lib's generated `package.json`/`.d.ts` (from #dhikr-d1x.3) to learn the exact export names and call signature for `PrayerTimeCalculator` as emitted by Kotlin/JS (names may be mangled/namespaced; `@JsExport` determines the surface).

- [ ] **Step 1: Configure GitHub Packages npm auth** → gate: `.npmrc` present, token from env.

Create root `.npmrc`:
```
@rsktash:registry=https://npm.pkg.github.com
//npm.pkg.github.com/:_authToken=${GITHUB_TOKEN}
```

- [ ] **Step 2: Add the dependency + install** → gate: `bun install` resolves `@rsktash/prayer-times`.

Add to `api/package.json` `dependencies`: `"@rsktash/prayer-times": "0.1.0"`. Run `GITHUB_TOKEN=<read-pat> bun install`.

- [ ] **Step 3: Write the failing smoke test** → gate: test asserts all five times.

Create `api/src/lib/prayer-times.test.ts`. Use the SAME known location/date and expected values as the lib golden test (#dhikr-d1x.2):
```ts
import { test, expect } from "bun:test";
// import shape depends on Kotlin/JS @JsExport output — confirm from the package .d.ts
import { PrayerTimeCalculator } from "@rsktash/prayer-times";

test("computes known prayer times (matches lib golden vector)", () => {
  // Tashkent 41.31, 69.24, known date — replace with the published API call shape
  const t = new PrayerTimeCalculator(/* args */).calculate(/* known date */);
  expect(t.fajr).toBe(EXPECTED_FAJR);
  expect(t.dhuhr).toBe(EXPECTED_DHUHR);
  expect(t.asr).toBe(EXPECTED_ASR);
  expect(t.maghrib).toBe(EXPECTED_MAGHRIB);
  expect(t.isha).toBe(EXPECTED_ISHA);
});
```

- [ ] **Step 4: Run the smoke test** → gate: `bun test` green.

Run: `cd api && bun test src/lib/prayer-times.test.ts`
Expected: PASS — Kotlin/JS math computes the same five times as JVM/iOS, from TS.

- [ ] **Step 5: Document the npm PAT requirement** → gate: README notes PAT.

Add a short "Installing private packages" note (GitHub Packages npm needs a read PAT in env even to install).

- [ ] **Step 6: Commit**

```bash
git add .npmrc api/package.json api/src/lib/prayer-times.test.ts
git commit -m "feat(api): consume @rsktash/prayer-times via npm + smoke test (dhikr-d1x.5.2)"
```


dependencies:
  -> parent-child dhikr-d1x.5
  -> blocks dhikr-d1x.3
  <- blocks dhikr-dj5.10
  -> blocks dhikr-d1x.6

--- comments ---
  [2026-06-02 01:07] rustam: FACADE API (from #dhikr-d1x.6, now unblocked): the npm package exports a namespace. TS usage:
  import { prayertimes } from '@rsktash/prayer-times';
  const t = prayertimes.computePrayerTimes(41.31, 69.24, 18000, 2024, 6, 1, 'default', 2);
  // t.fajr/sunrise/dhuhr/asr/maghrib/isha/tahajjud : number (hours-of-day 0..24)
Smoke test should assert t.fajr ~= 2.79453946196319 etc. (the golden vector, tol 1e-6 / toBeCloseTo(.,6)). method one of 'default'|'isna'|'umd'; asrJuristic 1=Shafii 2=Hanafi. Update the .5.2 test snippet (which referenced a PrayerTimeCalculator constructor) to this facade.
  [2026-06-02 01:13] rustam: VERIFIED end-to-end (2026-06-02): packed the Kotlin/JS lib with 'npm pack' -> bun add tarball -> TS 'import { prayertimes } from "prayer-times"; prayertimes.computePrayerTimes(41.31,69.24,18000,2024,6,1,"default",2)'. Output matched the Kotlin golden vector within 1e-6 (fajr 2.7945.., dhuhr 12.4337.., asr 17.5615.., maghrib 19.8400.., isha 21.4842..). Install = 3 packages (lib + @js-joda/core + format-util).
GOTCHA for .5.2: do NOT consume via 'bun add file:<build dir>' — the file: symlink makes kotlinx-datetime's require('@js-joda/core') resolve from the lib's real path (no node_modules there) and fail. The PUBLISHED package (or a packed tarball) installs as a real node_modules dir and resolves fine. So .5.2 must consume the published @rsktash/prayer-times, not a symlink to the build output.
  [2026-06-02 01:18] rustam: FACADE API UPDATED (dynamic methods, supersedes earlier note). TS usage:
  import { prayertimes } from '@rsktash/prayer-times';
  // preset OR build dynamically (e.g. method loaded from dhikr DB):
  const params = prayertimes.methodParamsPreset('default');               // or 'isna'|'umd'
  // const params = new prayertimes.MethodParamsJs(true,18, true,1, false,0, true,15); // fajrIsAngle,fajrValue, asrIsAngle,asrValue, maghribIsAngle,maghribValue, ishaIsAngle,ishaValue
  const t = prayertimes.computePrayerTimes(41.31, 69.24, 18000, 2024, 6, 1, 2, params); // ...,asrJuristic(1=Shafii,2=Hanafi), params
  // t.fajr..isha/tahajjud : number hours. Golden (default, Tashkent 2024-06-01): fajr~2.7945, isha~21.4843 (tol 1e-6).
Consume the PUBLISHED package (not file: symlink — see prior gotcha note).
  [2026-06-02 01:23] rustam: FACADE API FINAL (config object, supersedes prior notes). TS usage:
  import { prayertimes } from '@rsktash/prayer-times';
  const c = new prayertimes.PrayerTimeConfigJs(lat, lng, tzOffsetSeconds);
  c.methodParams = prayertimes.methodParamsPreset('default'); // or new MethodParamsJs(fajrIsAngle,fajrValue, asrIsAngle,asrValue, maghribIsAngle,maghribValue, ishaIsAngle,ishaValue) for DB-loaded methods
  c.asrJuristic = 2;            // 1=Shafii, 2=Hanafi
  c.highLatitudeMethod = 'angleBased'; // none|nearestLatitude|meccaTime|midnight|oneThird|oneSeventh|angleBased
  c.countryCode = 'UZ'; c.fajrMinutes = 0; /* + sunrise/dhuhr/asr/maghrib/ishaMinutes */
  const t = prayertimes.computePrayerTimes(c, 2024, 6, 1); // t.fajr..isha/tahajjud : number hours
Golden (default, Tashkent 2024-06-01 GMT+5): fajr~2.7945, isha~21.4843 (tol 1e-6). Consume PUBLISHED package (not file: symlink).

````

---

## `dhikr-d1x.6` — JS @JsExport facade for TS consumers (blocks d1x.5.2)

````text
dhikr-d1x.6  [closed] task p1 JS @JsExport facade for TS consumers (blocks d1x.5.2)
assignee: Rustam / Claude Opus 4.8
created:  2026-06-02 01:02:10
updated:  2026-06-02 01:23:12
closed:   2026-06-02 01:23:12 (Done (full-parity config facade). JS facade exports: PrayerTimesJs, MethodParamsJs (primitive mirror), methodParamsPreset(name), PrayerTimeConfigJs (constructor lat/lng/tzOffsetSec + settable: methodParams, asrJuristic, highLatitudeMethod[string], countryCode, 6 minute adjustments), computePrayerTimes(config, year, month, day). .d.ts exports all with getters+setters. jsTest covers preset + dynamic-custom + isna-differs (3 tests, all pass). VERIFIED from real TS (packed tarball): config-object with property setters matches golden vector. PrayerPlace.kt DROPPED (unused dead code — nothing referenced it). All 6 targets compile/test green. Commit deferred.)

### JS @JsExport facade for TS consumers

**Finding (during .3):** the Kotlin/JS library builds, but its generated `.d.ts` is
EMPTY — nothing is `@JsExport`ed, so `@rsktash/prayer-times` is unusable from
TypeScript/Bun. The golden test proves the math RUNS on JS (Kotlin test), but external
TS consumers get no callable surface. **Blocks #dhikr-d1x.5.2** (api npm consumption).

**Why a facade (not just annotating the existing API):** the natural entry point
`PrayerTimeCalculator.calcPrayerTimes(Instant, TimeZone)` takes `kotlinx-datetime`
types, not cleanly `@JsExport`-able / ergonomic from TS. Need a primitive-in/out facade.

**Scope (in the prayer-times-mpp repo):**
- Add a `@JsExport` facade, e.g.
  `@JsExport fun computePrayerTimes(lat: Double, lng: Double, tzOffsetSeconds: Int, year: Int, month: Int, day: Int, method: String, asrJuristic: Int): PrayerTimesJs`
  returning an exported class of Doubles (fajr/sunrise/dhuhr/asr/maghrib/isha/...).
- Map method/highLat enums to/from String/Int at the boundary.
- Add a jsTest calling the facade, matching the commonTest golden vector.
- Regenerate `.d.ts`; confirm the facade is exported.

**Anti-drift:** facade lives in the lib, NOT in dhikr api. Do NOT expose
kotlinx-datetime types across the JS boundary. Keep the Kotlin-native API
(Instant/TimeZone) intact for Maven consumers.

NOTE: created open (bd here has no 'draft' status). Confirm approach before executing.


dependencies:
  -> parent-child dhikr-d1x
  <- blocks dhikr-d1x.5.2

````

---

## `dhikr-d1x.7` — Pure-Kotlin Umm al-Qura Hijri (replace OS calendars + drop astro)

````text
dhikr-d1x.7  [closed] task p1 Pure-Kotlin Umm al-Qura Hijri (replace OS calendars + drop astro)
assignee: Rustam / Claude Opus 4.8
created:  2026-06-02 01:54:58
updated:  2026-06-02 02:02:17
closed:   2026-06-02 02:02:17 (Done — pure-Kotlin Umm al-Qura Hijri replaces the divergent OS calendars + dead astro. NEW: hijri/UmmAlQura.kt (301-value 12-bit month-length bitmask for 1300-1600 AH + Int-only Gregorian<->Hijri conversion, Kotlin/JS-safe) + pure commonMain HijriCalendar (source-compatible constructor). DATA: generated from JDK java.time HijrahChronology (official KACST data Android already uses) — exact, no transcription risk. DROPPED: astro/ (3326 lines), HijriCalendar_ (moon), expect/actual HijriCalendar + jvm(java.time)/ios(NSCalendar)/js(stub) actuals, jvmCommonMain source set. VALIDATION: jvmTest matched java.time HijrahChronology on ALL 106,282 days (1300-1599 AH); commonTest known-date pairs pass on JVM/JS/iOS; Hijri now WORKS on JS (was a throwing stub). JS facade gains gregorianToHijri()/HijriDateJs — verified from real TS (2024-07-07 -> 1446-01-01). commonMain 4350->1119 lines. All targets green. Commit deferred per housing convention.)

dependencies:
  -> parent-child dhikr-d1x

````
