package com.topjohnwu.dndsync.shared

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Shared Wear Data Layer messaging and peer-discovery helper with NodeClient fallback. */
object WearPeerClient {
    private const val TAG = "WearPeerClient"
    private const val PING_TIMEOUT_MS = 3_000L

    /** Returns true if a peer advertises [SyncConstants.DND_SYNC_CAPABILITY] or answers a ping RPC. */
    suspend fun isPeerConnected(context: Context): Boolean {
        val appContext = context.applicationContext
        return try {
            val capableNodes = getCapableNodes(appContext)
            if (capableNodes.isNotEmpty()) return true

            val connectedNodes = Wearable.getNodeClient(appContext).connectedNodes.await()
            if (connectedNodes.isEmpty()) return false

            val messageClient = Wearable.getMessageClient(appContext)
            coroutineScope {
                connectedNodes.map { node ->
                    async { pingNode(messageClient, node.id) }
                }.awaitAll().any { it }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query wearable connectivity state", e)
            false
        }
    }

    /**
     * Sends [data] to [path] on reachable capable peers, falling back to connected nodes if
     * capability discovery is unavailable, and returns the count of successful sends.
     */
    suspend fun sendMessage(
        context: Context,
        path: String,
        data: ByteArray = byteArrayOf(),
        onBeforeSend: () -> Unit = {},
    ): Int {
        val appContext = context.applicationContext
        val nodes = try {
            resolveTargetNodes(appContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error while searching reachable peer nodes for $path", e)
            return 0
        }

        if (nodes.isEmpty()) {
            Log.d(TAG, "No reachable peer nodes for $path")
            return 0
        }

        onBeforeSend()

        val messageClient = Wearable.getMessageClient(appContext)
        var sentCount = 0
        for (node in nodes) {
            try {
                val result = messageClient.sendMessage(node.id, path, data).await()
                Log.d(TAG, "Sent $path to ${node.id} (result: $result)")
                sentCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error sending $path to ${node.id}", e)
            }
        }
        return sentCount
    }

    private suspend fun getCapableNodes(context: Context): Set<Node> =
        Wearable.getCapabilityClient(context)
            .getCapability(SyncConstants.DND_SYNC_CAPABILITY, CapabilityClient.FILTER_REACHABLE)
            .await()
            .nodes

    private suspend fun resolveTargetNodes(context: Context): Set<Node> =
        getCapableNodes(context).ifEmpty {
            Wearable.getNodeClient(context).connectedNodes.await().toSet()
        }

    private suspend fun pingNode(messageClient: MessageClient, nodeId: String): Boolean =
        withTimeoutOrNull(PING_TIMEOUT_MS) {
            try {
                messageClient.sendRequest(nodeId, SyncConstants.PING_PATH, byteArrayOf()).await()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Ping failed for node $nodeId", e)
                false
            }
        } ?: false
}
