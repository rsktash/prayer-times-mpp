package prayertimes.hijri

import kotlinx.datetime.LocalDate

/**
 * Umm al-Qura (official Saudi) Islamic calendar — pure Kotlin, identical on every platform
 * (Android / JVM / iOS / JS), with no platform calendar APIs.
 *
 * Month lengths are the official KACST/Umm al-Qura data (generated from the JDK's
 * `java.time.chrono.HijrahChronology`, which Android already uses), encoded as one 12-bit
 * value per Hijri year for 1300..1600 AH (≈ 1882..2174 CE): for month `m` (1..12) the month
 * has 30 days iff bit `(12 - m)` is set, otherwise 29. Conversion uses only `Int` arithmetic
 * — no Julian Day, no `Long`/BigInt — so it is Kotlin/JS-safe.
 *
 * Outside the 1300..1600 AH window the converter throws; that span covers ~1882..2174 CE,
 * far beyond any prayer-times use. It returns the CIVIL Umm al-Qura date — declared
 * Ramadan/Eid may differ by a day after an actual crescent sighting.
 */
object UmmAlQura {
  const val MIN_YEAR = 1300
  const val MAX_YEAR = 1600

  /** Epoch day (days since 1970-01-01, proleptic ISO) of 1 Muharram 1300 AH. */
  private const val EPOCH_DAY = -31826

  /** One 12-bit month-length bitmask per AH year 1300..1600 (301 entries). */
  private val MONTH_BITS = intArrayOf(
    0xAAA, 0xD54, 0xEC9, 0x6D4, 0x6EA, 0x36C, 0xAAD, 0x555, 0x6A9, 0x792, 0xBA9, 0x5D4,
    0xADA, 0x55C, 0xD2D, 0x695, 0x74A, 0xB54, 0xB6A, 0x5AD, 0x4AE, 0xA4F, 0x517, 0x68B,
    0x6A5, 0xAD5, 0x2D6, 0x95B, 0x49D, 0xA4D, 0xD26, 0xD95, 0x5AC, 0x9B6, 0x2BA, 0xA5B,
    0x52B, 0xA95, 0x6CA, 0xAE9, 0x2F4, 0x976, 0x2B6, 0x956, 0xACA, 0xBA4, 0xBD2, 0x5D9,
    0x2DC, 0x96D, 0x54D, 0xAA5, 0xB52, 0xBA5, 0x5B4, 0x9B6, 0x557, 0x297, 0x54B, 0x6A3,
    0x752, 0xB65, 0x56A, 0xAAB, 0x52B, 0xC95, 0xD4A, 0xDA5, 0x5CA, 0xAD6, 0x957, 0x4AB,
    0x94B, 0xAA5, 0xB52, 0xB6A, 0x575, 0x276, 0x8B7, 0x45B, 0x555, 0x5A9, 0x5B4, 0x9DA,
    0x4DD, 0x26E, 0x936, 0xAAA, 0xD54, 0xDB2, 0x5D5, 0x2DA, 0x95B, 0x4AB, 0xA55, 0xB49,
    0xB64, 0xB71, 0x5B4, 0xAB5, 0xA55, 0xD25, 0xE92, 0xEC9, 0x6D4, 0xAE9, 0x96B, 0x4AB,
    0xA93, 0xD49, 0xDA4, 0xDB2, 0xAB9, 0x4BA, 0xA5B, 0x52B, 0xA95, 0xB2A, 0xB55, 0x55C,
    0x4BD, 0x23D, 0x91D, 0xA95, 0xB4A, 0xB5A, 0x56D, 0x2B6, 0x93B, 0x49B, 0x655, 0x6A9,
    0x754, 0xB6A, 0x56C, 0xAAD, 0x555, 0xB29, 0xB92, 0xBA9, 0x5D4, 0xADA, 0x55A, 0xAAB,
    0x595, 0x749, 0x764, 0xBAA, 0x5B5, 0x2B6, 0xA56, 0xE4D, 0xB25, 0xB52, 0xB6A, 0x5AD,
    0x2AE, 0x92F, 0x497, 0x64B, 0x6A5, 0x6AC, 0xAD6, 0x55D, 0x49D, 0xA4D, 0xD16, 0xD95,
    0x5AA, 0x5B5, 0x2DA, 0x95B, 0x4AD, 0x595, 0x6CA, 0x6E4, 0xAEA, 0x4F5, 0x2B6, 0x956,
    0xAAA, 0xB54, 0xBD2, 0x5D9, 0x2EA, 0x96D, 0x4AD, 0xA95, 0xB4A, 0xBA5, 0x5B2, 0x9B5,
    0x4D6, 0xA97, 0x547, 0x693, 0x749, 0xB55, 0x56A, 0xA6B, 0x52B, 0xA8B, 0xD46, 0xDA3,
    0x5CA, 0xAD6, 0x4DB, 0x26B, 0x94B, 0xAA5, 0xB52, 0xB69, 0x575, 0x176, 0x8B7, 0x25B,
    0x52B, 0x565, 0x5B4, 0x9DA, 0x4ED, 0x16D, 0x8B6, 0xAA6, 0xD52, 0xDA9, 0x5D4, 0xADA,
    0x95B, 0x4AB, 0x653, 0x729, 0x762, 0xBA9, 0x5B2, 0xAB5, 0x555, 0xB25, 0xD92, 0xEC9,
    0x6D2, 0xAE9, 0x56B, 0x4AB, 0xA55, 0xD29, 0xD54, 0xDAA, 0x9B5, 0x4BA, 0xA3B, 0x49B,
    0xA4D, 0xAAA, 0xAD5, 0x2DA, 0x95D, 0x45E, 0xA2E, 0xC9A, 0xD55, 0x6B2, 0x6B9, 0x4BA,
    0xA5D, 0x52D, 0xA95, 0xB52, 0xBA8, 0xBB4, 0x5B9, 0x2DA, 0x95A, 0xB4A, 0xDA4, 0xED1,
    0x6E8, 0xB6A, 0x56D, 0x535, 0x695, 0xD4A, 0xDA8, 0xDD4, 0x6DA, 0x55B, 0x29D, 0x62B,
    0xB15, 0xB4A, 0xB95, 0x5AA, 0xAAE, 0x92E, 0xC8F, 0x527, 0x695, 0x6AA, 0xAD6, 0x55D,
    0x29D,
  )

  /** Cumulative days from EPOCH to the start of year (MIN_YEAR + index); last entry = total. */
  private val YEAR_OFFSET = IntArray(MAX_YEAR - MIN_YEAR + 2).also { arr ->
    var acc = 0
    for (i in 0..(MAX_YEAR - MIN_YEAR)) {
      arr[i] = acc
      val bits = MONTH_BITS[i]
      var yearLen = 0
      for (m in 1..12) yearLen += 29 + ((bits ushr (12 - m)) and 1)
      acc += yearLen
    }
    arr[MAX_YEAR - MIN_YEAR + 1] = acc
  }

  private fun monthLength(year: Int, month: Int): Int =
    29 + ((MONTH_BITS[year - MIN_YEAR] ushr (12 - month)) and 1)

  /** Months in the table, 1 Muharram [MIN_YEAR] .. Dhul-Hijjah [MAX_YEAR]. */
  internal const val MONTH_COUNT = (MAX_YEAR - MIN_YEAR + 1) * 12

  /** Months from 1 Muharram [MIN_YEAR] to the start of [month] of [year]. */
  internal fun monthIndex(year: Int, month: Int): Int = (year - MIN_YEAR) * 12 + month - 1

  /** Epoch day of day 1 of the month [index] (see [monthIndex]); [MONTH_COUNT] gives the day after the table. */
  internal fun monthStartEpochDay(index: Int): Int {
    require(index in 0..MONTH_COUNT) { "Hijri month index $index outside 0..$MONTH_COUNT" }
    val year = MIN_YEAR + index / 12
    var days = YEAR_OFFSET[index / 12]
    for (m in 1..index % 12) days += monthLength(year, m)
    return EPOCH_DAY + days
  }

  /** Proleptic-ISO Gregorian date -> Umm al-Qura [HijriDate]. */
  fun fromGregorian(year: Int, month: Int, day: Int): HijriDate {
    // Every supported date's epoch day fits in an Int. It is read once: on JS each read is
    // emulated Long arithmetic, so the day of week comes from the Int.
    val epochDay = LocalDate(year, month, day).toEpochDays().toInt()
    return fromEpochDay(epochDay, isoDayOfWeek(epochDay))
  }

  /** ISO day of week, 1 = Monday .. 7 = Sunday; epoch day 0 (1970-01-01) was a Thursday. */
  private fun isoDayOfWeek(epochDay: Int): Int = (epochDay + 3).mod(7) + 1

  /** Days since 1970-01-01 (proleptic ISO) -> Umm al-Qura [HijriDate]. */
  fun fromEpochDay(epochDay: Int, isoDayOfWeek: Int): HijriDate {
    val total = YEAR_OFFSET[YEAR_OFFSET.size - 1]
    val offset = epochDay - EPOCH_DAY
    require(offset in 0 until total) {
      "Gregorian date is outside the Umm al-Qura range ($MIN_YEAR..$MAX_YEAR AH)"
    }
    // largest yi with YEAR_OFFSET[yi] <= offset
    var yi = 0
    var lo = 0
    var hi = YEAR_OFFSET.size - 2
    while (lo <= hi) {
      val mid = (lo + hi) ushr 1
      if (YEAR_OFFSET[mid] <= offset) {
        yi = mid
        lo = mid + 1
      } else {
        hi = mid - 1
      }
    }
    var dayOfYear = offset - YEAR_OFFSET[yi]
    val year = MIN_YEAR + yi
    var month = 1
    while (month < 12) {
      val len = monthLength(year, month)
      if (dayOfYear < len) break
      dayOfYear -= len
      month++
    }
    return HijriDate(
      year = year,
      month = month,
      day = dayOfYear + 1,
      dayOfWeek = isoDayOfWeek,
      confirmed = false,
      lastOfMonth = dayOfYear + 1 == monthLength(year, month),
    )
  }

  /** Umm al-Qura date -> days since 1970-01-01 (proleptic ISO). */
  fun toEpochDay(year: Int, month: Int, day: Int): Int {
    require(year in MIN_YEAR..MAX_YEAR) { "Hijri year $year outside $MIN_YEAR..$MAX_YEAR" }
    require(month in 1..12) { "Hijri month $month outside 1..12" }
    return monthStartEpochDay(monthIndex(year, month)) + (day - 1)
  }
}
