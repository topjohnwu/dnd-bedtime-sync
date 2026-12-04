package com.topjohnwu.dndsync

import android.content.Intent
import android.util.Log
import androidx.core.net.toUri
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.topjohnwu.dndsync.shared.SyncConstants
import com.topjohnwu.dndsync.shared.WatchStateReport
import com.topjohnwu.dndsync.shared.WearPeerClient
import kotlinx.coroutines.runBlocking

class DNDSyncListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        Log.d(TAG, "onMessageReceived: ${messageEvent.path}")

        when {
            messageEvent.path.equals(SyncConstants.URL_OPEN_PATH, ignoreCase = true) -> {
                val url = "https://github.com/topjohnwu/dnd-bedtime-sync#watch"
                val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }

            messageEvent.path.equals(SyncConstants.REPORT_STATE_PATH, ignoreCase = true) -> {
                val report = runCatching {
                    WatchStateReport.fromByteArray(
                        messageEvent.data,
                        WearPeerClient.getLocalVersionCode(this),
                    )
                }.getOrElse { e ->
                    Log.e(TAG, "Failed to deserialize WatchStateReport", e)
                    return
                }

                // onMessageReceived already executes on Play Services' background handler thread.
                // Blocking here ensures the short-lived WearableListenerService is not destroyed
                // before the report is processed.
                runBlocking {
                    SyncCoordinator.getInstance(this@DNDSyncListenerService)
                        .onWatchStateReported(report.state)
                }
            }

            else -> super.onMessageReceived(messageEvent)
        }
    }

    override fun onRequest(nodeId: String, path: String, data: ByteArray): Task<ByteArray>? {
        if (path.equals(SyncConstants.PING_PATH, ignoreCase = true)) {
            return WearPeerClient.handleHandshakeRequest(this, nodeId, data)
        }
        return super.onRequest(nodeId, path, data)
    }

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
