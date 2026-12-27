package dev.ottamote.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProtoWireTest {
    @Test
    fun framesUseVarintLengthsAcross127Bytes() {
        val payload = ByteArray(300) { it.toByte() }
        val output = ByteArrayOutputStream()

        ProtoFrames.write(output, payload)

        assertArrayEquals(payload, ProtoFrames.read(ByteArrayInputStream(output.toByteArray())))
        assertNull(ProtoFrames.read(ByteArrayInputStream(byteArrayOf())))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedWireTypes() {
        ProtoReader(byteArrayOf(0x0f)).fields()
    }

    @Test
    fun readsNestedFieldsAndSkipsUnknownFields() {
        val nested = ProtoWriter().int(1, 7).string(2, "tv").toByteArray()
        val encoded = ProtoWriter().int(8, 55).message(3, nested).toByteArray()
        val fields = ProtoReader(encoded).fields()

        assertEquals(55L, fields.first { it.number == 8 }.integer)
        val nestedFields = ProtoReader(fields.first { it.number == 3 }.bytes!!).fields()
        assertEquals(7L, nestedFields.first { it.number == 1 }.integer)
        assertEquals("tv", nestedFields.first { it.number == 2 }.bytes!!.toString(Charsets.UTF_8))
    }
}
