package com.example.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VpnGateRepository
import com.example.data.local.AppPreferences
import com.example.data.model.ProbeUiState
import com.example.data.model.ProtocolFilter
import com.example.data.model.ServerSort
import com.example.data.model.ThemeMode
import com.example.data.model.TunnelUiState
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnExporter
import com.example.data.vpn.InAppVpnController
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class MainUiState(
    val relays: List<VpnRelay> = emptyList(),
    val filteredRelays: List<VpnRelay> = emptyList(),
    val availableCountries: List<Pair<String, String>> = emptyList(),
    val selectedRelay: VpnRelay? = null,
    val inspectedRelay: VpnRelay? = null,
    val preferences: AppPreferences = AppPreferences(),
    val searchQuery: String = "",
    val selectedCountryCode: String? = null,
    val favoritesOnly: Boolean = false,
    val sortOrder: ServerSort = ServerSort.SCORE,
    val isRefreshing: Boolean = false,
    val isBatchProbing: Boolean = false,
    val errorMessage: String? = null,
    val probeState: ProbeUiState = ProbeUiState.Idle,
    val tunnelState: TunnelUiState = TunnelUiState.Disconnected,
    val tunnelLogs: List<String> = emptyList(),
    val installedOpenVpnPackage: String? = null,
)

class GlassGateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VpnGateRepository.create(application)
    private val vpnController = InAppVpnController(application)

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCountry = MutableStateFlow<String?>(null)
    private val _favoritesOnly = MutableStateFlow(false)
    private val _sortOrder = MutableStateFlow(ServerSort.SCORE)
    private val _isRefreshing = MutableStateFlow(false)
    private val _isBatchProbing = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _probeState = MutableStateFlow<ProbeUiState>(ProbeUiState.Idle)
    private val _inspectedIp = MutableStateFlow<String?>(null)
    private val _openVpnPackage = MutableStateFlow<String?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private data class FilterTuple(
        val query: String,
        val country: String?,
        val favOnly: Boolean,
        val sort: ServerSort,
    )

    private data class StatusTuple(
        val refreshing: Boolean,
        val batchProbing: Boolean,
        val error: String?,
        val probe: ProbeUiState,
        val inspectedIp: String?,
        val openVpnPkg: String?,
        val tunnel: TunnelUiState,
        val tunnelLogs: List<String>,
    )

    private val filterFlow = combine(
        _searchQuery,
        _selectedCountry,
        _favoritesOnly,
        _sortOrder,
    ) { query, country, favOnly, sort ->
        FilterTuple(query, country, favOnly, sort)
    }

    private val statusFlow = combine(
        combine(_isRefreshing, _isBatchProbing, _errorMessage, _probeState, _inspectedIp) { refreshing, batchProbing, error, probe, inspectedIp ->
            StatusTuple(refreshing, batchProbing, error, probe, inspectedIp, null, TunnelUiState.Disconnected, emptyList())
        },
        _openVpnPackage,
        vpnController.tunnelState,
        vpnController.tunnelLogs,
    ) { tuple, openVpnPkg, tunnel, logs ->
        tuple.copy(openVpnPkg = openVpnPkg, tunnel = tunnel, tunnelLogs = logs)
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.relaysFlow,
        repository.preferencesFlow,
        filterFlow,
        statusFlow,
    ) { relays, prefs, filter, status ->
        val countries = relays
            .map { it.countryShort to it.countryLong }
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first }
            .sortedBy { it.second }

        val q = filter.query.trim().lowercase()
        val filtered = relays.filter { relay ->
            val protoMatch = when (prefs.preferredProtocol) {
                ProtocolFilter.ALL -> true
                ProtocolFilter.UDP -> relay.protocol.equals("UDP", ignoreCase = true)
                ProtocolFilter.TCP -> relay.protocol.equals("TCP", ignoreCase = true)
            }
            val countryMatch = filter.country == null || relay.countryShort.equals(filter.country, true)
            val favMatch = !filter.favOnly || relay.isFavorite
            val searchMatch = q.isEmpty() ||
                relay.countryLong.lowercase().contains(q) ||
                relay.countryShort.lowercase().contains(q) ||
                relay.ip.contains(q) ||
                relay.operator.lowercase().contains(q) ||
                relay.hostName.lowercase().contains(q)
            protoMatch && countryMatch && favMatch && searchMatch
        }

        val sorted = when (filter.sort) {
            ServerSort.SCORE -> filtered.sortedWith(
                compareByDescending<VpnRelay> { it.isFavorite }.thenByDescending { it.score },
            )
            ServerSort.PING -> filtered.sortedWith(
                compareBy<VpnRelay> { it.effectivePingMs ?: Int.MAX_VALUE }.thenByDescending { it.score },
            )
            ServerSort.SPEED -> filtered.sortedWith(
                compareByDescending<VpnRelay> { it.speedBps }.thenByDescending { it.score },
            )
            ServerSort.COUNTRY -> filtered.sortedWith(
                compareBy<VpnRelay> { it.countryLong }.thenByDescending { it.score },
            )
        }

        val selected = relays.firstOrNull { it.ip == prefs.selectedRelayIp }
            ?: sorted.firstOrNull()
            ?: relays.firstOrNull()

        val inspected = status.inspectedIp?.let { targetIp ->
            relays.firstOrNull { it.ip == targetIp }
        }

        MainUiState(
            relays = relays,
            filteredRelays = sorted,
            availableCountries = countries,
            selectedRelay = selected,
            inspectedRelay = inspected,
            preferences = prefs,
            searchQuery = filter.query,
            selectedCountryCode = filter.country,
            favoritesOnly = filter.favOnly,
            sortOrder = filter.sort,
            isRefreshing = status.refreshing,
            isBatchProbing = status.batchProbing,
            errorMessage = status.error,
            probeState = status.probe,
            tunnelState = status.tunnel,
            tunnelLogs = status.tunnelLogs,
            installedOpenVpnPackage = status.openVpnPkg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(isRefreshing = true),
    )

    init {
        refreshOpenVpnDetection(application)
        viewModelScope.launch {
            val cachedCount = repository.getCachedCount()
            refreshFeed(silentIfCached = cachedCount > 0)
        }
    }

    fun refreshOpenVpnDetection(context: Context = getApplication()) {
        _openVpnPackage.value = OvpnExporter.detectInstalledOpenVpnApp(context)
    }

    fun refreshFeed(silentIfCached: Boolean = false) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _errorMessage.value = null
            val result = repository.refreshFeed()
            result.onSuccess { count ->
                if (!silentIfCached) {
                    _messages.tryEmit("Synced $count live VPNGate relays")
                }
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to reach VPNGate API"
            }
            _isRefreshing.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCountry(code: String?) {
        _selectedCountry.value = if (_selectedCountry.value == code) null else code
    }

    fun toggleFavoritesOnly() {
        _favoritesOnly.value = !_favoritesOnly.value
    }

    fun setSortOrder(sort: ServerSort) {
        _sortOrder.value = sort
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setPreferredProtocol(protocol: ProtocolFilter) {
        viewModelScope.launch { repository.setPreferredProtocol(protocol) }
    }

    fun selectRelay(relay: VpnRelay) {
        viewModelScope.launch {
            repository.selectRelay(relay.ip)
            _probeState.value = ProbeUiState.Idle
        }
    }

    fun toggleFavorite(relay: VpnRelay) {
        viewModelScope.launch {
            repository.toggleFavorite(relay)
        }
    }

    fun inspectRelay(relay: VpnRelay?) {
        _inspectedIp.value = relay?.ip
    }

    fun probeSelectedRelay() {
        val relay = uiState.value.selectedRelay ?: return
        probeRelay(relay)
    }

    fun probeRelay(relay: VpnRelay) {
        if (_probeState.value is ProbeUiState.Probing) return
        viewModelScope.launch {
            _probeState.value = ProbeUiState.Probing(relay.ip)
            val result = repository.probeRelay(relay)
            _probeState.value = if (result.reachable && result.rttMs != null) {
                val note = if (result.isTcpFallback) {
                    "Host responded via TCP:${result.probedPort} (${relay.protocol} profile ready)"
                } else {
                    "OpenVPN ${relay.protocol}:${result.probedPort} accepted TCP handshake"
                }
                ProbeUiState.Reachable(relay.ip, result.rttMs, note)
            } else {
                ProbeUiState.Unreachable(
                    relay.ip,
                    "No TCP reply on port ${result.probedPort}. Try another relay.",
                )
            }
        }
    }

    fun pickAndProbeFastest() {
        val pool = uiState.value.filteredRelays.ifEmpty { uiState.value.relays }.take(10)
        if (pool.isEmpty() || _isBatchProbing.value) return
        viewModelScope.launch {
            _isBatchProbing.value = true
            val results = repository.probeTopRelays(pool)
            val best = results
                .filter { it.reachable && it.rttMs != null }
                .minByOrNull { it.rttMs ?: Int.MAX_VALUE }
            if (best != null && best.rttMs != null) {
                repository.selectRelay(best.ip)
                val relay = pool.firstOrNull { it.ip == best.ip }
                val country = relay?.countryLong ?: best.ip
                _probeState.value = ProbeUiState.Reachable(
                    ip = best.ip,
                    rttMs = best.rttMs,
                    note = "Fastest verified relay: $country",
                )
                _messages.tryEmit("Selected fastest: $country (${best.rttMs} ms)")
            } else {
                _messages.tryEmit("No top relays responded — try refreshing feed")
            }
            _isBatchProbing.value = false
        }
    }

    fun probeTopBatch() {
        val pool = uiState.value.filteredRelays.ifEmpty { uiState.value.relays }.take(10)
        if (pool.isEmpty() || _isBatchProbing.value) return
        viewModelScope.launch {
            _isBatchProbing.value = true
            val results = repository.probeTopRelays(pool)
            val reachableCount = results.count { it.reachable }
            _messages.tryEmit("$reachableCount of ${results.size} relays reachable")
            _isBatchProbing.value = false
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            _probeState.value = ProbeUiState.Idle
            _messages.tryEmit("Cached relays cleared")
        }
    }

    fun prepareVpnConsent(context: Context) = vpnController.prepareConsentIntent(context)

    fun connectRelay(relay: VpnRelay) {
        viewModelScope.launch {
            repository.selectRelay(relay.ip)
            val result = vpnController.connect(relay)
            result.onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to start OpenVPN tunnel")
            }
        }
    }

    fun disconnectTunnel() {
        viewModelScope.launch {
            vpnController.disconnect()
        }
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    override fun onCleared() {
        vpnController.close()
        super.onCleared()
    }
}
