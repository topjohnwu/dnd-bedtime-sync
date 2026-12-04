package com.topjohnwu.dndsync.shared

import android.app.NotificationManager
import java.nio.ByteBuffer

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
    fun toByteArray(versionCode: Long): ByteArray = ByteBuffer.allocate(PAYLOAD_SIZE_BYTES)
        .putLong(versionCode)
        .put(state.toByte())
        .put(if (vibrate) 1 else 0)
        .array()

    companion object {
        private const val PAYLOAD_SIZE_BYTES = 10

        fun fromByteArray(bytes: ByteArray, expectedVersionCode: Long): SetWatchState {
            val buffer = unwrapVersionedPayload(
                bytes = bytes,
                expectedSize = PAYLOAD_SIZE_BYTES,
                expectedVersionCode = expectedVersionCode,
                name = "SetWatchState",
            )
            return SetWatchState(
                state = WatchState.fromByte(buffer.get()),
                vibrate = buffer.get().toInt() != 0,
            )
        }
    }
}

data class WatchStateReport(
    val state: WatchState,
) {
    fun toByteArray(versionCode: Long): ByteArray = ByteBuffer.allocate(PAYLOAD_SIZE_BYTES)
        .putLong(versionCode)
        .put(state.toByte())
        .array()

    companion object {
        private const val PAYLOAD_SIZE_BYTES = 9

        fun fromByteArray(bytes: ByteArray, expectedVersionCode: Long): WatchStateReport {
            val buffer = unwrapVersionedPayload(
                bytes = bytes,
                expectedSize = PAYLOAD_SIZE_BYTES,
                expectedVersionCode = expectedVersionCode,
                name = "WatchStateReport",
            )
            return WatchStateReport(state = WatchState.fromByte(buffer.get()))
        }
    }
}

private fun unwrapVersionedPayload(
    bytes: ByteArray,
    expectedSize: Int,
    expectedVersionCode: Long,
    name: String,
): ByteBuffer {
    require(bytes.size == expectedSize) {
        "$name payload has unexpected size: ${bytes.size} (expected $expectedSize)"
    }
    val buffer = ByteBuffer.wrap(bytes)
    val versionCode = buffer.long
    require(versionCode == expectedVersionCode) {
        "Version mismatch: peer=$versionCode expected=$expectedVersionCode"
    }
    return buffer
}
