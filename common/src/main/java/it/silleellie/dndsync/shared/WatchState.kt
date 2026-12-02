package it.silleellie.dndsync.shared

import android.app.NotificationManager

sealed interface WatchState {
    data object None : WatchState
    data class Dnd(val filter: Int) : WatchState {
        init {
            require(filter in DND_FILTER_RANGE) { "Invalid DND filter: $filter" }
        }
    }
    data object Bedtime : WatchState

    fun toByte(): Byte = when (this) {
        None -> CODE_NONE
        is Dnd -> filter.toByte()
        Bedtime -> CODE_BEDTIME
    }

    companion object {
        private const val CODE_NONE: Byte = 0
        private const val CODE_BEDTIME: Byte = 5

        val DND_FILTER_RANGE: IntRange =
            NotificationManager.INTERRUPTION_FILTER_PRIORITY..NotificationManager.INTERRUPTION_FILTER_ALARMS

        fun fromInterruptionFilter(filter: Int): WatchState? = when (filter) {
            NotificationManager.INTERRUPTION_FILTER_ALL -> None
            in DND_FILTER_RANGE -> Dnd(filter)
            else -> null
        }

        fun fromByte(code: Byte): WatchState = when (val value = code.toInt()) {
            CODE_NONE.toInt() -> None
            in DND_FILTER_RANGE -> Dnd(value)
            CODE_BEDTIME.toInt() -> Bedtime
            else -> throw IllegalArgumentException("Unknown WatchState code: $value")
        }
    }
}

data class SetWatchState(
    val state: WatchState,
    val vibrate: Boolean = false,
) {
    fun toByteArray(): ByteArray = byteArrayOf(state.toByte(), if (vibrate) 1 else 0)

    companion object {
        fun fromByteArray(bytes: ByteArray): SetWatchState {
            require(bytes.size >= 2) { "SetWatchState payload too short: ${bytes.size}" }
            return SetWatchState(
                state = WatchState.fromByte(bytes[0]),
                vibrate = bytes[1].toInt() != 0,
            )
        }
    }
}

data class WatchStateReport(
    val state: WatchState,
) {
    fun toByteArray(): ByteArray = byteArrayOf(state.toByte())

    companion object {
        fun fromByteArray(bytes: ByteArray): WatchStateReport {
            require(bytes.isNotEmpty()) { "WatchStateReport payload is empty" }
            return WatchStateReport(state = WatchState.fromByte(bytes[0]))
        }
    }
}
