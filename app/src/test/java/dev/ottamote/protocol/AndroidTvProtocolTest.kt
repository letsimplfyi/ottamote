package dev.ottamote.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class AndroidTvProtocolTest {
    @Test
    fun keyInjectContainsAndroidKeycodeAndDirection() {
        val envelope = ProtoReader(AndroidTvProtocol.keyInject(19, AndroidTvProtocol.START_LONG)).fields().single()
        assertEquals(10, envelope.number)
        val key = ProtoReader(envelope.bytes!!).fields()
        assertEquals(19L, key.first { it.number == 1 }.integer)
        assertEquals(AndroidTvProtocol.START_LONG.toLong(), key.first { it.number == 2 }.integer)
    }

    @Test
    fun answersRemotePingWithSameValue() {
        val ping = ProtoWriter().message(8, ProtoWriter().int(1, 1234).int(2, 9).toByteArray()).toByteArray()
        val event = AndroidTvProtocol.parseRemoteEvent(ping)
        assertEquals(AndroidTvProtocol.RemoteEvent.Ping(1234), event)
        val response = ProtoReader(AndroidTvProtocol.pingResponse(1234)).fields().single()
        assertEquals(9, response.number)
        assertEquals(1234L, ProtoReader(response.bytes!!).fields().single().integer)
    }
}
