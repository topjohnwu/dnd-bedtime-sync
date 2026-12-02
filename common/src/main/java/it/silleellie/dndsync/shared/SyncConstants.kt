package it.silleellie.dndsync.shared

import kotlinx.serialization.json.Json

internal val SignalJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

object SyncConstants {
    const val DND_SYNC_CAPABILITY = "dnd_sync"
    const val DND_SYNC_MESSAGE_PATH = "/wear-dnd-sync"
    const val URL_OPEN_PATH = "/open_link"
}
