package com.topjohnwu.dndsync

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.topjohnwu.dndsync.shared.SetWatchState
import com.topjohnwu.dndsync.shared.SyncConstants
import com.topjohnwu.dndsync.shared.WearPeerClient

class DNDSyncListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (!messageEvent.path.equals(SyncConstants.SET_STATE_PATH, ignoreCase = true)) {
            super.onMessageReceived(messageEvent)
            return
        }

        val command = runCatching {
            SetWatchState.fromByteArray(
                messageEvent.data,
                WearPeerClient.getLocalVersionCode(this),
            )
        }.getOrElse { e ->
            Log.e(TAG, "Failed to deserialize SetWatchState", e)
            return
        }
        WatchStateController(this).applyState(command.state, command.vibrate)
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
