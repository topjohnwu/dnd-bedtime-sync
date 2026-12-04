package com.topjohnwu.dndsync

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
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
import com.topjohnwu.dndsync.shared.PeerStatus
import com.topjohnwu.dndsync.shared.R as SharedR
import com.topjohnwu.dndsync.shared.SyncConstants
import com.topjohnwu.dndsync.shared.WearPeerClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var dndPermissionGranted by remember { mutableStateOf(checkDndPermission(context)) }
    var secureSettingsPermissionGranted by remember {
        mutableStateOf(checkSecureSettingsPermission(context))
    }
    var peerStatus by remember { mutableStateOf(PeerStatus.Disconnected) }
    var peerStatusJob by remember { mutableStateOf<Job?>(null) }

    fun refreshPermissions() {
        dndPermissionGranted = checkDndPermission(context)
        secureSettingsPermissionGranted = checkSecureSettingsPermission(context)
    }

    fun refreshPeerStatus() {
        peerStatusJob?.cancel()
        peerStatusJob = coroutineScope.launch {
            peerStatus = WearPeerClient.checkPeerStatus(context)
        }
    }

    LifecycleResumeEffect(Unit) {
        refreshPermissions()
        refreshPeerStatus()
        onPauseOrDispose {
            peerStatusJob?.cancel()
        }
    }

    DisposableEffect(context) {
        val capabilityClient = Wearable.getCapabilityClient(context)
        val listener = CapabilityClient.OnCapabilityChangedListener { info ->
            if (info.nodes.isEmpty()) {
                peerStatusJob?.cancel()
                peerStatusJob = null
                peerStatus = PeerStatus.Disconnected
            } else {
                refreshPeerStatus()
            }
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
                    val isConnected = peerStatus == PeerStatus.Connected
                    val phoneStatusText = stringResource(
                        when (peerStatus) {
                            PeerStatus.Connected -> R.string.phone_connected
                            PeerStatus.Disconnected -> R.string.phone_not_connected
                            PeerStatus.UpdatePeer -> R.string.phone_update_required
                            PeerStatus.UpdateLocal -> R.string.watch_update_required
                        },
                    )
                    StatusButton(
                        title = stringResource(R.string.phone_title),
                        isAvailable = isConnected,
                        description = phoneStatusText,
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
                                contentDescription = phoneStatusText,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        onClick = {
                            refreshPeerStatus()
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
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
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
        icon = { icon() },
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

private suspend fun sendHelpLinkToPhone(context: Context) {
    val sentCount = withContext(Dispatchers.IO) {
        WearPeerClient.sendMessage(context, SyncConstants.URL_OPEN_PATH)
    }
    val message = if (sentCount > 0) "Link opened on phone" else "Error sending message"
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
