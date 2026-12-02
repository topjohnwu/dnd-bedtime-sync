package it.silleellie.dndsync

import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import it.silleellie.dndsync.shared.SetWatchState
import it.silleellie.dndsync.shared.SyncConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DNDSyncListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var stateController: WatchStateController

    override fun onCreate() {
        super.onCreate()
        stateController = WatchStateController(this)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        when {
            messageEvent.path.equals(SyncConstants.SET_STATE_PATH, ignoreCase = true) -> {
                val command = runCatching {
                    SetWatchState.fromByteArray(messageEvent.data)
                }.getOrElse { e ->
                    Log.e(TAG, "Failed to deserialize SetWatchState", e)
                    return
                }
                stateController.applyState(command.state, command.vibrate)
            }

            messageEvent.path.equals(SyncConstants.REQUEST_STATE_PATH, ignoreCase = true) -> {
                val sourceNodeId = messageEvent.sourceNodeId
                serviceScope.launch {
                    stateController.reportCurrentState(sourceNodeId)
                }
            }

            else -> super.onMessageReceived(messageEvent)
        }
    }

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
