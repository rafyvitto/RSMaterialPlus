package com.rafyvitto.rsmaterialplus.remote.protocol

import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Minimal, standards-compliant Protobuf v3 wire encoder/decoder used for RustDesk's
 * `rendezvous.proto` and `message.proto` schemas.
 */
class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun writeTag(fieldNumber: Int, wireType: Int) {
        writeVarint32((fieldNumber shl 3) or wireType)
    }

    fun writeVarint32(value: Int) {
        var v = value
        while ((v and 0x7F.inv()) != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v and 0x7F)
    }

    fun writeVarint64(value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            out.write(((v and 0x7FL) or 0x80L).toInt())
            v = v ushr 7
        }
        out.write((v and 0x7FL).toInt())
    }

    fun writeInt32(fieldNumber: Int, value: Int, force: Boolean = false) {
        if (value == 0 && !force) return
        writeTag(fieldNumber, WIRE_VARINT)
        if (value >= 0) writeVarint32(value) else writeVarint64(value.toLong())
    }

    fun writeUInt32(fieldNumber: Int, value: Int, force: Boolean = false) {
        if (value == 0 && !force) return
        writeTag(fieldNumber, WIRE_VARINT)
        writeVarint32(value)
    }

    fun writeSInt32(fieldNumber: Int, value: Int, force: Boolean = false) {
        if (value == 0 && !force) return
        writeTag(fieldNumber, WIRE_VARINT)
        val zz = (value shl 1) xor (value shr 31)
        writeVarint32(zz)
    }

    fun writeInt64(fieldNumber: Int, value: Long, force: Boolean = false) {
        if (value == 0L && !force) return
        writeTag(fieldNumber, WIRE_VARINT)
        writeVarint64(value)
    }

    fun writeUInt64(fieldNumber: Int, value: Long, force: Boolean = false) {
        if (value == 0L && !force) return
        writeTag(fieldNumber, WIRE_VARINT)
        writeVarint64(value)
    }

    fun writeBool(fieldNumber: Int, value: Boolean, force: Boolean = false) {
        if (!value && !force) return
        writeTag(fieldNumber, WIRE_VARINT)
        out.write(if (value) 1 else 0)
    }

    fun writeDouble(fieldNumber: Int, value: Double, force: Boolean = false) {
        if (value == 0.0 && !force) return
        writeTag(fieldNumber, WIRE_FIXED64)
        val bits = java.lang.Double.doubleToRawLongBits(value)
        for (i in 0 until 8) out.write(((bits ushr (i * 8)) and 0xFFL).toInt())
    }

    fun writeString(fieldNumber: Int, value: String, force: Boolean = false) {
        if (value.isEmpty() && !force) return
        writeBytes(fieldNumber, value.toByteArray(Charsets.UTF_8), force = true)
    }

    fun writeBytes(fieldNumber: Int, value: ByteArray, force: Boolean = false) {
        if (value.isEmpty() && !force) return
        writeTag(fieldNumber, WIRE_LEN)
        writeVarint32(value.size)
        out.write(value)
    }

    fun writeMessage(fieldNumber: Int, encoded: ByteArray) {
        writeTag(fieldNumber, WIRE_LEN)
        writeVarint32(encoded.size)
        out.write(encoded)
    }

    fun toByteArray(): ByteArray = out.toByteArray()

    companion object {
        const val WIRE_VARINT = 0
        const val WIRE_FIXED64 = 1
        const val WIRE_LEN = 2
        const val WIRE_FIXED32 = 5

        inline fun build(block: ProtoWriter.() -> Unit): ByteArray = ProtoWriter().apply(block).toByteArray()
    }
}

class ProtoReader(private val data: ByteArray, private val start: Int = 0, private val end: Int = data.size) {
    private var pos: Int = start

    fun hasNext(): Boolean = pos < end

    /** Reads the next field tag; returns packed `(fieldNumber shl 3) or wireType`, or 0 on EOF. */
    fun readTag(): Int {
        if (pos >= end) return 0
        return readVarint32()
    }

    fun readVarint32(): Int {
        var shift = 0
        var result = 0
        while (shift < 32) {
            if (pos >= end) throw IOException("Truncated varint32")
            val b = data[pos++].toInt() and 0xFF
            result = result or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
        }
        // Consume negative int32 sign-extended to 64 bits
        while (shift < 64) {
            if (pos >= end) throw IOException("Truncated varint32 sign extension")
            val b = data[pos++].toInt() and 0xFF
            if ((b and 0x80) == 0) return result
            shift += 7
        }
        throw IOException("Malformed varint32")
    }

    fun readVarint64(): Long {
        var shift = 0
        var result = 0L
        while (shift < 64) {
            if (pos >= end) throw IOException("Truncated varint64")
            val b = data[pos++].toInt() and 0xFF
            result = result or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
        }
        throw IOException("Malformed varint64")
    }

    fun readSInt32(): Int {
        val raw = readVarint32()
        return (raw ushr 1) xor -(raw and 1)
    }

    fun readBool(): Boolean = readVarint64() != 0L

    fun readDouble(): Double {
        if (pos + 8 > end) throw IOException("Truncated fixed64")
        var bits = 0L
        for (i in 0 until 8) {
            bits = bits or ((data[pos++].toLong() and 0xFFL) shl (i * 8))
        }
        return java.lang.Double.longBitsToDouble(bits)
    }

    fun readBytes(): ByteArray {
        val len = readVarint32()
        if (len < 0 || pos + len > end) throw IOException("Invalid length-delimited field: $len")
        val copy = data.copyOfRange(pos, pos + len)
        pos += len
        return copy
    }

    fun readString(): String = readBytes().toString(Charsets.UTF_8)

    fun skipField(wireType: Int) {
        when (wireType) {
            ProtoWriter.WIRE_VARINT -> readVarint64()
            ProtoWriter.WIRE_FIXED64 -> {
                if (pos + 8 > end) throw IOException("Truncated fixed64 skip")
                pos += 8
            }
            ProtoWriter.WIRE_LEN -> {
                val len = readVarint32()
                if (len < 0 || pos + len > end) throw IOException("Invalid length skip: $len")
                pos += len
            }
            ProtoWriter.WIRE_FIXED32 -> {
                if (pos + 4 > end) throw IOException("Truncated fixed32 skip")
                pos += 4
            }
            else -> throw IOException("Unsupported wire type: $wireType")
        }
    }
}
