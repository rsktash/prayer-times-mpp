package prayertimes

import kotlin.js.JsModule
import kotlin.js.JsNonModule

@JsModule("@js-joda/timezone")
@JsNonModule
private external object JsJodaTimeZoneModule

/**
 * Keeps the full js-joda time-zone database import reachable from exported library code.
 *
 * Downstream Kotlin/JS consumers perform their own dead-code elimination, so every exported
 * entry point that resolves an IANA zone must call this before using [kotlinx.datetime.TimeZone].
 */
@Suppress("UNUSED_EXPRESSION")
internal fun ensureTimeZoneDatabase() {
  JsJodaTimeZoneModule
}
