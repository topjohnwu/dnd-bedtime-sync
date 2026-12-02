package it.silleellie.dndsync

import android.app.NotificationManager
import android.content.Intent
import android.util.Log
import androidx.core.net.toUri
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import it.silleellie.dndsync.shared.SyncConstants
import it.silleellie.dndsync.shared.WearSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DNDSyncListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var preferencesRepository: PreferencesRepository

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        Log.d(TAG, "onMessageReceived: $messageEvent")

        when {
            messageEvent.path.equals(SyncConstants.URL_OPEN_PATH, ignoreCase = true) -> {
                val url = "https://github.com/Silleellie/dnd-bedtime-sync#watch"
                val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }

            messageEvent.path.equals(SyncConstants.DND_SYNC_MESSAGE_PATH, ignoreCase = true) -> {
                val wearSignal = runCatching {
                    WearSignal.fromByteArray(messageEvent.data)
                }.getOrElse { e ->
                    Log.e(TAG, "Failed to deserialize WearSignal", e)
                    return
                }

                val dndStateWear = wearSignal.dndState ?: return
                Log.d(TAG, "dndStateWear: $dndStateWear")

                val notificationManager =
                    getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                val currentDndState = notificationManager.currentInterruptionFilter

                Log.d(TAG, "currentDndState: $currentDndState")
                if (currentDndState !in 0..4) {
                    Log.d(TAG, "Current DND state is not valid, should be in range [0,4]")
                }

                serviceScope.launch {
                    val shouldSync = preferencesRepository.getCurrent().watchDndSync
                    if (currentDndState != dndStateWear && shouldSync) {
                        Log.d(
                            TAG,
                            "currentDndState != dndStateWear: $currentDndState != $dndStateWear",
                        )
                        if (notificationManager.isNotificationPolicyAccessGranted) {
                            notificationManager.setInterruptionFilter(dndStateWear)
                            Log.d(TAG, "DND set to $dndStateWear")
                        } else {
                            Log.d(TAG, "attempting to set DND but access not granted")
                        }
                    }
                }
            }

            else -> super.onMessageReceived(messageEvent)
        }
    }

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
