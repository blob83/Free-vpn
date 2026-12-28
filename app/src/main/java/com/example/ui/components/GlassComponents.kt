package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ProbeUiState
import com.example.data.model.TunnelUiState
import com.example.ui.theme.LocalGlassTokens

@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val isPreview = LocalInspectionMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.baseColor),
    ) {
        Crossfade(
            targetState = tokens.isDark,
            animationSpec = tween(durationMillis = 360),
            label = "glass_wallpaper",
        ) { dark ->
            val resId = if (dark) {
                R.drawable.img_glass_bg_dark_1798452822932
            } else {
                R.drawable.img_glass_bg_light_1798452824487
            }
            val previewPainter = if (isPreview) painterResource(resId) else null
            AsyncImage(
                model = resId,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Gentle scrim for guaranteed foreground contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.backdropScrim),
        )

        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "glass_card_scale",
    )

    val fillBrush = remember(tokens, elevated) {
        Brush.verticalGradient(
            colors = if (elevated) {
                listOf(tokens.cardElevatedTop, tokens.cardElevatedBottom)
            } else {
                listOf(tokens.cardTop, tokens.cardBottom)
            },
        )
    }

    val borderBrush = remember(tokens) {
        Brush.linearGradient(
            colors = listOf(
                tokens.borderBright,
                tokens.borderSoft,
                tokens.borderSoft,
                tokens.borderBright.copy(alpha = if (tokens.isDark) 0.24f else 0.7f),
            ),
        )
    }

    val baseModifier = modifier
        .scale(scale)
        .clip(shape)
        .background(fillBrush)
        .border(width = 1.dp, brush = borderBrush, shape = shape)

    val clickableModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = tokens.accent.copy(alpha = 0.22f)),
            onClick = onClick,
        )
    } else {
        baseModifier
    }

    Box(modifier = clickableModifier, content = content)
}

@Composable
fun LiquidGlassPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val tokens = LocalGlassTokens.current
    val tint = accentColor ?: tokens.accent
    val bgColor by animateColorAsState(
        targetValue = if (active) tint.copy(alpha = if (tokens.isDark) 0.24f else 0.16f) else tokens.cardBottom,
        animationSpec = tween(220),
        label = "pill_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) tint.copy(alpha = 0.72f) else tokens.borderBright.copy(alpha = if (tokens.isDark) 0.22f else 0.75f),
        animationSpec = tween(220),
        label = "pill_border",
    )
    val fgColor by animateColorAsState(
        targetValue = if (active) (if (tokens.isDark) Color.White else tint) else tokens.textSecondary,
        animationSpec = tween(220),
        label = "pill_fg",
    )

    val shape = RoundedCornerShape(999.dp)
    val interactiveMod = if (onClick != null) {
        modifier
            .height(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 32.dp),
                onClick = onClick,
            )
    } else {
        modifier
    }

    Box(
        modifier = interactiveMod,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(bgColor)
                .border(1.dp, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fgColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun LiquidGlassOrb(
    tunnelState: TunnelUiState,
    probeState: ProbeUiState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
) {
    val tokens = LocalGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val isConnecting = tunnelState is TunnelUiState.Connecting || tunnelState is TunnelUiState.Disconnecting
    val isConnected = tunnelState is TunnelUiState.Connected
    val isError = tunnelState is TunnelUiState.Error || probeState is ProbeUiState.Unreachable
    val isProbing = probeState is ProbeUiState.Probing
    val isBusy = isConnecting || isProbing

    var elapsedSeconds by remember(tunnelState) { mutableLongStateOf(0L) }
    LaunchedEffect(tunnelState) {
        if (tunnelState is TunnelUiState.Connected) {
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - tunnelState.sinceMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    val ringColor by animateColorAsState(
        targetValue = when {
            isConnected -> tokens.positive
            isError -> tokens.negative
            isBusy -> tokens.warning
            else -> tokens.accent
        },
        animationSpec = tween(320),
        label = "orb_ring_color",
    )

    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "orb_scale",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "orb_anim")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isBusy) 1300 else 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_spin",
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isConnected) 1.09f else 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isBusy) 850 else 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_pulse",
    )

    val labelText = when (tunnelState) {
        is TunnelUiState.Connected -> "Connected"
        is TunnelUiState.Connecting -> "Connecting"
        is TunnelUiState.Disconnecting -> "Stopping"
        is TunnelUiState.Error -> "Retry"
        TunnelUiState.Disconnected -> "Connect"
    }

    val subText = when (tunnelState) {
        is TunnelUiState.Connected -> {
            val mins = elapsedSeconds / 60L
            val secs = elapsedSeconds % 60L
            val hrs = mins / 60L
            if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins % 60L, secs)
            else String.format("%02d:%02d", mins, secs)
        }
        is TunnelUiState.Connecting -> "OpenVPN 3"
        is TunnelUiState.Disconnecting -> "Closing tunnel"
        is TunnelUiState.Error -> "Tap to retry"
        TunnelUiState.Disconnected -> "Tap to start"
    }

    Box(
        modifier = modifier
            .size(size)
            .scale(pressScale)
            .semantics {
                contentDescription = "$labelText VPN tunnel"
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled && tunnelState !is TunnelUiState.Disconnecting,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = ringColor.copy(alpha = 0.35f)),
                role = Role.Button,
                onClick = onClick,
            )
            .drawBehind {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseRadius = this.size.minDimension / 2f

                // Outer radial halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = if (tokens.isDark) 0.32f else 0.24f),
                            ringColor.copy(alpha = 0.0f),
                        ),
                        center = center,
                        radius = baseRadius * pulseScale,
                    ),
                    radius = baseRadius * pulseScale,
                    center = center,
                )

                // Outer hairline caustic ring
                drawCircle(
                    color = ringColor.copy(alpha = if (isBusy || isConnected) 0.45f else 0.20f),
                    radius = baseRadius * 0.88f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Rotating specular sweep arc
                rotate(degrees = spinAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                ringColor.copy(alpha = if (isBusy) 0.95f else 0.65f),
                                Color.White.copy(alpha = if (tokens.isDark) 0.85f else 0.95f),
                                Color.Transparent,
                            ),
                            center = center,
                        ),
                        startAngle = 0f,
                        sweepAngle = if (isBusy) 220f else if (isConnected) 180f else 120f,
                        useCenter = false,
                        topLeft = Offset(
                            center.x - baseRadius * 0.82f,
                            center.y - baseRadius * 0.82f,
                        ),
                        size = Size(baseRadius * 1.64f, baseRadius * 1.64f),
                        style = Stroke(
                            width = if (isBusy) 3.5.dp.toPx() else 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        ),
                    )
                }

                // Core liquid glass sphere body
                val sphereRadius = baseRadius * 0.72f
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = if (tokens.isDark) {
                            listOf(
                                Color(0x52FFFFFF),
                                ringColor.copy(alpha = if (isConnected) 0.34f else 0.22f),
                                Color(0xCC0A1529),
                            )
                        } else {
                            listOf(
                                Color(0xF5FFFFFF),
                                Color(0xDCEAF4FF),
                                ringColor.copy(alpha = if (isConnected) 0.26f else 0.16f),
                            )
                        },
                        startY = center.y - sphereRadius,
                        endY = center.y + sphereRadius,
                    ),
                    radius = sphereRadius,
                    center = center,
                )

                // Crisp rim specular border on sphere
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (tokens.isDark) 0.72f else 0.95f),
                            ringColor.copy(alpha = 0.40f),
                            Color.White.copy(alpha = 0.18f),
                        ),
                        start = Offset(center.x - sphereRadius, center.y - sphereRadius),
                        end = Offset(center.x + sphereRadius, center.y + sphereRadius),
                    ),
                    radius = sphereRadius,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx()),
                )

                // Top glass reflection highlight crescent
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (tokens.isDark) 0.30f else 0.65f),
                            Color.Transparent,
                        ),
                        startY = center.y - sphereRadius * 0.88f,
                        endY = center.y - sphereRadius * 0.1f,
                    ),
                    topLeft = Offset(center.x - sphereRadius * 0.56f, center.y - sphereRadius * 0.86f),
                    size = Size(sphereRadius * 1.12f, sphereRadius * 0.62f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = if (isConnected) Icons.Rounded.Check else Icons.Filled.PowerSettingsNew,
                contentDescription = null,
                tint = if (tokens.isDark) Color.White else ringColor,
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = labelText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary,
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isConnected) tokens.positive else tokens.textSecondary,
            )
        }
    }
}

enum class GlassTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tab_home",
    ),
    SERVERS(
        labelRes = R.string.nav_servers,
        selectedIcon = Icons.Rounded.Dns,
        unselectedIcon = Icons.Outlined.Dns,
        testTag = "nav_tab_servers",
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_settings",
    ),
}

@Composable
fun FloatingGlassNavBar(
    currentTab: GlassTab,
    onTabSelected: (GlassTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(32.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(tokens.navBg)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            tokens.borderBright.copy(alpha = if (tokens.isDark) 0.50f else 0.95f),
                            tokens.borderSoft,
                        ),
                    ),
                    shape = shape,
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) tokens.pillActive else Color.Transparent,
                    animationSpec = tween(220),
                    label = "nav_pill_bg",
                )
                val fgColor by animateColorAsState(
                    targetValue = if (selected) tokens.accent else tokens.textSecondary,
                    animationSpec = tween(220),
                    label = "nav_fg",
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillBg)
                        .testTag(tab.testTag)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = tokens.accent.copy(alpha = 0.25f)),
                            onClick = { onTabSelected(tab) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = stringResource(tab.labelRes),
                        tint = fgColor,
                        modifier = Modifier.size(21.dp),
                    )
                    if (selected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = fgColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlassNavRail(
    currentTab: GlassTab,
    onTabSelected: (GlassTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .padding(start = 16.dp, top = 20.dp, bottom = 20.dp)
            .clip(shape)
            .background(tokens.navBg)
            .border(1.dp, tokens.borderBright.copy(alpha = if (tokens.isDark) 0.42f else 0.9f), shape)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val pillBg by animateColorAsState(
                targetValue = if (selected) tokens.pillActive else Color.Transparent,
                animationSpec = tween(220),
                label = "rail_pill_bg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (selected) tokens.accent else tokens.textSecondary,
                animationSpec = tween(220),
                label = "rail_fg",
            )
            Column(
                modifier = Modifier
                    .size(width = 72.dp, height = 60.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(pillBg)
                    .testTag(tab.testTag)
                    .clickable(onClick = { onTabSelected(tab) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                    tint = fgColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SignalBars(
    pingMs: Int?,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val level = when {
        pingMs == null || pingMs <= 0 -> 1
        pingMs < 60 -> 4
        pingMs < 130 -> 3
        pingMs < 240 -> 2
        else -> 1
    }
    val activeColor = when (level) {
        4, 3 -> tokens.positive
        2 -> tokens.warning
        else -> tokens.negative
    }
    val inactiveColor = tokens.textSecondary.copy(alpha = 0.25f)

    Canvas(modifier = modifier.size(width = 18.dp, height = 14.dp)) {
        val barWidth = 3.dp.toPx()
        val gap = (size.width - barWidth * 4) / 3f
        for (i in 0 until 4) {
            val fraction = 0.32f + (i * 0.22f)
            val h = size.height * fraction
            drawRoundRect(
                color = if (i < level) activeColor else inactiveColor,
                topLeft = Offset(x = i * (barWidth + gap), y = size.height - h),
                size = Size(width = barWidth, height = h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
