package it.silleellie.dndsync

import android.app.NotificationManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.getSystemService
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import it.silleellie.dndsync.shared.PhoneSignal
import it.silleellie.dndsync.shared.SyncConstants

class DNDSyncListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (!messageEvent.path.equals(SyncConstants.DND_SYNC_MESSAGE_PATH, ignoreCase = true)) {
            super.onMessageReceived(messageEvent)
            return
        }

        Log.d(TAG, "received path: ${SyncConstants.DND_SYNC_MESSAGE_PATH}")

        val phoneSignal = runCatching {
            PhoneSignal.fromByteArray(messageEvent.data)
        }.getOrElse { e ->
            Log.e(TAG, "Failed to deserialize PhoneSignal", e)
            return
        }

        Log.d(TAG, "dndStatePhone: ${phoneSignal.dndState}")

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val currentDndState = notificationManager.currentInterruptionFilter

        Log.d(TAG, "currentDndState: $currentDndState")
        if (currentDndState !in 0..4) {
            Log.d(TAG, "Current DND state is suspicious, should be in range [0,4]")
        }

        val dndStatePhone = phoneSignal.dndState
        if (dndStatePhone != null && dndStatePhone == currentDndState) {
            // Avoid redundant signal propagation loops when both dnd_as_bedtime and
            // watch_dnd_sync are enabled.
            return
        } else if (dndStatePhone != null) {
            Log.d(TAG, "dndStatePhone != currentDndState: $dndStatePhone != $currentDndState")

            changeDndSetting(notificationManager, dndStatePhone)

            Log.d(TAG, "vibrate: ${phoneSignal.vibratePref}")
            if (phoneSignal.vibratePref) {
                vibrate()
            }
        }

        val currentBedtimeState = Settings.Global.getInt(
            applicationContext.contentResolver,
            getBedtimeSettingName(),
            -1,
        )

        val bedtimeStatePhone = phoneSignal.bedtimeState
        if (bedtimeStatePhone != null && bedtimeStatePhone != currentBedtimeState) {
            Log.d(
                TAG,
                "bedtimeStatePhone != currentBedtimeState: $bedtimeStatePhone != $currentBedtimeState",
            )

            // Activating/disabling bedtime also activates/disables DND.
            // 2 = INTERRUPTION_FILTER_PRIORITY, 1 = INTERRUPTION_FILTER_ALL
            val dndState = if (bedtimeStatePhone == 1) 2 else 1
            changeDndSetting(notificationManager, dndState)

            val bedtimeModeSuccess = changeBedtimeSetting(bedtimeStatePhone)
            if (bedtimeModeSuccess) {
                Log.d(TAG, "Bedtime mode value toggled")
            } else {
                Log.d(TAG, "Bedtime mode toggle failed")
            }

            if (phoneSignal.powersavePref) {
                val powerModeSuccess = changePowerModeSetting(bedtimeStatePhone)
                if (powerModeSuccess) {
                    Log.d(TAG, "Power Saver mode toggled")
                } else {
                    Log.d(TAG, "Power Saver mode toggle failed")
                }
            }

            Log.d(TAG, "vibrate: ${phoneSignal.vibratePref}")
            if (phoneSignal.vibratePref) {
                vibrate()
            }
        }
    }

    private fun changeDndSetting(notificationManager: NotificationManager, newSetting: Int) {
        if (notificationManager.isNotificationPolicyAccessGranted) {
            notificationManager.setInterruptionFilter(newSetting)
            Log.d(TAG, "DND set to $newSetting")
        } else {
            Log.d(TAG, "attempting to set DND but access not granted")
        }
    }

    private fun getBedtimeSettingName(): String =
        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) {
            "setting_bedtime_mode_running_state"
        } else {
            "bedtime_mode"
        }

    private fun changeBedtimeSetting(newSetting: Int): Boolean {
        val settingBedtimeStr = getBedtimeSettingName()
        val bedtimeModeSuccess = Settings.Global.putInt(
            applicationContext.contentResolver,
            settingBedtimeStr,
            newSetting,
        )
        val zenModeSuccess = Settings.Global.putInt(
            applicationContext.contentResolver,
            "zen_mode",
            newSetting,
        )

        return bedtimeModeSuccess && zenModeSuccess
    }

    /**
     * Changes the power mode setting.
     *
     * **NOTE:** does not seem to work on non-Samsung watches, like the Pixel Watch.
     */
    private fun changePowerModeSetting(newSetting: Int): Boolean {
        val resolver = applicationContext.contentResolver
        val lowPower = Settings.Global.putInt(resolver, "low_power", newSetting)
        val restrictedDevicePerformance =
            Settings.Global.putInt(resolver, "restricted_device_performance", newSetting)
        val lowPowerBackDataOff =
            Settings.Global.putInt(resolver, "low_power_back_data_off", newSetting)
        val smConnectivityDisable =
            Settings.Secure.putInt(resolver, "sm_connectivity_disable", newSetting)

        return lowPower && restrictedDevicePerformance &&
            lowPowerBackDataOff && smConnectivityDisable
    }

    private fun vibrate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibrator = getSystemService<VibratorManager>()?.defaultVibrator
            vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = getSystemService<Vibrator>()
            @Suppress("DEPRECATION")
            vibrator?.vibrate(500)
        }
    }

    companion object {
        private const val TAG = "DNDSyncListenerService"
    }
}
