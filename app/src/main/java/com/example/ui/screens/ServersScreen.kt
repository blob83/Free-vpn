package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ServerSort
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import com.example.ui.MainUiState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.SignalBars
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MonoMetricStyle

@Composable
fun ServersScreen(
    uiState: MainUiState,
    onSearchChange: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onSelectCountry: (String?) -> Unit,
    onCycleSort: () -> Unit,
    onProbeTopBatch: () -> Unit,
    onRefresh: () -> Unit,
    onSelectRelay: (VpnRelay) -> Unit,
    onInspectRelay: (VpnRelay) -> Unit,
    onToggleFavorite: (VpnRelay) -> Unit,
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 104.dp),
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_servers),
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = "${uiState.filteredRelays.size} of ${uiState.relays.size} relays • ${uiState.sortOrder.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onProbeTopBatch,
                        enabled = !uiState.isBatchProbing && uiState.filteredRelays.isNotEmpty(),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.cardBottom)
                            .border(1.dp, tokens.borderBright.copy(alpha = 0.28f), CircleShape)
                            .testTag("servers_probe_batch_button"),
                    ) {
                        if (uiState.isBatchProbing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = tokens.accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.NetworkCheck,
                                contentDescription = stringResource(R.string.action_probe_all),
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.cardBottom)
                            .border(1.dp, tokens.borderBright.copy(alpha = 0.28f), CircleShape)
                            .testTag("servers_refresh_button"),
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
            }

            // Glass search capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(tokens.cardTop)
                    .border(1.dp, tokens.borderBright.copy(alpha = if (tokens.isDark) 0.35f else 0.9f), RoundedCornerShape(25.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.label_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary.copy(alpha = 0.78f),
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("servers_search_input"),
                    )
                }
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.testTag("servers_clear_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear_search),
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Filter chips strip
        LazyRow(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(top = 6.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                LiquidGlassPill(
                    text = "Starred",
                    icon = if (uiState.favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    active = uiState.favoritesOnly,
                    accentColor = tokens.warning,
                    onClick = onToggleFavoritesOnly,
                    modifier = Modifier.testTag("filter_favorites_chip"),
                )
            }
            item {
                LiquidGlassPill(
                    text = uiState.sortOrder.shortLabel(),
                    icon = Icons.Rounded.Sort,
                    active = uiState.sortOrder != ServerSort.SCORE,
                    onClick = onCycleSort,
                    modifier = Modifier.testTag("filter_sort_chip"),
                )
            }
            items(uiState.availableCountries, key = { it.first }) { (code, name) ->
                val flag = OvpnParser.countryCodeToFlag(code)
                LiquidGlassPill(
                    text = "$flag ${if (name.length > 14) code else name}",
                    active = uiState.selectedCountryCode == code,
                    onClick = { onSelectCountry(code) },
                )
            }
        }

        // Server List
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = contentBottomPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (uiState.filteredRelays.isEmpty()) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (uiState.isRefreshing && uiState.relays.isEmpty()) {
                                CircularProgressIndicator(color = tokens.accent)
                                Text(
                                    text = stringResource(R.string.label_loading_servers),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary,
                                )
                            } else {
                                Text(
                                    text = if (uiState.favoritesOnly) {
                                        stringResource(R.string.label_empty_favorites)
                                    } else {
                                        stringResource(R.string.label_empty_servers)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary,
                                )
                                if (uiState.relays.isEmpty()) {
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
                }
            } else {
                items(
                    items = uiState.filteredRelays,
                    key = { it.ip },
                ) { relay ->
                    RelayListCard(
                        relay = relay,
                        isSelected = relay.ip == uiState.selectedRelay?.ip,
                        onSelect = { onSelectRelay(relay) },
                        onInspect = { onInspectRelay(relay) },
                        onToggleFavorite = { onToggleFavorite(relay) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RelayListCard(
    relay: VpnRelay,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onInspect: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val flagEmoji = androidx.compose.runtime.remember(relay.countryShort) {
        OvpnParser.countryCodeToFlag(relay.countryShort)
    }
    val speedText = androidx.compose.runtime.remember(relay.speedBps) {
        OvpnParser.formatSpeed(relay.speedBps)
    }
    val pingColor = when {
        relay.isReachable == false -> tokens.negative
        relay.effectivePingMs == null -> tokens.textSecondary
        relay.effectivePingMs!! < 80 -> tokens.positive
        relay.effectivePingMs!! < 180 -> tokens.warning
        else -> tokens.negative
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = isSelected,
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = 1.4.dp,
                        color = tokens.accent.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(22.dp),
                    )
                } else {
                    Modifier
                },
            )
            .testTag("relay_row_${relay.ip}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Country flag tile
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) tokens.pillActive else tokens.baseColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = flagEmoji,
                    fontSize = 22.sp,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Main relay info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = relay.countryLong.ifBlank { relay.countryShort },
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                Text(
                    text = "${relay.ip} • ${relay.protocol}:${relay.port}",
                    style = MonoMetricStyle.copy(fontSize = 11.sp),
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SignalBars(pingMs = relay.effectivePingMs)
                    Text(
                        text = when {
                            relay.isReachable == false -> "No reply"
                            relay.effectivePingMs != null -> "${relay.effectivePingMs} ms"
                            else -> "—"
                        },
                        style = MonoMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = pingColor,
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                    )
                    Text(
                        text = speedText,
                        style = MonoMetricStyle.copy(fontSize = 11.sp),
                        color = tokens.textSecondary,
                    )
                }
            }

            // Secondary inspect trigger + favorite star
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("fav_button_${relay.ip}"),
                ) {
                    Icon(
                        imageVector = if (relay.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = if (relay.isFavorite) tokens.warning else tokens.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onInspect)
                        .testTag("details_button_${relay.ip}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Details",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accent,
                    )
                }
            }
        }
    }
}

private fun ServerSort.shortLabel(): String = when (this) {
    ServerSort.SCORE -> "Score"
    ServerSort.PING -> "Ping"
    ServerSort.SPEED -> "Speed"
    ServerSort.COUNTRY -> "A–Z"
}
