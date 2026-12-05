package com.topjohnwu.dndsync.shared

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import java.nio.ByteBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

enum class PeerStatus {
    Disconnected,
    Connected,
    UpdatePeer,
    UpdateLocal,
}

/** Shared Wear Data Layer messaging and peer-handshake helper. */
object WearPeerClient {
    private const val TAG = "WearPeerClient"
    private val PING_TIMEOUT = 3.seconds

    @Volatile
    private var cachedVersionCode: Long? = null

    fun getLocalVersionCode(context: Context): Long =
        cachedVersionCode ?: context.applicationContext.let { appContext ->
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).longVersionCode
        }.also { cachedVersionCode = it }

    /** Verifies reachability and strict version match with capable [SyncConstants.DND_SYNC_CAPABILITY] peers. */
    suspend fun checkPeerStatus(context: Context): PeerStatus {
        val appContext = context.applicationContext
        return try {
            val capableNodes = getCapableNodes(appContext)
            if (capableNodes.isEmpty()) return PeerStatus.Disconnected

            val localVersion = getLocalVersionCode(appContext)
            val localBytes = encodeVersionCode(localVersion)
            val messageClient = Wearable.getMessageClient(appContext)
            val results = coroutineScope {
                capableNodes.map { node ->
                    async { pingNode(messageClient, node.id, localVersion, localBytes) }
                }.awaitAll()
            }
            results.firstOrNull { it == PeerStatus.Connected }
                ?: results.firstOrNull { it != null }
                ?: PeerStatus.Disconnected
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query wearable connectivity state", e)
            PeerStatus.Disconnected
        }
    }

    /** Handles an incoming [SyncConstants.PING_PATH] handshake RPC and returns local version code. */
    fun handleHandshakeRequest(context: Context, nodeId: String, data: ByteArray): Task<ByteArray> {
        val localVersion = getLocalVersionCode(context.applicationContext)
        val peerVersion = decodeVersionCode(data)
        if (peerVersion != localVersion) {
            Log.w(TAG, "Handshake mismatch from $nodeId: peer=$peerVersion local=$localVersion")
        } else {
            Log.d(TAG, "Handshake from $nodeId: version=$peerVersion")
        }
        return Tasks.forResult(encodeVersionCode(localVersion))
    }

    /**
     * Sends [data] to [path] on reachable capable peers, returning the count of successful sends.
     */
    suspend fun sendMessage(
        context: Context,
        path: String,
        data: ByteArray = byteArrayOf(),
        onBeforeSend: () -> Unit = {},
    ): Int {
        val appContext = context.applicationContext
        val nodes = try {
            getCapableNodes(appContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error while searching capable peer nodes for $path", e)
            return 0
        }

        if (nodes.isEmpty()) {
            Log.d(TAG, "No capable peer nodes for $path")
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

    private fun encodeVersionCode(versionCode: Long): ByteArray =
        ByteBuffer.allocate(Long.SIZE_BYTES).putLong(versionCode).array()

    private fun decodeVersionCode(bytes: ByteArray): Long? =
        if (bytes.size == Long.SIZE_BYTES) ByteBuffer.wrap(bytes).long else null

    private suspend fun pingNode(
        messageClient: MessageClient,
        nodeId: String,
        localVersion: Long,
        localBytes: ByteArray,
    ): PeerStatus? = withTimeoutOrNull(PING_TIMEOUT) {
        try {
            val response = messageClient
                .sendRequest(nodeId, SyncConstants.PING_PATH, localBytes)
                .await()
            val peerVersion = decodeVersionCode(response)
            when {
                peerVersion == null || peerVersion < localVersion -> PeerStatus.UpdatePeer
                peerVersion > localVersion -> PeerStatus.UpdateLocal
                else -> PeerStatus.Connected
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Handshake failed for node $nodeId", e)
            null
        }
    }
}
