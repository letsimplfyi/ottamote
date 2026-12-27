package dev.ottamote.protocol

internal object AndroidTvProtocol {
    const val PAIRING_PORT = 6467
    const val REMOTE_PORT = 6466
    const val START_LONG = 1
    const val END_LONG = 2
    const val SHORT = 3
    const val FEATURES = 615

    sealed interface PairingReply {
        data object RequestAcknowledged : PairingReply
        data object OptionsReceived : PairingReply
        data object ConfigurationAcknowledged : PairingReply
        data object SecretAcknowledged : PairingReply
        data class Failure(val status: Int) : PairingReply
        data class Unexpected(val field: Int) : PairingReply
    }

    sealed interface RemoteEvent {
        data class Configure(val features: Int) : RemoteEvent
        data object SetActive : RemoteEvent
        data class Ping(val value: Int) : RemoteEvent
        data object Started : RemoteEvent
        data object Other : RemoteEvent
    }

    fun pairingRequest(clientName: String): ByteArray = outer(
        10,
        ProtoWriter().string(1, "atvremote").string(2, clientName).toByteArray(),
    )

    fun pairingOptions(): ByteArray {
        val hexCode = ProtoWriter().int(1, 3).int(2, 6).toByteArray()
        val options = ProtoWriter().message(1, hexCode).int(3, 1).toByteArray()
        return outer(20, options)
    }

    fun pairingConfiguration(): ByteArray {
        val hexCode = ProtoWriter().int(1, 3).int(2, 6).toByteArray()
        return outer(30, ProtoWriter().message(1, hexCode).int(2, 1).toByteArray())
    }

    fun pairingSecret(secret: ByteArray): ByteArray = outer(
        40,
        ProtoWriter().bytes(1, secret).toByteArray(),
    )

    fun parsePairingReply(frame: ByteArray): PairingReply {
        val fields = ProtoReader(frame).fields()
        val status = fields.firstOrNull { it.number == 2 }?.integer?.toInt() ?: 200
        if (status != 200) return PairingReply.Failure(status)
        val field = fields.firstOrNull { it.number != 1 && it.number != 2 }?.number ?: 0
        return when (field) {
            11 -> PairingReply.RequestAcknowledged
            20 -> PairingReply.OptionsReceived
            31 -> PairingReply.ConfigurationAcknowledged
            41 -> PairingReply.SecretAcknowledged
            else -> PairingReply.Unexpected(field)
        }
    }

    fun remoteConfigure(features: Int): ByteArray {
        val deviceInfo = ProtoWriter()
            .string(1, android.os.Build.MODEL ?: "Android")
            .string(2, android.os.Build.MANUFACTURER ?: "Android")
            .int(3, 1)
            .string(4, android.os.Build.VERSION.RELEASE ?: "1")
            .string(5, "dev.ottamote")
            .string(6, "0.1.0")
            .toByteArray()
        val configure = ProtoWriter().int(1, features).message(2, deviceInfo).toByteArray()
        return ProtoWriter().message(1, configure).toByteArray()
    }

    fun remoteSetActive(features: Int = FEATURES): ByteArray = ProtoWriter()
        .message(2, ProtoWriter().int(1, features).toByteArray())
        .toByteArray()

    fun pingResponse(value: Int): ByteArray = ProtoWriter()
        .message(9, ProtoWriter().int(1, value).toByteArray())
        .toByteArray()

    fun keyInject(keyCode: Int, direction: Int): ByteArray = ProtoWriter()
        .message(10, ProtoWriter().int(1, keyCode).int(2, direction).toByteArray())
        .toByteArray()

    fun parseRemoteEvent(frame: ByteArray): RemoteEvent {
        val field = ProtoReader(frame).fields().firstOrNull() ?: return RemoteEvent.Other
        val body = field.bytes ?: return RemoteEvent.Other
        return when (field.number) {
            1 -> {
                val configure = ProtoReader(body).fields()
                val features = configure.firstOrNull { it.number == 1 }?.integer?.toInt() ?: 0
                RemoteEvent.Configure(features)
            }
            2 -> RemoteEvent.SetActive
            8 -> {
                val value = ProtoReader(body).fields().firstOrNull { it.number == 1 }?.integer?.toInt() ?: 0
                RemoteEvent.Ping(value)
            }
            40 -> RemoteEvent.Started
            else -> RemoteEvent.Other
        }
    }

    private fun outer(field: Int, payload: ByteArray): ByteArray = ProtoWriter()
        .int(1, 2)
        .int(2, 200)
        .message(field, payload)
        .toByteArray()
}
