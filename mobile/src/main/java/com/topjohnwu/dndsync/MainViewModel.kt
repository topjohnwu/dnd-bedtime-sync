package com.topjohnwu.dndsync

import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import com.topjohnwu.dndsync.shared.PreferenceKeys
import com.topjohnwu.dndsync.shared.SyncConstants
import com.topjohnwu.dndsync.shared.WearPeerClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

    private val _connectivityState = MutableStateFlow(false)
    val connectivityState: StateFlow<Boolean> = _connectivityState.asStateFlow()

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info ->
        if (info.nodes.isNotEmpty()) {
            _connectivityState.value = true
        } else {
            viewModelScope.launch {
                updateConnectivityState()
            }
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
        viewModelScope.launch {
            updateConnectivityState()
        }
    }

    suspend fun updateConnectivityState() {
        _connectivityState.value = WearPeerClient.isPeerConnected(app)
    }

    fun setPreference(key: PreferenceKeys, value: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setValue(key, value)
        }
    }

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
}
