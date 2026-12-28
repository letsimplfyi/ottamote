package dev.ottamote.protocol

import java.io.Closeable
import java.io.IOException
import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey
import java.security.cert.X509Certificate
import javax.net.ssl.SSLSocket

internal class PairingClient(
    private val identity: ClientIdentity,
    private val identityStore: ClientIdentityStore,
) {
    suspend fun begin(host: String): PairingSession = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        require(host.isNotBlank() && host.length <= 253 && host.none { it.isWhitespace() }) { "Enter a TV IP address or host name" }
        val socket = TvTls.context(identity).socketFactory.createSocket() as SSLSocket
        try {
            socket.connect(InetSocketAddress(host, AndroidTvProtocol.PAIRING_PORT), CONNECT_TIMEOUT_MS)
            socket.soTimeout = PAIRING_TIMEOUT_MS
            socket.startHandshake()
            val peer = socket.session.peerCertificates.firstOrNull() as? X509Certificate
                ?: throw IOException("TV did not provide a certificate")
            val input = socket.inputStream
            val output = socket.outputStream
            expectReply(input, output, AndroidTvProtocol.pairingRequest("Ottamote"), 11)
            expectReply(input, output, AndroidTvProtocol.pairingOptions(), 20)
            expectReply(input, output, AndroidTvProtocol.pairingConfiguration(), 31)
            PairingSession(socket, identity, peer, host, identityStore)
        } catch (error: Exception) {
            runCatching { socket.close() }
            throw error
        }
    }

    private fun expectReply(input: java.io.InputStream, output: java.io.OutputStream, message: ByteArray, expected: Int) {
        ProtoFrames.write(output, message)
        val response = ProtoFrames.read(input) ?: throw IOException("TV closed the pairing connection")
        when (val reply = AndroidTvProtocol.parsePairingReply(response)) {
            is AndroidTvProtocol.PairingReply.Failure -> throw IOException("TV rejected pairing (status ${reply.status})")
            is AndroidTvProtocol.PairingReply.Unexpected -> throw IOException("Unexpected TV pairing response: ${reply.field}")
            else -> {
                val actual = when (reply) {
                    AndroidTvProtocol.PairingReply.RequestAcknowledged -> 11
                    AndroidTvProtocol.PairingReply.OptionsReceived -> 20
                    AndroidTvProtocol.PairingReply.ConfigurationAcknowledged -> 31
                    AndroidTvProtocol.PairingReply.SecretAcknowledged -> 41
                    else -> 0
                }
                if (actual != expected) throw IOException("Unexpected TV pairing response: $actual")
            }
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val PAIRING_TIMEOUT_MS = 120_000
    }
}

internal class PairingSession internal constructor(
    private val socket: SSLSocket,
    private val identity: ClientIdentity,
    val peerCertificate: X509Certificate,
    private val host: String,
    private val identityStore: ClientIdentityStore,
) : Closeable {
    suspend fun finish(code: String, tvName: String = "Android TV") = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        require(code.matches(Regex("[0-9a-fA-F]{6}"))) { "Enter the six-character code shown on the TV" }
        try {
            val secret = pairingSecret(code.uppercase(), identity.certificate, peerCertificate)
            ProtoFrames.write(socket.outputStream, AndroidTvProtocol.pairingSecret(secret))
            val response = ProtoFrames.read(socket.inputStream) ?: throw IOException("TV closed the pairing connection")
            when (val reply = AndroidTvProtocol.parsePairingReply(response)) {
                AndroidTvProtocol.PairingReply.SecretAcknowledged -> identityStore.savePairedTv(tvName, host, peerCertificate)
                is AndroidTvProtocol.PairingReply.Failure -> throw IOException("TV rejected pairing (status ${reply.status})")
                is AndroidTvProtocol.PairingReply.Unexpected -> throw IOException("Unexpected TV pairing response: ${reply.field}")
                else -> throw IOException("TV did not confirm pairing")
            }
        } finally {
            close()
        }
    }

    override fun close() {
        runCatching { socket.close() }
    }

    private fun pairingSecret(code: String, client: X509Certificate, server: X509Certificate): ByteArray {
        val clientKey = client.publicKey as? RSAPublicKey ?: throw IOException("Client certificate is not RSA")
        val serverKey = server.publicKey as? RSAPublicKey ?: throw IOException("TV certificate is not RSA")
        val digest = MessageDigest.getInstance("SHA-256")
        listOf(clientKey.modulus, clientKey.publicExponent, serverKey.modulus, serverKey.publicExponent)
            .forEach { digest.update(unsignedBytes(it)) }
        digest.update(code.substring(2).chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        val result = digest.digest()
        if ((result[0].toInt() and 0xff) != code.substring(0, 2).toInt(16)) {
            throw IllegalArgumentException("That code does not match the TV. Check it and try again.")
        }
        return result
    }

    private fun unsignedBytes(value: BigInteger): ByteArray {
        val bytes = value.toByteArray()
        return if (bytes.size > 1 && bytes[0] == 0.toByte()) bytes.copyOfRange(1, bytes.size) else bytes
    }
}
