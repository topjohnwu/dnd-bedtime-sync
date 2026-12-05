package com.topjohnwu.dndsync

import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import com.topjohnwu.dndsync.shared.PeerStatus
import com.topjohnwu.dndsync.shared.PreferenceKeys
import com.topjohnwu.dndsync.shared.SyncConstants
import com.topjohnwu.dndsync.shared.WearPeerClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

enum class RoutineTestState {
    Idle,
    Testing,
    Success,
    FailedSleepOn,
    FailedSleepOff,
}

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val preferencesRepository = PreferencesRepository(app)
    private val capabilityClient = Wearable.getCapabilityClient(app)

    val preferences: StateFlow<SyncPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncPreferences(),
    )

    val isSamsungRoutinesAvailable: Boolean =
        SamsungRoutineHelper.isSamsungRoutinesAvailable(app)

    private val _hasNotificationAccess = MutableStateFlow(checkNotificationAccess())
    val hasNotificationAccess: StateFlow<Boolean> = _hasNotificationAccess.asStateFlow()

    private val _canPostTriggerNotifications =
        MutableStateFlow(SamsungRoutineHelper.canPostTriggerNotifications(app))
    val canPostTriggerNotifications: StateFlow<Boolean> =
        _canPostTriggerNotifications.asStateFlow()

    private val _peerStatus = MutableStateFlow(PeerStatus.Disconnected)
    val peerStatus: StateFlow<PeerStatus> = _peerStatus.asStateFlow()

    private val _routineTestState = MutableStateFlow(RoutineTestState.Idle)
    val routineTestState: StateFlow<RoutineTestState> = _routineTestState.asStateFlow()

    private var peerStatusJob: Job? = null
    private var routineTestJob: Job? = null

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info ->
        if (info.nodes.isEmpty()) {
            peerStatusJob?.cancel()
            peerStatusJob = null
            _peerStatus.value = PeerStatus.Disconnected
        } else {
            refreshPeerStatus()
        }
    }

    init {
        capabilityClient.addListener(capabilityListener, SyncConstants.DND_SYNC_CAPABILITY)
        refreshStates()
    }

    override fun onCleared() {
        capabilityClient.removeListener(capabilityListener, SyncConstants.DND_SYNC_CAPABILITY)
    }

    fun refreshStates() {
        _hasNotificationAccess.value = checkNotificationAccess()
        _canPostTriggerNotifications.value =
            SamsungRoutineHelper.canPostTriggerNotifications(app)
        refreshPeerStatus()
    }

    private fun refreshPeerStatus(): Job {
        peerStatusJob?.cancel()
        return viewModelScope.launch {
            _peerStatus.value = WearPeerClient.checkPeerStatus(app)
        }.also { peerStatusJob = it }
    }

    suspend fun updatePeerStatus() {
        refreshPeerStatus().join()
    }

    fun setPreference(key: PreferenceKeys, value: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setValue(key, value)
        }
    }

    fun resetRoutineTestState() {
        routineTestJob?.cancel()
        routineTestJob = null
        _routineTestState.value = RoutineTestState.Idle
    }

    fun testSamsungRoutines() {
        if (routineTestJob?.isActive == true) return
        _routineTestState.value = RoutineTestState.Testing
        routineTestJob = viewModelScope.launch {
            val initialActive = withContext(Dispatchers.IO) {
                SamsungRoutineHelper.isSamsungSleepModeActive(app)
            }
            val coordinator = SyncCoordinator.getInstance(app)

            var firstDispatched = false
            var restoreAttempted = false
            var cancelled = false
            try {
                if (!withContext(Dispatchers.IO) {
                        coordinator.triggerSamsungSleepTest(!initialActive)
                    }
                ) {
                    refreshStates()
                    _routineTestState.value = RoutineTestState.Idle
                    return@launch
                }
                firstDispatched = true

                if (!awaitSamsungSleepMode(!initialActive)) {
                    _routineTestState.value = if (!initialActive) {
                        RoutineTestState.FailedSleepOn
                    } else {
                        RoutineTestState.FailedSleepOff
                    }
                    return@launch
                }

                delay(ROUTINE_TEST_SETTLE_DELAY)

                restoreAttempted = true
                if (!withContext(Dispatchers.IO) {
                        coordinator.triggerSamsungSleepTest(initialActive)
                    }
                ) {
                    refreshStates()
                    _routineTestState.value = RoutineTestState.Idle
                    return@launch
                }

                _routineTestState.value = if (awaitSamsungSleepMode(initialActive)) {
                    RoutineTestState.Success
                } else if (initialActive) {
                    RoutineTestState.FailedSleepOn
                } else {
                    RoutineTestState.FailedSleepOff
                }
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            } finally {
                withContext(NonCancellable + Dispatchers.IO) {
                    if (firstDispatched &&
                        !restoreAttempted &&
                        (cancelled || SamsungRoutineHelper.isSamsungSleepModeActive(app) != initialActive)
                    ) {
                        coordinator.triggerSamsungSleepTest(initialActive)
                    }
                }
            }
        }
    }

    private suspend fun awaitSamsungSleepMode(targetActive: Boolean): Boolean =
        withTimeoutOrNull(ROUTINE_TEST_TIMEOUT) {
            callbackFlow {
                val resolver = app.contentResolver
                val observer = object : ContentObserver(null) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(Unit)
                    }
                }
                resolver.registerContentObserver(
                    Settings.Global.getUriFor(SamsungRoutineHelper.SAMSUNG_MODE_ENABLED_KEY),
                    false,
                    observer,
                )
                resolver.registerContentObserver(
                    Settings.Global.getUriFor(SamsungRoutineHelper.SAMSUNG_MODE_ID_KEY),
                    false,
                    observer,
                )
                trySend(Unit)
                awaitClose {
                    resolver.unregisterContentObserver(observer)
                }
            }
                .conflate()
                .map { SamsungRoutineHelper.isSamsungSleepModeActive(app) }
                .flowOn(Dispatchers.IO)
                .first { it == targetActive }
        } != null

    fun requestNotificationPermission() {
        _hasNotificationAccess.value = checkNotificationAccess()
        if (!_hasNotificationAccess.value) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            app.startActivity(intent)
        }
    }

    private fun checkNotificationAccess(): Boolean {
        val notificationManager =
            app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) return false

        val enabledListeners = Settings.Secure.getString(
            app.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false

        return enabledListeners.split(':').any { entry ->
            ComponentName.unflattenFromString(entry)?.packageName == app.packageName
        }
    }

    companion object {
        private val ROUTINE_TEST_TIMEOUT = 3.seconds
        private val ROUTINE_TEST_SETTLE_DELAY = 400.milliseconds
    }
}
