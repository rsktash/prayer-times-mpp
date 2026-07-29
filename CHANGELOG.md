# Changelog

## 0.2.1

### Changed

- `PrayerTimesDate` is no longer `sealed`. Consumers may implement it to model app-specific prayer
  schedules (e.g. a day extended with the previous tahajjud and next fajr) while staying compatible
  with every API that accepts `PrayerTimesDate`. `IPrayerTimes` itself stays sealed; implement one
  of its non-sealed subtypes.

## 0.2.0

### Removed

- `PrayerTimeConfig.timeZoneOffset`. **Removed, not deprecated:** leaving the builder property unset
  used its `0` default and silently calculated every prayer as though the location were at UTC.
  Removal turns that wrong answer into a compile error instead of preserving it behind a deprecation.
  **Migration:** remove the builder assignment and pass the location's `TimeZone` to
  `calcPrayerTimes(date, zone)`.
- `TimeZone.offset()`, which returned the offset at the current instant rather than at the date being
  calculated. **Migration:** use `offsetAt(instant)` when an offset is actually needed, or pass the
  named zone through the calculation and conversion APIs.

### Changed

- `RawPrayerTimes` is now `UtPrayerHours`, **and its `Double` fields changed meaning** from local
  clock hours to hours of universal time at the location's meridian. These values may be negative or
  exceed 24. A consumer reading the doubles directly gets different numbers with no compile error.
  **Migration:** use `UtPrayerHours`, do not wrap its values into `[0, 24)`, and call
  `convertToDate(zone)` when absolute prayer instants are required.
- `PrayerTimes.timeZone` and `UtPrayerHours.convertToDate` now require an explicit zone; calculation
  no longer retains an implicit/default zone for later conversion. **Migration:** construct
  `PrayerTimes` with a `TimeZone` and pass the same location zone to `convertToDate(zone)`.

### Added

- `computePrayerTimesZoned` and `PrayerTimeConfigJsZoned` provide the primary JS API, accepting an
  IANA zone ID and returning epoch-millisecond instants that can be formatted with `Intl`. Named-zone
  support is supplied transitively by `@js-joda/timezone` 2.23.0. It is pinned because 2.24.0 and
  newer require `@js-joda/core` 5.7.0 or newer, while kotlinx-datetime 0.8.0 pins core 3.2.0 and npm
  consumers otherwise hit `ERESOLVE`. **Migration:** replace fixed-offset configuration with
  `PrayerTimeConfigJsZoned(latitude, longitude, zoneId)` and call `computePrayerTimesZoned`.

### Deprecated

- The offset-based JS API, `PrayerTimeConfigJs` and `computePrayerTimes`, is deprecated and will be
  removed in 1.0 because a fixed offset cannot represent daylight-saving transitions.
  **Migration:** use `PrayerTimeConfigJsZoned` and `computePrayerTimesZoned` with an IANA zone ID.
