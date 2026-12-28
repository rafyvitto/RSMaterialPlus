package com.rafyvitto.rsmaterialplus.remote.protocol

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Pure-Kotlin NaCl (`TweetNaCl` XSalsa20-Poly1305, X25519 `crypto_box`, Ed25519 `crypto_sign`),
 * keyed BLAKE2b (`generichash`), and RustDesk's `Encrypt` / `KxTranscript` stream cipher.
 *
 * Byte-for-byte compatible with RustDesk's `sodiumoxide` wire layer (`hbb_common/src/tcp.rs`).
 */
object RustDeskCrypto {
    const val SECRETBOX_KEY_BYTES = 32
    const val SECRETBOX_NONCE_BYTES = 24
    const val SECRETBOX_MAC_BYTES = 16
    const val BOX_PUBLIC_KEY_BYTES = 32
    const val BOX_SECRET_KEY_BYTES = 32
    const val SIGN_PUBLIC_KEY_BYTES = 32
    const val SIGN_SECRET_KEY_BYTES = 64
    const val SIGN_BYTES = 64
    const val KX_VERSION_LATEST = 1

    private val KX_SPLIT_CONTEXT = "rdkx-spl".toByteArray(Charsets.US_ASCII)
    private const val KX_SPLIT_INITIATOR: Byte = 1
    private const val KX_SPLIT_RESPONDER: Byte = 2
    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    fun decodeBase64Key(base64: String): ByteArray? = runCatching {
        Base64.getDecoder().decode(base64.trim())
    }.getOrNull()?.takeIf { it.size == SIGN_PUBLIC_KEY_BYTES }

    fun encodeBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    /** RustDesk login password challenge response: SHA256(SHA256(password + salt) + challenge). */
    fun hashPassword(password: String, salt: String, challenge: String): ByteArray {
        val h1 = sha256(password.toByteArray(Charsets.UTF_8) + salt.toByteArray(Charsets.UTF_8))
        return sha256(h1 + challenge.toByteArray(Charsets.UTF_8))
    }

    fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    data class KeyPair(val publicKey: ByteArray, val secretKey: ByteArray)

    fun generateBoxKeyPair(): KeyPair {
        val pk = ByteArray(BOX_PUBLIC_KEY_BYTES)
        val sk = randomBytes(BOX_SECRET_KEY_BYTES)
        TweetNaCl.cryptoBoxKeyPairFromSk(pk, sk)
        return KeyPair(pk, sk)
    }

    fun generateSignKeyPair(): KeyPair {
        val pk = ByteArray(SIGN_PUBLIC_KEY_BYTES)
        val sk = ByteArray(SIGN_SECRET_KEY_BYTES)
        val seed = randomBytes(32)
        TweetNaCl.cryptoSignKeyPairFromSeed(pk, sk, seed)
        return KeyPair(pk, sk)
    }

    fun signKeyPairFromSeed(seed32: ByteArray): KeyPair {
        require(seed32.size == 32) { "Ed25519 seed must be 32 bytes" }
        val pk = ByteArray(SIGN_PUBLIC_KEY_BYTES)
        val sk = ByteArray(SIGN_SECRET_KEY_BYTES)
        TweetNaCl.cryptoSignKeyPairFromSeed(pk, sk, seed32)
        return KeyPair(pk, sk)
    }

    /** Returns `signature(64) || message` (same format as `sodiumoxide::crypto::sign::sign`). */
    fun sign(message: ByteArray, secretKey64: ByteArray): ByteArray {
        require(secretKey64.size == SIGN_SECRET_KEY_BYTES)
        return TweetNaCl.cryptoSign(message, secretKey64)
    }

    /** Verifies `signature(64) || message` and returns `message`, or `null` if invalid. */
    fun signOpen(signedMessage: ByteArray, publicKey32: ByteArray): ByteArray? {
        if (publicKey32.size != SIGN_PUBLIC_KEY_BYTES || signedMessage.size < SIGN_BYTES) return null
        return TweetNaCl.cryptoSignOpen(signedMessage, publicKey32)
    }

    /** `sodiumoxide::crypto::box_::seal` (returns MAC(16) || ciphertext). */
    fun boxSeal(plaintext: ByteArray, nonce24: ByteArray, theirPk32: ByteArray, ourSk32: ByteArray): ByteArray {
        require(nonce24.size == SECRETBOX_NONCE_BYTES)
        require(theirPk32.size == BOX_PUBLIC_KEY_BYTES)
        require(ourSk32.size == BOX_SECRET_KEY_BYTES)
        return TweetNaCl.cryptoBox(plaintext, nonce24, theirPk32, ourSk32)
    }

    /** `sodiumoxide::crypto::box_::open`, returns plaintext or null on auth failure. */
    fun boxOpen(ciphertext: ByteArray, nonce24: ByteArray, theirPk32: ByteArray, ourSk32: ByteArray): ByteArray? {
        if (nonce24.size != SECRETBOX_NONCE_BYTES || theirPk32.size != BOX_PUBLIC_KEY_BYTES || ourSk32.size != BOX_SECRET_KEY_BYTES) {
            return null
        }
        return TweetNaCl.cryptoBoxOpen(ciphertext, nonce24, theirPk32, ourSk32)
    }

    /** `sodiumoxide::crypto::secretbox::seal` (returns MAC(16) || ciphertext). */
    fun secretboxSeal(plaintext: ByteArray, nonce24: ByteArray, key32: ByteArray): ByteArray {
        require(nonce24.size == SECRETBOX_NONCE_BYTES)
        require(key32.size == SECRETBOX_KEY_BYTES)
        return TweetNaCl.cryptoSecretBox(plaintext, nonce24, key32)
    }

    /** `sodiumoxide::crypto::secretbox::open`, returns plaintext or null on auth failure. */
    fun secretboxOpen(ciphertext: ByteArray, nonce24: ByteArray, key32: ByteArray): ByteArray? {
        if (nonce24.size != SECRETBOX_NONCE_BYTES || key32.size != SECRETBOX_KEY_BYTES) return null
        return TweetNaCl.cryptoSecretBoxOpen(ciphertext, nonce24, key32)
    }

    fun kxVersionFor(advertised: Int): Int = minOf(advertised, KX_VERSION_LATEST)

    data class KxTranscript(
        val initiatorPk: ByteArray,
        val responderPk: ByteArray,
        val advertised: Int,
        val picked: Int,
    )

    /**
     * Stateful per-connection RustDesk stream cipher (`hbb_common::tcp::Encrypt`).
     * Supports both v0 (single shared key) and v1 (BLAKE2b transcript-bound split directional keys).
     */
    class StreamEncrypt private constructor(
        private val sendKey: ByteArray,
        private val recvKey: ByteArray,
    ) {
        private var sendSeq: Long = 0
        private var recvSeq: Long = 0

        @Synchronized
        fun encrypt(plaintext: ByteArray): ByteArray {
            sendSeq += 1
            return secretboxSeal(plaintext, seqNonce(sendSeq), sendKey)
        }

        @Synchronized
        fun decrypt(ciphertext: ByteArray): ByteArray {
            if (ciphertext.size <= 1) return ciphertext
            recvSeq += 1
            return secretboxOpen(ciphertext, seqNonce(recvSeq), recvKey)
                ?: throw SecurityException("RustDesk stream decryption failed at seq $recvSeq")
        }

        companion object {
            fun v0(key: ByteArray): StreamEncrypt {
                require(key.size == SECRETBOX_KEY_BYTES)
                val copy = key.copyOf()
                return StreamEncrypt(copy, copy)
            }

            fun v1Split(key: ByteArray, isInitiator: Boolean, transcript: KxTranscript): StreamEncrypt {
                require(key.size == SECRETBOX_KEY_BYTES)
                require(transcript.initiatorPk.size == BOX_PUBLIC_KEY_BYTES)
                require(transcript.responderPk.size == BOX_PUBLIC_KEY_BYTES)
                val initKey = deriveSubkey(key, KX_SPLIT_INITIATOR, transcript)
                val respKey = deriveSubkey(key, KX_SPLIT_RESPONDER, transcript)
                return if (isInitiator) StreamEncrypt(initKey, respKey) else StreamEncrypt(respKey, initKey)
            }

            fun negotiated(key: ByteArray, isInitiator: Boolean, transcript: KxTranscript): StreamEncrypt =
                if (transcript.picked == 0) v0(key) else v1Split(key, isInitiator, transcript)

            fun deriveSubkey(key: ByteArray, direction: Byte, t: KxTranscript): ByteArray {
                val blake = Blake2b(outLen = SECRETBOX_KEY_BYTES, key = key)
                blake.update(KX_SPLIT_CONTEXT)
                blake.update(byteArrayOf(direction))
                blake.update(leInt32(t.advertised))
                blake.update(leInt32(t.picked))
                blake.update(t.initiatorPk)
                blake.update(t.responderPk)
                return blake.finalizeHash()
            }

            private fun seqNonce(seq: Long): ByteArray {
                val nonce = ByteArray(SECRETBOX_NONCE_BYTES)
                for (i in 0 until 8) nonce[i] = ((seq ushr (i * 8)) and 0xFFL).toByte()
                return nonce
            }

            private fun leInt32(v: Int): ByteArray = byteArrayOf(
                (v and 0xFF).toByte(),
                ((v ushr 8) and 0xFF).toByte(),
                ((v ushr 16) and 0xFF).toByte(),
                ((v ushr 24) and 0xFF).toByte(),
            )
        }
    }
}

/**
 * RFC 7693 BLAKE2b (matches libsodium `crypto_generichash_blake2b` used by RustDesk v1 key split).
 */
internal class Blake2b(private val outLen: Int = 32, key: ByteArray? = null) {
    private val h = LongArray(8)
    private val buf = ByteArray(128)
    private var bufLen = 0
    private var t0 = 0L
    private var t1 = 0L

    init {
        require(outLen in 1..64)
        val keyLen = key?.size ?: 0
        require(keyLen <= 64)
        System.arraycopy(IV, 0, h, 0, 8)
        h[0] = h[0] xor (0x01010000L or (keyLen.toLong() shl 8) or outLen.toLong())
        if (key != null && keyLen > 0) {
            val block = ByteArray(128)
            System.arraycopy(key, 0, block, 0, keyLen)
            update(block)
        }
    }

    fun update(input: ByteArray, offset: Int = 0, length: Int = input.size - offset) {
        var pos = offset
        var rem = length
        while (rem > 0) {
            if (bufLen == 128) {
                t0 += 128L
                if (java.lang.Long.compareUnsigned(t0, 128L) < 0) t1 += 1L
                compress(false)
                bufLen = 0
            }
            val take = minOf(rem, 128 - bufLen)
            System.arraycopy(input, pos, buf, bufLen, take)
            bufLen += take
            pos += take
            rem -= take
        }
    }

    fun finalizeHash(): ByteArray {
        t0 += bufLen.toLong()
        if (java.lang.Long.compareUnsigned(t0, bufLen.toLong()) < 0) t1 += 1L
        for (i in bufLen until 128) buf[i] = 0
        compress(true)
        val out = ByteArray(outLen)
        for (i in 0 until outLen) {
            out[i] = ((h[i ushr 3] ushr ((i and 7) * 8)) and 0xFFL).toByte()
        }
        return out
    }

    private fun compress(last: Boolean) {
        val m = LongArray(16)
        for (i in 0 until 16) {
            val off = i * 8
            m[i] = (buf[off].toLong() and 0xFFL) or
                ((buf[off + 1].toLong() and 0xFFL) shl 8) or
                ((buf[off + 2].toLong() and 0xFFL) shl 16) or
                ((buf[off + 3].toLong() and 0xFFL) shl 24) or
                ((buf[off + 4].toLong() and 0xFFL) shl 32) or
                ((buf[off + 5].toLong() and 0xFFL) shl 40) or
                ((buf[off + 6].toLong() and 0xFFL) shl 48) or
                ((buf[off + 7].toLong() and 0xFFL) shl 56)
        }
        val v = LongArray(16)
        System.arraycopy(h, 0, v, 0, 8)
        System.arraycopy(IV, 0, v, 8, 8)
        v[12] = v[12] xor t0
        v[13] = v[13] xor t1
        if (last) v[14] = v[14].inv()

        fun g(a: Int, b: Int, c: Int, d: Int, x: Long, y: Long) {
            v[a] = v[a] + v[b] + x
            v[d] = java.lang.Long.rotateRight(v[d] xor v[a], 32)
            v[c] = v[c] + v[d]
            v[b] = java.lang.Long.rotateRight(v[b] xor v[c], 24)
            v[a] = v[a] + v[b] + y
            v[d] = java.lang.Long.rotateRight(v[d] xor v[a], 16)
            v[c] = v[c] + v[d]
            v[b] = java.lang.Long.rotateRight(v[b] xor v[c], 63)
        }

        for (r in 0 until 12) {
            val s = SIGMA[r % 10]
            g(0, 4, 8, 12, m[s[0]], m[s[1]])
            g(1, 5, 9, 13, m[s[2]], m[s[3]])
            g(2, 6, 10, 14, m[s[4]], m[s[5]])
            g(3, 7, 11, 15, m[s[6]], m[s[7]])
            g(0, 5, 10, 15, m[s[8]], m[s[9]])
            g(1, 6, 11, 12, m[s[10]], m[s[11]])
            g(2, 7, 8, 13, m[s[12]], m[s[13]])
            g(3, 4, 9, 14, m[s[14]], m[s[15]])
        }
        for (i in 0 until 8) h[i] = h[i] xor v[i] xor v[i + 8]
    }

    companion object {
        private val IV = longArrayOf(
            0x6a09e667f3bcc908L, -0x4498517a7b3558c5L, 0x3c6ef372fe94f82bL, -0x5ab00ac5a0e2c90fL,
            0x510e527fade682d1L, -0x64fa9773d4c193e1L, 0x1f83d9abfb41bd6bL, 0x5be0cd19137e2179L,
        )
        private val SIGMA = arrayOf(
            intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
            intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3),
            intArrayOf(11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4),
            intArrayOf(7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8),
            intArrayOf(9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13),
            intArrayOf(2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9),
            intArrayOf(12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11),
            intArrayOf(13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10),
            intArrayOf(6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5),
            intArrayOf(10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0),
        )
    }
}

/**
 * Pure-Kotlin port of Bernstein's public-domain TweetNaCl:
 * - XSalsa20-Poly1305 (`crypto_secretbox`)
 * - X25519 + HSalsa20 + XSalsa20-Poly1305 (`crypto_box`)
 * - Ed25519 (`crypto_sign` / `crypto_sign_open`)
 */
internal object TweetNaCl {
    private val SIGMA = "expand 32-byte k".toByteArray(Charsets.US_ASCII)
    private val ZERO16 = ByteArray(16)
    private val BASE_9 = ByteArray(32).apply { this[0] = 9 }

    private fun ld32(x: ByteArray, o: Int): Int =
        (x[o].toInt() and 0xFF) or
            ((x[o + 1].toInt() and 0xFF) shl 8) or
            ((x[o + 2].toInt() and 0xFF) shl 16) or
            ((x[o + 3].toInt() and 0xFF) shl 24)

    private fun st32(x: ByteArray, o: Int, u: Int) {
        x[o] = (u and 0xFF).toByte()
        x[o + 1] = ((u ushr 8) and 0xFF).toByte()
        x[o + 2] = ((u ushr 16) and 0xFF).toByte()
        x[o + 3] = ((u ushr 24) and 0xFF).toByte()
    }

    private fun core(out: ByteArray, inp: ByteArray, k: ByteArray, h: Boolean) {
        val j0 = 0x61707865 // "expa"
        val j5 = 0x3320646e // "nd 3"
        val j10 = 0x79622d32 // "2-by"
        val j15 = 0x6b206574 // "te k"
        val j1 = ld32(k, 0)
        val j2 = ld32(k, 4)
        val j3 = ld32(k, 8)
        val j4 = ld32(k, 12)
        val j6 = ld32(inp, 0)
        val j7 = ld32(inp, 4)
        val j8 = ld32(inp, 8)
        val j9 = ld32(inp, 12)
        val j11 = ld32(k, 16)
        val j12 = ld32(k, 20)
        val j13 = ld32(k, 24)
        val j14 = ld32(k, 28)

        var x0 = j0; var x1 = j1; var x2 = j2; var x3 = j3
        var x4 = j4; var x5 = j5; var x6 = j6; var x7 = j7
        var x8 = j8; var x9 = j9; var x10 = j10; var x11 = j11
        var x12 = j12; var x13 = j13; var x14 = j14; var x15 = j15

        // 10 double-rounds (20 rounds) fully in local Int registers — zero heap allocations
        for (r in 0 until 10) {
            // Column round
            x4 = x4 xor Integer.rotateLeft(x0 + x12, 7)
            x8 = x8 xor Integer.rotateLeft(x4 + x0, 9)
            x12 = x12 xor Integer.rotateLeft(x8 + x4, 13)
            x0 = x0 xor Integer.rotateLeft(x12 + x8, 18)

            x9 = x9 xor Integer.rotateLeft(x5 + x1, 7)
            x13 = x13 xor Integer.rotateLeft(x9 + x5, 9)
            x1 = x1 xor Integer.rotateLeft(x13 + x9, 13)
            x5 = x5 xor Integer.rotateLeft(x1 + x13, 18)

            x14 = x14 xor Integer.rotateLeft(x10 + x6, 7)
            x2 = x2 xor Integer.rotateLeft(x14 + x10, 9)
            x6 = x6 xor Integer.rotateLeft(x2 + x14, 13)
            x10 = x10 xor Integer.rotateLeft(x6 + x2, 18)

            x3 = x3 xor Integer.rotateLeft(x15 + x11, 7)
            x7 = x7 xor Integer.rotateLeft(x3 + x15, 9)
            x11 = x11 xor Integer.rotateLeft(x7 + x3, 13)
            x15 = x15 xor Integer.rotateLeft(x11 + x7, 18)

            // Row round
            x1 = x1 xor Integer.rotateLeft(x0 + x3, 7)
            x2 = x2 xor Integer.rotateLeft(x1 + x0, 9)
            x3 = x3 xor Integer.rotateLeft(x2 + x1, 13)
            x0 = x0 xor Integer.rotateLeft(x3 + x2, 18)

            x6 = x6 xor Integer.rotateLeft(x5 + x4, 7)
            x7 = x7 xor Integer.rotateLeft(x6 + x5, 9)
            x4 = x4 xor Integer.rotateLeft(x7 + x6, 13)
            x5 = x5 xor Integer.rotateLeft(x4 + x7, 18)

            x11 = x11 xor Integer.rotateLeft(x10 + x9, 7)
            x8 = x8 xor Integer.rotateLeft(x11 + x10, 9)
            x9 = x9 xor Integer.rotateLeft(x8 + x11, 13)
            x10 = x10 xor Integer.rotateLeft(x9 + x8, 18)

            x12 = x12 xor Integer.rotateLeft(x15 + x14, 7)
            x13 = x13 xor Integer.rotateLeft(x12 + x15, 9)
            x14 = x14 xor Integer.rotateLeft(x13 + x12, 13)
            x15 = x15 xor Integer.rotateLeft(x14 + x13, 18)
        }

        if (h) {
            st32(out, 0, x0)
            st32(out, 4, x5)
            st32(out, 8, x10)
            st32(out, 12, x15)
            st32(out, 16, x6)
            st32(out, 20, x7)
            st32(out, 24, x8)
            st32(out, 28, x9)
        } else {
            st32(out, 0, x0 + j0)
            st32(out, 4, x1 + j1)
            st32(out, 8, x2 + j2)
            st32(out, 12, x3 + j3)
            st32(out, 16, x4 + j4)
            st32(out, 20, x5 + j5)
            st32(out, 24, x6 + j6)
            st32(out, 28, x7 + j7)
            st32(out, 32, x8 + j8)
            st32(out, 36, x9 + j9)
            st32(out, 40, x10 + j10)
            st32(out, 44, x11 + j11)
            st32(out, 48, x12 + j12)
            st32(out, 52, x13 + j13)
            st32(out, 56, x14 + j14)
            st32(out, 60, x15 + j15)
        }
    }

    private fun hsalsa20(out: ByteArray, n: ByteArray, k: ByteArray) = core(out, n, k, true)
    private fun salsa20(out: ByteArray, n: ByteArray, k: ByteArray) = core(out, n, k, false)

    private fun streamSalsa20Xor(c: ByteArray, m: ByteArray?, bIn: Int, n: ByteArray, k: ByteArray) {
        val z = ByteArray(16)
        val x = ByteArray(64)
        System.arraycopy(n, 0, z, 0, 8)
        var b = bIn
        var off = 0
        while (b >= 64) {
            salsa20(x, z, k)
            if (m != null) {
                for (i in 0 until 64) c[off + i] = (m[off + i].toInt() xor x[i].toInt()).toByte()
            } else {
                System.arraycopy(x, 0, c, off, 64)
            }
            var u = 1
            for (i in 8 until 16) {
                u += z[i].toInt() and 0xFF
                z[i] = (u and 0xFF).toByte()
                u = u ushr 8
            }
            b -= 64
            off += 64
        }
        if (b > 0) {
            salsa20(x, z, k)
            if (m != null) {
                for (i in 0 until b) c[off + i] = (m[off + i].toInt() xor x[i].toInt()).toByte()
            } else {
                System.arraycopy(x, 0, c, off, b)
            }
        }
    }

    private fun streamXSalsa20Xor(c: ByteArray, m: ByteArray?, b: Int, n: ByteArray, k: ByteArray) {
        val s = ByteArray(32)
        hsalsa20(s, n, k)
        val nTail = n.copyOfRange(16, 24)
        streamSalsa20Xor(c, m, b, nTail, s)
    }

    private fun ld32u(x: ByteArray, o: Int): Long = ld32(x, o).toLong() and 0xFFFF_FFFFL

    /**
     * High-speed constant-time 5-limb radix-2^26 Poly1305 (Donna style) — ~30x faster than
     * byte-limb schoolbook multiplication with zero per-block allocations.
     */
    private fun poly1305(out: ByteArray, outOff: Int, m: ByteArray, mOffIn: Int, nIn: Int, k: ByteArray) {
        val r0 = ld32u(k, 0) and 0x3ffffffL
        val r1 = (ld32u(k, 3) ushr 2) and 0x3ffff03L
        val r2 = (ld32u(k, 6) ushr 4) and 0x3ffc0ffL
        val r3 = (ld32u(k, 9) ushr 6) and 0x3f03fffL
        val r4 = (ld32u(k, 12) ushr 8) and 0x00fffffL

        val s1 = r1 * 5L
        val s2 = r2 * 5L
        val s3 = r3 * 5L
        val s4 = r4 * 5L

        var h0 = 0L
        var h1 = 0L
        var h2 = 0L
        var h3 = 0L
        var h4 = 0L

        var mOff = mOffIn
        var remaining = nIn
        var tailBuf: ByteArray? = null

        while (remaining > 0) {
            val blk: ByteArray
            val bOff: Int
            val hibit: Long
            if (remaining >= 16) {
                blk = m
                bOff = mOff
                hibit = 1L shl 24
                mOff += 16
                remaining -= 16
            } else {
                val tb = tailBuf ?: ByteArray(16).also { tailBuf = it }
                System.arraycopy(m, mOff, tb, 0, remaining)
                tb[remaining] = 1
                for (i in remaining + 1 until 16) tb[i] = 0
                blk = tb
                bOff = 0
                hibit = 0L
                remaining = 0
            }

            h0 += ld32u(blk, bOff) and 0x3ffffffL
            h1 += (ld32u(blk, bOff + 3) ushr 2) and 0x3ffffffL
            h2 += (ld32u(blk, bOff + 6) ushr 4) and 0x3ffffffL
            h3 += (ld32u(blk, bOff + 9) ushr 6) and 0x3ffffffL
            h4 += (ld32u(blk, bOff + 12) ushr 8) or hibit

            val d0 = h0 * r0 + h1 * s4 + h2 * s3 + h3 * s2 + h4 * s1
            var d1 = h0 * r1 + h1 * r0 + h2 * s4 + h3 * s3 + h4 * s2
            var d2 = h0 * r2 + h1 * r1 + h2 * r0 + h3 * s4 + h4 * s3
            var d3 = h0 * r3 + h1 * r2 + h2 * r1 + h3 * r0 + h4 * s4
            var d4 = h0 * r4 + h1 * r3 + h2 * r2 + h3 * r1 + h4 * r0

            var c = d0 ushr 26; h0 = d0 and 0x3ffffffL
            d1 += c; c = d1 ushr 26; h1 = d1 and 0x3ffffffL
            d2 += c; c = d2 ushr 26; h2 = d2 and 0x3ffffffL
            d3 += c; c = d3 ushr 26; h3 = d3 and 0x3ffffffL
            d4 += c; c = d4 ushr 26; h4 = d4 and 0x3ffffffL
            h0 += c * 5L; c = h0 ushr 26; h0 = h0 and 0x3ffffffL
            h1 += c
        }

        // Full carry chain
        var c = h1 ushr 26; h1 = h1 and 0x3ffffffL
        h2 += c; c = h2 ushr 26; h2 = h2 and 0x3ffffffL
        h3 += c; c = h3 ushr 26; h3 = h3 and 0x3ffffffL
        h4 += c; c = h4 ushr 26; h4 = h4 and 0x3ffffffL
        h0 += c * 5L; c = h0 ushr 26; h0 = h0 and 0x3ffffffL
        h1 += c

        // Compute h + 5 - 2^130
        var g0 = h0 + 5L; c = g0 ushr 26; g0 = g0 and 0x3ffffffL
        var g1 = h1 + c; c = g1 ushr 26; g1 = g1 and 0x3ffffffL
        var g2 = h2 + c; c = g2 ushr 26; g2 = g2 and 0x3ffffffL
        var g3 = h3 + c; c = g3 ushr 26; g3 = g3 and 0x3ffffffL
        val g4 = h4 + c - (1L shl 26)

        // Constant-time select h if h < p, else g
        val mask = (g4 ushr 63) - 1L
        val invMask = mask.inv()
        h0 = (h0 and invMask) or (g0 and mask)
        h1 = (h1 and invMask) or (g1 and mask)
        h2 = (h2 and invMask) or (g2 and mask)
        h3 = (h3 and invMask) or (g3 and mask)
        h4 = (h4 and invMask) or (g4 and mask)

        // Pack 5x26-bit limbs into 4x32-bit words and add pad s = k[16..31]
        var f0 = ((h0) or (h1 shl 26)) and 0xFFFF_FFFFL
        var f1 = ((h1 ushr 6) or (h2 shl 20)) and 0xFFFF_FFFFL
        var f2 = ((h2 ushr 12) or (h3 shl 14)) and 0xFFFF_FFFFL
        var f3 = ((h3 ushr 18) or (h4 shl 8)) and 0xFFFF_FFFFL

        f0 += ld32u(k, 16)
        f1 += ld32u(k, 20) + (f0 ushr 32)
        f2 += ld32u(k, 24) + (f1 ushr 32)
        f3 += ld32u(k, 28) + (f2 ushr 32)

        st32(out, outOff, f0.toInt())
        st32(out, outOff + 4, f1.toInt())
        st32(out, outOff + 8, f2.toInt())
        st32(out, outOff + 12, f3.toInt())
    }

    private fun verify16(x: ByteArray, xOff: Int, y: ByteArray, yOff: Int): Boolean {
        var d = 0
        for (i in 0 until 16) d = d or ((x[xOff + i].toInt() xor y[yOff + i].toInt()) and 0xFF)
        return d == 0
    }

    fun cryptoSecretBox(plaintext: ByteArray, nonce24: ByteArray, key32: ByteArray): ByteArray {
        val m = ByteArray(32 + plaintext.size)
        System.arraycopy(plaintext, 0, m, 32, plaintext.size)
        val c = ByteArray(m.size)
        streamXSalsa20Xor(c, m, m.size, nonce24, key32)
        poly1305(c, 16, c, 32, c.size - 32, c)
        return c.copyOfRange(16, c.size)
    }

    fun cryptoSecretBoxOpen(ciphertext: ByteArray, nonce24: ByteArray, key32: ByteArray): ByteArray? {
        if (ciphertext.size < 16) return null
        val c = ByteArray(16 + ciphertext.size)
        System.arraycopy(ciphertext, 0, c, 16, ciphertext.size)
        val subkey = ByteArray(32)
        streamXSalsa20Xor(subkey, null, 32, nonce24, key32)
        val mac = ByteArray(16)
        poly1305(mac, 0, c, 32, c.size - 32, subkey)
        if (!verify16(mac, 0, c, 16)) return null
        val m = ByteArray(c.size)
        streamXSalsa20Xor(m, c, c.size, nonce24, key32)
        return m.copyOfRange(32, m.size)
    }

    // ---- Field arithmetic mod 2^255 - 19 (16 limbs of 16-bit signed longs) ----

    private fun gf(init: Long = 0L): LongArray = LongArray(16).apply { this[0] = init }

    private val GF0 = gf(0)
    private val GF1 = gf(1)
    private val _121665 = gf(0xDB41).apply { this[1] = 1 }
    private val D = longArrayOf(
        0x78a3, 0x1359, 0x4dca, 0x75eb, 0xd8ab, 0x4141, 0x0a4d, 0x0070,
        0xe898, 0x7779, 0x4079, 0x8cc7, 0xfe73, 0x2b6f, 0x6cee, 0x5203,
    )
    private val D2 = longArrayOf(
        0xf159, 0x26b2, 0x9b94, 0xebd6, 0xb156, 0x8283, 0x149a, 0x00e0,
        0xd130, 0xeef3, 0x80f2, 0x198e, 0xfce7, 0x56df, 0xd9dc, 0x2406,
    )
    private val X_BASE = longArrayOf(
        0xd51a, 0x8f25, 0x2d60, 0xc956, 0xa7b2, 0x9525, 0xc760, 0x692c,
        0xdc5c, 0xfdd6, 0xe231, 0xc0a4, 0x53fe, 0xcd6e, 0x36d3, 0x2169,
    )
    private val Y_BASE = longArrayOf(
        0x6658, 0x6666, 0x6666, 0x6666, 0x6666, 0x6666, 0x6666, 0x6666,
        0x6666, 0x6666, 0x6666, 0x6666, 0x6666, 0x6666, 0x6666, 0x6666,
    )
    private val I_CONST = longArrayOf(
        0xa0b0, 0x4a0e, 0x1b27, 0xc4ee, 0xe478, 0xad2f, 0x1806, 0x2f43,
        0xd7a7, 0x3dfb, 0x0099, 0x2b4d, 0xdf0b, 0x4fc1, 0x2480, 0x2b83,
    )

    private fun car25519(o: LongArray) {
        for (i in 0 until 16) {
            o[i] += 1L shl 16
            val c = o[i] shr 16
            if (i < 15) {
                o[i + 1] += c - 1
            } else {
                o[0] += 38 * (c - 1)
            }
            o[i] -= c shl 16
        }
    }

    private fun sel25519(p: LongArray, q: LongArray, b: Int) {
        val c = -(b.toLong())
        for (i in 0 until 16) {
            val t = c and (p[i] xor q[i])
            p[i] = p[i] xor t
            q[i] = q[i] xor t
        }
    }

    private fun pack25519(o: ByteArray, n: LongArray) {
        val t = n.copyOf()
        val m = LongArray(16)
        car25519(t)
        car25519(t)
        car25519(t)
        for (j in 0 until 2) {
            m[0] = t[0] - 0xffed
            for (i in 1 until 15) {
                m[i] = t[i] - 0xffff - ((m[i - 1] shr 16) and 1)
                m[i - 1] = m[i - 1] and 0xffff
            }
            m[15] = t[15] - 0x7fff - ((m[14] shr 16) and 1)
            val b = ((m[15] shr 16) and 1).toInt()
            m[14] = m[14] and 0xffff
            sel25519(t, m, 1 - b)
        }
        for (i in 0 until 16) {
            o[2 * i] = (t[i] and 0xff).toByte()
            o[2 * i + 1] = ((t[i] shr 8) and 0xff).toByte()
        }
    }

    private fun neq25519(a: LongArray, b: LongArray): Boolean {
        val c = ByteArray(32)
        val d = ByteArray(32)
        pack25519(c, a)
        pack25519(d, b)
        return !RustDeskCrypto.constantTimeEquals(c, d)
    }

    private fun par25519(a: LongArray): Byte {
        val d = ByteArray(32)
        pack25519(d, a)
        return (d[0].toInt() and 1).toByte()
    }

    private fun unpack25519(o: LongArray, n: ByteArray) {
        for (i in 0 until 16) {
            o[i] = (n[2 * i].toLong() and 0xff) + ((n[2 * i + 1].toLong() and 0xff) shl 8)
        }
        o[15] = o[15] and 0x7fff
    }

    private fun A(o: LongArray, a: LongArray, b: LongArray) {
        for (i in 0 until 16) o[i] = a[i] + b[i]
    }

    private fun Z(o: LongArray, a: LongArray, b: LongArray) {
        for (i in 0 until 16) o[i] = a[i] - b[i]
    }

    private fun M(o: LongArray, a: LongArray, b: LongArray) {
        val t = LongArray(31)
        for (i in 0 until 16) {
            for (j in 0 until 16) t[i + j] += a[i] * b[j]
        }
        for (i in 0 until 15) t[i] += 38 * t[i + 16]
        for (i in 0 until 16) o[i] = t[i]
        car25519(o)
        car25519(o)
    }

    private fun S(o: LongArray, a: LongArray) = M(o, a, a)

    private fun inv25519(o: LongArray, i: LongArray) {
        val c = i.copyOf()
        for (a in 253 downTo 0) {
            S(c, c)
            if (a != 2 && a != 4) M(c, c, i)
        }
        System.arraycopy(c, 0, o, 0, 16)
    }

    private fun pow2523(o: LongArray, i: LongArray) {
        val c = i.copyOf()
        for (a in 250 downTo 0) {
            S(c, c)
            if (a != 1) M(c, c, i)
        }
        System.arraycopy(c, 0, o, 0, 16)
    }

    // ---- X25519 / crypto_box ----

    fun scalarmult(q: ByteArray, n: ByteArray, p: ByteArray) {
        val z = n.copyOf()
        z[31] = ((z[31].toInt() and 127) or 64).toByte()
        z[0] = (z[0].toInt() and 248).toByte()
        val x = LongArray(80)
        unpack25519(x, p)
        val a = gf(1)
        val b = LongArray(16).also { System.arraycopy(x, 0, it, 0, 16) }
        val c = gf(0)
        val d = gf(1)
        val e = LongArray(16)
        val f = LongArray(16)

        for (i in 254 downTo 0) {
            val r = ((z[i ushr 3].toInt() ushr (i and 7)) and 1)
            sel25519(a, b, r)
            sel25519(c, d, r)
            A(e, a, c)
            Z(a, a, c)
            A(c, b, d)
            Z(b, b, d)
            S(d, e)
            S(f, a)
            M(a, c, a)
            M(c, b, e)
            A(e, a, c)
            Z(a, a, c)
            S(b, a)
            Z(c, d, f)
            M(a, c, _121665)
            A(a, a, d)
            M(c, c, a)
            M(a, d, f)
            M(d, b, x)
            S(b, e)
            sel25519(a, b, r)
            sel25519(c, d, r)
        }
        inv25519(c, c)
        M(a, a, c)
        pack25519(q, a)
    }

    fun cryptoBoxKeyPairFromSk(pk: ByteArray, sk: ByteArray) {
        scalarmult(pk, sk, BASE_9)
    }

    private fun boxBeforeNm(k: ByteArray, theirPk: ByteArray, ourSk: ByteArray) {
        val s = ByteArray(32)
        scalarmult(s, ourSk, theirPk)
        hsalsa20(k, ZERO16, s)
    }

    fun cryptoBox(plaintext: ByteArray, nonce24: ByteArray, theirPk: ByteArray, ourSk: ByteArray): ByteArray {
        val k = ByteArray(32)
        boxBeforeNm(k, theirPk, ourSk)
        return cryptoSecretBox(plaintext, nonce24, k)
    }

    fun cryptoBoxOpen(ciphertext: ByteArray, nonce24: ByteArray, theirPk: ByteArray, ourSk: ByteArray): ByteArray? {
        val k = ByteArray(32)
        boxBeforeNm(k, theirPk, ourSk)
        return cryptoSecretBoxOpen(ciphertext, nonce24, k)
    }

    // ---- Ed25519 / crypto_sign ----

    private fun sha512(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-512")
        for (p in parts) md.update(p)
        return md.digest()
    }

    private fun add(p: Array<LongArray>, q: Array<LongArray>) {
        val a = LongArray(16)
        val b = LongArray(16)
        val c = LongArray(16)
        val d = LongArray(16)
        val t = LongArray(16)
        val e = LongArray(16)
        val f = LongArray(16)
        val g = LongArray(16)
        val h = LongArray(16)
        Z(a, p[1], p[0])
        Z(t, q[1], q[0])
        M(a, a, t)
        A(b, p[0], p[1])
        A(t, q[0], q[1])
        M(b, b, t)
        M(c, p[3], q[3])
        M(c, c, D2)
        M(d, p[2], q[2])
        A(d, d, d)
        Z(e, b, a)
        Z(f, d, c)
        A(g, d, c)
        A(h, b, a)
        M(p[0], e, f)
        M(p[1], h, g)
        M(p[2], g, f)
        M(p[3], e, h)
    }

    private fun cswap(p: Array<LongArray>, q: Array<LongArray>, b: Int) {
        for (i in 0 until 4) sel25519(p[i], q[i], b)
    }

    private fun pack(r: ByteArray, p: Array<LongArray>) {
        val tx = LongArray(16)
        val ty = LongArray(16)
        val zi = LongArray(16)
        inv25519(zi, p[2])
        M(tx, p[0], zi)
        M(ty, p[1], zi)
        pack25519(r, ty)
        r[31] = (r[31].toInt() xor (par25519(tx).toInt() shl 7)).toByte()
    }

    private fun scalarmultEd(p: Array<LongArray>, q: Array<LongArray>, s: ByteArray) {
        System.arraycopy(GF0, 0, p[0], 0, 16)
        System.arraycopy(GF1, 0, p[1], 0, 16)
        System.arraycopy(GF1, 0, p[2], 0, 16)
        System.arraycopy(GF0, 0, p[3], 0, 16)
        for (i in 255 downTo 0) {
            val b = ((s[i ushr 3].toInt() ushr (i and 7)) and 1)
            cswap(p, q, b)
            add(q, p)
            add(p, p)
            cswap(p, q, b)
        }
    }

    private fun scalarbase(p: Array<LongArray>, s: ByteArray) {
        val q = Array(4) { LongArray(16) }
        System.arraycopy(X_BASE, 0, q[0], 0, 16)
        System.arraycopy(Y_BASE, 0, q[1], 0, 16)
        System.arraycopy(GF1, 0, q[2], 0, 16)
        M(q[3], X_BASE, Y_BASE)
        scalarmultEd(p, q, s)
    }

    private fun unpackneg(r: Array<LongArray>, p: ByteArray): Boolean {
        val t = LongArray(16)
        val chk = LongArray(16)
        val num = LongArray(16)
        val den = LongArray(16)
        val den2 = LongArray(16)
        val den4 = LongArray(16)
        val den6 = LongArray(16)
        System.arraycopy(GF1, 0, r[2], 0, 16)
        unpack25519(r[1], p)
        S(num, r[1])
        M(den, num, D)
        Z(num, num, r[2])
        A(den, r[2], den)
        S(den2, den)
        S(den4, den2)
        M(den6, den4, den2)
        M(t, den6, num)
        M(t, t, den)
        pow2523(t, t)
        M(t, t, num)
        M(t, t, den)
        M(t, t, den)
        M(r[0], t, den)
        S(chk, r[0])
        M(chk, chk, den)
        if (neq25519(chk, num)) M(r[0], r[0], I_CONST)
        S(chk, r[0])
        M(chk, chk, den)
        if (neq25519(chk, num)) return false
        if (par25519(r[0]).toInt() == ((p[31].toInt() ushr 7) and 1)) Z(r[0], GF0, r[0])
        M(r[3], r[0], r[1])
        return true
    }

    private val L = longArrayOf(
        0xed, 0xd3, 0xf5, 0x5c, 0x1a, 0x63, 0x12, 0x58,
        0xd6, 0x9c, 0xf7, 0xa2, 0xde, 0xf9, 0xde, 0x14,
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0x10,
    )

    private fun modL(r: ByteArray, x: LongArray) {
        for (i in 63 downTo 32) {
            var carry = 0L
            for (j in i - 32 until i - 12) {
                x[j] += carry - 16 * x[i] * L[j - (i - 32)]
                carry = (x[j] + 128) shr 8
                x[j] -= carry shl 8
            }
            x[i - 12] += carry
            x[i] = 0
        }
        var carry = 0L
        for (j in 0 until 32) {
            x[j] += carry - (x[31] shr 4) * L[j]
            carry = x[j] shr 8
            x[j] = x[j] and 255
        }
        for (j in 0 until 32) x[j] -= carry * L[j]
        for (i in 0 until 32) {
            x[i + 1] += x[i] shr 8
            r[i] = (x[i] and 255).toByte()
        }
    }

    private fun reduce(r: ByteArray) {
        val x = LongArray(64)
        for (i in 0 until 64) x[i] = (r[i].toLong() and 0xFFL)
        r.fill(0)
        modL(r, x)
    }

    fun cryptoSignKeyPairFromSeed(pk: ByteArray, sk: ByteArray, seed32: ByteArray) {
        val d = sha512(seed32)
        d[0] = (d[0].toInt() and 248).toByte()
        d[31] = (d[31].toInt() and 127).toByte()
        d[31] = (d[31].toInt() or 64).toByte()
        val p = Array(4) { LongArray(16) }
        scalarbase(p, d)
        pack(pk, p)
        System.arraycopy(seed32, 0, sk, 0, 32)
        System.arraycopy(pk, 0, sk, 32, 32)
    }

    fun cryptoSign(message: ByteArray, sk64: ByteArray): ByteArray {
        val d = sha512(sk64.copyOfRange(0, 32))
        d[0] = (d[0].toInt() and 248).toByte()
        d[31] = (d[31].toInt() and 127).toByte()
        d[31] = (d[31].toInt() or 64).toByte()

        val r = sha512(d.copyOfRange(32, 64), message)
        reduce(r)
        val p = Array(4) { LongArray(16) }
        scalarbase(p, r)
        val sigR = ByteArray(32)
        pack(sigR, p)

        val h = sha512(sigR, sk64.copyOfRange(32, 64), message)
        reduce(h)

        val x = LongArray(64)
        for (i in 0 until 32) x[i] = (r[i].toLong() and 0xFFL)
        for (i in 0 until 32) {
            for (j in 0 until 32) {
                x[i + j] += (h[i].toLong() and 0xFFL) * (d[j].toLong() and 0xFFL)
            }
        }
        val sigS = ByteArray(32)
        modL(sigS, x)

        val out = ByteArray(64 + message.size)
        System.arraycopy(sigR, 0, out, 0, 32)
        System.arraycopy(sigS, 0, out, 32, 32)
        System.arraycopy(message, 0, out, 64, message.size)
        return out
    }

    fun cryptoSignOpen(signedMessage: ByteArray, pk32: ByteArray): ByteArray? {
        if (signedMessage.size < 64) return null
        val q = Array(4) { LongArray(16) }
        if (!unpackneg(q, pk32)) return null
        val sigR = signedMessage.copyOfRange(0, 32)
        val sigS = signedMessage.copyOfRange(32, 64)
        val msg = signedMessage.copyOfRange(64, signedMessage.size)
        val h = sha512(sigR, pk32, msg)
        reduce(h)
        val p = Array(4) { LongArray(16) }
        scalarmultEd(p, q, h)
        val b = Array(4) { LongArray(16) }
        scalarbase(b, sigS)
        add(p, b)
        val t = ByteArray(32)
        pack(t, p)
        if (!RustDeskCrypto.constantTimeEquals(t, sigR)) return null
        return msg
    }
}
