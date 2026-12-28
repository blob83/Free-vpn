package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ProbeUiState
import com.example.data.model.TunnelUiState
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import com.example.ui.MainUiState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassOrb
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.SignalBars
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MonoMetricStyle

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onOrbClick: (VpnRelay) -> Unit,
    onPickFastest: () -> Unit,
    onChooseServer: () -> Unit,
    onOpenServers: () -> Unit,
    onInspectRelay: (VpnRelay) -> Unit,
    onToggleFavorite: (VpnRelay) -> Unit,
    onExportOvpn: (VpnRelay) -> Unit,
    onShareOvpn: (VpnRelay) -> Unit,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp),
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val selected = uiState.selectedRelay
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = contentBottomPadding.calculateBottomPadding()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top minimal glass header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = if (uiState.relays.isNotEmpty()) {
                            "${uiState.relays.size} live relays • VPNGate"
                        } else {
                            stringResource(R.string.tagline)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !uiState.isRefreshing,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.cardBottom)
                        .border(1.dp, tokens.borderBright.copy(alpha = 0.28f), CircleShape)
                        .testTag("home_refresh_button"),
                ) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = tokens.accent,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Offline fallback / error notice if present
            if (uiState.errorMessage != null) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    shape = RoundedCornerShape(18.dp),
                    onClick = onRefresh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = tokens.warning,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (uiState.relays.isNotEmpty()) {
                                stringResource(R.string.label_error_cached_fallback)
                            } else {
                                uiState.errorMessage
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.action_retry),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent,
                        )
                    }
                }
            }

            // Hero Liquid Glass Orb
            LiquidGlassOrb(
                tunnelState = uiState.tunnelState,
                probeState = uiState.probeState,
                enabled = selected != null,
                onClick = { if (selected != null) onOrbClick(selected) },
                modifier = Modifier.testTag("hero_connect_orb"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Live status pill beneath orb
            AnimatedContent(
                targetState = uiState.tunnelState,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tunnel_status_text",
            ) { state ->
                val (statusTitle, statusDetail, statusColor) = when (state) {
                    is TunnelUiState.Connected -> Triple(
                        stringResource(R.string.status_vpn_connected),
                        "Tunneling via ${state.country} (${state.ip}) • ${state.protocolLabel}",
                        tokens.positive,
                    )
                    is TunnelUiState.Connecting -> Triple(
                        stringResource(R.string.status_vpn_connecting),
                        "Negotiating encrypted session with ${state.country} (${state.ip})",
                        tokens.warning,
                    )
                    is TunnelUiState.Disconnecting -> Triple(
                        stringResource(R.string.status_vpn_disconnecting),
                        "Shutting down ${state.country} tunnel",
                        tokens.warning,
                    )
                    is TunnelUiState.Error -> Triple(
                        "Connection Error",
                        state.message,
                        tokens.negative,
                    )
                    TunnelUiState.Disconnected -> Triple(
                        stringResource(R.string.status_vpn_disconnected),
                        if (selected != null) {
                            "Built-in OpenVPN 3 ready • Tap orb to connect"
                        } else {
                            "Fetching live VPNGate relays…"
                        },
                        tokens.textSecondary,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state is TunnelUiState.Connected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = statusColor,
                        )
                    }
                    Text(
                        text = statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Selected Relay Glass Card
            if (selected != null) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_relay_card"),
                    elevated = true,
                    onClick = { onInspectRelay(selected) },
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.pillActive),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = OvpnParser.countryCodeToFlag(selected.countryShort),
                                    fontSize = 24.sp,
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selected.countryLong.ifBlank { selected.countryShort },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${selected.ip} • ${selected.protocol}:${selected.port}",
                                    style = MonoMetricStyle.copy(fontSize = 12.sp),
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            IconButton(
                                onClick = { onToggleFavorite(selected) },
                                modifier = Modifier.testTag("selected_favorite_button"),
                            ) {
                                Icon(
                                    imageVector = if (selected.isFavorite) {
                                        Icons.Rounded.Star
                                    } else {
                                        Icons.Rounded.StarBorder
                                    },
                                    contentDescription = stringResource(R.string.action_favorite),
                                    tint = if (selected.isFavorite) tokens.warning else tokens.textSecondary,
                                )
                            }
                            IconButton(
                                onClick = onChooseServer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(tokens.pillActive)
                                    .testTag("home_switch_server_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Choose server",
                                    tint = tokens.accent,
                                )
                            }
                        }

                        // Compact glass metric strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(tokens.baseColor.copy(alpha = if (tokens.isDark) 0.34f else 0.55f))
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RelayMetricCell(
                                label = stringResource(R.string.label_latency),
                                value = selected.effectivePingMs?.let { "${it} ms" } ?: "—",
                                trailing = { SignalBars(pingMs = selected.effectivePingMs) },
                                modifier = Modifier.weight(1f),
                            )
                            RelayMetricCell(
                                label = stringResource(R.string.label_throughput),
                                value = OvpnParser.formatSpeed(selected.speedBps),
                                modifier = Modifier.weight(1.15f),
                            )
                            RelayMetricCell(
                                label = stringResource(R.string.label_sessions),
                                value = "${selected.numVpnSessions}",
                                modifier = Modifier.weight(0.75f),
                            )
                            RelayMetricCell(
                                label = stringResource(R.string.label_uptime),
                                value = OvpnParser.formatUptime(selected.uptimeMs),
                                modifier = Modifier.weight(0.85f),
                            )
                        }

                        // Action row inside selected relay card
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassPill(
                                text = stringResource(R.string.action_export_ovpn),
                                icon = Icons.Rounded.Download,
                                active = true,
                                onClick = { onExportOvpn(selected) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_export_ovpn_button"),
                            )
                            LiquidGlassPill(
                                text = stringResource(R.string.action_share_ovpn),
                                icon = Icons.Rounded.Share,
                                onClick = { onShareOvpn(selected) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_share_ovpn_button"),
                            )
                            LiquidGlassPill(
                                text = stringResource(R.string.action_inspect),
                                icon = Icons.Rounded.Tune,
                                onClick = { onInspectRelay(selected) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_inspect_button"),
                            )
                        }
                    }
                }
            } else {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(color = tokens.accent)
                            Text(
                                text = stringResource(R.string.label_loading_servers),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.label_error_fetch),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                            )
                            LiquidGlassPill(
                                text = stringResource(R.string.action_retry),
                                icon = Icons.Rounded.Refresh,
                                active = true,
                                onClick = onRefresh,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick utility pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassPill(
                    text = if (uiState.isBatchProbing) "Probing…" else stringResource(R.string.action_auto_best),
                    icon = Icons.Rounded.AutoAwesome,
                    active = uiState.isBatchProbing,
                    onClick = if (uiState.isBatchProbing || uiState.relays.isEmpty()) null else onPickFastest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_pick_fastest_button"),
                )
                LiquidGlassPill(
                    text = "Choose Server",
                    icon = Icons.Rounded.SwapHoriz,
                    active = true,
                    onClick = onChooseServer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_browse_servers_button"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.tunnelLogs.isNotEmpty()) {
                var logsExpanded by rememberSaveable { mutableStateOf(false) }
                val autoShow = uiState.tunnelState is TunnelUiState.Error
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("home_tunnel_logs_card"),
                    shape = RoundedCornerShape(18.dp),
                    onClick = { logsExpanded = !logsExpanded },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = if (autoShow) tokens.negative else tokens.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "OpenVPN 3 Log (${uiState.tunnelLogs.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (logsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (logsExpanded) "Collapse logs" else "Expand logs",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        AnimatedVisibility(visible = logsExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.baseColor.copy(alpha = if (tokens.isDark) 0.45f else 0.65f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                uiState.tunnelLogs.takeLast(12).forEach { line ->
                                    Text(
                                        text = line,
                                        style = MonoMetricStyle.copy(fontSize = 11.sp),
                                        color = if (line.startsWith("ERROR:")) tokens.negative else tokens.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Cipher ${selected?.cipher ?: "AES-128-CBC"} • Auth ${selected?.auth ?: "SHA1"} • Embedded OpenVPN 3",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RelayMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val tokens = LocalGlassTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            maxLines = 1,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = value,
                style = MonoMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) trailing()
        }
    }
}
