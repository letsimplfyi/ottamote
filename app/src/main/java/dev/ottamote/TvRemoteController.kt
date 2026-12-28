package dev.ottamote

import android.content.Context
import dev.ottamote.protocol.AndroidTvProtocol
import dev.ottamote.protocol.ClientIdentityStore
import dev.ottamote.protocol.DiscoveredTv
import dev.ottamote.protocol.KeyHoldTracker
import dev.ottamote.protocol.PairedTv
import dev.ottamote.protocol.PairingClient
import dev.ottamote.protocol.PairingSession
import dev.ottamote.protocol.RemoteClient
import dev.ottamote.protocol.TvDiscovery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicBoolean

internal data class PairedTvUi(
    val fingerprint: String,
    val name: String,
    val hosts: Set<String>,
    val lastConnectedAt: Long,
)

internal data class RemoteUiState(
    val stage: Stage = Stage.SCANNING,
    val host: String = "",
    val tvName: String = "",
    val status: String = "Looking for TVs on your Wi‑Fi…",
    val isError: Boolean = false,
    val discovered: List<DiscoveredTv> = emptyList(),
    val paired: List<PairedTvUi> = emptyList(),
    val heldKey: String? = null,
) {
    enum class Stage { SCANNING, IDLE, PAIRING, ENTER_CODE, CONNECTING, CONNECTED }
}

internal class TvRemoteController(
    context: Context,
    private val settings: SettingsStore,
) : Closeable {
    private val appContext = context.applicationContext
    private val identityStore = ClientIdentityStore(appContext)
    private val pairingClient: PairingClient
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val discovery = TvDiscovery(appContext)
    private val holdTracker = KeyHoldTracker(::sendKey)

    private val _state = MutableStateFlow(RemoteUiState())
    val state = _state.asStateFlow()

    private var remote: RemoteClient? = null
    private var pairing: PairingSession? = null
    private var pairingHost: String = ""
    private var pairingName: String = "Android TV"
    private var autoJob: Job? = null
    private var discoveredJob: Job? = null
    private var pruneJob: Job? = null
    private var started = false
    private var autoConnectDelayMs = AUTO_CONNECT_DELAY_MS

    init {
        pairingClient = PairingClient(identityStore.loadOrCreate(), identityStore)
        discoveredJob = scope.launch {
            discovery.devices.collect { devices ->
                val list = devices.values.sortedWith(
                    compareBy<DiscoveredTv>({ it.name.equals("Android TV", ignoreCase = true) }, { it.name }),
                )
                _state.value = _state.value.copy(discovered = list)
            }
        }
        pruneJob = scope.launch {
            while (true) {
                delay(PRUNE_INTERVAL_MS)
                val known = identityStore.pairedTvs()
                val active = buildSet {
                    known.forEach { addAll(it.hosts) }
                    addAll(discovery.devices.value.keys)
                }
                discovery.prune(active)
                if (discovery.devices.value.isEmpty() &&
                    _state.value.stage !in setOf(RemoteUiState.Stage.ENTER_CODE, RemoteUiState.Stage.CONNECTED)
                ) discovery.restart()
                refreshPaired()
                if (_state.value.stage !in setOf(RemoteUiState.Stage.CONNECTED, RemoteUiState.Stage.ENTER_CODE)) {
                    scheduleAutoConnect()
                }
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        discovery.start()
        refreshPaired()
        scheduleAutoConnect()
    }

    fun rescan() {
        discovery.restart()
        refreshPaired()
        scheduleAutoConnect()
    }

    fun setAutoConnect(enabled: Boolean) {
        settings.setAutoConnect(enabled)
        if (enabled) scheduleAutoConnect() else autoJob?.cancel()
    }

    fun pairDirect(host: String) {
        val clean = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/').trim()
        if (clean.isBlank()) {
            _state.value = _state.value.copy(status = "Select a TV from the list, or enter its address.", isError = true)
            return
        }
        beginPairing(DiscoveredTv(clean, clean))
    }

    fun pairDiscovered(tv: DiscoveredTv) = beginPairing(tv)

    fun submitCode(code: String) {
        val session = pairing ?: return
        val clean = code.trim()
        if (!clean.matches(Regex("[0-9a-fA-F]{6}"))) {
            _state.value = _state.value.copy(isError = true, status = "Enter the 6-character code shown on your TV.")
            return
        }
        val name = pairingName.ifBlank { "Android TV" }
        autoJob?.cancel()
        _state.value = _state.value.copy(stage = RemoteUiState.Stage.CONNECTING, status = "Finishing setup for $name…", isError = false)
        scope.launch {
            val result = runCatching { session.finish(clean, name) }
            if (result.isSuccess) {
                val tv = result.getOrThrow()
                pairing = null
                refreshPaired()
                connect(tv.certificate, tv.name, tv.hosts.firstOrNull() ?: pairingHost)
            } else {
                _state.value = _state.value.copy(
                    stage = RemoteUiState.Stage.ENTER_CODE,
                    status = result.exceptionOrNull()?.message ?: "That code was not accepted. Try again.",
                    isError = true,
                )
            }
        }
    }

    fun cancelPairing() {
        runCatching { pairing?.close() }
        pairing = null
        _state.value = _state.value.copy(stage = RemoteUiState.Stage.IDLE, status = "Choose a TV to get started.", isError = false)
        scheduleAutoConnect()
    }

    fun connectToPaired(fingerprint: String) {
        val tv = identityStore.pairedTvs().firstOrNull { it.fingerprint == fingerprint } ?: return
        autoJob?.cancel()
        connect(tv.certificate, tv.name, tv.hosts.firstOrNull() ?: "")
    }

    fun forgetTv(fingerprint: String) {
        identityStore.forgetTv(fingerprint)
        if (remote?.isFor(fingerprint) == true) disconnect()
        refreshPaired()
        scheduleAutoConnect()
    }

    fun forgetAll() {
        identityStore.forgetAll()
        disconnect()
        refreshPaired()
        scheduleAutoConnect()
    }

    fun disconnect() {
        autoJob?.cancel()
        runCatching { remote?.close() }
        remote = null
        holdTracker.releaseAll()
        _state.value = _state.value.copy(
            stage = RemoteUiState.Stage.IDLE,
            host = "",
            tvName = "",
            heldKey = null,
            status = "Choose a TV to connect.",
            isError = false,
        )
        scheduleAutoConnect()
    }

    fun press(keyCode: Int) {
        holdTracker.down(keyCode)
    }

    fun release(keyCode: Int) {
        holdTracker.up(keyCode)
    }

    private fun sendKey(keyCode: Int, direction: Int): Boolean {
        val client = remote ?: return false
        return runCatching { client.sendKey(keyCode, direction) }.getOrDefault(false)
    }

    private fun beginPairing(tv: DiscoveredTv) {
        autoJob?.cancel()
        _state.value = _state.value.copy(
            stage = RemoteUiState.Stage.PAIRING,
            status = "Connecting to ${tv.label}…",
            isError = false,
        )
        scope.launch {
            val result = runCatching { pairingClient.begin(tv.host) }
            if (result.isSuccess) {
                pairing = result.getOrThrow()
                pairingHost = tv.host
                pairingName = tv.label
                _state.value = _state.value.copy(
                    stage = RemoteUiState.Stage.ENTER_CODE,
                    status = "Enter the code shown on ${tv.label}",
                    isError = false,
                )
            } else {
                _state.value = _state.value.copy(
                    stage = RemoteUiState.Stage.IDLE,
                    status = friendlyError(result.exceptionOrNull(), "Could not reach ${tv.label}. Make sure it is on and on the same Wi‑Fi."),
                    isError = true,
                )
                scheduleAutoConnect()
            }
        }
    }

    private fun connect(certificate: X509Certificate, name: String, preferredHost: String) {
        val fingerprint = identityStore.fingerprint(certificate)
        val candidates = buildList {
            add(preferredHost)
            identityStore.pairedTvs().firstOrNull { it.fingerprint == fingerprint }?.hosts?.forEach { add(it) }
            discovery.devices.value.values
                .filter { tv -> identityStore.pairedTv(tv.host)?.fingerprint == fingerprint }
                .forEach { add(it.host) }
        }.filter { it.isNotBlank() }.distinct()

        if (candidates.isEmpty()) {
            _state.value = _state.value.copy(
                stage = RemoteUiState.Stage.IDLE,
                status = "Could not find $name on this network. It will connect automatically when it appears.",
                isError = true,
            )
            return
        }
        _state.value = _state.value.copy(
            stage = RemoteUiState.Stage.CONNECTING,
            tvName = name,
            status = "Connecting to $name…",
            isError = false,
        )
        scope.launch {
            var lastError: Throwable? = null
            for (host in candidates) {
                val attemptOk = AtomicBoolean(true)
                val client = RemoteClient(host, identityStore.loadOrCreate(), certificate) { ready, error ->
                    if (ready) {
                        val tv = identityStore.savePairedTv(name, host, certificate)
                        autoConnectDelayMs = AUTO_CONNECT_DELAY_MS
                        refreshPaired()
                        holdTracker.releaseAll()
                        _state.value = _state.value.copy(
                            stage = RemoteUiState.Stage.CONNECTED,
                            host = host,
                            tvName = tv.name,
                            status = "Connected to ${tv.name}",
                            isError = false,
                            heldKey = null,
                        )
                    } else if (_state.value.stage == RemoteUiState.Stage.CONNECTED && _state.value.host == host) {
                        disconnect()
                    } else {
                        attemptOk.set(false)
                        _state.value = _state.value.copy(
                            stage = RemoteUiState.Stage.IDLE,
                            status = friendlyError(error?.let(::Exception), "Lost connection to $name."),
                            isError = true,
                        )
                        scheduleAutoConnect()
                    }
                }
                val result = runCatching { withContext(Dispatchers.IO) { client.connect() } }
                if (result.isSuccess && attemptOk.get()) {
                    remote = client
                    return@launch
                }
                lastError = result.exceptionOrNull()
                attemptOk.set(false)
                runCatching { client.close() }
            }
            autoConnectDelayMs = (autoConnectDelayMs * 2).coerceAtMost(10_000L)
            _state.value = _state.value.copy(
                stage = RemoteUiState.Stage.IDLE,
                status = friendlyError(lastError, "Could not reach $name on this network."),
                isError = true,
            )
            scheduleAutoConnect()
        }
    }

    private fun scheduleAutoConnect() {
        autoJob?.cancel()
        if (!settings.state.value.autoConnect) return
        val delayMs = autoConnectDelayMs
        autoJob = scope.launch {
            delay(delayMs)
            if (_state.value.stage !in setOf(RemoteUiState.Stage.IDLE, RemoteUiState.Stage.SCANNING)) return@launch
            if (remote != null || pairing != null) return@launch
            val paired = identityStore.pairedTvs()
            if (paired.isEmpty()) return@launch
            val discovered = discovery.devices.value.values.toList()
            val candidates = mutableListOf<Pair<PairedTv, String>>()
            for (tv in discovered) {
                val exact = paired.firstOrNull { tv.host in it.hosts }
                if (exact != null) candidates += exact to tv.host
                else paired.forEach { candidates += it to tv.host }
            }
            val remembered = paired.flatMap { tv -> tv.hosts.map { tv to it } }.distinctBy { it.second }
            for (candidate in remembered) {
                if (candidates.any { it.second == candidate.second }) continue
                if (withContext(Dispatchers.IO) { hostReachable(candidate.second) }) candidates += candidate
            }
            val chosen = candidates.firstOrNull() ?: return@launch
            connect(chosen.first.certificate, chosen.first.name, chosen.second)
        }
    }

    private fun hostReachable(host: String): Boolean {
        for (port in listOf(AndroidTvProtocol.REMOTE_PORT, AndroidTvProtocol.PAIRING_PORT)) {
            runCatching { java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, port), 300) } }
                .onSuccess { return true }
        }
        return false
    }

    private fun refreshPaired() {
        _state.value = _state.value.copy(
            paired = identityStore.pairedTvs().map {
                PairedTvUi(it.fingerprint, it.name, it.hosts, it.lastConnectedAt)
            },
        )
    }

    private fun RemoteClient.isFor(fingerprint: String): Boolean =
        identityStore.fingerprint(peerCertificate) == fingerprint

    override fun close() {
        autoJob?.cancel()
        discoveredJob?.cancel()
        pruneJob?.cancel()
        runCatching { remote?.close() }
        runCatching { pairing?.close() }
        discovery.close()
        scope.cancel()
    }

    companion object {
        private const val AUTO_CONNECT_DELAY_MS = 900L
        private const val PRUNE_INTERVAL_MS = 8_000L
    }

    private fun friendlyError(error: Throwable?, fallback: String): String = when {
        error == null -> fallback
        error.message?.contains("certificate changed", true) == true ->
            "This TV changed its pairing. Select it and pair again."
        error.message?.contains("failed to connect", true) == true ||
            error.message?.contains("EHOSTUNREACH", true) == true ||
            error.message?.contains("ENETUNREACH", true) == true ||
            error.message?.contains("No route to host", true) == true ->
                "$fallback Check that your phone and TV are on the same Wi‑Fi."
        else -> error.message ?: fallback
    }
}
