package com.topjohnwu.dndsync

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Filter out unnecessary notification IPCs at the OS level while keeping
            // onInterruptionFilterChanged(). Manifest filter metadata is intentionally omitted
            // so migrateNotificationFilter() can choose per-device defaults (it only applies
            // when all types are still allowed).
            val filterTypes = if (SamsungRoutineHelper.isSamsungDevice) {
                0
            } else {
                FLAG_FILTER_TYPE_SILENT or FLAG_FILTER_TYPE_ONGOING
            }
            migrateNotificationFilter(filterTypes, emptyList())
        }

        wellbeingBedtimeActive = if (SamsungRoutineHelper.isSamsungDevice) {
            false
        } else {
            runCatching {
                activeNotifications.any { sbn ->
                    isWindDownNotification(sbn) && sbn.notification.actions?.size == 2
                }
            }.getOrDefault(false)
        }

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

    private fun currentBedtimeActive(): Boolean =
        wellbeingBedtimeActive || SamsungRoutineHelper.isSamsungSleepModeActive(this)

    private fun registerSamsungModeObserver() {
        if (!SamsungRoutineHelper.isSamsungDevice || observerRegistered) return
        contentResolver.registerContentObserver(
            Settings.Global.getUriFor(SamsungRoutineHelper.SAMSUNG_MODE_ENABLED_KEY),
            false,
            samsungModeObserver,
        )
        contentResolver.registerContentObserver(
            Settings.Global.getUriFor(SamsungRoutineHelper.SAMSUNG_MODE_ID_KEY),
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
        if (SamsungRoutineHelper.isSamsungDevice || !isWindDownNotification(sbn)) return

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
        if (SamsungRoutineHelper.isSamsungDevice || !isWindDownNotification(sbn)) return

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
    }
}
