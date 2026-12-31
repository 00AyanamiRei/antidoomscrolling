package app.antidoomscrolling.data.db

import app.antidoomscrolling.time.TimeStatus
import app.antidoomscrolling.time.UntrustedReason

object EnumCodes {
    const val TIME_TRUSTED: String = "TRUSTED"
    const val TIME_UNTRUSTED_AUTO_TIME_OFF: String = "UNTRUSTED_AUTO_TIME_OFF"
    const val TIME_UNTRUSTED_AUTO_ZONE_OFF: String = "UNTRUSTED_AUTO_ZONE_OFF"
    const val TIME_UNTRUSTED_BOTH_OFF: String = "UNTRUSTED_BOTH_OFF"

    fun encodeTimeStatus(status: TimeStatus): String = when (status) {
        is TimeStatus.Trusted -> TIME_TRUSTED
        is TimeStatus.Untrusted -> when (status.reason) {
            UntrustedReason.AUTO_TIME_OFF -> TIME_UNTRUSTED_AUTO_TIME_OFF
            UntrustedReason.AUTO_TIME_ZONE_OFF -> TIME_UNTRUSTED_AUTO_ZONE_OFF
            UntrustedReason.BOTH_OFF -> TIME_UNTRUSTED_BOTH_OFF
        }
    }

    fun decodeTimeStatus(code: String): TimeStatus = when (code) {
        TIME_TRUSTED -> TimeStatus.Trusted
        TIME_UNTRUSTED_AUTO_TIME_OFF -> TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_OFF)
        TIME_UNTRUSTED_AUTO_ZONE_OFF -> TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_ZONE_OFF)
        TIME_UNTRUSTED_BOTH_OFF -> TimeStatus.Untrusted(UntrustedReason.BOTH_OFF)
        else -> TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_OFF) // fail-closed on UNKNOWN
    }
}
