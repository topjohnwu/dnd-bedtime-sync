package it.silleellie.dndsync

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.getSystemService
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import it.silleellie.dndsync.shared.SyncConstants
import it.silleellie.dndsync.shared.WatchState
import it.silleellie.dndsync.shared.WatchStateReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class WatchStateController(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    val bedtimeSettingKey: String
        get() = if (isSamsung) SAMSUNG_BEDTIME_KEY else STANDARD_BEDTIME_KEY

    fun readState(): WatchState {
        if (isBedtimeEnabled()) return WatchState.Bedtime
        val filter = notificationManager.currentInterruptionFilter
        return if (filter in DND_FILTER_RANGE) {
            WatchState.Dnd(filter)
        } else {
            WatchState.None
        }
    }

    fun applyState(target: WatchState, vibrate: Boolean) {
        val current = readState()
        if (current == target) {
            Log.d(TAG, "Watch already in state $target, skipping")
            return
        }

        Log.d(TAG, "Applying watch state: $current -> $target")
        when (target) {
            WatchState.None -> {
                if (isBedtimeEnabled()) {
                    setBedtimeEnabled(false)
                }
                setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }

            is WatchState.Dnd -> {
                val filter = target.filter.takeIf { it in DND_FILTER_RANGE }
                    ?: NotificationManager.INTERRUPTION_FILTER_PRIORITY
                if (isBedtimeEnabled()) {
                    setBedtimeEnabled(false)
                }
                setInterruptionFilter(filter)
            }

            WatchState.Bedtime -> {
                // On Pixel Watch / standard Wear OS, DND and Bedtime are mutually exclusive,
                // so setting DND alongside bedtime_mode overrides Bedtime. Samsung requires both.
                if (isSamsung) {
                    setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                }
                setBedtimeEnabled(true)
            }
        }

        if (vibrate) {
            vibrate()
        }
    }

    suspend fun reportCurrentState(targetNodeId: String? = null) {
        val state = readState()
        val data = WatchStateReport(state).toByteArray()
        val messageClient = Wearable.getMessageClient(appContext)

        val nodeIds = if (targetNodeId != null) {
            listOf(targetNodeId)
        } else {
            try {
                Wearable.getCapabilityClient(appContext)
                    .getCapability(
                        SyncConstants.DND_SYNC_CAPABILITY,
                        CapabilityClient.FILTER_REACHABLE,
                    )
                    .await()
                    .nodes
                    .map { it.id }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error while searching reachable phone nodes", e)
                return
            }
        }

        if (nodeIds.isEmpty()) {
            Log.d(TAG, "No reachable phone nodes to report state $state")
            return
        }

        for (nodeId in nodeIds) {
            try {
                val result = messageClient.sendMessage(
                    nodeId,
                    SyncConstants.REPORT_STATE_PATH,
                    data,
                ).await()
                Log.d(TAG, "Reported state $state to $nodeId (result: $result)")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error reporting state $state to $nodeId", e)
            }
        }
    }

    private fun isBedtimeEnabled(): Boolean =
        Settings.Global.getInt(appContext.contentResolver, bedtimeSettingKey, 0) == 1

    private fun setBedtimeEnabled(enabled: Boolean) {
        val value = if (enabled) 1 else 0
        runCatching {
            val resolver = appContext.contentResolver
            val bedtimeSuccess = Settings.Global.putInt(resolver, bedtimeSettingKey, value)
            val zenSuccess = if (isSamsung) {
                Settings.Global.putInt(resolver, "zen_mode", value)
            } else {
                true
            }
            if (!bedtimeSuccess || !zenSuccess) {
                Log.w(TAG, "Failed to update bedtime setting ($bedtimeSettingKey=$value)")
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed writing bedtime setting ($bedtimeSettingKey=$value)", e)
        }
    }

    private fun setInterruptionFilter(filter: Int) {
        if (notificationManager.isNotificationPolicyAccessGranted) {
            notificationManager.setInterruptionFilter(filter)
            Log.d(TAG, "DND filter set to $filter")
        } else {
            Log.w(TAG, "Attempted to set DND filter to $filter without notification policy access")
        }
    }

    private fun vibrate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibrator = appContext.getSystemService<VibratorManager>()?.defaultVibrator
            vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = appContext.getSystemService<Vibrator>()
            @Suppress("DEPRECATION")
            vibrator?.vibrate(500)
        }
    }

    companion object {
        private const val TAG = "WatchStateController"
        private const val SAMSUNG_BEDTIME_KEY = "setting_bedtime_mode_running_state"
        private const val STANDARD_BEDTIME_KEY = "bedtime_mode"

        private val DND_FILTER_RANGE =
            NotificationManager.INTERRUPTION_FILTER_PRIORITY..NotificationManager.INTERRUPTION_FILTER_ALARMS
    }
}
