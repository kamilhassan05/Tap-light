package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ShieldMoon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.TapLightUiState
import com.example.ui.components.AmberBadgeChip
import com.example.ui.components.LiveSeismographCard
import com.example.ui.components.PostureStatusPill
import com.example.ui.components.TorchBeacon
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDeepInk
import com.example.ui.theme.MintReady
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SmokedSurface
import com.example.ui.theme.SoftFilament
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TungstenAmber
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    uiState: TapLightUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val sensitivityPercent = (uiState.settings.sensitivity * 100f).roundToInt()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Studio Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.studio_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = TungstenAmber,
                    )
                }

                AmberBadgeChip(
                    label = stringResource(R.string.sensitivity_quick_label),
                    value = "$sensitivityPercent%",
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("quick_sensitivity_chip"),
                )
            }

            PostureStatusPill(
                posture = uiState.runtime.posture,
                isListeningActive = uiState.runtime.isListeningActive,
                allowFaceDown = uiState.settings.allowFaceDown,
            )

            // Centerpiece Torch Beacon
            TorchBeacon(
                isTorchOn = uiState.runtime.isTorchOn,
                hasFlashlight = uiState.runtime.hasFlashlight,
                lastSingleKnockTimestampMs = uiState.runtime.lastSingleKnockTimestampMs,
                lastDoubleKnockTimestampMs = uiState.runtime.lastDoubleKnockTimestampMs,
                onToggleTorch = onToggleTorch,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (!uiState.runtime.hasFlashlight) {
                        stringResource(R.string.torch_unavailable)
                    } else if (uiState.runtime.isTorchOn) {
                        stringResource(R.string.torch_on_label)
                    } else {
                        stringResource(R.string.torch_off_label)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (uiState.runtime.isTorchOn) SoftFilament else MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (uiState.runtime.isTorchOn) {
                        stringResource(R.string.torch_tap_hint_on)
                    } else {
                        stringResource(R.string.torch_tap_hint_off)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            // Background Knock Guard Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("background_guard_card"),
                shape = MaterialTheme.shapes.large,
                color = if (uiState.settings.serviceEnabled) SlateCard else SmokedSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (uiState.settings.serviceEnabled) {
                        TungstenAmber.copy(alpha = 0.55f)
                    } else {
                        StudioBorder
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (uiState.settings.serviceEnabled) AmberContainer else SlateCard,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ShieldMoon,
                                    contentDescription = null,
                                    tint = if (uiState.settings.serviceEnabled) TungstenAmber else MutedSteel,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.bg_guard_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.settings.serviceEnabled) {
                                    stringResource(R.string.bg_guard_desc_on)
                                } else {
                                    stringResource(R.string.bg_guard_desc_off)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Switch(
                            checked = uiState.settings.serviceEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                } else {
                                    onToggleService(enabled)
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("background_guard_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AmberDeepInk,
                                checkedTrackColor = TungstenAmber,
                                uncheckedThumbColor = MutedSteel,
                                uncheckedTrackColor = SlateCard,
                                uncheckedBorderColor = StudioBorder,
                            ),
                        )
                    }

                    if (!hasNotificationPermission) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = AmberContainer,
                            border = BorderStroke(1.dp, TungstenAmber.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = TungstenAmber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.permission_notif_needed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SoftFilament,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onRequestNotificationPermission,
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = TungstenAmber,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("grant_notification_button"),
                                ) {
                                    Text(text = stringResource(R.string.permission_grant_action))
                                }
                            }
                        }
                    }
                }
            }

            // Live Z-Axis Seismograph
            LiveSeismographCard(
                title = stringResource(R.string.seismograph_title),
                waveSamples = uiState.runtime.waveSamples,
                latestImpulse = uiState.runtime.latestImpulse,
                recentPeakImpulse = uiState.runtime.recentPeakImpulse,
                thresholdMps2 = uiState.thresholdMps2,
                isListeningActive = uiState.runtime.isListeningActive,
            )

            // Session summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = SmokedSurface,
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.session_knocks_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = uiState.runtime.doubleKnockCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = SoftFilament,
                            modifier = Modifier.testTag("double_knock_counter"),
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = SmokedSurface,
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "SCREEN-OFF GUARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (uiState.runtime.isServiceRunning) "ACTIVE" else "STANDBY",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (uiState.runtime.isServiceRunning) MintReady else MutedSteel,
                            modifier = Modifier.testTag("guard_status_label"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
