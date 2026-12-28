package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ProbeUiState
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelayInspectorSheet(
    relay: VpnRelay,
    probeState: ProbeUiState,
    openVpnDetected: Boolean,
    onDismiss: () -> Unit,
    onUseAndClose: (VpnRelay) -> Unit,
    onProbe: (VpnRelay) -> Unit,
    onToggleFavorite: (VpnRelay) -> Unit,
    onLaunchOpenVpn: (VpnRelay) -> Unit,
    onSaveOvpn: (VpnRelay) -> Unit,
    onShareOvpn: (VpnRelay) -> Unit,
    onCopyOvpn: (VpnRelay) -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRawPreview by remember(relay.ip) { mutableStateOf(false) }

    val rawSnippet = remember(relay.ovpnBase64) {
        OvpnParser.decodeBase64(relay.ovpnBase64)
            .lineSequence()
            .filter { it.isNotBlank() && !it.trimStart().startsWith("#") && !it.trimStart().startsWith(";") }
            .takeWhile { !it.trimStart().startsWith("<ca>") }
            .take(36)
            .joinToString("\n")
    }

    val isProbingThis = probeState is ProbeUiState.Probing && probeState.ip == relay.ip
    val thisProbeResult = when {
        probeState is ProbeUiState.Reachable && probeState.ip == relay.ip -> "${probeState.rttMs} ms • ${probeState.note}"
        probeState is ProbeUiState.Unreachable && probeState.ip == relay.ip -> probeState.reason
        else -> null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (tokens.isDark) tokens.baseColor.copy(alpha = 0.96f) else tokens.baseColor.copy(alpha = 0.98f),
        contentColor = tokens.textPrimary,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Title header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.pillActive),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = OvpnParser.countryCodeToFlag(relay.countryShort),
                        fontSize = 26.sp,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = relay.countryLong.ifBlank { relay.countryShort },
                        style = MaterialTheme.typography.headlineSmall,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = relay.hostName.ifBlank { relay.ip },
                        style = MonoMetricStyle.copy(fontSize = 11.sp),
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onToggleFavorite(relay) }) {
                    Icon(
                        imageVector = if (relay.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = if (relay.isFavorite) tokens.warning else tokens.textSecondary,
                    )
                }
            }

            // Primary Launch / Select CTA
            Button(
                onClick = {
                    if (openVpnDetected) onLaunchOpenVpn(relay) else onUseAndClose(relay)
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("inspector_primary_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Connect Now (OpenVPN 3)",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            // Quick utility pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassPill(
                    text = if (isProbingThis) "Testing…" else "Test TCP",
                    icon = Icons.Rounded.NetworkCheck,
                    active = isProbingThis,
                    onClick = if (isProbingThis) null else ({ onProbe(relay) }),
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassPill(
                    text = stringResource(R.string.action_export_ovpn),
                    icon = Icons.Rounded.Download,
                    onClick = { onSaveOvpn(relay) },
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassPill(
                    text = stringResource(R.string.action_share_ovpn),
                    icon = Icons.Rounded.Share,
                    onClick = { onShareOvpn(relay) },
                    modifier = Modifier.weight(1f),
                )
            }

            if (isProbingThis || thisProbeResult != null) {
                LiquidGlassCard(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isProbingThis) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = tokens.warning,
                            )
                            Text(
                                text = stringResource(R.string.status_probing),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                            )
                        } else if (thisProbeResult != null) {
                            Text(
                                text = thisProbeResult,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (probeState is ProbeUiState.Reachable) tokens.positive else tokens.negative,
                            )
                        }
                    }
                }
            }

            // Technical telemetry grid
            LiquidGlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SpecRow(stringResource(R.string.label_endpoint), "${relay.ip}:${relay.port}", mono = true)
                    SpecRow(stringResource(R.string.label_protocol), relay.protocol, mono = true)
                    SpecRow(stringResource(R.string.label_cipher), relay.cipher, mono = true)
                    SpecRow(stringResource(R.string.label_auth), relay.auth, mono = true)
                    SpecRow(stringResource(R.string.label_throughput), OvpnParser.formatSpeed(relay.speedBps), mono = true)
                    SpecRow(
                        stringResource(R.string.label_latency),
                        relay.effectivePingMs?.let { "$it ms" } ?: "—",
                        mono = true,
                    )
                    SpecRow(stringResource(R.string.label_uptime), OvpnParser.formatUptime(relay.uptimeMs), mono = true)
                    SpecRow("Total Traffic", OvpnParser.formatTraffic(relay.totalTrafficBytes), mono = true)
                    SpecRow(stringResource(R.string.label_sessions), "${relay.numVpnSessions} active • ${relay.totalUsers} total")
                    SpecRow(stringResource(R.string.label_policy), relay.logType)
                    SpecRow(stringResource(R.string.label_operator), relay.operator)
                    if (relay.message.isNotBlank()) {
                        Text(
                            text = relay.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
            }

            // Collapsible .ovpn directive preview + copy
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassPill(
                    text = if (showRawPreview) "Hide .ovpn Header" else stringResource(R.string.label_ovpn_preview),
                    icon = Icons.Rounded.Code,
                    active = showRawPreview,
                    onClick = { showRawPreview = !showRawPreview },
                )
                LiquidGlassPill(
                    text = stringResource(R.string.action_copy_ovpn),
                    icon = Icons.Rounded.ContentCopy,
                    onClick = { onCopyOvpn(relay) },
                )
            }

            AnimatedVisibility(visible = showRawPreview) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tokens.baseColor.copy(alpha = if (tokens.isDark) 0.7f else 0.9f))
                        .border(1.dp, tokens.borderSoft, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = "$rawSnippet\n… (certificates omitted from preview)",
                        style = MonoCodeStyle,
                        color = tokens.textPrimary.copy(alpha = 0.9f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecRow(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (mono) {
                MonoMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            },
            color = tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
