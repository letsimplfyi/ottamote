package dev.ottamote.protocol

import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.security.cert.X509Certificate
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class RemoteClient(
    private val host: String,
    private val identity: ClientIdentity,
    private val peerCertificate: X509Certificate,
    private val onReady: (Boolean, String?) -> Unit,
) : Closeable {
    private val closed = AtomicBoolean(false)
    private val closing = AtomicBoolean(false)
    private val writer: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "Ottamote-TV-writer").apply { isDaemon = true }
    }

    @Volatile private var socket: SSLSocket? = null
    @Volatile private var ready = false
    @Volatile private var negotiatedFeatures = AndroidTvProtocol.FEATURES

    suspend fun connect() = withContext(Dispatchers.IO) {
        check(socket == null) { "Remote is already connected" }
        val clientSocket = TvTls.context(identity, peerCertificate).socketFactory.createSocket() as SSLSocket
        try {
            clientSocket.connect(InetSocketAddress(host, AndroidTvProtocol.REMOTE_PORT), CONNECT_TIMEOUT_MS)
            clientSocket.soTimeout = 0
            clientSocket.startHandshake()
            socket = clientSocket
            Thread({ readLoop(clientSocket) }, "Ottamote-TV-reader").apply { isDaemon = true }.start()
        } catch (error: Exception) {
            runCatching { clientSocket.close() }
            throw error
        }
    }

    fun sendKey(keyCode: Int, direction: Int): Boolean {
        if (closed.get() || !ready) return false
        return send(AndroidTvProtocol.keyInject(keyCode, direction))
    }

    override fun close() {
        if (!closing.compareAndSet(false, true)) return
        ready = false
        val activeSocket = socket
        writer.shutdown()
        Thread({
            try {
                if (!writer.awaitTermination(CLOSE_DRAIN_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    writer.shutdownNow()
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                writer.shutdownNow()
            } finally {
                closed.set(true)
                runCatching { activeSocket?.close() }
                if (socket === activeSocket) socket = null
            }
        }, "Ottamote-TV-close").apply { isDaemon = true }.start()
    }

    private fun readLoop(clientSocket: SSLSocket) {
        var failure: String? = null
        try {
            while (!closed.get()) {
                val frame = ProtoFrames.read(clientSocket.inputStream) ?: break
                when (val event = AndroidTvProtocol.parseRemoteEvent(frame)) {
                    is AndroidTvProtocol.RemoteEvent.Configure -> {
                        negotiatedFeatures = event.features and AndroidTvProtocol.FEATURES
                        send(AndroidTvProtocol.remoteConfigure(negotiatedFeatures))
                    }
                    AndroidTvProtocol.RemoteEvent.SetActive -> send(AndroidTvProtocol.remoteSetActive(negotiatedFeatures))
                    is AndroidTvProtocol.RemoteEvent.Ping -> send(AndroidTvProtocol.pingResponse(event.value))
                    AndroidTvProtocol.RemoteEvent.Started -> {
                        ready = true
                        onReady(true, null)
                    }
                    AndroidTvProtocol.RemoteEvent.Other -> Unit
                }
            }
            if (!closed.get()) failure = "TV closed the remote connection"
        } catch (error: Exception) {
            if (!closed.get()) failure = error.message ?: "Remote connection failed"
        } finally {
            val notifyDisconnect = !closed.get() && !closing.get()
            closing.set(true)
            closed.set(true)
            ready = false
            runCatching { clientSocket.close() }
            socket = null
            writer.shutdownNow()
            if (notifyDisconnect) onReady(false, failure)
        }
    }

    private fun send(message: ByteArray): Boolean {
        if (closed.get() || closing.get()) return false
        val activeSocket = socket ?: return false
        return try {
            writer.execute {
                if (!closed.get()) {
                    try {
                        synchronized(activeSocket.outputStream) {
                            ProtoFrames.write(activeSocket.outputStream, message)
                        }
                    } catch (error: Exception) {
                        if (!closed.get()) onReady(false, error.message ?: "Could not send remote key")
                        close()
                    }
                }
            }
            true
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            false
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val CLOSE_DRAIN_TIMEOUT_MS = 300L
    }
}
