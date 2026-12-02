package it.silleellie.dndsync

import android.service.notification.NotificationListenerService
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import it.silleellie.dndsync.shared.SyncConstants
import it.silleellie.dndsync.shared.WearSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class DNDNotificationService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        Log.d(TAG, "listener connected")
        running = true
    }

    override fun onListenerDisconnected() {
        Log.d(TAG, "listener disconnected")
        running = false
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        Log.d(TAG, "interruption filter changed to $interruptionFilter")

        // Preferences live on the mobile app, so always send the signal and let the phone
        // decide whether to apply it.
        serviceScope.launch {
            sendDndSync(WearSignal.fromState(interruptionFilter))
        }
    }

    private suspend fun sendDndSync(wearSignal: WearSignal) {
        val capabilityInfo = try {
            Wearable.getCapabilityClient(this).getCapability(
                SyncConstants.DND_SYNC_CAPABILITY,
                CapabilityClient.FILTER_REACHABLE,
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error while searching reachable phone nodes", e)
            return
        }

        val connectedNodes = capabilityInfo.nodes
        if (connectedNodes.isEmpty()) {
            Log.d(TAG, "Unable to retrieve node with sync capability!")
            return
        }

        val data = wearSignal.toByteArray()
        val messageClient = Wearable.getMessageClient(this)
        for (node in connectedNodes) {
            try {
                val result = messageClient.sendMessage(
                    node.id,
                    SyncConstants.DND_SYNC_MESSAGE_PATH,
                    data,
                ).await()
                Log.d(TAG, "message sent to ${node.id}: $result")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error while sending message to node ${node.id}", e)
            }
        }
    }

    companion object {
        private const val TAG = "DNDNotificationService"

        var running: Boolean = false
            private set
    }
}
