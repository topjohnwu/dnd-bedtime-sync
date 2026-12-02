package it.silleellie.dndsync

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import it.silleellie.dndsync.shared.R as SharedR
import it.silleellie.dndsync.shared.SyncConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var dndPermissionGranted by remember { mutableStateOf(checkDndPermission(context)) }
    var secureSettingsPermissionGranted by remember {
        mutableStateOf(checkSecureSettingsPermission(context))
    }
    var isConnected by remember { mutableStateOf(false) }

    fun refreshPermissions() {
        dndPermissionGranted = checkDndPermission(context)
        secureSettingsPermissionGranted = checkSecureSettingsPermission(context)
    }

    LifecycleResumeEffect(Unit) {
        refreshPermissions()
        val job = coroutineScope.launch {
            isConnected = fetchPhoneConnected(context)
        }
        onPauseOrDispose {
            job.cancel()
        }
    }

    DisposableEffect(context) {
        val capabilityClient = Wearable.getCapabilityClient(context)
        val listener = CapabilityClient.OnCapabilityChangedListener { info ->
            isConnected = info.nodes.isNotEmpty()
        }
        capabilityClient.addListener(listener, SyncConstants.DND_SYNC_CAPABILITY)
        onDispose {
            capabilityClient.removeListener(listener, SyncConstants.DND_SYNC_CAPABILITY)
        }
    }

    AppScaffold {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()

        ScreenScaffold(scrollState = listState) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    ListHeader(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                    ) {
                        Text(text = stringResource(R.string.permission_header))
                    }
                }

                item {
                    StatusButton(
                        title = stringResource(R.string.dnd_permission_title),
                        isAvailable = dndPermissionGranted,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(
                                    id = if (dndPermissionGranted) {
                                        SharedR.drawable.do_not_disturb_on
                                    } else {
                                        R.drawable.do_not_disturb_off
                                    },
                                ),
                                contentDescription = stringResource(
                                    if (dndPermissionGranted) {
                                        R.string.dnd_permission_allowed
                                    } else {
                                        R.string.dnd_permission_not_allowed
                                    },
                                ),
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        onClick = {
                            refreshPermissions()
                            if (!dndPermissionGranted) {
                                coroutineScope.launch { sendHelpLinkToPhone(context) }
                            }
                        },
                    )
                }

                item {
                    StatusButton(
                        title = stringResource(R.string.secure_settings_permission_title),
                        isAvailable = secureSettingsPermissionGranted,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(
                                    id = if (secureSettingsPermissionGranted) {
                                        R.drawable.lock
                                    } else {
                                        R.drawable.no_encryption
                                    },
                                ),
                                contentDescription = stringResource(
                                    if (secureSettingsPermissionGranted) {
                                        R.string.secure_settings_permission_allowed
                                    } else {
                                        R.string.secure_settings_permission_not_allowed
                                    },
                                ),
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        onClick = {
                            refreshPermissions()
                            if (!secureSettingsPermissionGranted) {
                                coroutineScope.launch { sendHelpLinkToPhone(context) }
                            }
                        },
                    )
                }

                item {
                    StatusButton(
                        title = stringResource(R.string.phone_title),
                        isAvailable = isConnected,
                        description = stringResource(
                            if (isConnected) {
                                R.string.phone_connected
                            } else {
                                R.string.phone_not_connected
                            },
                        ),
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(
                                    id = if (isConnected) {
                                        R.drawable.mobile_friendly
                                    } else {
                                        R.drawable.mobile_off
                                    },
                                ),
                                contentDescription = stringResource(
                                    if (isConnected) {
                                        R.string.phone_connected
                                    } else {
                                        R.string.phone_not_connected
                                    },
                                ),
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        onClick = {
                            coroutineScope.launch {
                                isConnected = fetchPhoneConnected(context)
                                if (!isConnected) {
                                    sendHelpLinkToPhone(context)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusButton(
    title: String,
    isAvailable: Boolean,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val statusText = description ?: stringResource(
        if (isAvailable) R.string.granted else R.string.denied,
    )

    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = if (isAvailable) {
            ButtonDefaults.filledTonalButtonColors()
        } else {
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                secondaryContentColor = MaterialTheme.colorScheme.onErrorContainer,
                iconColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        },
        icon = icon?.let { iconContent -> { iconContent() } },
        secondaryLabel = { Text(text = statusText) },
    ) {
        Text(text = title)
    }
}

private fun checkDndPermission(context: Context): Boolean {
    val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    return notificationManager.isNotificationPolicyAccessGranted
}

private fun checkSecureSettingsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_SECURE_SETTINGS,
    ) == PackageManager.PERMISSION_GRANTED

private suspend fun fetchPhoneConnected(context: Context): Boolean = try {
    val capabilityInfo = Wearable.getCapabilityClient(context)
        .getCapability(SyncConstants.DND_SYNC_CAPABILITY, CapabilityClient.FILTER_REACHABLE)
        .await()
    capabilityInfo.nodes.isNotEmpty()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.e(TAG, "Error checking phone connectivity", e)
    false
}

private suspend fun sendHelpLinkToPhone(context: Context) {
    try {
        withContext(Dispatchers.IO) {
            val capabilityInfo = Wearable.getCapabilityClient(context)
                .getCapability(
                    SyncConstants.DND_SYNC_CAPABILITY,
                    CapabilityClient.FILTER_REACHABLE,
                )
                .await()
            if (capabilityInfo.nodes.isEmpty()) {
                throw IllegalStateException("No reachable nodes found")
            }

            val messageClient = Wearable.getMessageClient(context)
            val connectedNodes = Wearable.getNodeClient(context).connectedNodes.await()
            for (node in connectedNodes) {
                val result = messageClient.sendMessage(
                    node.id,
                    SyncConstants.URL_OPEN_PATH,
                    byteArrayOf(),
                ).await()
                Log.d(TAG, "Message sent to ${node.id}: $result")
            }
        }
        Toast.makeText(context, "Link opened on phone", Toast.LENGTH_SHORT).show()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Error sending message to phone", e)
        Toast.makeText(context, "Error sending message", Toast.LENGTH_SHORT).show()
    }
}

private const val TAG = "MainScreen"
