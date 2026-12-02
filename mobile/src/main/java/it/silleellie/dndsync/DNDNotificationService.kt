package it.silleellie.dndsync

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DNDNotificationService : NotificationListenerService() {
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

    override fun onListenerConnected() {
        val bedtimeActive = runCatching {
            activeNotifications.any { sbn ->
                isWindDownNotification(sbn) && sbn.notification.actions?.size == 2
            }
        }.getOrDefault(false)

        serviceScope.launch {
            syncCoordinator.setInitialPhoneBedtime(bedtimeActive)
        }
    }

    private fun isWindDownNotification(sbn: StatusBarNotification): Boolean =
        sbn.packageName == WELLBEING_PACKAGE &&
            sbn.notification.channelId == WIND_DOWN_CHANNEL_ID

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isWindDownNotification(sbn)) return

        // Depending on the number of actions, bedtime mode is either active or paused:
        // * 2 actions ("Pause" and "Turn off") -> bedtime ON
        // * 1 action ("Restart bedtime") -> bedtime paused / OFF
        val active = when (sbn.notification.actions?.size) {
            2 -> true
            1 -> false
            else -> return
        }

        Log.d(TAG, "bedtime notification posted: active=$active")
        serviceScope.launch {
            syncCoordinator.onPhoneBedtimeChanged(active)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isWindDownNotification(sbn)) return

        Log.d(TAG, "bedtime notification removed")
        serviceScope.launch {
            syncCoordinator.onPhoneBedtimeChanged(false)
        }
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        Log.d(TAG, "interruption filter changed to $interruptionFilter")
        serviceScope.launch {
            syncCoordinator.onPhoneDndChanged(interruptionFilter)
        }
    }

    companion object {
        private const val TAG = "DNDNotificationService"
        private const val WELLBEING_PACKAGE = "com.google.android.apps.wellbeing"
        private const val WIND_DOWN_CHANNEL_ID = "wind_down_notifications"
    }
}
