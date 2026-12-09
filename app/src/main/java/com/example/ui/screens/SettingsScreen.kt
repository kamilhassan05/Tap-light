package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.TapLightUiState
import com.example.ui.components.LiveSeismographCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDeepInk
import com.example.ui.theme.MintReady
import com.example.ui.theme.MintReadyContainer
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SmokedSurface
import com.example.ui.theme.SoftFilament
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TungstenAmber
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    uiState: TapLightUiState,
    onSensitivityChange: (Float) -> Unit,
    onHapticToggle: (Boolean) -> Unit,
    onAllowFaceDownToggle: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val sensitivityPercent = (uiState.settings.sensitivity * 100f).roundToInt()

    var showTestHitBanner by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.runtime.lastDoubleKnockTimestampMs) {
        if (uiState.runtime.lastDoubleKnockTimestampMs > 0L) {
            showTestHitBanner = true
            delay(1_400L)
            showTestHitBanner = false
        }
    }

    val testBannerColor by animateColorAsState(
        targetValue = if (showTestHitBanner) AmberContainer else MintReadyContainer.copy(alpha = 0.4f),
        animationSpec = tween(220),
        label = "test_banner_color",
    )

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Knock Sensitivity Adjustment Slider Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = SmokedSurface,
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = AmberContainer,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = stringResource(R.string.cd_sensitivity_icon),
                                    tint = TungstenAmber,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sensitivity_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    stringResource(R.string.seismograph_threshold_format),
                                    uiState.thresholdMps2,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Text(
                            text = "$sensitivityPercent%",
                            style = MaterialTheme.typography.titleLarge,
                            color = SoftFilament,
                            modifier = Modifier.testTag("sensitivity_percent_text"),
                        )
                    }

                    Slider(
                        value = uiState.settings.sensitivity,
                        onValueChange = onSensitivityChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = TungstenAmber,
                            activeTrackColor = TungstenAmber,
                            inactiveTrackColor = SlateCard,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sensitivity_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.sensitivity_firm),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.sensitivity_balanced),
                            style = MaterialTheme.typography.labelSmall,
                            color = TungstenAmber,
                        )
                        Text(
                            text = stringResource(R.string.sensitivity_light),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Live Desk Test Pad
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = SmokedSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (showTestHitBanner) TungstenAmber else StudioBorder,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.calibration_test_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.calibration_test_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = testBannerColor,
                        border = BorderStroke(
                            1.dp,
                            if (showTestHitBanner) TungstenAmber else MintReady.copy(alpha = 0.35f),
                        ),
                    ) {
                        Text(
                            text = if (showTestHitBanner) {
                                stringResource(R.string.calibration_test_hit)
                            } else {
                                stringResource(R.string.calibration_test_waiting)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (showTestHitBanner) SoftFilament else MintReady,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }

                    LiveSeismographCard(
                        title = stringResource(R.string.seismograph_title),
                        waveSamples = uiState.runtime.waveSamples,
                        latestImpulse = uiState.runtime.latestImpulse,
                        recentPeakImpulse = uiState.runtime.recentPeakImpulse,
                        thresholdMps2 = uiState.thresholdMps2,
                        isListeningActive = uiState.runtime.isListeningActive,
                    )
                }
            }

            // Behavior & Haptics
            SettingToggleCard(
                icon = Icons.Rounded.Vibration,
                iconContentDescription = stringResource(R.string.cd_haptic_icon),
                title = stringResource(R.string.haptic_toggle_title),
                description = stringResource(R.string.haptic_toggle_desc),
                checked = uiState.settings.hapticEnabled,
                onCheckedChange = onHapticToggle,
                switchTestTag = "haptic_toggle_switch",
            )

            SettingToggleCard(
                icon = Icons.Rounded.ScreenRotation,
                iconContentDescription = stringResource(R.string.cd_facedown_icon),
                title = stringResource(R.string.facedown_toggle_title),
                description = stringResource(R.string.facedown_toggle_desc),
                checked = uiState.settings.allowFaceDown,
                onCheckedChange = onAllowFaceDownToggle,
                switchTestTag = "facedown_toggle_switch",
            )

            // Low-Power Architecture & OEM Battery Tip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = SmokedSurface,
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MintReadyContainer,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.BatterySaver,
                                    contentDescription = stringResource(R.string.cd_power_icon),
                                    tint = MintReady,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.low_power_info_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Text(
                        text = stringResource(R.string.low_power_info_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("battery_settings_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.battery_settings_button),
                            color = SoftFilament,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingToggleCard(
    icon: ImageVector,
    iconContentDescription: String,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = SmokedSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SlateCard,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = iconContentDescription,
                        tint = if (checked) TungstenAmber else MutedSteel,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(switchTestTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AmberDeepInk,
                    checkedTrackColor = TungstenAmber,
                    uncheckedThumbColor = MutedSteel,
                    uncheckedTrackColor = SlateCard,
                    uncheckedBorderColor = StudioBorder,
                ),
            )
        }
    }
}
