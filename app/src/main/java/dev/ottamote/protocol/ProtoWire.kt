package dev.ottamote.protocol

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/** Minimal protobuf wire codec for the fields used by Android TV Remote v2. */
internal class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun int(field: Int, value: Int) = apply {
        tag(field, 0)
        varint(value.toLong())
    }

    fun string(field: Int, value: String) = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun bytes(field: Int, value: ByteArray) = apply {
        tag(field, 2)
        varint(value.size.toLong())
        out.write(value)
    }

    fun message(field: Int, value: ByteArray) = bytes(field, value)

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun tag(field: Int, wireType: Int) {
        require(field in 1..536_870_911)
        varint(((field shl 3) or wireType).toLong())
    }

    private fun varint(value: Long) {
        var remaining = value
        while (remaining and -128L != 0L) {
            out.write(((remaining.toInt() and 0x7f) or 0x80))
            remaining = remaining ushr 7
        }
        out.write(remaining.toInt())
    }
}

internal data class ProtoField(
    val number: Int,
    val wireType: Int,
    val integer: Long? = null,
    val bytes: ByteArray? = null,
)

internal class ProtoReader(private val data: ByteArray) {
    private var offset = 0

    fun fields(): List<ProtoField> = buildList {
        while (offset < data.size) {
            val tag = readVarint().toInt()
            val number = tag ushr 3
            val wireType = tag and 7
            require(number > 0) { "Invalid protobuf field number" }
            when (wireType) {
                0 -> add(ProtoField(number, wireType, integer = readVarint()))
                1 -> {
                    requireRemaining(8)
                    offset += 8
                }
                2 -> {
                    val length = readVarint()
                    require(length in 0..MAX_MESSAGE_SIZE.toLong()) { "Invalid protobuf field length" }
                    val size = length.toInt()
                    requireRemaining(size)
                    add(ProtoField(number, wireType, bytes = data.copyOfRange(offset, offset + size)))
                    offset += size
                }
                5 -> {
                    requireRemaining(4)
                    offset += 4
                }
                else -> throw IllegalArgumentException("Unsupported protobuf wire type: $wireType")
            }
        }
    }

    private fun readVarint(): Long {
        var result = 0L
        var shift = 0
        repeat(10) {
            requireRemaining(1)
            val byte = data[offset++].toInt() and 0xff
            result = result or ((byte and 0x7f).toLong() shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
        }
        throw IllegalArgumentException("Malformed protobuf varint")
    }

    private fun requireRemaining(count: Int) {
        require(count >= 0 && offset <= data.size - count) { "Truncated protobuf message" }
    }

    companion object {
        const val MAX_MESSAGE_SIZE = 1 shl 20
    }
}

internal object ProtoFrames {
    fun write(output: OutputStream, message: ByteArray) {
        require(message.size <= ProtoReader.MAX_MESSAGE_SIZE) { "Protobuf message too large" }
        var size = message.size
        while (size and 0x7f.inv() != 0) {
            output.write((size and 0x7f) or 0x80)
            size = size ushr 7
        }
        output.write(size)
        output.write(message)
        output.flush()
    }

    fun read(input: InputStream): ByteArray? {
        val first = input.read()
        if (first == -1) return null
        var length = first and 0x7f
        var shift = 7
        var byte = first
        while (byte and 0x80 != 0) {
            require(shift < 32) { "Invalid protobuf frame length" }
            byte = input.read()
            if (byte == -1) throw EOFException("Truncated protobuf frame length")
            length = length or ((byte and 0x7f) shl shift)
            shift += 7
        }
        require(length in 0..ProtoReader.MAX_MESSAGE_SIZE) { "Invalid protobuf frame length: $length" }
        val frame = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val count = input.read(frame, offset, length - offset)
            if (count < 0) throw EOFException("Truncated protobuf frame")
            offset += count
        }
        return frame
    }
}
