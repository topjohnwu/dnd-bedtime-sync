package com.topjohnwu.dndsync

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.topjohnwu.dndsync.shared.PeerStatus
import com.topjohnwu.dndsync.shared.PreferenceKeys
import com.topjohnwu.dndsync.shared.R as SharedR
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val hasNotificationAccess by viewModel.hasNotificationAccess.collectAsStateWithLifecycle()
    val canPostTriggerNotifications by viewModel.canPostTriggerNotifications.collectAsStateWithLifecycle()
    val peerStatus by viewModel.peerStatus.collectAsStateWithLifecycle()
    val routineTestState by viewModel.routineTestState.collectAsStateWithLifecycle()
    var isDialogOpen by remember { mutableStateOf(false) }
    var refreshingConnection by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        viewModel.refreshStates()
        if (isGranted) {
            if (SamsungRoutineHelper.canPostTriggerNotifications(context)) {
                viewModel.setPreference(PreferenceKeys.WatchBedtimeSync, true)
            } else {
                SamsungRoutineHelper.openNotificationSettings(context)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        ) {
            SamsungRoutineHelper.openNotificationSettings(context)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshStates()
        onPauseOrDispose {}
    }

    if (isDialogOpen) {
        AlertDialog(
            icon = {
                Icon(
                    painter = painterResource(R.drawable.notifications),
                    contentDescription = null,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.notifications_permission_title),
                    textAlign = TextAlign.Center,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.about_notification_permission_desc),
                    textAlign = TextAlign.Center,
                )
            },
            onDismissRequest = { isDialogOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        isDialogOpen = false
                        viewModel.requestNotificationPermission()
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { isDialogOpen = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(SharedR.string.app_name)) },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                actions = {
                    IconButton(
                        onClick = {
                            val url = "https://github.com/topjohnwu/dnd-bedtime-sync"
                            val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.github),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = stringResource(R.string.open_github),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
        ) {
            WatchStatusCard(
                peerStatus = peerStatus,
                hasNotificationAccess = hasNotificationAccess,
                loading = refreshingConnection,
                onRefresh = {
                    coroutineScope.launch {
                        refreshingConnection = true
                        try {
                            viewModel.updatePeerStatus()
                        } finally {
                            refreshingConnection = false
                        }
                    }
                },
            )

            AnimatedVisibility(visible = !hasNotificationAccess) {
                PermissionBanner(onGrantClick = { isDialogOpen = true })
            }

            PreferenceSection(title = R.string.phone_to_watch_header) {
                SwitchSettingItem(
                    iconRes = SharedR.drawable.do_not_disturb_on,
                    titleRes = R.string.sync_dnd_title,
                    subtitleRes = R.string.sync_dnd_desc,
                    checked = preferences.dndSync,
                    onCheckedChange = { viewModel.setPreference(PreferenceKeys.DndSync, it) },
                    enabled = hasNotificationAccess,
                    position = GroupPosition.Top,
                )
                SwitchSettingItem(
                    iconRes = R.drawable.rule_settings,
                    titleRes = R.string.sync_dnd_as_bedtime_title,
                    subtitleRes = R.string.sync_dnd_as_bedtime_desc,
                    checked = preferences.dndAsBedtime,
                    onCheckedChange = { viewModel.setPreference(PreferenceKeys.DndAsBedtime, it) },
                    enabled = preferences.dndSync && hasNotificationAccess,
                    position = GroupPosition.Middle,
                )
                SwitchSettingItem(
                    iconRes = R.drawable.bedtime,
                    titleRes = R.string.sync_bedtime_title,
                    subtitleRes = if (SamsungRoutineHelper.isSamsungDevice) {
                        R.string.sync_bedtime_samsung_desc
                    } else {
                        R.string.sync_bedtime_desc
                    },
                    checked = preferences.bedtimeSync,
                    onCheckedChange = { viewModel.setPreference(PreferenceKeys.BedtimeSync, it) },
                    enabled = hasNotificationAccess,
                    position = GroupPosition.Middle,
                )
                SwitchSettingItem(
                    iconRes = R.drawable.watch_vibration,
                    titleRes = R.string.watch_vibrate_title,
                    subtitleRes = R.string.watch_vibrate_desc,
                    checked = preferences.watchVibrate,
                    onCheckedChange = { viewModel.setPreference(PreferenceKeys.WatchVibrate, it) },
                    position = GroupPosition.Bottom,
                )
            }

            PreferenceSection(title = R.string.watch_to_phone_header) {
                SwitchSettingItem(
                    iconRes = SharedR.drawable.do_not_disturb_on,
                    titleRes = R.string.watch_sync_dnd_title,
                    subtitleRes = R.string.watch_sync_dnd_desc,
                    checked = preferences.watchDndSync,
                    onCheckedChange = { viewModel.setPreference(PreferenceKeys.WatchDndSync, it) },
                    enabled = hasNotificationAccess,
                    position = GroupPosition.Top,
                )

                if (viewModel.isSamsungRoutinesAvailable) {
                    fun importRoutine(enableSleep: Boolean) {
                        viewModel.resetRoutineTestState()
                        coroutineScope.launch {
                            if (!SamsungRoutineHelper.launchRoutineImport(context, enableSleep)) {
                                Toast.makeText(
                                    context,
                                    R.string.samsung_import_routine_error,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }

                    val sleepSyncActive = preferences.watchBedtimeSync && canPostTriggerNotifications
                    SwitchSettingItem(
                        iconRes = R.drawable.bedtime,
                        titleRes = R.string.samsung_sleep_sync_title,
                        subtitleRes = R.string.samsung_sleep_sync_desc,
                        checked = sleepSyncActive,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                viewModel.resetRoutineTestState()
                            }
                            if (enabled && !canPostTriggerNotifications) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !SamsungRoutineHelper.hasPostNotificationsPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                } else {
                                    SamsungRoutineHelper.openNotificationSettings(context)
                                }
                            } else {
                                viewModel.setPreference(PreferenceKeys.WatchBedtimeSync, enabled)
                            }
                        },
                        position = if (sleepSyncActive) {
                            GroupPosition.Middle
                        } else {
                            GroupPosition.Bottom
                        },
                    )
                    AnimatedVisibility(visible = sleepSyncActive) {
                        RoutineImportCard(
                            position = GroupPosition.Bottom,
                            testState = routineTestState,
                            onImportSleepOn = { importRoutine(enableSleep = true) },
                            onImportSleepOff = { importRoutine(enableSleep = false) },
                            onTestTriggers = { viewModel.testSamsungRoutines() },
                        )
                    }
                } else {
                    SwitchSettingItem(
                        iconRes = R.drawable.bedtime,
                        titleRes = R.string.watch_bedtime_as_dnd_title,
                        subtitleRes = R.string.watch_bedtime_as_dnd_desc,
                        checked = preferences.watchBedtimeSync,
                        onCheckedChange = {
                            viewModel.setPreference(PreferenceKeys.WatchBedtimeSync, it)
                        },
                        enabled = hasNotificationAccess,
                        position = GroupPosition.Bottom,
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchStatusCard(
    peerStatus: PeerStatus,
    hasNotificationAccess: Boolean,
    loading: Boolean,
    onRefresh: () -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = when (peerStatus) {
            PeerStatus.Connected -> MaterialTheme.colorScheme.primaryContainer
            PeerStatus.UpdatePeer, PeerStatus.UpdateLocal -> MaterialTheme.colorScheme.errorContainer
            PeerStatus.Disconnected -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "status_card_container",
    )
    val contentColor by animateColorAsState(
        targetValue = when (peerStatus) {
            PeerStatus.Connected -> MaterialTheme.colorScheme.onPrimaryContainer
            PeerStatus.UpdatePeer, PeerStatus.UpdateLocal -> MaterialTheme.colorScheme.onErrorContainer
            PeerStatus.Disconnected -> MaterialTheme.colorScheme.onSurface
        },
        label = "status_card_content",
    )
    val badgeColor by animateColorAsState(
        targetValue = when (peerStatus) {
            PeerStatus.Connected -> MaterialTheme.colorScheme.primary
            PeerStatus.UpdatePeer, PeerStatus.UpdateLocal -> MaterialTheme.colorScheme.error
            PeerStatus.Disconnected -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "status_badge_container",
    )
    val badgeIconColor by animateColorAsState(
        targetValue = when (peerStatus) {
            PeerStatus.Connected -> MaterialTheme.colorScheme.onPrimary
            PeerStatus.UpdatePeer, PeerStatus.UpdateLocal -> MaterialTheme.colorScheme.onError
            PeerStatus.Disconnected -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "status_badge_icon",
    )

    val titleRes = when (peerStatus) {
        PeerStatus.Connected -> R.string.connectivity_state_connected
        PeerStatus.UpdatePeer, PeerStatus.UpdateLocal -> R.string.connectivity_state_version_mismatch
        PeerStatus.Disconnected -> R.string.connectivity_state_disconnected
    }
    val subtitleRes = when (peerStatus) {
        PeerStatus.Connected -> if (hasNotificationAccess) {
            R.string.status_ready_to_sync
        } else {
            R.string.status_permission_needed
        }
        PeerStatus.UpdatePeer -> R.string.status_watch_update_required
        PeerStatus.UpdateLocal -> R.string.status_phone_update_required
        PeerStatus.Disconnected -> R.string.status_watch_disconnected_hint
    }

    Surface(
        onClick = onRefresh,
        enabled = !loading,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = badgeColor,
                contentColor = badgeIconColor,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            if (peerStatus == PeerStatus.Connected) {
                                R.drawable.watch_check
                            } else {
                                R.drawable.watch
                            },
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                )
            }

            if (loading) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp),
                ) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(
                        painter = painterResource(R.drawable.refresh),
                        contentDescription = stringResource(R.string.refresh_connection),
                        tint = contentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(onGrantClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.notifications),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.notifications_permission_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.notifications_permission_banner_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                )
            }
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.notifications_permission_grant))
            }
        }
    }
}

@Composable
private fun PreferenceSection(
    @StringRes title: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

private enum class GroupPosition { Top, Middle, Bottom }

private fun groupShape(position: GroupPosition): RoundedCornerShape {
    val outer = 20.dp
    val inner = 4.dp
    return when (position) {
        GroupPosition.Top -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner,
        )
        GroupPosition.Middle -> RoundedCornerShape(inner)
        GroupPosition.Bottom -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer,
        )
    }
}

@Composable
private fun SwitchSettingItem(
    @DrawableRes iconRes: Int,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    position: GroupPosition,
    enabled: Boolean = true,
) {
    val shape = groupShape(position)
    val contentAlpha = if (enabled) 1f else 0.38f

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                modifier = Modifier.size(24.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                )
                Text(
                    text = stringResource(subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (checked) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.check),
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun RoutineImportCard(
    position: GroupPosition,
    testState: RoutineTestState,
    onImportSleepOn: () -> Unit,
    onImportSleepOff: () -> Unit,
    onTestTriggers: () -> Unit,
) {
    Surface(
        shape = groupShape(position),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.samsung_routines_import_title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.samsung_routines_import_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val isTesting = testState == RoutineTestState.Testing
                FilledTonalButton(
                    onClick = onImportSleepOn,
                    enabled = !isTesting,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.download),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.samsung_import_sleep_on_short),
                        maxLines = 1,
                    )
                }
                FilledTonalButton(
                    onClick = onImportSleepOff,
                    enabled = !isTesting,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.download),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.samsung_import_sleep_off_short),
                        maxLines = 1,
                    )
                }
            }
            OutlinedButton(
                onClick = onTestTriggers,
                enabled = testState != RoutineTestState.Testing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (testState == RoutineTestState.Testing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.samsung_test_triggers_running))
                } else {
                    Icon(
                        painter = painterResource(R.drawable.play_arrow),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.samsung_test_triggers))
                }
            }
            val isResultState = testState != RoutineTestState.Idle &&
                testState != RoutineTestState.Testing
            var displayedResult by remember { mutableStateOf<RoutineTestState?>(null) }
            if (isResultState && displayedResult != testState) {
                displayedResult = testState
            }
            AnimatedVisibility(visible = isResultState) {
                val result = displayedResult ?: return@AnimatedVisibility
                val resultRes = when (result) {
                    RoutineTestState.Success -> R.string.samsung_test_triggers_success
                    RoutineTestState.FailedSleepOn -> R.string.samsung_test_triggers_failed_on
                    RoutineTestState.FailedSleepOff -> R.string.samsung_test_triggers_failed_off
                    RoutineTestState.Idle, RoutineTestState.Testing -> return@AnimatedVisibility
                }
                Text(
                    text = stringResource(resultRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result == RoutineTestState.Success) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
