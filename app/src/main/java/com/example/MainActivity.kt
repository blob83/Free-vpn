package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ServerSort
import com.example.data.model.TunnelUiState
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnExporter
import com.example.ui.GlassGateViewModel
import com.example.ui.components.FloatingGlassNavBar
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassNavRail
import com.example.ui.components.GlassTab
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RelayInspectorSheet
import com.example.ui.screens.ServerPickerSheet
import com.example.ui.screens.ServersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.GlassGateTheme
import com.example.ui.theme.LocalGlassTokens

class MainActivity : ComponentActivity() {

    private val viewModel: GlassGateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            GlassGateTheme(themeMode = uiState.preferences.themeMode) {
                GlassGateApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshOpenVpnDetection(this)
    }
}

@Composable
private fun GlassGateApp(viewModel: GlassGateViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(GlassTab.HOME) }
    var showServerPicker by rememberSaveable { mutableStateOf(false) }
    var pendingSaveRelay by remember { mutableStateOf<VpnRelay?>(null) }
    var pendingConnectRelay by remember { mutableStateOf<VpnRelay?>(null) }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val relay = pendingConnectRelay
        pendingConnectRelay = null
        if (result.resultCode == Activity.RESULT_OK && relay != null) {
            viewModel.connectRelay(relay)
        } else if (result.resultCode != Activity.RESULT_OK) {
            viewModel.emitMessage("VPN permission is required to connect")
        }
    }

    val startInAppConnect: (VpnRelay) -> Unit = { relay ->
        val consentIntent = viewModel.prepareVpnConsent(context)
        if (consentIntent != null) {
            pendingConnectRelay = relay
            vpnConsentLauncher.launch(consentIntent)
        } else {
            pendingConnectRelay = null
            viewModel.connectRelay(relay)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        val relay = pendingConnectRelay
        if (relay != null) {
            startInAppConnect(relay)
        }
    }

    val requestConnectWithPermissions: (VpnRelay) -> Unit = { relay ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingConnectRelay = relay
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startInAppConnect(relay)
        }
    }

    val saveOvpnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-openvpn-profile"),
    ) { uri ->
        val relay = pendingSaveRelay
        pendingSaveRelay = null
        if (uri != null && relay != null) {
            val ok = OvpnExporter.writeProfileToUri(context, relay, uri)
            viewModel.emitMessage(
                if (ok) "Saved ${relay.safeFileName}" else "Could not save profile",
            )
        }
    }

    val startSaveOvpn: (VpnRelay) -> Unit = { relay ->
        pendingSaveRelay = relay
        saveOvpnLauncher.launch(relay.safeFileName)
    }

    val launchRelayInOpenVpn: (VpnRelay) -> Unit = { relay ->
        val launched = OvpnExporter.launchInOpenVpnClient(context, relay)
        if (!launched) {
            viewModel.inspectRelay(relay)
            viewModel.emitMessage("Install OpenVPN Connect or save the .ovpn profile")
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back button returns from secondary tabs to Home
    BackHandler(enabled = currentTab != GlassTab.HOME) {
        currentTab = GlassTab.HOME
    }

    GlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp
            val bottomPadding = if (useNavRail) {
                PaddingValues(bottom = 28.dp)
            } else {
                PaddingValues(bottom = 104.dp)
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    GlassNavRail(
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it },
                        modifier = Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(durationMillis = 220),
                        label = "tab_crossfade",
                    ) { tab ->
                        when (tab) {
                            GlassTab.HOME -> HomeScreen(
                                uiState = uiState,
                                onRefresh = { viewModel.refreshFeed() },
                                onOrbClick = { relay ->
                                    when (uiState.tunnelState) {
                                        is TunnelUiState.Connected,
                                        is TunnelUiState.Connecting,
                                        -> viewModel.disconnectTunnel()
                                        else -> requestConnectWithPermissions(relay)
                                    }
                                },
                                onPickFastest = { viewModel.pickAndProbeFastest() },
                                onChooseServer = { showServerPicker = true },
                                onOpenServers = { currentTab = GlassTab.SERVERS },
                                onInspectRelay = { viewModel.inspectRelay(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onExportOvpn = startSaveOvpn,
                                onShareOvpn = { relay ->
                                    if (!OvpnExporter.shareProfile(context, relay)) {
                                        viewModel.emitMessage("Could not share profile")
                                    }
                                },
                                contentBottomPadding = bottomPadding,
                            )

                            GlassTab.SERVERS -> ServersScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::updateSearchQuery,
                                onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                                onSelectCountry = viewModel::selectCountry,
                                onCycleSort = {
                                    val entries = ServerSort.entries
                                    val next = entries[(entries.indexOf(uiState.sortOrder) + 1) % entries.size]
                                    viewModel.setSortOrder(next)
                                },
                                onProbeTopBatch = viewModel::probeTopBatch,
                                onRefresh = { viewModel.refreshFeed() },
                                onSelectRelay = { relay ->
                                    viewModel.selectRelay(relay)
                                    currentTab = GlassTab.HOME
                                },
                                onInspectRelay = { viewModel.inspectRelay(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                contentBottomPadding = bottomPadding,
                            )

                            GlassTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetProtocol = viewModel::setPreferredProtocol,
                                onRefresh = { viewModel.refreshFeed() },
                                onClearCache = viewModel::clearCache,
                                contentBottomPadding = bottomPadding,
                            )
                        }
                    }

                    // Snackbar floating cleanly above nav bar
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                bottom = if (useNavRail) 20.dp else 88.dp,
                            ),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(18.dp),
                            containerColor = tokens.navBg,
                            contentColor = tokens.textPrimary,
                        )
                    }

                    if (!useNavRail) {
                        FloatingGlassNavBar(
                            currentTab = currentTab,
                            onTabSelected = { currentTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }

    if (showServerPicker) {
        ServerPickerSheet(
            uiState = uiState,
            onSearchChange = viewModel::updateSearchQuery,
            onSelectCountry = viewModel::selectCountry,
            onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
            onCycleSort = {
                val entries = ServerSort.entries
                val next = entries[(entries.indexOf(uiState.sortOrder) + 1) % entries.size]
                viewModel.setSortOrder(next)
            },
            onPickRelay = { relay ->
                viewModel.selectRelay(relay)
                showServerPicker = false
                viewModel.emitMessage("Selected ${relay.countryLong} (${relay.ip})")
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onDismiss = { showServerPicker = false },
        )
    }

    val inspected = uiState.inspectedRelay
    if (inspected != null) {
        RelayInspectorSheet(
            relay = inspected,
            probeState = uiState.probeState,
            openVpnDetected = uiState.installedOpenVpnPackage != null,
            onDismiss = { viewModel.inspectRelay(null) },
            onUseAndClose = { relay ->
                viewModel.inspectRelay(null)
                currentTab = GlassTab.HOME
                requestConnectWithPermissions(relay)
            },
            onProbe = viewModel::probeRelay,
            onToggleFavorite = viewModel::toggleFavorite,
            onLaunchOpenVpn = { relay ->
                viewModel.inspectRelay(null)
                currentTab = GlassTab.HOME
                requestConnectWithPermissions(relay)
            },
            onSaveOvpn = startSaveOvpn,
            onShareOvpn = { relay ->
                if (!OvpnExporter.shareProfile(context, relay)) {
                    viewModel.emitMessage("Could not share profile")
                }
            },
            onCopyOvpn = { relay ->
                val ok = OvpnExporter.copyProfileToClipboard(context, relay)
                viewModel.emitMessage(if (ok) "Profile copied to clipboard" else "Could not copy profile")
            },
        )
    }
}
