package com.rafyvitto.rsmaterialplus

import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.remote.protocol.BytesCodec
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RendezvousProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RustDeskCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class RustDeskProtocolTest {

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    /**
     * Exact fixed wire vectors pinned in `github.com/rustdesk/hbb_common/src/tcp.rs` lines 472-505.
     * Passing these proves byte-for-byte wire compatibility with official RustDesk peers and hbbs/hbbr.
     */
    @Test
    fun rustdeskOfficialWireCryptoVectors() {
        val key = ByteArray(32) { 0x11 }
        val v0Cipher = RustDeskCrypto.StreamEncrypt.v0(key)
        assertEquals(
            "3b768f827fdcc4af555b9e42533be6611e2c333481",
            v0Cipher.encrypt("hello".toByteArray(Charsets.US_ASCII)).toHex(),
        )

        val initPk = ByteArray(32) { 0x22 }
        val respPk = ByteArray(32) { 0x33 }
        val t1 = RustDeskCrypto.KxTranscript(initPk, respPk, advertised = 1, picked = 1)
        assertEquals(
            "c189ec6e1935c0751cfc85a0f075405cae507d7925bb19687caf56cbb54e0ecf",
            RustDeskCrypto.StreamEncrypt.deriveSubkey(key, 1, t1).toHex(),
        )
        assertEquals(
            "8a62648e9195cb10ea900c0a24d2a166c1e982347a2dc6833c3e756bf5715d36",
            RustDeskCrypto.StreamEncrypt.deriveSubkey(key, 2, t1).toHex(),
        )

        val t3 = RustDeskCrypto.KxTranscript(initPk, respPk, advertised = 3, picked = 1)
        assertEquals(
            "25b0778ae600f9731c7fa457d1cc5d40071b0aa3d34c90b53e1d5344b0e7123a",
            RustDeskCrypto.StreamEncrypt.deriveSubkey(key, 1, t3).toHex(),
        )
        assertEquals(
            "5bbde0ac6a708d4cd1ff807125d79cb6030bde62f7a66b6cc1a79e31bd657756",
            RustDeskCrypto.StreamEncrypt.deriveSubkey(key, 2, t3).toHex(),
        )
    }

    @Test
    fun ed25519AndX25519EndToEndHandshakeRoundTrip() {
        val hostSign = RustDeskCrypto.generateSignKeyPair()
        val hostBox = RustDeskCrypto.generateBoxKeyPair()
        val clientBox = RustDeskCrypto.generateBoxKeyPair()

        // Host signs IdPk
        val idPkBytes = RendezvousProto.IdPk(
            id = "482910374",
            pk = hostBox.publicKey,
            kxVersion = 1,
        ).encode()
        val signed = RustDeskCrypto.sign(idPkBytes, hostSign.secretKey)

        // Controller verifies signature and extracts host ephemeral X25519 key
        val opened = RustDeskCrypto.signOpen(signed, hostSign.publicKey)
        assertNotNull(opened)
        val decodedIdPk = RendezvousProto.IdPk.decode(opened!!)
        assertEquals("482910374", decodedIdPk.id)
        assertArrayEquals(hostBox.publicKey, decodedIdPk.pk)

        // Tampered signature must fail
        val tampered = signed.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        assertNull(RustDeskCrypto.signOpen(tampered, hostSign.publicKey))

        // Controller seals 32-byte symmetric key to hostBox.publicKey
        val symKey = RustDeskCrypto.randomBytes(32)
        val zeroNonce = ByteArray(24)
        val sealedSym = RustDeskCrypto.boxSeal(symKey, zeroNonce, decodedIdPk.pk, clientBox.secretKey)

        // Host opens symmetric key
        val recovered = RustDeskCrypto.boxOpen(sealedSym, zeroNonce, clientBox.publicKey, hostBox.secretKey)
        assertNotNull(recovered)
        assertArrayEquals(symKey, recovered)

        // Both sides derive split v1 keys and exchange encrypted messages
        val transcript = RustDeskCrypto.KxTranscript(
            initiatorPk = clientBox.publicKey,
            responderPk = hostBox.publicKey,
            advertised = 1,
            picked = 1,
        )
        val clientEnc = RustDeskCrypto.StreamEncrypt.v1Split(symKey, isInitiator = true, transcript = transcript)
        val hostEnc = RustDeskCrypto.StreamEncrypt.v1Split(recovered!!, isInitiator = false, transcript = transcript)

        val c2h = clientEnc.encrypt("tap 500,800".toByteArray())
        assertEquals("tap 500,800", hostEnc.decrypt(c2h).toString(Charsets.UTF_8))

        val h2c = hostEnc.encrypt("h264-frame".toByteArray())
        assertEquals("h264-frame", clientEnc.decrypt(h2c).toString(Charsets.UTF_8))
    }

    @Test
    fun bytesCodecAllLengthHeaderTiers() {
        val sizes = listOf(0, 1, 0x3F, 0x40, 0x3FFF, 0x4000, 0x40000)
        val out = ByteArrayOutputStream()
        for (size in sizes) {
            val payload = ByteArray(size) { (it and 0xFF).toByte() }
            BytesCodec.writeFrame(out, payload)
        }
        val input = ByteArrayInputStream(out.toByteArray())
        for (size in sizes) {
            val read = BytesCodec.readFrame(input)
            assertNotNull(read)
            assertEquals(size, read!!.size)
            if (size > 0) assertEquals((size - 1) and 0xFF, read[size - 1].toInt() and 0xFF)
        }
        assertNull(BytesCodec.readFrame(input))
    }

    @Test
    fun protobufMessagesRoundTrip() {
        val mouse = MessageProto.RustDeskMessage.OfMouseEvent(
            MessageProto.MouseEvent(mask = MessageProto.MouseEvent.MOUSE_TYPE_WHEEL, x = -12, y = -90),
        )
        val decodedMouse = MessageProto.RustDeskMessage.decode(mouse.encode())
        assertTrue(decodedMouse is MessageProto.RustDeskMessage.OfMouseEvent)
        val m = (decodedMouse as MessageProto.RustDeskMessage.OfMouseEvent).msg
        assertEquals(MessageProto.MouseEvent.MOUSE_TYPE_WHEEL, m.mask)
        assertEquals(-12, m.x)
        assertEquals(-90, m.y)

        val video = MessageProto.RustDeskMessage.OfVideoFrame(
            MessageProto.VideoFrame(
                codec = MessageProto.VideoCodec.H264,
                frames = listOf(MessageProto.EncodedVideoFrame(byteArrayOf(0, 0, 0, 1, 0x65), key = true, pts = 12345L)),
                display = 0,
            ),
        )
        val decodedVideo = MessageProto.RustDeskMessage.decode(video.encode()) as MessageProto.RustDeskMessage.OfVideoFrame
        assertEquals(MessageProto.VideoCodec.H264, decodedVideo.msg.codec)
        assertEquals(1, decodedVideo.msg.frames.size)
        assertTrue(decodedVideo.msg.frames[0].key)
        assertEquals(12345L, decodedVideo.msg.frames[0].pts)
    }

    @Test
    fun passwordChallengeHashMatchesExpected() {
        val h1 = RustDeskCrypto.hashPassword("s3cr3t!", "salt12", "chal99")
        val h2 = RustDeskCrypto.hashPassword("s3cr3t!", "salt12", "chal99")
        val wrong = RustDeskCrypto.hashPassword("wrong!", "salt12", "chal99")
        assertTrue(RustDeskCrypto.constantTimeEquals(h1, h2))
        assertFalse(RustDeskCrypto.constantTimeEquals(h1, wrong))
    }

    @Test
    fun rustdeskConfigFormattingAndHostParsing() {
        assertEquals("123 456 789", RustDeskConfig.formatIdForDisplay("123456789"))
        assertEquals("123456789", RustDeskConfig.sanitizeId("123 456 789"))
        assertEquals("my.server.com" to 21116, RustDeskConfig.parseHostPort("my.server.com", 21116))
        assertEquals("10.0.0.5" to 21120, RustDeskConfig.parseHostPort("10.0.0.5:21120", 21116))
        assertTrue(RustDeskConfig.isDirectAddress("192.168.1.50"))
        assertTrue(RustDeskConfig.isDirectAddress("10.0.0.5:21118"))
        assertFalse(RustDeskConfig.isDirectAddress("123 456 789"))
        assertEquals("192.168.1.50", RustDeskConfig.sanitizeId(" 192.168.1.50 "))
    }

    @Test
    fun fastPoly1305AndSalsa20MultiBlockKeyframeRoundTrip() {
        val key = RustDeskCrypto.randomBytes(32)
        val enc = RustDeskCrypto.StreamEncrypt.v0(key)
        val dec = RustDeskCrypto.StreamEncrypt.v0(key)
        val testLengths = listOf(0, 1, 15, 16, 17, 31, 32, 63, 64, 65, 1024, 131_073)
        for (len in testLengths) {
            val plain = ByteArray(len) { ((it * 31 + 7) and 0xFF).toByte() }
            val sealed = enc.encrypt(plain)
            val opened = dec.decrypt(sealed)
            assertArrayEquals("Mismatch at payload length $len", plain, opened)
        }

        // Verify HEVC VideoFrame wire tag (field 11) roundtrip
        val hevc = MessageProto.RustDeskMessage.OfVideoFrame(
            MessageProto.VideoFrame(
                codec = MessageProto.VideoCodec.H265,
                frames = listOf(MessageProto.EncodedVideoFrame(byteArrayOf(0, 0, 0, 1, 0x40), key = true, pts = 999L)),
                display = 0,
            ),
        )
        val decodedHevc = MessageProto.RustDeskMessage.decode(hevc.encode()) as MessageProto.RustDeskMessage.OfVideoFrame
        assertEquals(MessageProto.VideoCodec.H265, decodedHevc.msg.codec)
        assertEquals(1, decodedHevc.msg.frames.size)
        assertTrue(decodedHevc.msg.frames[0].key)
    }

    @Test
    fun appVersionCheckMatchesOrRejectsMismatchedPeers() {
        val wireV1 = com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.buildWireVersion("1.0.0")
        val wireV2 = com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.buildWireVersion("1.0.1")
        assertEquals("1.4.0+rsm-1.0.0", wireV1)

        val match = com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.check("1.0.0", wireV1)
        assertTrue(match is com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.Result.Match)

        val mismatch = com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.check("1.0.0", wireV2)
        assertTrue(mismatch is com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.Result.Mismatch)
        val msg = (mismatch as com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.Result.Mismatch).errorMessage()
        assertTrue(msg.contains("1.0.0") && msg.contains("1.0.1"))

        val external = com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.check("1.0.0", "1.4.0")
        assertTrue(external is com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck.Result.ExternalRustDeskPeer)
    }
}
