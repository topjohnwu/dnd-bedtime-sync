package it.silleellie.dndsync

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DNDNotificationService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var stateController: WatchStateController
    private var reportJob: Job? = null
    private var observerRegistered = false

    private val bedtimeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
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
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        Log.d(TAG, "listener connected")
        running = true
        registerBedtimeObserver()
    }

    override fun onListenerDisconnected() {
        Log.d(TAG, "listener disconnected")
        running = false
        unregisterBedtimeObserver()
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        Log.d(TAG, "interruption filter changed to $interruptionFilter")
        scheduleStateReport()
    }

    private fun scheduleStateReport() {
        reportJob?.cancel()
        reportJob = serviceScope.launch {
            delay(REPORT_DEBOUNCE_MS)
            stateController.reportCurrentState()
        }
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

        var running: Boolean = false
            private set
    }
}
