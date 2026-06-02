package prayertimes.prayertimes
import kotlinx.datetime.*
import kotlin.time.Clock
import kotlin.time.Instant
import prayertimes.model.TimeName

data class PrayerTime<T : Any>(
    val name: TimeName,
    var time: T,
)

sealed interface IPrayerTimes<T : Any> {
    var date: Instant
    var fajr: T
    var sunrise: T
    var duha: T
    var dhuhr: T
    var asr: T
    var sunset: T
    var maghrib: T
    var isha: T
    var tahajjud: T

    fun toList(): List<PrayerTime<T>> {
        return listOf(
            PrayerTime(TimeName.Fajr, fajr),
            PrayerTime(TimeName.Sunrise, sunrise),
            PrayerTime(TimeName.Duha, duha),
            PrayerTime(TimeName.Dhuhr, dhuhr),
            PrayerTime(TimeName.Asr, asr),
            PrayerTime(TimeName.Sunset, sunset),
            PrayerTime(TimeName.Maghrib, maghrib),
            PrayerTime(TimeName.Isha, isha),
            PrayerTime(TimeName.Tahajjud, tahajjud),
        )
    }

    fun fromList(list: List<PrayerTime<T>>) {
        list.forEach {
            when (it.name) {
                TimeName.Fajr -> fajr = it.time
                TimeName.Sunrise -> sunrise = it.time
                TimeName.Duha -> duha = it.time
                TimeName.Dhuhr -> dhuhr = it.time
                TimeName.Asr -> asr = it.time
                TimeName.Sunset -> sunset = it.time
                TimeName.Maghrib -> maghrib = it.time
                TimeName.Isha -> isha = it.time
                TimeName.Tahajjud -> tahajjud = it.time
                else -> {}
            }
        }
    }
}

sealed interface PrayerTimesDate:  IPrayerTimes<Instant>{
    val timeZone: TimeZone
}

data class PrayerTimes(
    override val timeZone: TimeZone = TimeZone.currentSystemDefault(),
    override var date: Instant = Clock.System.now(),
    override var fajr: Instant = date,
    override var sunrise: Instant = date,
    override var duha: Instant = date,
    override var dhuhr: Instant = date,
    override var asr: Instant = date,
    override var sunset: Instant = date,
    override var maghrib: Instant = date,
    override var isha: Instant = date,
    override var tahajjud: Instant = date,
) : PrayerTimesDate

data class RawPrayerTimes(
    override var date: Instant = Clock.System.now(),
    override var fajr: Double = 0.0,
    override var sunrise: Double = 0.0,
    override var duha: Double = 0.0,
    override var dhuhr: Double = 0.0,
    override var asr: Double = 0.0,
    override var sunset: Double = 0.0,
    override var maghrib: Double = 0.0,
    override var isha: Double = 0.0,
    override var tahajjud: Double = 0.0,
) : IPrayerTimes<Double>



data class LocalPrayerTimes(
    override var date: Instant,
    override var fajr: LocalDateTime,
    override var sunrise: LocalDateTime,
    override var duha: LocalDateTime,
    override var dhuhr: LocalDateTime,
    override var asr: LocalDateTime,
    override var sunset: LocalDateTime,
    override var maghrib: LocalDateTime,
    override var isha: LocalDateTime,
    override var tahajjud: LocalDateTime,
) : IPrayerTimes<LocalDateTime>