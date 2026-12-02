package it.silleellie.dndsync.shared

import kotlinx.serialization.Serializable

@Serializable
data class WearSignal(
    val dndState: Int? = null,
) {
    fun toByteArray(): ByteArray = SignalJson.encodeToString(this).encodeToByteArray()

    companion object {
        fun fromState(dndState: Int): WearSignal =
            WearSignal(dndState = dndState.takeIf { it in 0..4 })

        fun fromByteArray(bytes: ByteArray): WearSignal =
            SignalJson.decodeFromString(bytes.decodeToString())
    }
}
