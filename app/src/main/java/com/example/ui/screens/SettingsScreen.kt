package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ProtocolFilter
import com.example.data.model.ThemeMode
import com.example.data.util.OvpnExporter
import com.example.ui.MainUiState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.theme.LocalGlassTokens
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetProtocol: (ProtocolFilter) -> Unit,
    onRefresh: () -> Unit,
    onClearCache: () -> Unit,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp),
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    val syncLabel = remember(uiState.preferences.lastSyncEpochMs, uiState.relays.size) {
        if (uiState.preferences.lastSyncEpochMs > 0L) {
            val formatted = DateFormat.getTimeInstance(DateFormat.SHORT)
                .format(Date(uiState.preferences.lastSyncEpochMs))
            "Synced $formatted • ${uiState.relays.size} relays"
        } else {
            null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = contentBottomPadding.calculateBottomPadding()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.textPrimary,
            )

            // Glass Appearance
            LiquidGlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_appearance),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassPill(
                            text = stringResource(R.string.label_theme_dark),
                            active = uiState.preferences.themeMode == ThemeMode.DARK,
                            onClick = { onSetThemeMode(ThemeMode.DARK) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_dark_pill"),
                        )
                        LiquidGlassPill(
                            text = stringResource(R.string.label_theme_light),
                            active = uiState.preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_light_pill"),
                        )
                        LiquidGlassPill(
                            text = stringResource(R.string.label_theme_system),
                            active = uiState.preferences.themeMode == ThemeMode.SYSTEM,
                            onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_system_pill"),
                        )
                    }
                }
            }

            // Preferred Protocol
            LiquidGlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_preferred_proto),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassPill(
                            text = stringResource(R.string.label_proto_any),
                            active = uiState.preferences.preferredProtocol == ProtocolFilter.ALL,
                            onClick = { onSetProtocol(ProtocolFilter.ALL) },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassPill(
                            text = stringResource(R.string.label_proto_udp),
                            active = uiState.preferences.preferredProtocol == ProtocolFilter.UDP,
                            onClick = { onSetProtocol(ProtocolFilter.UDP) },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassPill(
                            text = stringResource(R.string.label_proto_tcp),
                            active = uiState.preferences.preferredProtocol == ProtocolFilter.TCP,
                            onClick = { onSetProtocol(ProtocolFilter.TCP) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Embedded OpenVPN 3 engine status
            LiquidGlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.positive,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Built-in OpenVPN 3 Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                            )
                            Text(
                                text = "Connects directly inside GlassGate via Android VpnService (AGPL-3.0 openvpn3 core).",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                            )
                        }
                    }
                    if (uiState.installedOpenVpnPackage == null) {
                        LiquidGlassPill(
                            text = "Optional: OpenVPN Connect (Play Store)",
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = { OvpnExporter.openOpenVpnPlayStore(context) },
                            modifier = Modifier.testTag("settings_get_openvpn_button"),
                        )
                    }
                }
            }

            // Cache & Feed
            LiquidGlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_auto_refresh),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = syncLabel ?: stringResource(R.string.label_not_synced),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassPill(
                            text = stringResource(R.string.action_refresh),
                            icon = Icons.Rounded.Refresh,
                            active = true,
                            onClick = if (uiState.isRefreshing) null else onRefresh,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassPill(
                            text = "Clear Cache",
                            icon = Icons.Rounded.DeleteOutline,
                            accentColor = tokens.negative,
                            onClick = onClearCache,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_cache_button"),
                        )
                    }
                }
            }

            // About & Attribution
            LiquidGlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.label_about_engine),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.label_about_engine_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    Text(
                        text = stringResource(R.string.label_vpngate_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    LiquidGlassPill(
                        text = stringResource(R.string.label_open_vpngate_site),
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { OvpnExporter.openVpnGateSite(context) },
                    )
                }
            }
        }
    }
}
