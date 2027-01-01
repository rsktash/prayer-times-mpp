# Changelog

## 0.8.0

### Added

- The holy day `Miraj`, the night of the Mi'raj: 26 Rajab, the day whose evening begins 27 Rajab, as `Baraat` is
  14 Sha'ban and `LaylatUlQadr` 26 Ramadan. Every caller sees it, on every platform; the web build answers
  `"Miraj"` as the date's `holiday`. A `when` over `HijriHoliday` without an `else` needs the new entry. No other
  holy day, Hijri date or prayer time changes.

### Changed

- The published POMs give the source repository's `https` address; GitHub no longer serves the `git://` one.

## 0.7.0

### Added

- The extension `MECCAH_RAMADAN`: in Ramadan it sets Isha 30 minutes later than the method's regular Isha, so
  the Umm al-Qura method's 90 minutes after Maghrib become 120. Ramadan is the library's own Umm al-Qura month,
  counted by the civil day: from the evening of 1 Ramadan to the evening of its last day, 29 or 30. The method's
  and the person's Isha minutes are added as on any other day. Every other time, and every other day, stays as
  the regular pass made it. No place's times move unless its method names the extension.

### Changed

- The reference place that the high-latitude methods `NearestLatitude` and `MeccaTime` measure from is computed
  without the method's extension, so an extension is applied once. No time made with `DUMRF_SUMMER` moves.

## 0.6.0

### Added

- The one-day correction of one Hijri month of one authority, on every target: `hijriCorrection` makes it
  from today, the authority's month starts, its id and -1 or +1; `hijriCorrectionHolds` says whether it still
  counts; `correctedHijriDate` converts a day with it; `hijriCorrectionToKeep` says what to keep when the
  authority or an older version's shift is read. It moves the first day of its month only, so the holy
  days of every other month stay, and it ends with its month, with a change of authority, and when the
  month's first day is published. The web build has the same four functions, with `HijriCorrectionJs`.
  `hijriDate` and its `shift` are unchanged.
- The sample file `hijri-month-start-samples.json` has a `corrections` part with a row for each case; its
  earlier rows are unchanged.

### Changed

- `HijriDate` and `HijriDateInfo` take `lastOfMonth`, whether the next day begins another month, and it has no
  default: code that builds one from the parts of another date has to pass it on.

### Fixed

- The night of Raghaib is marked in every year. When Rajab begins on a Friday, the Thursday before its first
  Friday is the last day of Jumada al-Akhirah, and no day was marked.

## 0.5.0

### Added

- `hijriDate(gregorian, monthStarts, shift)`: the Hijri date of a civil day counted from an authority's published
  month starts (`HijriMonthStart`: Hijri year, month and the civil day 1), with Umm al-Qura for every month that
  has none. An unannounced month start moves only as far as needed to keep each month 29 or 30 days, forward
  after an announced start and backward before one; announced starts never move. `shift` then moves the result
  as `HijriCalendar`'s `adjustment` does, and the weekday stays that of the civil day. With no month starts the
  result equals `HijriCalendar(gregorian, adjustment = shift)`.
- `HijriDate.confirmed`: true when the date's month began on a published start. It defaults to false, so
  existing callers see no change.
- `isHijriDateExpected(date, today, announcedMonths)`: whether a date of `hijriDate` is only expected: its
  month is one the authority announces, its start is not yet published, and the month has not ended before
  `today`.
- The web build exports `hijriDate`, `isHijriDateExpected` and `calculatedHijriMonthStart(year, month)` (Umm
  al-Qura's day 1 of a Hijri month as `YYYY-MM-DD`), with `HijriMonthStartJs` and a `confirmed` field on
  `HijriDateJs` (false from `gregorianToHijri`).

## 0.4.0

### Changed

- `HijriDate.getHoliday()` now answers from the same holy-day rule as `HijriDateInfo`, so every caller sees
  the same holy days. Callers of `HijriDate.getHoliday()` see two changes: an ordinary Friday is no longer
  answered as `Juma` (it answers null), and the first of Ramadan now answers `Ramadan`.
- Mawlid is marked on 12 Rabi' al-Awwal only; 9 Rabi' al-Awwal is no longer a holy day. Every caller sees this,
  `HijriDate` and `HijriDateInfo` alike, on every platform.
- `HijriCalendar`'s `adjustment` now moves the Hijri date: the result is the Umm al-Qura date of the civil date
  plus `adjustment` days, so month and year roll over correctly, and the weekday stays that of the civil date.
  Before, the adjustment was accepted and ignored. Callers passing 0 (the default) see no change.

## 0.3.1

### Changed

- The JavaScript build computes a day's prayer times and its Hijri date about twice as fast: the per-day path no
  longer builds its instants through Kotlin's emulated 64-bit numbers. Every computed time and date is the same as
  in 0.3.0 on every platform.

## 0.3.0

### Added

- `MethodParams.extension` (and `extension` on the web `MethodParamsJs`): the name of a rule too specific
  for the method's regular settings. The library computes the regular times first, then applies the named
  extension as a second pass. The one extension the library knows is `DUMRF_SUMMER`: from 29 April to
  2 August it sets Isha by the summer schedule of the Spiritual Administration of Muslims of Russia (an 18°
  night portion through June, stepping back to 15° over 36 days either side); at Moscow with `AngleBased`
  that is up to 21 minutes later than the regular Isha. Every other time, and every other day, stays as the
  regular pass made it.
  An unknown name is ignored. No place's times move unless its method names an extension.

### Changed

- At high latitudes in summer, the high-latitude step now measures the night to the sunrise as calculated,
  not to the sunrise with the method's sunrise minutes added. Only methods with a sunrise adjustment move,
  and only on the days the high-latitude step sets Fajr or Isha: Fajr moves by about the adjustment plus the
  night portion of it (about 6 minutes for a 5-minute adjustment), and Isha by the night portion of it
  (about 1 to 2 minutes).

## 0.2.4

### Changed

- Times are now calculated from midnight at the place's longitude, as in the standard PrayTimes method,
  instead of from noon on the time zone's clock. A place's times no longer depend on its time zone or on
  the time-zone rules of the Java or JavaScript runtime, and they come closer to the sun's real position.
  In Uzbekistan every time moves by less than a minute; at high latitudes times move more, by up to about
  an hour on a few days at the edge of polar night.
- 0.2.3 was published to npm only; 0.2.4 is the first Maven Central release with the polar-day change of
  0.2.3.

## 0.2.3

### Changed

- A day that does not work at the place — one whose Fajr, Sunrise, Dhuhr, Asr, Maghrib and Isha are
  not all present in strict order to the minute, as on polar days and polar nights or on low-sun
  winter days when Asr falls on or before Dhuhr — now takes all its times from the nearest latitude
  toward the equator, along the place's longitude in 0.1° steps, where that day works. Every other
  setting stays the place's, including its high-latitude rule for Fajr and Isha. Such a day no longer
  returns missing Sunrise or Sunset times that the conversions filled with the requested date.
- Every day that works at the place is unchanged, to the bit.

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
