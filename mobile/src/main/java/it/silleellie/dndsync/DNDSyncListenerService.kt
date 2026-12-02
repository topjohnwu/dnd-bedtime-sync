package it.silleellie.dndsync

import android.content.Intent
import android.util.Log
import androidx.core.net.toUri
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import it.silleellie.dndsync.shared.SyncConstants
import it.silleellie.dndsync.shared.WatchStateReport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DNDSyncListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var syncCoordinator: SyncCoordinator

    override fun onCreate() {
        super.onCreate()
        syncCoordinator = SyncCoordinator.getInstance(this)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        Log.d(TAG, "onMessageReceived: ${messageEvent.path}")

        when {
            messageEvent.path.equals(SyncConstants.URL_OPEN_PATH, ignoreCase = true) -> {
                val url = "https://github.com/Silleellie/dnd-bedtime-sync#watch"
                val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }

            messageEvent.path.equals(SyncConstants.REPORT_STATE_PATH, ignoreCase = true) -> {
                val report = runCatching {
                    WatchStateReport.fromByteArray(messageEvent.data)
                }.getOrElse { e ->
                    Log.e(TAG, "Failed to deserialize WatchStateReport", e)
                    return
                }

                serviceScope.launch {
                    syncCoordinator.onWatchStateReported(report.state)
                }
            }

            else -> super.onMessageReceived(messageEvent)
        }
    }

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
