package it.silleellie.dndsync

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import it.silleellie.dndsync.shared.PhoneSignal
import it.silleellie.dndsync.shared.SyncConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class DNDNotificationService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var preferencesRepository: PreferencesRepository

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isWindDownNotification(sbn: StatusBarNotification): Boolean =
        sbn.packageName == WELLBEING_PACKAGE &&
            sbn.notification.channelId == WIND_DOWN_CHANNEL_ID

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isWindDownNotification(sbn)) return

        // Depending on the number of actions, bedtime mode is either active or paused:
        // * 2 actions ("Pause" and "Turn off") -> bedtime ON
        // * 1 action ("Restart bedtime") -> bedtime paused / OFF
        val actionCount = sbn.notification.actions?.size ?: return
        val state = when (actionCount) {
            2 -> {
                Log.d(TAG, "bedtime mode is on")
                PhoneSignal.BEDTIME_ON
            }
            1 -> {
                Log.d(TAG, "bedtime mode is off (paused)")
                PhoneSignal.BEDTIME_OFF
            }
            else -> return
        }

        serviceScope.launch {
            val prefs = preferencesRepository.getCurrent()
            if (prefs.bedtimeSync) {
                sendDndSync(
                    PhoneSignal.fromState(
                        state = state,
                        dndAsBedtime = prefs.dndAsBedtime,
                        powersavePref = prefs.powerSave,
                        vibratePref = prefs.watchVibrate,
                    ),
                )
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isWindDownNotification(sbn)) return

        serviceScope.launch {
            val prefs = preferencesRepository.getCurrent()
            if (prefs.bedtimeSync) {
                Log.d(TAG, "bedtime mode is off")
                sendDndSync(
                    PhoneSignal.fromState(
                        state = PhoneSignal.BEDTIME_OFF,
                        dndAsBedtime = prefs.dndAsBedtime,
                        powersavePref = prefs.powerSave,
                        vibratePref = prefs.watchVibrate,
                    ),
                )
            }
        }
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        Log.d(TAG, "interruption filter changed to $interruptionFilter")

        serviceScope.launch {
            val prefs = preferencesRepository.getCurrent()
            Log.d(TAG, "dnd sync is ${prefs.dndSync}")
            if (prefs.dndSync) {
                sendDndSync(
                    PhoneSignal.fromState(
                        state = interruptionFilter,
                        dndAsBedtime = prefs.dndAsBedtime,
                        powersavePref = prefs.powerSave,
                        vibratePref = prefs.watchVibrate,
                    ),
                )
            }
        }
    }

    private suspend fun sendDndSync(phoneSignal: PhoneSignal) {
        val capabilityInfo = try {
            Wearable.getCapabilityClient(this).getCapability(
                SyncConstants.DND_SYNC_CAPABILITY,
                CapabilityClient.FILTER_REACHABLE,
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error while searching reachable wear nodes", e)
            return
        }

        val connectedNodes = capabilityInfo.nodes
        if (connectedNodes.isEmpty()) {
            Log.d(TAG, "Unable to retrieve node with sync capability!")
            return
        }

        val data = phoneSignal.toByteArray()
        val messageClient = Wearable.getMessageClient(this)
        for (node in connectedNodes) {
            try {
                val result = messageClient.sendMessage(
                    node.id,
                    SyncConstants.DND_SYNC_MESSAGE_PATH,
                    data,
                ).await()
                Log.d(TAG, "send successful! Receiver node id: ${node.id} (result: $result)")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error while sending message to node ${node.id}", e)
            }
        }
    }

    companion object {
        private const val TAG = "DNDNotificationService"
        private const val WELLBEING_PACKAGE = "com.google.android.apps.wellbeing"
        private const val WIND_DOWN_CHANNEL_ID = "wind_down_notifications"
    }
}
