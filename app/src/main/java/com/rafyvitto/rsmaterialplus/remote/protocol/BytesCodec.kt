package com.rafyvitto.rsmaterialplus.remote.protocol

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Exact implementation of RustDesk's `hbb_common::bytes_codec::BytesCodec` variable-length
 * TCP frame header (1 to 4 bytes little-endian, lowest 2 bits = headerByteCount - 1, upper bits = payload length).
 */
object BytesCodec {
    const val MAX_FRAME_LENGTH: Int = 0x3FFF_FFFF
    const val DEFAULT_MAX_PACKET_LENGTH: Int = 16 * 1024 * 1024

    fun encodeFrame(payload: ByteArray): ByteArray {
        val len = payload.size
        require(len <= MAX_FRAME_LENGTH) { "Frame too large: $len" }
        val header = encodeHeader(len)
        val out = ByteArray(header.size + len)
        System.arraycopy(header, 0, out, 0, header.size)
        System.arraycopy(payload, 0, out, header.size, len)
        return out
    }

    fun encodeHeader(len: Int): ByteArray = when {
        len <= 0x3F -> byteArrayOf(((len shl 2) and 0xFF).toByte())
        len <= 0x3FFF -> {
            val h = (len shl 2) or 0x1
            byteArrayOf((h and 0xFF).toByte(), ((h ushr 8) and 0xFF).toByte())
        }
        len <= 0x3FFFFF -> {
            val h = (len shl 2) or 0x2
            byteArrayOf(
                (h and 0xFF).toByte(),
                ((h ushr 8) and 0xFF).toByte(),
                ((h ushr 16) and 0xFF).toByte(),
            )
        }
        len <= MAX_FRAME_LENGTH -> {
            val h = (len shl 2) or 0x3
            byteArrayOf(
                (h and 0xFF).toByte(),
                ((h ushr 8) and 0xFF).toByte(),
                ((h ushr 16) and 0xFF).toByte(),
                ((h ushr 24) and 0xFF).toByte(),
            )
        }
        else -> throw IllegalArgumentException("Frame length overflow: $len")
    }

    @Throws(IOException::class)
    fun writeFrame(out: OutputStream, payload: ByteArray) {
        val header = encodeHeader(payload.size)
        synchronized(out) {
            out.write(header)
            if (payload.isNotEmpty()) out.write(payload)
            out.flush()
        }
    }

    /**
     * Reads one RustDesk framed packet from [input]. Returns `null` on clean EOF before the header.
     */
    @Throws(IOException::class)
    fun readFrame(input: InputStream, maxPacketLength: Int = DEFAULT_MAX_PACKET_LENGTH): ByteArray? {
        val first = input.read()
        if (first < 0) return null
        val headLen = (first and 0x3) + 1
        var n = first
        if (headLen > 1) {
            val b1 = input.read()
            if (b1 < 0) throw EOFException("Truncated frame header (byte 1)")
            n = n or (b1 shl 8)
        }
        if (headLen > 2) {
            val b2 = input.read()
            if (b2 < 0) throw EOFException("Truncated frame header (byte 2)")
            n = n or (b2 shl 16)
        }
        if (headLen > 3) {
            val b3 = input.read()
            if (b3 < 0) throw EOFException("Truncated frame header (byte 3)")
            n = n or (b3 shl 24)
        }
        val payloadLen = n ushr 2
        if (payloadLen > maxPacketLength) {
            throw IOException("RustDesk packet exceeds limit: $payloadLen > $maxPacketLength")
        }
        val buf = ByteArray(payloadLen)
        var offset = 0
        while (offset < payloadLen) {
            val read = input.read(buf, offset, payloadLen - offset)
            if (read < 0) throw EOFException("Truncated frame payload: got $offset / $payloadLen")
            offset += read
        }
        return buf
    }
}
