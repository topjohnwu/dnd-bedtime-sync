package it.silleellie.dndsync

import android.app.NotificationManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import it.silleellie.dndsync.shared.SetWatchState
import it.silleellie.dndsync.shared.SyncConstants
import it.silleellie.dndsync.shared.WatchState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class SyncCoordinator private constructor(private val appContext: Context) {
    private val preferencesRepository = PreferencesRepository(appContext)
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val mutex = Mutex()

    private var phoneBedtimeActive = false
    private var lastCommandedWatchState: WatchState? = null
    private var lastCommandedAtMs = 0L
    private var suppressedPhoneFilter: Int? = null
    private var suppressedPhoneFilterUntilMs = 0L

    suspend fun setInitialPhoneBedtime(active: Boolean) {
        mutex.withLock {
            phoneBedtimeActive = active
            Log.d(TAG, "Initial phone bedtime state: $active")
        }
    }

    suspend fun onPhoneBedtimeChanged(active: Boolean) {
        mutex.withLock {
            if (phoneBedtimeActive == active) return
            phoneBedtimeActive = active

            val prefs = preferencesRepository.getCurrent()
            if (!prefs.bedtimeSync) return

            val target = if (active) WatchState.Bedtime else WatchState.None
            sendWatchState(target, prefs.watchVibrate)
        }
    }

    suspend fun onPhoneDndChanged(filter: Int) {
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            if (suppressedPhoneFilter == filter && now < suppressedPhoneFilterUntilMs) {
                Log.d(TAG, "Ignoring watch-initiated phone DND change to $filter")
                suppressedPhoneFilter = null
                return
            }

            val baseState = WatchState.fromInterruptionFilter(filter) ?: return

            val prefs = preferencesRepository.getCurrent()
            if (!prefs.dndSync) return

            // When phone bedtime mode is active and bedtime sync is enabled, keep the watch
            // in Bedtime rather than overwriting it with a DND state triggered by Digital Wellbeing.
            if (prefs.bedtimeSync && phoneBedtimeActive) {
                Log.d(TAG, "Phone bedtime active; skipping DND sync for filter $filter")
                return
            }

            val target = if (baseState is WatchState.Dnd && prefs.dndAsBedtime) {
                WatchState.Bedtime
            } else {
                baseState
            }
            sendWatchState(target, prefs.watchVibrate)
        }
    }

    suspend fun onWatchStateReported(watchState: WatchState) {
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            if (watchState == lastCommandedWatchState && now - lastCommandedAtMs < ECHO_WINDOW_MS) {
                Log.d(TAG, "Ignoring echo watch report: $watchState")
                return
            }

            val prefs = preferencesRepository.getCurrent()
            if (!prefs.watchDndSync) return

            val targetPhoneFilter = when (watchState) {
                WatchState.None -> NotificationManager.INTERRUPTION_FILTER_ALL
                is WatchState.Dnd -> watchState.filter
                WatchState.Bedtime -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
            }

            if (notificationManager.currentInterruptionFilter == targetPhoneFilter) {
                Log.d(TAG, "Phone DND already at $targetPhoneFilter for watch state $watchState")
                return
            }

            if (!notificationManager.isNotificationPolicyAccessGranted) {
                Log.w(TAG, "Cannot set phone DND to $targetPhoneFilter: policy access not granted")
                return
            }

            suppressedPhoneFilter = targetPhoneFilter
            suppressedPhoneFilterUntilMs = now + ECHO_WINDOW_MS
            notificationManager.setInterruptionFilter(targetPhoneFilter)
            Log.d(TAG, "Set phone DND to $targetPhoneFilter from watch state $watchState")
        }
    }

    private suspend fun sendWatchState(target: WatchState, vibrate: Boolean) {
        val connectedNodes = try {
            Wearable.getCapabilityClient(appContext).getCapability(
                SyncConstants.DND_SYNC_CAPABILITY,
                CapabilityClient.FILTER_REACHABLE,
            ).await().nodes
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error while searching reachable wear nodes", e)
            return
        }

        if (connectedNodes.isEmpty()) {
            Log.d(TAG, "No reachable watch nodes for sync capability")
            return
        }

        lastCommandedWatchState = target
        lastCommandedAtMs = SystemClock.elapsedRealtime()

        val data = SetWatchState(state = target, vibrate = vibrate).toByteArray()
        val messageClient = Wearable.getMessageClient(appContext)
        for (node in connectedNodes) {
            try {
                val result = messageClient.sendMessage(
                    node.id,
                    SyncConstants.SET_STATE_PATH,
                    data,
                ).await()
                Log.d(TAG, "Sent $target to node ${node.id} (result: $result)")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error sending $target to node ${node.id}", e)
            }
        }
    }

    companion object {
        private const val TAG = "SyncCoordinator"
        private const val ECHO_WINDOW_MS = 3_000L

        @Volatile
        private var instance: SyncCoordinator? = null

        fun getInstance(context: Context): SyncCoordinator =
            instance ?: synchronized(this) {
                instance ?: SyncCoordinator(context.applicationContext).also { instance = it }
            }
    }
}
