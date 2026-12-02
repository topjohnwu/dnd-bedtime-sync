package it.silleellie.dndsync.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface WatchState {
    @Serializable
    @SerialName("none")
    data object None : WatchState

    @Serializable
    @SerialName("dnd")
    data class Dnd(val filter: Int) : WatchState

    @Serializable
    @SerialName("bedtime")
    data object Bedtime : WatchState
}

@Serializable
data class SetWatchState(
    val state: WatchState,
    val vibrate: Boolean = false,
) {
    fun toByteArray(): ByteArray = SignalJson.encodeToString(this).encodeToByteArray()

    companion object {
        fun fromByteArray(bytes: ByteArray): SetWatchState =
            SignalJson.decodeFromString(bytes.decodeToString())
    }
}

@Serializable
data class WatchStateReport(
    val state: WatchState,
) {
    fun toByteArray(): ByteArray = SignalJson.encodeToString(this).encodeToByteArray()

    companion object {
        fun fromByteArray(bytes: ByteArray): WatchStateReport =
            SignalJson.decodeFromString(bytes.decodeToString())
    }
}
