package com.rafyvitto.rsmaterialplus.remote.network

import com.rafyvitto.rsmaterialplus.remote.protocol.BytesCodec
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RendezvousProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RustDeskCrypto
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * RustDesk framed TCP stream (`BytesCodec` + optional `RustDeskCrypto.StreamEncrypt`).
 */
class FramedTcpSocket(private val socket: Socket) : Closeable {
    private val input = BufferedInputStream(socket.getInputStream(), 64 * 1024)
    private val output = BufferedOutputStream(socket.getOutputStream(), 64 * 1024)

    @Volatile
    private var encrypt: RustDeskCrypto.StreamEncrypt? = null

    val isSecured: Boolean get() = encrypt != null

    fun setEncryption(cipher: RustDeskCrypto.StreamEncrypt) {
        encrypt = cipher
    }

    fun setReadTimeout(timeoutMs: Int) {
        socket.soTimeout = timeoutMs
    }

    @Throws(IOException::class)
    fun sendRaw(payload: ByteArray) {
        val wire = encrypt?.encrypt(payload) ?: payload
        BytesCodec.writeFrame(output, wire)
    }

    @Throws(IOException::class)
    fun sendRendezvous(msg: RendezvousProto.RendezvousMessage) = sendRaw(msg.encode())

    @Throws(IOException::class)
    fun sendMessage(msg: MessageProto.RustDeskMessage) = sendRaw(msg.encode())

    @Throws(IOException::class)
    fun readRaw(): ByteArray? {
        val frame = BytesCodec.readFrame(input) ?: return null
        val cipher = encrypt ?: return frame
        return cipher.decrypt(frame)
    }

    @Throws(IOException::class)
    fun readRendezvous(): RendezvousProto.RendezvousMessage? {
        val bytes = readRaw() ?: return null
        return RendezvousProto.RendezvousMessage.decode(bytes)
    }

    @Throws(IOException::class)
    fun readMessage(): MessageProto.RustDeskMessage? {
        val bytes = readRaw() ?: return null
        return MessageProto.RustDeskMessage.decode(bytes)
    }

    override fun close() {
        runCatching { socket.close() }
    }

    companion object {
        private const val SOCKET_BUF_BYTES = 128 * 1024

        fun configureLowLatency(socket: Socket, readTimeoutMs: Int = 15_000): FramedTcpSocket {
            runCatching { socket.tcpNoDelay = true }
            runCatching { socket.trafficClass = 0x10 } // IPTOS_LOWDELAY
            runCatching { socket.sendBufferSize = SOCKET_BUF_BYTES }
            runCatching { socket.receiveBufferSize = SOCKET_BUF_BYTES }
            socket.soTimeout = readTimeoutMs
            return FramedTcpSocket(socket)
        }

        @Throws(IOException::class)
        fun connect(host: String, port: Int, connectTimeoutMs: Int = 8_000, readTimeoutMs: Int = 15_000): FramedTcpSocket {
            val socket = Socket()
            runCatching { socket.tcpNoDelay = true }
            runCatching { socket.trafficClass = 0x10 }
            runCatching { socket.sendBufferSize = SOCKET_BUF_BYTES }
            runCatching { socket.receiveBufferSize = SOCKET_BUF_BYTES }
            socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
            socket.soTimeout = readTimeoutMs
            return FramedTcpSocket(socket)
        }
    }
}
