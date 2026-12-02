package it.silleellie.dndsync

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import it.silleellie.dndsync.shared.PreferenceKeys
import it.silleellie.dndsync.shared.SyncConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val preferencesRepository = PreferencesRepository(app)
    private val capabilityClient = Wearable.getCapabilityClient(app)

    val preferences: StateFlow<SyncPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncPreferences(),
    )

    private val _dndPermissionGranted = MutableStateFlow(checkDndPermission())
    val dndPermissionGranted: StateFlow<Boolean> = _dndPermissionGranted.asStateFlow()

    private val _notificationState = MutableStateFlow(isNotificationListenerEnabled(app))
    val notificationState: StateFlow<Boolean> = _notificationState.asStateFlow()

    private val _connectivityState = MutableStateFlow(false)
    val connectivityState: StateFlow<Boolean> = _connectivityState.asStateFlow()

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info ->
        _connectivityState.value = info.nodes.isNotEmpty()
    }

    init {
        capabilityClient.addListener(capabilityListener, SyncConstants.DND_SYNC_CAPABILITY)
        refreshStates()
    }

    override fun onCleared() {
        capabilityClient.removeListener(capabilityListener, SyncConstants.DND_SYNC_CAPABILITY)
    }

    fun refreshStates() {
        _dndPermissionGranted.value = checkDndPermission()
        _notificationState.value = isNotificationListenerEnabled(app)
        viewModelScope.launch {
            updateConnectivityState()
        }
    }

    suspend fun updateConnectivityState() {
        try {
            val capabilityInfo = capabilityClient.getCapability(
                SyncConstants.DND_SYNC_CAPABILITY,
                CapabilityClient.FILTER_REACHABLE,
            ).await()
            _connectivityState.value = capabilityInfo.nodes.isNotEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query wearable connectivity state", e)
            _connectivityState.value = false
        }
    }

    fun setPreference(key: PreferenceKeys, value: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setValue(key, value)
        }
    }

    fun requestNotificationPermission() {
        _notificationState.value = isNotificationListenerEnabled(app)
        if (!_notificationState.value) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            app.startActivity(intent)
        }
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        )
        return enabledListeners != null && enabledListeners.contains(context.packageName)
    }

    private fun checkDndPermission(): Boolean {
        val notificationManager =
            app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return notificationManager.isNotificationPolicyAccessGranted
    }

    companion object {
        private const val TAG = "MainViewModel"
    }
}
