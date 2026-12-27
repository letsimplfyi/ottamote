package dev.ottamote

import android.content.Context
import dev.ottamote.protocol.AndroidTvProtocol
import dev.ottamote.protocol.ClientIdentity
import dev.ottamote.protocol.ClientIdentityStore
import dev.ottamote.protocol.KeyHoldTracker
import dev.ottamote.protocol.PairingClient
import dev.ottamote.protocol.PairingSession
import dev.ottamote.protocol.RemoteClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.Closeable

internal data class RemoteUiState(
    val stage: Stage = Stage.IDLE,
    val host: String = "",
    val status: String = "Enter your TV's IP address to pair.",
    val isError: Boolean = false,
) {
    enum class Stage { IDLE, PAIRING, ENTER_CODE, CONNECTING, CONNECTED }
}

internal class TvRemoteController(context: Context) : Closeable {
    private val identityStore = ClientIdentityStore(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(RemoteUiState())
    val state = _state.asStateFlow()

    private var identity: ClientIdentity? = null
    private var pairingSession: PairingSession? = null
    private var remoteClient: RemoteClient? = null
    private val heldKeys = KeyHoldTracker { key, direction -> remoteClient?.sendKey(key, direction) == true }

    suspend fun load(host: String) {
        identity = withContext(Dispatchers.IO) { identityStore.loadOrCreate() }
        if (identityStore.pairedTv(host) != null) connectPairedTv(host)
    }

    private suspend fun requireIdentity(): ClientIdentity = identity
        ?: withContext(Dispatchers.IO) { identityStore.loadOrCreate() }.also { identity = it }

    suspend fun beginPairing(host: String) {
        if (host.isBlank()) {
            _state.value = RemoteUiState(status = "Enter your TV's IP address first.", isError = true)
            return
        }
        disconnect()
        _state.value = RemoteUiState(RemoteUiState.Stage.PAIRING, host, "Connecting to TV…")
        try {
            pairingSession = PairingClient(requireIdentity(), identityStore).begin(host)
            _state.value = RemoteUiState(
                RemoteUiState.Stage.ENTER_CODE,
                host,
                "Enter the six-character code shown on the TV.",
            )
        } catch (error: Exception) {
            pairingSession?.close()
            pairingSession = null
            _state.value = RemoteUiState(
                RemoteUiState.Stage.IDLE,
                host,
                error.message ?: "Could not start pairing",
                isError = true,
            )
        }
    }

    suspend fun finishPairing(code: String) {
        val session = pairingSession ?: run {
            _state.value = _state.value.copy(status = "Start pairing first.", isError = true)
            return
        }
        val host = _state.value.host
        _state.value = _state.value.copy(stage = RemoteUiState.Stage.PAIRING, status = "Checking code…", isError = false)
        try {
            session.finish(code)
            pairingSession = null
            connectPairedTv(host)
        } catch (error: Exception) {
            pairingSession = null
            _state.value = RemoteUiState(
                RemoteUiState.Stage.IDLE,
                host,
                error.message ?: "Pairing failed",
                isError = true,
            )
        }
    }

    suspend fun connectPairedTv(host: String) {
        if (host.isBlank()) {
            _state.value = RemoteUiState(status = "Enter your TV's IP address first.", isError = true)
            return
        }
        disconnect()
        val clientIdentity = requireIdentity()
        val peerCertificate = identityStore.pairedTv(host)
        if (peerCertificate == null) {
            _state.value = RemoteUiState(
                RemoteUiState.Stage.IDLE,
                host,
                "No pairing found for $host. Tap Pair TV to add it.",
            )
            return
        }
        _state.value = RemoteUiState(RemoteUiState.Stage.CONNECTING, host, "Connecting to TV…")
        try {
            val client = RemoteClient(host, clientIdentity, peerCertificate) { ready, error ->
                scope.launch {
                    if (ready) {
                        _state.value = RemoteUiState(RemoteUiState.Stage.CONNECTED, host, "Connected to $host")
                    } else if (_state.value.stage != RemoteUiState.Stage.IDLE) {
                        _state.value = RemoteUiState(
                            RemoteUiState.Stage.IDLE,
                            host,
                            error?.let { "Connection lost: $it. Tap Reconnect." }
                                ?: "TV closed the remote connection. Tap Reconnect.",
                            isError = true,
                        )
                    }
                }
            }
            remoteClient = client
            client.connect()
        } catch (error: Exception) {
            remoteClient?.close()
            remoteClient = null
            _state.value = RemoteUiState(
                RemoteUiState.Stage.IDLE,
                host,
                "Could not reach $host: ${error.message ?: "connection failed"}. Tap Reconnect when the TV is on.",
                isError = true,
            )
        }
    }

    fun pressKey(keyCode: Int) = heldKeys.down(keyCode)

    fun releaseKey(keyCode: Int) = heldKeys.up(keyCode)

    fun tapKey(keyCode: Int): Boolean = remoteClient?.sendKey(keyCode, AndroidTvProtocol.SHORT) == true

    fun disconnect() {
        heldKeys.releaseAll()
        pairingSession?.close()
        pairingSession = null
        remoteClient?.close()
        remoteClient = null
        if (_state.value.stage != RemoteUiState.Stage.IDLE) {
            _state.value = _state.value.copy(stage = RemoteUiState.Stage.IDLE, isError = false)
        }
    }

    override fun close() {
        disconnect()
        scope.cancel()
    }
}
