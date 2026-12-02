package it.silleellie.dndsync

import android.util.Log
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

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
