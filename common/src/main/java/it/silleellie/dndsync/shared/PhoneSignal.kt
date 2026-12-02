package it.silleellie.dndsync.shared

import kotlinx.serialization.Serializable

@Serializable
data class PhoneSignal(
    val dndState: Int? = null,
    val bedtimeState: Int? = null,
    val powersavePref: Boolean = false,
    val vibratePref: Boolean = false,
) {
    fun toByteArray(): ByteArray = SignalJson.encodeToString(this).encodeToByteArray()

    companion object {
        const val BEDTIME_ON = 5
        const val BEDTIME_OFF = 6

        fun fromState(
            state: Int,
            dndAsBedtime: Boolean,
            powersavePref: Boolean,
            vibratePref: Boolean,
        ): PhoneSignal {
            var dndState: Int? = null
            var bedtimeState: Int? = null

            // DnD disabled:
            // 0 = INTERRUPTION_FILTER_UNKNOWN
            // 1 = INTERRUPTION_FILTER_ALL
            // DnD enabled:
            // 2 = INTERRUPTION_FILTER_PRIORITY
            // 3 = INTERRUPTION_FILTER_NONE
            // 4 = INTERRUPTION_FILTER_ALARMS
            // Custom:
            // 5 = BEDTIME ON
            // 6 = BEDTIME OFF
            if (state in 0..4) {
                dndState = state
                if (dndAsBedtime) {
                    bedtimeState = if (state > 1) 1 else 0
                }
            } else if (state == BEDTIME_ON || state == BEDTIME_OFF) {
                bedtimeState = if (state == BEDTIME_ON) 1 else 0
            }

            return PhoneSignal(
                dndState = dndState,
                bedtimeState = bedtimeState,
                powersavePref = powersavePref,
                vibratePref = vibratePref,
            )
        }

        fun fromByteArray(bytes: ByteArray): PhoneSignal =
            SignalJson.decodeFromString(bytes.decodeToString())
    }
}
