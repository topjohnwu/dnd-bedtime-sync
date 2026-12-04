package com.topjohnwu.dndsync

import android.app.NotificationManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.topjohnwu.dndsync.shared.SetWatchState
import com.topjohnwu.dndsync.shared.SyncConstants
import com.topjohnwu.dndsync.shared.WatchState
import com.topjohnwu.dndsync.shared.WearPeerClient
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SyncCoordinator private constructor(private val appContext: Context) {
    private val preferencesRepository = PreferencesRepository(appContext)
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val useSamsungSleepRoutines =
        SamsungRoutineHelper.isSamsungRoutinesAvailable(appContext)
    private val mutex = Mutex()

    private var phoneBedtimeActive = false
    private var lastWatchState: WatchState? = null
    private var lastCommandedWatchState: WatchState? = null
    private var lastCommandedAtMs = 0L
    private var suppressedPhoneFilter: Int? = null
    private var suppressedPhoneFilterUntilMs = 0L
    private var suppressedPhoneBedtime: Boolean? = null
    private var suppressedPhoneBedtimeUntilMs = 0L
    private var suppressedRoutineDndExpectActive: Boolean? = null
    private var suppressedRoutineDndUntilMs = 0L
    private var routineTestSuppressUntilMs = 0L
    private var pendingDndFilterAfterSleepOff: Int? = null

    suspend fun setInitialPhoneBedtime(active: Boolean) {
        mutex.withLock {
            phoneBedtimeActive = active
            Log.d(TAG, "Initial phone bedtime state: $active")
        }
    }

    suspend fun onPhoneBedtimeChanged(active: Boolean) {
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            if (now < routineTestSuppressUntilMs) {
                Log.d(TAG, "Ignoring routine-test phone bedtime change to $active")
                phoneBedtimeActive = active
                return
            }
            if (suppressedPhoneBedtime != null && now < suppressedPhoneBedtimeUntilMs) {
                Log.d(TAG, "Ignoring watch-initiated phone bedtime change to $active")
                phoneBedtimeActive = active
                if (suppressedPhoneBedtime == active) {
                    suppressedPhoneBedtime = null
                }
                return
            }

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
            if (now < routineTestSuppressUntilMs) {
                Log.d(TAG, "Ignoring routine-test phone DND change to $filter")
                return
            }
            if (suppressedPhoneFilter == filter && now < suppressedPhoneFilterUntilMs) {
                Log.d(TAG, "Ignoring watch-initiated phone DND change to $filter")
                suppressedPhoneFilter = null
                return
            }
            val expectedRoutineDndActive = suppressedRoutineDndExpectActive
            if (expectedRoutineDndActive != null && now < suppressedRoutineDndUntilMs) {
                val isDndActive = filter != NotificationManager.INTERRUPTION_FILTER_ALL
                if (isDndActive == expectedRoutineDndActive) {
                    Log.d(TAG, "Ignoring routine-initiated phone DND change to $filter")
                    suppressedRoutineDndExpectActive = null
                    if (!isDndActive) {
                        val pendingFilter = pendingDndFilterAfterSleepOff
                        if (pendingFilter != null) {
                            pendingDndFilterAfterSleepOff = null
                            applyPhoneDndFilter(pendingFilter, now)
                        }
                    }
                    return
                }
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

            val previousWatchState = lastWatchState
            lastWatchState = watchState
            val prefs = preferencesRepository.getCurrent()

            when (watchState) {
                WatchState.Bedtime -> {
                    pendingDndFilterAfterSleepOff = null
                    if (!prefs.watchBedtimeSync) return

                    if (useSamsungSleepRoutines) {
                        if (SamsungRoutineHelper.isSamsungSleepModeActive(appContext)) {
                            Log.d(TAG, "Samsung Sleep mode already active")
                            phoneBedtimeActive = true
                            return
                        }
                        if (SamsungRoutineHelper.triggerSleepMode(appContext, enableSleep = true)) {
                            armRoutineSuppression(enableSleep = true, now = now)
                        }
                        return
                    }

                    applyPhoneDndFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY, now)
                }

                is WatchState.Dnd -> {
                    if (useSamsungSleepRoutines && prefs.watchBedtimeSync) {
                        val samsungSleepActiveOrPending =
                            SamsungRoutineHelper.isSamsungSleepModeActive(appContext) ||
                                (suppressedPhoneBedtime == true && now < suppressedPhoneBedtimeUntilMs)
                        if (samsungSleepActiveOrPending &&
                            SamsungRoutineHelper.triggerSleepMode(appContext, enableSleep = false)
                        ) {
                            armRoutineSuppression(enableSleep = false, now = now)
                            pendingDndFilterAfterSleepOff =
                                if (prefs.watchDndSync) watchState.filter else null
                        }
                    }

                    if (prefs.watchDndSync) {
                        applyPhoneDndFilter(watchState.filter, now)
                    } else if (!useSamsungSleepRoutines &&
                        prefs.watchBedtimeSync &&
                        previousWatchState == WatchState.Bedtime
                    ) {
                        applyPhoneDndFilter(NotificationManager.INTERRUPTION_FILTER_ALL, now)
                    }
                }

                WatchState.None -> {
                    pendingDndFilterAfterSleepOff = null
                    if (useSamsungSleepRoutines && prefs.watchBedtimeSync) {
                        val samsungSleepActiveOrPending =
                            SamsungRoutineHelper.isSamsungSleepModeActive(appContext) ||
                                (suppressedPhoneBedtime == true && now < suppressedPhoneBedtimeUntilMs)
                        if (samsungSleepActiveOrPending &&
                            SamsungRoutineHelper.triggerSleepMode(appContext, enableSleep = false)
                        ) {
                            armRoutineSuppression(enableSleep = false, now = now)
                            return
                        }
                    }

                    val clearFromDnd = prefs.watchDndSync && previousWatchState != WatchState.Bedtime
                    val clearFromBedtime = !useSamsungSleepRoutines &&
                        prefs.watchBedtimeSync &&
                        previousWatchState !is WatchState.Dnd
                    if (clearFromDnd || clearFromBedtime) {
                        applyPhoneDndFilter(NotificationManager.INTERRUPTION_FILTER_ALL, now)
                    }
                }
            }
        }
    }

    suspend fun triggerSamsungSleepTest(enableSleep: Boolean): Boolean = mutex.withLock {
        val now = SystemClock.elapsedRealtime()
        if (SamsungRoutineHelper.triggerSleepMode(appContext, enableSleep)) {
            routineTestSuppressUntilMs = now + ROUTINE_ECHO_WINDOW_MS
            true
        } else {
            false
        }
    }

    private fun armRoutineSuppression(enableSleep: Boolean, now: Long) {
        suppressedPhoneBedtime = enableSleep
        suppressedPhoneBedtimeUntilMs = now + ROUTINE_ECHO_WINDOW_MS
        suppressedRoutineDndExpectActive = enableSleep
        suppressedRoutineDndUntilMs = now + ROUTINE_ECHO_WINDOW_MS
    }

    private fun applyPhoneDndFilter(targetPhoneFilter: Int, now: Long) {
        if (notificationManager.currentInterruptionFilter == targetPhoneFilter) {
            Log.d(TAG, "Phone DND already at $targetPhoneFilter")
            return
        }

        if (!notificationManager.isNotificationPolicyAccessGranted) {
            Log.w(TAG, "Cannot set phone DND to $targetPhoneFilter: policy access not granted")
            return
        }

        suppressedPhoneFilter = targetPhoneFilter
        suppressedPhoneFilterUntilMs = now + ECHO_WINDOW_MS
        notificationManager.setInterruptionFilter(targetPhoneFilter)
        Log.d(TAG, "Set phone DND to $targetPhoneFilter")
    }

    private suspend fun sendWatchState(target: WatchState, vibrate: Boolean) {
        WearPeerClient.sendMessage(
            context = appContext,
            path = SyncConstants.SET_STATE_PATH,
            data = SetWatchState(state = target, vibrate = vibrate)
                .toByteArray(WearPeerClient.getLocalVersionCode(appContext)),
            onBeforeSend = {
                lastWatchState = target
                lastCommandedWatchState = target
                lastCommandedAtMs = SystemClock.elapsedRealtime()
            },
        )
    }

    companion object {
        private const val TAG = "SyncCoordinator"
        private const val ECHO_WINDOW_MS = 3_000L
        private const val ROUTINE_ECHO_WINDOW_MS = 5_000L

        @Volatile
        private var instance: SyncCoordinator? = null

        fun getInstance(context: Context): SyncCoordinator =
            instance ?: synchronized(this) {
                instance ?: SyncCoordinator(context.applicationContext).also { instance = it }
            }
    }
}
