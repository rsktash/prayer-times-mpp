package prayertimes.prayertimes

import kotlinx.datetime.number
import prayertimes.hijri.HijriMonth
import prayertimes.hijri.UmmAlQura

/**
 * Umm al-Qura's Isha in Ramadan: [LATER_MINUTES] minutes after the method's regular Isha, so 120 minutes after
 * Maghrib instead of 90. It counts by the civil day, as the calendar's rows do: from the evening of 1 Ramadan to
 * the evening of Ramadan's last day. The evening before 1 Ramadan keeps the regular Isha.
 */
internal object MeccahRamadanIsha : MethodExtension {
  const val NAME = "MECCAH_RAMADAN"

  private const val LATER_MINUTES = 30.0

  override fun apply(input: ExtensionInput): UtPrayerHours {
    val date = input.date
    val hijriMonth = UmmAlQura.fromGregorian(date.year, date.month.number, date.day).month
    if (hijriMonth != HijriMonth.Ramadan.ordinal + 1) return input.times
    return input.times.copy(isha = input.times.isha + LATER_MINUTES / 60)
  }
}
