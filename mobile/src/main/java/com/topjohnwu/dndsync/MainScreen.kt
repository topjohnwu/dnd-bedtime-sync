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
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
    val connectivityState by viewModel.connectivityState.collectAsStateWithLifecycle()
    var isDialogOpen by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        viewModel.refreshStates()
        if (isGranted) {
            if (SamsungRoutineHelper.canPostTriggerNotifications(context)) {
                viewModel.setPreference(PreferenceKeys.SamsungSleepSync, true)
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
                    contentDescription = stringResource(R.string.notifications_permission_title),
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    Row(modifier = Modifier.padding(end = 10.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.github),
                            tint = MaterialTheme.colorScheme.onSurface,
                            contentDescription = "GitHub",
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val url = "https://github.com/Silleellie/dnd-bedtime-sync"
                                    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }
                                .padding(4.dp)
                                .size(25.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            CategoryTitle(R.string.phone_sync_header)
            SettingItem(
                leadingText = R.string.sync_dnd_title,
                icon = {
                    Icon(
                        painter = painterResource(SharedR.drawable.do_not_disturb_on),
                        contentDescription = stringResource(R.string.sync_dnd_title),
                    )
                },
                checked = preferences.dndSync,
                onCheckedChange = { viewModel.setPreference(PreferenceKeys.DndSync, it) },
                enabled = hasNotificationAccess,
                position = GroupPosition.Top,
            )
            SettingItem(
                leadingText = R.string.sync_dnd_as_bedtime_title,
                supportingText = R.string.sync_dnd_as_bedtime_desc,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.rule_settings),
                        contentDescription = stringResource(R.string.sync_dnd_as_bedtime_title),
                    )
                },
                checked = preferences.dndAsBedtime,
                onCheckedChange = { viewModel.setPreference(PreferenceKeys.DndAsBedtime, it) },
                enabled = preferences.dndSync && hasNotificationAccess,
                position = GroupPosition.Middle,
            )
            SettingItem(
                leadingText = R.string.sync_bedtime_title,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.bedtime),
                        contentDescription = stringResource(R.string.sync_bedtime_title),
                    )
                },
                checked = preferences.bedtimeSync,
                onCheckedChange = { viewModel.setPreference(PreferenceKeys.BedtimeSync, it) },
                enabled = hasNotificationAccess,
                position = GroupPosition.Bottom,
            )

            CategoryTitle(R.string.watch_sync_header)
            SettingItem(
                leadingText = R.string.watch_sync_dnd_title,
                icon = {
                    Icon(
                        painter = painterResource(SharedR.drawable.do_not_disturb_on),
                        contentDescription = stringResource(R.string.watch_sync_dnd_title),
                    )
                },
                checked = preferences.watchDndSync,
                onCheckedChange = { viewModel.setPreference(PreferenceKeys.WatchDndSync, it) },
                enabled = hasNotificationAccess,
                position = GroupPosition.Top,
            )
            SettingItem(
                leadingText = R.string.watch_vibrate_title,
                supportingText = R.string.watch_vibrate_desc,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.watch_vibration),
                        contentDescription = stringResource(R.string.watch_vibrate_title),
                    )
                },
                checked = preferences.watchVibrate,
                onCheckedChange = { viewModel.setPreference(PreferenceKeys.WatchVibrate, it) },
                position = GroupPosition.Bottom,
            )

            if (viewModel.isSamsungRoutinesAvailable) {
                fun importRoutine(enableSleep: Boolean) {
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

                CategoryTitle(R.string.samsung_routines_header)
                SettingItem(
                    leadingText = R.string.samsung_sleep_sync_title,
                    supportingText = R.string.samsung_sleep_sync_desc,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.bedtime),
                            contentDescription = stringResource(R.string.samsung_sleep_sync_title),
                        )
                    },
                    checked = preferences.samsungSleepSync && canPostTriggerNotifications,
                    onCheckedChange = { enabled ->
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
                            viewModel.setPreference(PreferenceKeys.SamsungSleepSync, enabled)
                        }
                    },
                    position = GroupPosition.Top,
                )
                SettingItem(
                    leadingText = R.string.samsung_import_sleep_on_title,
                    supportingText = R.string.samsung_import_sleep_on_desc,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.rule_settings),
                            contentDescription =
                                stringResource(R.string.samsung_import_sleep_on_title),
                        )
                    },
                    onCheckedChange = { importRoutine(enableSleep = true) },
                    position = GroupPosition.Middle,
                )
                SettingItem(
                    leadingText = R.string.samsung_import_sleep_off_title,
                    supportingText = R.string.samsung_import_sleep_off_desc,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.rule_settings),
                            contentDescription =
                                stringResource(R.string.samsung_import_sleep_off_title),
                        )
                    },
                    onCheckedChange = { importRoutine(enableSleep = false) },
                    position = GroupPosition.Bottom,
                )
            }

            var loading by remember { mutableStateOf(false) }

            CategoryTitle(R.string.permission_header)
            SettingItem(
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.notifications),
                        contentDescription = stringResource(R.string.notifications_permission_title),
                    )
                },
                leadingText = R.string.notifications_permission_title,
                supportingText = if (hasNotificationAccess) {
                    R.string.notifications_permission_allowed
                } else {
                    R.string.notifications_permission_not_allowed
                },
                onCheckedChange = { isDialogOpen = true },
                enabled = !hasNotificationAccess,
                checked = hasNotificationAccess,
                position = GroupPosition.Top,
            )
            SettingItem(
                icon = {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Icon(
                            painter = painterResource(
                                if (connectivityState) R.drawable.watch_check else R.drawable.watch,
                            ),
                            contentDescription = stringResource(R.string.connectivity_state_title),
                        )
                    }
                },
                leadingText = R.string.connectivity_state_title,
                supportingText = if (connectivityState) {
                    R.string.connectivity_state_connected
                } else {
                    R.string.connectivity_state_disconnected
                },
                enabled = !loading,
                onCheckedChange = {
                    coroutineScope.launch {
                        loading = true
                        try {
                            viewModel.updateConnectivityState()
                        } finally {
                            loading = false
                        }
                    }
                },
                position = GroupPosition.Bottom,
            )
        }
    }
}

private enum class GroupPosition { Top, Middle, Bottom }

@Composable
private fun SettingItem(
    onCheckedChange: (Boolean) -> Unit,
    @StringRes leadingText: Int,
    position: GroupPosition,
    checked: Boolean? = null,
    @StringRes supportingText: Int? = null,
    icon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val large = MaterialTheme.shapes.large.topStart
    val small = MaterialTheme.shapes.small.topStart
    val shape = RoundedCornerShape(
        topStart = if (position == GroupPosition.Top) large else small,
        topEnd = if (position == GroupPosition.Top) large else small,
        bottomStart = if (position == GroupPosition.Bottom) large else small,
        bottomEnd = if (position == GroupPosition.Bottom) large else small,
    )

    val interactionSource = remember { MutableInteractionSource() }
    ListItem(
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        supportingContent = supportingText?.let { textRes ->
            { Text(stringResource(textRes)) }
        },
        trailingContent = checked?.let { isChecked ->
            {
                Switch(
                    checked = isChecked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled,
                    interactionSource = interactionSource,
                )
            }
        },
        leadingContent = icon,
        modifier = Modifier
            .padding(vertical = 2.dp, horizontal = 12.dp)
            .clip(shape)
            .clickable(
                enabled = enabled,
                onClick = { onCheckedChange(checked != true) },
                interactionSource = interactionSource,
                indication = ripple(),
            ),
    ) {
        Text(stringResource(leadingText))
    }
}

@Composable
private fun CategoryTitle(@StringRes title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.labelLarge.copy(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
        ),
        textAlign = TextAlign.Start,
        modifier = Modifier
            .padding(vertical = 8.dp, horizontal = 16.dp)
            .fillMaxWidth(),
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
