package it.silleellie.dndsync.shared

import kotlinx.serialization.json.Json

internal val SignalJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

object SyncConstants {
    const val DND_SYNC_CAPABILITY = "dnd_sync"
    const val SET_STATE_PATH = "/watch-set-state"
    const val REPORT_STATE_PATH = "/watch-report-state"
    const val REQUEST_STATE_PATH = "/watch-request-state"
    const val URL_OPEN_PATH = "/open_link"
}
