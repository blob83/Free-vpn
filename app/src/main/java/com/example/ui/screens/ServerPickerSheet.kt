package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerPickerSheet(
    uiState: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectCountry: (String?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onCycleSort: () -> Unit,
    onPickRelay: (VpnRelay) -> Unit,
    onToggleFavorite: (VpnRelay) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .heightIn(max = 580.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Choose Server",
                            style = MaterialTheme.typography.headlineSmall,
                            color = tokens.textPrimary,
                        )
                        Text(
                            text = "${uiState.filteredRelays.size} relays • ${uiState.sortOrder.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("picker_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = tokens.textSecondary,
                        )
                    }
                }

                // Compact glass search box
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(tokens.cardTop)
                        .border(1.dp, tokens.borderBright.copy(alpha = if (tokens.isDark) 0.32f else 0.9f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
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
                                .testTag("picker_search_input"),
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            LazyRow(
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
                    )
                }
                item {
                    LiquidGlassPill(
                        text = when (uiState.sortOrder) {
                            ServerSort.SCORE -> "Score"
                            ServerSort.PING -> "Ping"
                            ServerSort.SPEED -> "Speed"
                            ServerSort.COUNTRY -> "A–Z"
                        },
                        icon = Icons.Rounded.Sort,
                        active = uiState.sortOrder != ServerSort.SCORE,
                        onClick = onCycleSort,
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.filteredRelays.isEmpty()) {
                    item {
                        Text(
                            text = if (uiState.favoritesOnly) {
                                stringResource(R.string.label_empty_favorites)
                            } else {
                                stringResource(R.string.label_empty_servers)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(uiState.filteredRelays, key = { it.ip }) { relay ->
                        val isSelected = relay.ip == uiState.selectedRelay?.ip
                        LiquidGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            elevated = isSelected,
                            onClick = { onPickRelay(relay) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.2.dp, tokens.accent.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("picker_relay_${relay.ip}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = OvpnParser.countryCodeToFlag(relay.countryShort),
                                    fontSize = 22.sp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SignalBars(pingMs = relay.effectivePingMs)
                                        Text(
                                            text = relay.effectivePingMs?.let { "$it ms" } ?: "—",
                                            style = MonoMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                            color = tokens.textSecondary,
                                        )
                                        Text(
                                            text = "• ${OvpnParser.formatSpeed(relay.speedBps)} • ${relay.protocol}",
                                            style = MonoMetricStyle.copy(fontSize = 11.sp),
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(onClick = { onToggleFavorite(relay) }) {
                                    Icon(
                                        imageVector = if (relay.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = stringResource(R.string.action_favorite),
                                        tint = if (relay.isFavorite) tokens.warning else tokens.textSecondary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
