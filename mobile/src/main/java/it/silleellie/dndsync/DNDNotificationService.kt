package it.silleellie.dndsync

import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DNDNotificationService : NotificationListenerService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var syncCoordinator: SyncCoordinator
    private val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
    private var observerRegistered = false

    @Volatile
    private var wellbeingBedtimeActive = false

    private val samsungModeObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            val active = currentBedtimeActive()
            Log.d(TAG, "samsung mode setting changed: bedtimeActive=$active")
            serviceScope.launch {
                syncCoordinator.onPhoneBedtimeChanged(active)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        syncCoordinator = SyncCoordinator.getInstance(this)
    }

    override fun onDestroy() {
        unregisterSamsungModeObserver()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        wellbeingBedtimeActive = runCatching {
            activeNotifications.any { sbn ->
                isWindDownNotification(sbn) && sbn.notification.actions?.size == 2
            }
        }.getOrDefault(false)

        registerSamsungModeObserver()

        val bedtimeActive = currentBedtimeActive()
        serviceScope.launch {
            syncCoordinator.setInitialPhoneBedtime(bedtimeActive)
        }
    }

    override fun onListenerDisconnected() {
        unregisterSamsungModeObserver()
    }

    private fun isWindDownNotification(sbn: StatusBarNotification): Boolean =
        sbn.packageName == WELLBEING_PACKAGE &&
            sbn.notification.channelId == WIND_DOWN_CHANNEL_ID

    private fun isSamsungBedtimeActive(): Boolean =
        Settings.Global.getString(contentResolver, SAMSUNG_MODE_ENABLED_KEY) == "1" &&
            Settings.Global.getString(contentResolver, SAMSUNG_MODE_ID_KEY) == SAMSUNG_BEDTIME_MODE_ID

    private fun currentBedtimeActive(): Boolean =
        wellbeingBedtimeActive || (isSamsung && isSamsungBedtimeActive())

    private fun registerSamsungModeObserver() {
        if (!isSamsung || observerRegistered) return
        contentResolver.registerContentObserver(
            Settings.Global.getUriFor(SAMSUNG_MODE_ENABLED_KEY),
            false,
            samsungModeObserver,
        )
        contentResolver.registerContentObserver(
            Settings.Global.getUriFor(SAMSUNG_MODE_ID_KEY),
            false,
            samsungModeObserver,
        )
        observerRegistered = true
    }

    private fun unregisterSamsungModeObserver() {
        if (!observerRegistered) return
        contentResolver.unregisterContentObserver(samsungModeObserver)
        observerRegistered = false
    }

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

        wellbeingBedtimeActive = active
        val bedtimeActive = currentBedtimeActive()
        Log.d(TAG, "bedtime notification posted: active=$active")
        serviceScope.launch {
            syncCoordinator.onPhoneBedtimeChanged(bedtimeActive)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isWindDownNotification(sbn)) return

        wellbeingBedtimeActive = false
        val bedtimeActive = currentBedtimeActive()
        Log.d(TAG, "bedtime notification removed")
        serviceScope.launch {
            syncCoordinator.onPhoneBedtimeChanged(bedtimeActive)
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
        private const val SAMSUNG_MODE_ENABLED_KEY = "mode_enabled"
        private const val SAMSUNG_MODE_ID_KEY = "mode_id"
        private const val SAMSUNG_BEDTIME_MODE_ID = "100"
    }
}
