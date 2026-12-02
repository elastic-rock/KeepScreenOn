package com.elasticrock.keepscreenon.ui.main

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddModerator
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.EnergySavingsLeaf
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoEncryption
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elasticrock.keepscreenon.R
import com.elasticrock.keepscreenon.data.model.KeepScreenOnState
import com.elasticrock.keepscreenon.service.QSTileService
import com.elasticrock.keepscreenon.ui.components.PreferenceItem
import com.elasticrock.keepscreenon.ui.components.PreferenceSubtitle
import com.elasticrock.keepscreenon.ui.components.PreferenceSwitch
import com.elasticrock.keepscreenon.util.notificationPermission
import com.elasticrock.keepscreenon.util.reviewPrompt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onInfoButtonClick: () -> Unit,
    viewModel: MainScreenViewModel = hiltViewModel()
) {
    val state = viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val requestPermission = { action: String ->
        context.startActivity(Intent(action, "package:${context.packageName}".toUri()))
    }

    LifecycleResumeEffect(context) {
        val granted = Settings.canDrawOverlays(context)
        if (granted && !canDrawOverlays && state.value.overlayMode) {
            viewModel.onOverlayModeChange(true)
        }
        canDrawOverlays = granted
        onPauseOrDispose {}
    }

    val layoutDirection = LocalLayoutDirection.current
    val displayCutout = WindowInsets.displayCutout.asPaddingValues()
    val startPadding = displayCutout.calculateStartPadding(layoutDirection)
    val endPadding = displayCutout.calculateEndPadding(layoutDirection)

    LaunchedEffect(state.value.displayReviewPrompt) {
        if (context.applicationContext.packageName == "eu.davidweis.keepscreenon") {
            reviewPrompt(context, activity!!)
        }
    }

    Scaffold(
        Modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(text = stringResource(R.string.keep_screen_on))
                },
                modifier = Modifier.padding(start = startPadding, end = endPadding),
                actions = {
                    IconButton(onClick = onInfoButtonClick) {
                        Icon(Icons.Filled.Info, contentDescription = stringResource(id = R.string.about))
                    }
                }
            )
        },
        floatingActionButton = {
            val keepScreenOnState = state.value.keepScreenOnState
            if (keepScreenOnState is KeepScreenOnState.PermissionNotGranted) {
                ExtendedFloatingActionButton(
                    text = {
                        Text(stringResource(R.string.grant_permission))
                    },
                    icon = {
                        Icon(imageVector = Icons.Filled.AddModerator, contentDescription = null)
                    },
                    onClick = { requestPermission(keepScreenOnState.settingsAction) }
                )
            } else if (keepScreenOnState is KeepScreenOnState.Enabled) {
                ExtendedFloatingActionButton(
                    text = {
                        Text(stringResource(R.string.disable))
                    },
                    icon = {
                        Icon(imageVector = Icons.Filled.NoEncryption, contentDescription = null)
                    },
                    onClick = {
                        viewModel.onKeepScreenOnDisabled()
                    }
                )
            } else {
                ExtendedFloatingActionButton(
                    text = {
                        Text(stringResource(R.string.keep_screen_on))
                    },
                    icon = {
                        Icon(imageVector = Icons.Filled.Lock, contentDescription = null)
                    },
                    onClick = {
                        viewModel.onKeepScreenOnEnabled()
                    }
                )
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
        content = { innerPadding ->
            LazyColumn(
                contentPadding = innerPadding,
                modifier = Modifier.padding(start = startPadding, end = endPadding)
            ) {

                item {
                    PreferenceSubtitle(text = stringResource(id = R.string.permissions))
                }

                item {
                    if (state.value.canWriteSystemSettings) {
                        PreferenceItem(
                            title = stringResource(id = R.string.modify_system_settings),
                            description = stringResource(id = R.string.permission_granted),
                            enabled = false,
                            icon = Icons.Filled.Settings
                        )
                    } else {
                        PreferenceItem(
                            title = stringResource(id = R.string.modify_system_settings),
                            description = stringResource(R.string.required_for_timeout_mode),
                            enabled = true,
                            icon = Icons.Filled.Settings,
                            onClick = { requestPermission(Settings.ACTION_MANAGE_WRITE_SETTINGS) }
                        )
                    }
                }

                if (state.value.overlayMode && !canDrawOverlays) {
                    item {
                        PreferenceItem(
                            title = stringResource(R.string.grant_overlay_permission),
                            description = stringResource(R.string.overlay_permission_description),
                            icon = Icons.Filled.Layers,
                            onClick = { requestPermission(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item {
                        var shouldShowRequestPermissionRationale by remember { mutableStateOf(false) }
                        val requestPermissionLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.RequestPermission()
                        ) { isGranted: Boolean ->
                            if (!isGranted && shouldShowRequestPermissionRationale) {
                                viewModel.onNotificationDeniedPermanentlyChange(true)
                            }
                        }
                        if (state.value.isNotificationPermissionGranted) {
                            PreferenceItem(
                                title = stringResource(id = R.string.notifications),
                                description = stringResource(id = R.string.permission_granted),
                                enabled = false,
                                icon = Icons.Filled.Notifications
                            )
                        } else {
                            PreferenceItem(
                                title = stringResource(id = R.string.notifications),
                                description = stringResource(id = R.string.posted_when_keep_screen_on_is_active),
                                enabled = true,
                                icon = Icons.Filled.Notifications,
                                onClick = {
                                    if (shouldShowRequestPermissionRationale(activity!!, notificationPermission)) {
                                        shouldShowRequestPermissionRationale = true
                                    }
                                    if (viewModel.state.value.isNotificationPermissionDeniedPermanently) {
                                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply { putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName) })
                                    } else {
                                        requestPermissionLauncher.launch(notificationPermission)
                                    }
                                }
                            )
                        }
                    }
                }

                item {
                    if (state.value.isIgnoringBatteryOptimizations) {
                        PreferenceItem(
                            title = stringResource(id = R.string.ignore_battery_optimizations),
                            description = stringResource(id = R.string.permission_granted),
                            enabled = false,
                            icon = Icons.Filled.EnergySavingsLeaf
                        )
                    } else {
                        PreferenceItem(
                            title = stringResource(id = R.string.ignore_battery_optimizations),
                            description = stringResource(id = R.string.needed_to_restore_timeout_automatically),
                            enabled = true,
                            icon = Icons.Filled.EnergySavingsLeaf,
                            onClick = { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        )
                    }
                }

                item {
                    PreferenceSubtitle(text = stringResource(id = R.string.options))
                }

                item {
                    PreferenceSwitch(
                        title = stringResource(R.string.overlay_mode),
                        description = stringResource(R.string.overlay_mode_description),
                        icon = Icons.Filled.Layers,
                        isChecked = state.value.overlayMode,
                        onClick = {
                            val enabled = !state.value.overlayMode
                            viewModel.onOverlayModeChange(enabled)
                            if (enabled && !canDrawOverlays) {
                                requestPermission(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                            }
                        }
                    )
                }

                item {
                    if (state.value.isTileAdded) {
                        PreferenceItem(
                            title = stringResource(id = R.string.qs_tile),
                            description = stringResource(id = R.string.tile_already_added),
                            enabled = false,
                            icon = Icons.Filled.AutoAwesomeMosaic
                        )
                    } else {
                        val tileLabelStringResource = stringResource(R.string.keep_screen_on)
                        PreferenceItem(
                            title = stringResource(id = R.string.qs_tile),
                            description = stringResource(id = R.string.add_qs_tile),
                            enabled = true,
                            icon = Icons.Filled.AutoAwesomeMosaic,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val statusBarService = context.getSystemService(StatusBarManager::class.java)
                                    statusBarService.requestAddTileService(
                                        ComponentName(context, QSTileService::class.java.name),
                                        tileLabelStringResource,
                                        Icon.createWithResource(context, R.drawable.outline_lock_clock_qs),
                                        {}) {}
                                } else {
                                    viewModel.onAddTileDialogOpen()
                                }
                            }
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    item {
                        PreferenceItem(
                            title = stringResource(id = R.string.widget),
                            description = stringResource(R.string.add_widget_to_home_screen),
                            icon = Icons.Filled.DashboardCustomize,
                            onClick = {
                                viewModel.onAddWidget()
                            }
                        )
                    }
                }

                item {
                    val checked = state.value.isRestoreWhenBatteryLowEnabled && state.value.isIgnoringBatteryOptimizations
                    PreferenceSwitch(
                        title = stringResource(id = (R.string.restore_timeout_when_battery_low)),
                        description = if (!state.value.isIgnoringBatteryOptimizations) stringResource(R.string.the_app_must_be_exempt_from_battery_optimizations) else null,
                        icon = Icons.Filled.BatteryAlert,
                        isChecked = checked,
                        enabled = state.value.isIgnoringBatteryOptimizations,
                        onClick = {
                            viewModel.onRestoreWhenBatteryLowChange(!checked)
                        }
                    )
                }

                item {
                    val checked = state.value.isRestoreWhenScreenOffEnabled && state.value.isIgnoringBatteryOptimizations
                    PreferenceSwitch(
                        title = stringResource(id = (R.string.restore_timeout_when_screen_is_turned_off)),
                        description = if (!state.value.isIgnoringBatteryOptimizations) stringResource(R.string.the_app_must_be_exempt_from_battery_optimizations) else null,
                        icon = Icons.Filled.Lock,
                        isChecked = checked,
                        enabled = state.value.isIgnoringBatteryOptimizations,
                        onClick = {
                            viewModel.onRestoreWhenScreenOffChange(!checked)
                        }
                    )
                }

                item {
                    val checked = state.value.isRestoreOnShutdown && state.value.isIgnoringBatteryOptimizations
                    PreferenceSwitch(
                        title = stringResource(id = (R.string.restore_timeout_when_device_is_powered_off)),
                        description = if (!state.value.isIgnoringBatteryOptimizations) stringResource(R.string.the_app_must_be_exempt_from_battery_optimizations) else null,
                        icon = Icons.Filled.PowerSettingsNew,
                        isChecked = checked,
                        enabled = state.value.isIgnoringBatteryOptimizations,
                        onClick = {
                            viewModel.onRestoreOnShutdownChange(!checked)
                        }
                    )
                }

                item {
                    var expanded by remember { mutableStateOf(false) }

                    val timeoutOptions = mapOf(
                        60000 to pluralStringResource(R.plurals.minute, 1, 1),
                        120000 to pluralStringResource(R.plurals.minute, 2, 2),
                        300000 to pluralStringResource(R.plurals.minute, 5, 5),
                        600000 to pluralStringResource(R.plurals.minute, 10, 10),
                        1800000 to pluralStringResource(R.plurals.minute, 30, 30),
                        3600000 to pluralStringResource(R.plurals.hour, 1, 1),
                        7200000 to pluralStringResource(R.plurals.hour, 2, 2),
                        Int.MAX_VALUE to stringResource(R.string.always_on)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = timeoutOptions[state.value.maxTimeout]!!,
                                onValueChange = {},
                                label = { Text(stringResource(id = R.string.set_timeout_value)) },
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                            ) {
                                timeoutOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(text = option.value, style = MaterialTheme.typography.bodyLarge) },
                                        onClick = {
                                            viewModel.onMaxTimeoutChange(option.key)
                                            expanded = false
                                        },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = state.value.maxTimeout > 600000
                        ) {
                            Text(
                                text = stringResource(R.string.screen_timeout_warning),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                            )
                        }
                    }
                }

                item {
                    val screenTimeout = state.value.currentScreenTimeout
                    Text(
                        text = if (screenTimeout < 60000) {
                            stringResource(R.string.current_screen_timeout) + pluralStringResource(R.plurals.second, screenTimeout/1000, screenTimeout/1000)
                        } else if (screenTimeout < 3600000) {
                            stringResource(R.string.current_screen_timeout) + pluralStringResource(R.plurals.minute, screenTimeout/60000, screenTimeout/60000)
                        } else if (screenTimeout < 86400000) {
                            stringResource(R.string.current_screen_timeout) + pluralStringResource(R.plurals.hour, screenTimeout/3600000, screenTimeout/3600000)
                        } else if (screenTimeout == Int.MAX_VALUE) {
                            stringResource(R.string.current_screen_timeout) + stringResource(R.string.always_on)
                        } else {
                            stringResource(R.string.current_screen_timeout) + pluralStringResource(R.plurals.day, screenTimeout/86400000, screenTimeout/86400000)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, top = 24.dp, bottom = 12.dp),
                    )
                }

                item {
                    Spacer(modifier = Modifier.size(80.dp))
                }
            }

            if (state.value.addTileDialogOpen) {
                AlertDialog(
                    title = {
                        Text(stringResource(R.string.add_qs_tile))
                    },
                    text = {
                        Text(stringResource(R.string.add_qs_tile_instructions))
                    },
                    onDismissRequest = {
                        viewModel.onAddTileDialogClose()
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.onAddTileDialogClose()
                            }
                        ) {
                            Text(stringResource(R.string.ok))
                        }
                    }
                )
            }

            val density = LocalDensity.current
            val tappableElement = WindowInsets.tappableElement
            val bottomPixels = tappableElement.getBottom(density)
            val usingTappableBars = remember(bottomPixels) {
                bottomPixels != 0
            }
            val barHeight = remember(bottomPixels) {
                tappableElement.asPaddingValues(density).calculateBottomPadding()
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Bottom
            ) {
                if (usingTappableBars) {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .fillMaxWidth()
                            .height(barHeight)
                    )
                }
            }
        }
    )
}
