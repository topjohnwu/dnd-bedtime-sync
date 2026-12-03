package it.silleellie.dndsync

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import it.silleellie.dndsync.shared.SetWatchState
import it.silleellie.dndsync.shared.SyncConstants

class DNDSyncListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (!messageEvent.path.equals(SyncConstants.SET_STATE_PATH, ignoreCase = true)) {
            super.onMessageReceived(messageEvent)
            return
        }

        val command = runCatching {
            SetWatchState.fromByteArray(messageEvent.data)
        }.getOrElse { e ->
            Log.e(TAG, "Failed to deserialize SetWatchState", e)
            return
        }
        WatchStateController(this).applyState(command.state, command.vibrate)
    }

    override fun onRequest(nodeId: String, path: String, data: ByteArray): Task<ByteArray>? {
        if (path.equals(SyncConstants.PING_PATH, ignoreCase = true)) {
            Log.d(TAG, "onRequest: ping from $nodeId")
            return Tasks.forResult(byteArrayOf(1))
        }
        return super.onRequest(nodeId, path, data)
    }

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
