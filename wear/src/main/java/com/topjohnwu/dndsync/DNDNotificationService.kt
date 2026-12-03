package com.topjohnwu.dndsync

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DNDNotificationService : NotificationListenerService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var stateController: WatchStateController
    private var observerRegistered = false

    private val reportRunnable = Runnable {
        serviceScope.launch {
            stateController.reportCurrentState()
        }
    }

    private val bedtimeObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            Log.d(TAG, "bedtime setting changed")
            scheduleStateReport()
        }
    }

    override fun onCreate() {
        super.onCreate()
        stateController = WatchStateController(this)
    }

    override fun onDestroy() {
        unregisterBedtimeObserver()
        mainHandler.removeCallbacks(reportRunnable)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        Log.d(TAG, "listener connected")
        registerBedtimeObserver()
    }

    override fun onListenerDisconnected() {
        Log.d(TAG, "listener disconnected")
        unregisterBedtimeObserver()
        mainHandler.removeCallbacks(reportRunnable)
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        Log.d(TAG, "interruption filter changed to $interruptionFilter")
        scheduleStateReport()
    }

    private fun scheduleStateReport() {
        mainHandler.removeCallbacks(reportRunnable)
        mainHandler.postDelayed(reportRunnable, REPORT_DEBOUNCE_MS)
    }

    private fun registerBedtimeObserver() {
        if (observerRegistered) return
        contentResolver.registerContentObserver(
            Settings.Global.getUriFor(stateController.bedtimeSettingKey),
            false,
            bedtimeObserver,
        )
        observerRegistered = true
    }

    private fun unregisterBedtimeObserver() {
        if (!observerRegistered) return
        contentResolver.unregisterContentObserver(bedtimeObserver)
        observerRegistered = false
    }

    companion object {
        private const val TAG = "DNDNotificationService"
        private const val REPORT_DEBOUNCE_MS = 250L
    }
}
