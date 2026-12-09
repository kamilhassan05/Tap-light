package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sensor.SurfacePosture
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDeepInk
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.LuminousFlame
import com.example.ui.theme.MintReady
import com.example.ui.theme.MintReadyContainer
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SmokedSurface
import com.example.ui.theme.SoftFilament
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TungstenAmber
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun TorchBeacon(
    isTorchOn: Boolean,
    hasFlashlight: Boolean,
    lastSingleKnockTimestampMs: Long,
    lastDoubleKnockTimestampMs: Long,
    onToggleTorch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glowAlpha by animateFloatAsState(
        targetValue = if (isTorchOn) 1f else 0.14f,
        animationSpec = tween(durationMillis = 360),
        label = "torch_glow_alpha",
    )

    val buttonContainerColor by animateColorAsState(
        targetValue = if (isTorchOn) TungstenAmber else ElevatedCard,
        animationSpec = spring(stiffness = 380f),
        label = "torch_container_color",
    )

    val buttonContentColor by animateColorAsState(
        targetValue = if (isTorchOn) AmberDeepInk else SoftFilament,
        animationSpec = tween(durationMillis = 250),
        label = "torch_icon_color",
    )

    val ringBorderColor by animateColorAsState(
        targetValue = if (isTorchOn) SoftFilament else StudioBorder,
        animationSpec = tween(durationMillis = 260),
        label = "torch_border_color",
    )

    val singlePulseProgress = remember { Animatable(1f) }
    val doublePulseProgress = remember { Animatable(1f) }

    LaunchedEffect(lastSingleKnockTimestampMs) {
        if (lastSingleKnockTimestampMs > 0L) {
            singlePulseProgress.snapTo(0f)
            singlePulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        }
    }

    LaunchedEffect(lastDoubleKnockTimestampMs) {
        if (lastDoubleKnockTimestampMs > 0L) {
            doublePulseProgress.snapTo(0f)
            doublePulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            )
        }
    }

    Box(
        modifier = modifier
            .size(220.dp)
            .drawBehind {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f

                // Ambient warm studio glow behind beacon
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LuminousFlame.copy(alpha = 0.42f * glowAlpha),
                            TungstenAmber.copy(alpha = 0.18f * glowAlpha),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = maxRadius,
                    ),
                    radius = maxRadius,
                    center = center,
                )

                // Subtle single-knock tap ring
                val singleP = singlePulseProgress.value
                if (singleP < 1f) {
                    val radius = (maxRadius * 0.56f) + (maxRadius * 0.34f * singleP)
                    drawCircle(
                        color = TungstenAmber.copy(alpha = (1f - singleP) * 0.55f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }

                // Dual shockwave rings on confirmed double knock
                val doubleP = doublePulseProgress.value
                if (doubleP < 1f) {
                    val outerR = (maxRadius * 0.55f) + (maxRadius * 0.44f * doubleP)
                    val innerR = (maxRadius * 0.50f) + (maxRadius * 0.32f * doubleP)
                    drawCircle(
                        color = SoftFilament.copy(alpha = (1f - doubleP) * 0.85f),
                        radius = outerR,
                        center = center,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                    drawCircle(
                        color = LuminousFlame.copy(alpha = (1f - doubleP) * 0.65f),
                        radius = innerR,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Outer etched studio bezel ring
        Box(
            modifier = Modifier
                .size(152.dp)
                .clip(CircleShape)
                .background(SmokedSurface.copy(alpha = 0.85f))
                .border(width = 1.5.dp, color = ringBorderColor, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(buttonContainerColor)
                    .clickable(
                        enabled = hasFlashlight,
                        role = Role.Button,
                        onClick = onToggleTorch,
                    )
                    .testTag("torch_beacon_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isTorchOn) {
                        Icons.Filled.FlashlightOn
                    } else {
                        Icons.Outlined.FlashlightOff
                    },
                    contentDescription = stringResource(R.string.cd_torch_beacon),
                    tint = buttonContentColor,
                    modifier = Modifier.size(46.dp),
                )
            }
        }
    }
}

@Composable
fun PostureStatusPill(
    posture: SurfacePosture,
    isListeningActive: Boolean,
    allowFaceDown: Boolean,
    modifier: Modifier = Modifier,
) {
    val (label, isReady) = when (posture) {
        SurfacePosture.FLAT_FACE_UP -> stringResource(R.string.posture_flat_up) to true
        SurfacePosture.FLAT_FACE_DOWN -> {
            if (allowFaceDown && isListeningActive) {
                stringResource(R.string.posture_flat_down) to true
            } else {
                stringResource(R.string.posture_face_down_disabled) to false
            }
        }
        SurfacePosture.TILTED_INACTIVE -> stringResource(R.string.posture_tilted) to false
        SurfacePosture.UNKNOWN -> stringResource(R.string.posture_unknown) to false
    }

    val bgColor by animateColorAsState(
        targetValue = if (isReady) MintReadyContainer else SlateCard,
        animationSpec = tween(220),
        label = "posture_bg",
    )
    val accentColor by animateColorAsState(
        targetValue = if (isReady) MintReady else MutedSteel,
        animationSpec = tween(220),
        label = "posture_accent",
    )

    Surface(
        modifier = modifier.testTag("posture_status_pill"),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isReady) Icons.Rounded.Sensors else Icons.Rounded.SensorsOff,
                contentDescription = stringResource(R.string.cd_posture_icon),
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
            )
        }
    }
}

@Composable
fun LiveSeismographCard(
    title: String,
    waveSamples: List<Float>,
    latestImpulse: Float,
    recentPeakImpulse: Float,
    thresholdMps2: Float,
    isListeningActive: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = SmokedSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = String.format(
                        Locale.US,
                        stringResource(R.string.seismograph_threshold_format),
                        thresholdMps2,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = TungstenAmber,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBg)
                    .border(1.dp, StudioBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxScale = (thresholdMps2 * 2.2f).coerceAtLeast(1.4f)
                    val count = waveSamples.size.coerceAtLeast(1)
                    val stepX = size.width / count
                    val barWidth = (stepX * 0.56f).coerceAtLeast(2.dp.toPx())

                    // Subtle baseline guide
                    drawLine(
                        color = StudioBorder.copy(alpha = 0.5f),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )

                    // Threshold dashed line
                    val normThreshold = (thresholdMps2 / maxScale).coerceIn(0.05f, 0.96f)
                    val thresholdY = size.height * (1f - normThreshold)
                    drawLine(
                        color = TungstenAmber.copy(alpha = 0.72f),
                        start = Offset(0f, thresholdY),
                        end = Offset(size.width, thresholdY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                    )

                    // Impulse bars
                    waveSamples.forEachIndexed { index, sample ->
                        val normalized = (sample / maxScale).coerceIn(0.04f, 1f)
                        val barHeight = (size.height * normalized).coerceAtLeast(2.dp.toPx())
                        val x = index * stepX + (stepX - barWidth) / 2f
                        val y = size.height - barHeight
                        val exceeded = sample >= thresholdMps2 && isListeningActive
                        val barColor = when {
                            exceeded -> SoftFilament
                            isListeningActive -> TungstenAmber.copy(alpha = 0.62f)
                            else -> MutedSteel.copy(alpha = 0.36f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "PEAK %.2f · NOW %.2f m/s²",
                        recentPeakImpulse,
                        latestImpulse,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (recentPeakImpulse >= thresholdMps2) {
                        SoftFilament
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isListeningActive) MintReady else MutedSteel),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isListeningActive) "200 Hz FIFO" else "5 Hz IDLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isListeningActive) MintReady else MutedSteel,
                    )
                }
            }
        }
    }
}

@Composable
fun AmberBadgeChip(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = MaterialTheme.shapes.medium,
        color = AmberContainer,
        border = BorderStroke(1.dp, TungstenAmber.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TungstenAmber,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = SoftFilament,
            )
        }
    }
}
