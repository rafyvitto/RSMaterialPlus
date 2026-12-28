package com.rafyvitto.rsmaterialplus.remote.protocol

/**
 * Exact Protobuf v3 bindings for `github.com/rustdesk/rustdesk/libs/base/protos/message.proto`.
 */
object MessageProto {

    enum class PreferCodec(val value: Int) {
        AUTO(0), VP9(1), H264(2), H265(3), VP8(4), AV1(5)
    }

    enum class ControlKey(val value: Int) {
        UNKNOWN(0),
        ALT(1),
        BACKSPACE(2),
        CAPS_LOCK(3),
        CONTROL(4),
        DELETE(5),
        DOWN_ARROW(6),
        END(7),
        ESCAPE(8),
        HOME(21),
        LEFT_ARROW(22),
        META(23),
        PAGE_DOWN(25),
        PAGE_UP(26),
        RETURN(27),
        RIGHT_ARROW(28),
        SHIFT(29),
        SPACE(30),
        TAB(31),
        UP_ARROW(32),
        VOLUME_MUTE(76),
        VOLUME_UP(77),
        VOLUME_DOWN(78),
        POWER(79),
        LOCK_SCREEN(101);

        companion object {
            fun fromValue(v: Int): ControlKey = entries.firstOrNull { it.value == v } ?: UNKNOWN
        }
    }

    enum class KeyboardMode(val value: Int) {
        LEGACY(0), MAP(1), TRANSLATE(2), AUTO(3);

        companion object {
            fun fromValue(v: Int): KeyboardMode = entries.firstOrNull { it.value == v } ?: LEGACY
        }
    }

    data class SignedId(val id: ByteArray = ByteArray(0)) {
        fun encode(): ByteArray = ProtoWriter.build { writeBytes(1, id) }

        companion object {
            fun decode(bytes: ByteArray): SignedId {
                val r = ProtoReader(bytes)
                var id = ByteArray(0)
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> id = r.readBytes()
                        else -> r.skipField(tag and 7)
                    }
                }
                return SignedId(id)
            }
        }
    }

    data class PublicKey(
        val asymmetricValue: ByteArray = ByteArray(0),
        val symmetricValue: ByteArray = ByteArray(0),
        val kxVersion: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeBytes(1, asymmetricValue)
            writeBytes(2, symmetricValue)
            writeUInt32(3, kxVersion)
        }

        companion object {
            fun decode(bytes: ByteArray): PublicKey {
                val r = ProtoReader(bytes)
                var asym = ByteArray(0)
                var sym = ByteArray(0)
                var kx = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> asym = r.readBytes()
                        2 -> sym = r.readBytes()
                        3 -> kx = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return PublicKey(asym, sym, kx)
            }
        }
    }

    data class Hash(val salt: String = "", val challenge: String = "") {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, salt)
            writeString(2, challenge)
        }

        companion object {
            fun decode(bytes: ByteArray): Hash {
                val r = ProtoReader(bytes)
                var salt = ""
                var challenge = ""
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> salt = r.readString()
                        2 -> challenge = r.readString()
                        else -> r.skipField(tag and 7)
                    }
                }
                return Hash(salt, challenge)
            }
        }
    }

    data class SupportedDecoding(
        val abilityVp9: Int = 0,
        val abilityH264: Int = 1,
        val abilityH265: Int = 0,
        val prefer: PreferCodec = PreferCodec.H264,
        val abilityVp8: Int = 0,
        val abilityAv1: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeInt32(1, abilityVp9)
            writeInt32(2, abilityH264)
            writeInt32(3, abilityH265)
            writeInt32(4, prefer.value)
            writeInt32(5, abilityVp8)
            writeInt32(6, abilityAv1)
        }
    }

    data class SupportedEncoding(
        val h264: Boolean = true,
        val h265: Boolean = false,
        val vp8: Boolean = false,
        val av1: Boolean = false,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeBool(1, h264)
            writeBool(2, h265)
            writeBool(3, vp8)
            writeBool(4, av1)
        }

        companion object {
            fun decode(bytes: ByteArray): SupportedEncoding {
                val r = ProtoReader(bytes)
                var h264 = false
                var h265 = false
                var vp8 = false
                var av1 = false
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> h264 = r.readBool()
                        2 -> h265 = r.readBool()
                        3 -> vp8 = r.readBool()
                        4 -> av1 = r.readBool()
                        else -> r.skipField(tag and 7)
                    }
                }
                return SupportedEncoding(h264, h265, vp8, av1)
            }
        }
    }

    data class OptionMessage(
        val imageQuality: Int = 3, // Balanced
        val supportedDecoding: SupportedDecoding? = null,
        val customFps: Int = 30,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeInt32(1, imageQuality)
            supportedDecoding?.let { writeMessage(10, it.encode()) }
            writeInt32(11, customFps)
        }
    }

    data class LoginRequest(
        val username: String = "",
        val password: ByteArray = ByteArray(0),
        val myId: String = "",
        val myName: String = "",
        val option: OptionMessage? = null,
        val videoAckRequired: Boolean = false,
        val sessionId: Long = 0L,
        val version: String = "1.4.0",
        val myPlatform: String = "Android",
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, username)
            writeBytes(2, password)
            writeString(4, myId)
            writeString(5, myName)
            option?.let { writeMessage(6, it.encode()) }
            writeBool(9, videoAckRequired)
            writeUInt64(10, sessionId)
            writeString(11, version)
            writeString(13, myPlatform)
        }

        companion object {
            fun decode(bytes: ByteArray): LoginRequest {
                val r = ProtoReader(bytes)
                var username = ""
                var password = ByteArray(0)
                var myId = ""
                var myName = ""
                var videoAck = false
                var sessionId = 0L
                var version = ""
                var platform = ""
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> username = r.readString()
                        2 -> password = r.readBytes()
                        4 -> myId = r.readString()
                        5 -> myName = r.readString()
                        9 -> videoAck = r.readBool()
                        10 -> sessionId = r.readVarint64()
                        11 -> version = r.readString()
                        13 -> platform = r.readString()
                        else -> r.skipField(tag and 7)
                    }
                }
                return LoginRequest(username, password, myId, myName, null, videoAck, sessionId, version, platform)
            }
        }
    }

    data class DisplayInfo(
        val x: Int = 0,
        val y: Int = 0,
        val width: Int = 720,
        val height: Int = 1280,
        val name: String = "Android",
        val online: Boolean = true,
        val cursorEmbedded: Boolean = false,
        val scale: Double = 1.0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeSInt32(1, x)
            writeSInt32(2, y)
            writeInt32(3, width)
            writeInt32(4, height)
            writeString(5, name)
            writeBool(6, online)
            writeBool(7, cursorEmbedded)
            writeDouble(9, scale)
        }

        companion object {
            fun decode(bytes: ByteArray): DisplayInfo {
                val r = ProtoReader(bytes)
                var x = 0
                var y = 0
                var w = 0
                var h = 0
                var name = ""
                var online = false
                var cursorEmbedded = false
                var scale = 1.0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> x = r.readSInt32()
                        2 -> y = r.readSInt32()
                        3 -> w = r.readVarint32()
                        4 -> h = r.readVarint32()
                        5 -> name = r.readString()
                        6 -> online = r.readBool()
                        7 -> cursorEmbedded = r.readBool()
                        9 -> scale = r.readDouble()
                        else -> r.skipField(tag and 7)
                    }
                }
                return DisplayInfo(x, y, w, h, name, online, cursorEmbedded, scale)
            }
        }
    }

    data class PeerInfo(
        val username: String = "",
        val hostname: String = "",
        val platform: String = "Android",
        val displays: List<DisplayInfo> = emptyList(),
        val currentDisplay: Int = 0,
        val version: String = "1.4.0",
        val encoding: SupportedEncoding = SupportedEncoding(h264 = true),
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, username)
            writeString(2, hostname)
            writeString(3, platform)
            displays.forEach { writeMessage(4, it.encode()) }
            writeInt32(5, currentDisplay)
            writeString(7, version)
            writeMessage(10, encoding.encode())
        }

        companion object {
            fun decode(bytes: ByteArray): PeerInfo {
                val r = ProtoReader(bytes)
                var username = ""
                var hostname = ""
                var platform = ""
                val displays = mutableListOf<DisplayInfo>()
                var currentDisplay = 0
                var version = ""
                var encoding = SupportedEncoding(h264 = true)
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> username = r.readString()
                        2 -> hostname = r.readString()
                        3 -> platform = r.readString()
                        4 -> displays.add(DisplayInfo.decode(r.readBytes()))
                        5 -> currentDisplay = r.readVarint32()
                        7 -> version = r.readString()
                        10 -> encoding = SupportedEncoding.decode(r.readBytes())
                        else -> r.skipField(tag and 7)
                    }
                }
                return PeerInfo(username, hostname, platform, displays, currentDisplay, version, encoding)
            }
        }
    }

    data class LoginResponse(
        val error: String? = null,
        val peerInfo: PeerInfo? = null,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            if (error != null) writeString(1, error, force = true)
            else if (peerInfo != null) writeMessage(2, peerInfo.encode())
        }

        companion object {
            fun decode(bytes: ByteArray): LoginResponse {
                val r = ProtoReader(bytes)
                var error: String? = null
                var info: PeerInfo? = null
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> error = r.readString()
                        2 -> info = PeerInfo.decode(r.readBytes())
                        else -> r.skipField(tag and 7)
                    }
                }
                return LoginResponse(error, info)
            }
        }
    }

    data class EncodedVideoFrame(
        val data: ByteArray = ByteArray(0),
        val key: Boolean = false,
        val pts: Long = 0L,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeBytes(1, data)
            writeBool(2, key)
            writeInt64(3, pts)
        }

        companion object {
            fun decode(bytes: ByteArray): EncodedVideoFrame {
                val r = ProtoReader(bytes)
                var data = ByteArray(0)
                var key = false
                var pts = 0L
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> data = r.readBytes()
                        2 -> key = r.readBool()
                        3 -> pts = r.readVarint64()
                        else -> r.skipField(tag and 7)
                    }
                }
                return EncodedVideoFrame(data, key, pts)
            }
        }
    }

    data class EncodedVideoFrames(val frames: List<EncodedVideoFrame> = emptyList()) {
        fun encode(): ByteArray = ProtoWriter.build {
            frames.forEach { writeMessage(1, it.encode()) }
        }

        companion object {
            fun decode(bytes: ByteArray): EncodedVideoFrames {
                val r = ProtoReader(bytes)
                val frames = mutableListOf<EncodedVideoFrame>()
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> frames.add(EncodedVideoFrame.decode(r.readBytes()))
                        else -> r.skipField(tag and 7)
                    }
                }
                return EncodedVideoFrames(frames)
            }
        }
    }

    enum class VideoCodec { H264, H265, VP8, VP9, AV1, UNKNOWN }

    data class VideoFrame(
        val codec: VideoCodec = VideoCodec.H264,
        val frames: List<EncodedVideoFrame> = emptyList(),
        val display: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            val encoded = EncodedVideoFrames(frames).encode()
            val field = when (codec) {
                VideoCodec.VP9 -> 6
                VideoCodec.H264 -> 10
                VideoCodec.H265 -> 11
                VideoCodec.VP8 -> 12
                VideoCodec.AV1 -> 13
                VideoCodec.UNKNOWN -> 10
            }
            writeMessage(field, encoded)
            writeInt32(14, display)
        }

        companion object {
            fun decode(bytes: ByteArray): VideoFrame {
                val r = ProtoReader(bytes)
                var codec = VideoCodec.UNKNOWN
                var frames = emptyList<EncodedVideoFrame>()
                var display = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        6 -> { codec = VideoCodec.VP9; frames = EncodedVideoFrames.decode(r.readBytes()).frames }
                        10 -> { codec = VideoCodec.H264; frames = EncodedVideoFrames.decode(r.readBytes()).frames }
                        11 -> { codec = VideoCodec.H265; frames = EncodedVideoFrames.decode(r.readBytes()).frames }
                        12 -> { codec = VideoCodec.VP8; frames = EncodedVideoFrames.decode(r.readBytes()).frames }
                        13 -> { codec = VideoCodec.AV1; frames = EncodedVideoFrames.decode(r.readBytes()).frames }
                        14 -> display = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return VideoFrame(codec, frames, display)
            }
        }
    }

    data class MouseEvent(
        val mask: Int = 0,
        val x: Int = 0,
        val y: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeInt32(1, mask)
            writeSInt32(2, x)
            writeSInt32(3, y)
        }

        companion object {
            const val LEFT_MOVE = 8
            const val LEFT_DOWN = 9
            const val LEFT_UP = 10
            const val RIGHT_UP = 18
            const val WHEEL_BUTTON_DOWN = 33
            const val WHEEL_BUTTON_UP = 34
            const val BACK_UP = 66
            const val MOUSE_TYPE_WHEEL = 3

            fun decode(bytes: ByteArray): MouseEvent {
                val r = ProtoReader(bytes)
                var mask = 0
                var x = 0
                var y = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> mask = r.readVarint32()
                        2 -> x = r.readSInt32()
                        3 -> y = r.readSInt32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return MouseEvent(mask, x, y)
            }
        }
    }

    data class KeyEvent(
        val down: Boolean = false,
        val press: Boolean = false,
        val controlKey: ControlKey? = null,
        val chr: Int? = null,
        val unicode: Int? = null,
        val seq: String? = null,
        val mode: KeyboardMode = KeyboardMode.LEGACY,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeBool(1, down)
            writeBool(2, press)
            controlKey?.let { writeInt32(3, it.value, force = true) }
            chr?.let { writeUInt32(4, it, force = true) }
            unicode?.let { writeUInt32(5, it, force = true) }
            seq?.let { writeString(6, it, force = true) }
            writeInt32(9, mode.value)
        }

        companion object {
            fun decode(bytes: ByteArray): KeyEvent {
                val r = ProtoReader(bytes)
                var down = false
                var press = false
                var ctrl: ControlKey? = null
                var chr: Int? = null
                var unicode: Int? = null
                var seq: String? = null
                var mode = KeyboardMode.LEGACY
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> down = r.readBool()
                        2 -> press = r.readBool()
                        3 -> ctrl = ControlKey.fromValue(r.readVarint32())
                        4 -> chr = r.readVarint32()
                        5 -> unicode = r.readVarint32()
                        6 -> seq = r.readString()
                        9 -> mode = KeyboardMode.fromValue(r.readVarint32())
                        else -> r.skipField(tag and 7)
                    }
                }
                return KeyEvent(down, press, ctrl, chr, unicode, seq, mode)
            }
        }
    }

    data class Clipboard(
        val compress: Boolean = false,
        val content: ByteArray = ByteArray(0),
        val format: Int = 0, // Text
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeBool(1, compress)
            writeBytes(2, content)
            writeInt32(5, format)
        }

        companion object {
            fun decode(bytes: ByteArray): Clipboard {
                val r = ProtoReader(bytes)
                var compress = false
                var content = ByteArray(0)
                var format = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> compress = r.readBool()
                        2 -> content = r.readBytes()
                        5 -> format = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return Clipboard(compress, content, format)
            }
        }
    }

    data class TestDelay(
        val time: Long = 0L,
        val fromClient: Boolean = false,
        val lastDelay: Int = 0,
        val targetBitrate: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeInt64(1, time)
            writeBool(2, fromClient)
            writeUInt32(3, lastDelay)
            writeUInt32(4, targetBitrate)
        }

        companion object {
            fun decode(bytes: ByteArray): TestDelay {
                val r = ProtoReader(bytes)
                var time = 0L
                var fromClient = false
                var lastDelay = 0
                var targetBitrate = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> time = r.readVarint64()
                        2 -> fromClient = r.readBool()
                        3 -> lastDelay = r.readVarint32()
                        4 -> targetBitrate = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return TestDelay(time, fromClient, lastDelay, targetBitrate)
            }
        }
    }

    sealed class Misc {
        data class ChatMessage(val text: String) : Misc()
        data class CloseReason(val reason: String) : Misc()
        data object RefreshVideo : Misc()
        data object VideoReceived : Misc()
        data class Option(val option: OptionMessage) : Misc()
        data class Unknown(val field: Int) : Misc()

        fun encode(): ByteArray = ProtoWriter.build {
            when (this@Misc) {
                is ChatMessage -> writeMessage(4, ProtoWriter.build { writeString(1, text) })
                is Option -> writeMessage(7, option.encode())
                is CloseReason -> writeString(9, reason, force = true)
                RefreshVideo -> writeBool(10, true, force = true)
                VideoReceived -> writeBool(12, true, force = true)
                is Unknown -> Unit
            }
        }

        companion object {
            fun decode(bytes: ByteArray): Misc {
                val r = ProtoReader(bytes)
                var res: Misc = Unknown(0)
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (val field = tag ushr 3) {
                        4 -> {
                            val cr = ProtoReader(r.readBytes())
                            var text = ""
                            while (cr.hasNext()) {
                                val ct = cr.readTag()
                                if ((ct ushr 3) == 1) text = cr.readString() else cr.skipField(ct and 7)
                            }
                            res = ChatMessage(text)
                        }
                        9 -> res = CloseReason(r.readString())
                        10 -> { r.readBool(); res = RefreshVideo }
                        12 -> { r.readBool(); res = VideoReceived }
                        else -> {
                            r.skipField(tag and 7)
                            if (res is Unknown) res = Unknown(field)
                        }
                    }
                }
                return res
            }
        }
    }

    sealed class RustDeskMessage {
        data class OfSignedId(val msg: SignedId) : RustDeskMessage()
        data class OfPublicKey(val msg: PublicKey) : RustDeskMessage()
        data class OfTestDelay(val msg: TestDelay) : RustDeskMessage()
        data class OfVideoFrame(val msg: VideoFrame) : RustDeskMessage()
        data class OfLoginRequest(val msg: LoginRequest) : RustDeskMessage()
        data class OfLoginResponse(val msg: LoginResponse) : RustDeskMessage()
        data class OfHash(val msg: Hash) : RustDeskMessage()
        data class OfMouseEvent(val msg: MouseEvent) : RustDeskMessage()
        data class OfKeyEvent(val msg: KeyEvent) : RustDeskMessage()
        data class OfClipboard(val msg: Clipboard) : RustDeskMessage()
        data class OfMisc(val msg: Misc) : RustDeskMessage()
        data class OfPeerInfo(val msg: PeerInfo) : RustDeskMessage()
        data object Empty : RustDeskMessage()
        data class Unknown(val fieldNumber: Int) : RustDeskMessage()

        fun encode(): ByteArray = ProtoWriter.build {
            when (this@RustDeskMessage) {
                is OfSignedId -> writeMessage(3, msg.encode())
                is OfPublicKey -> writeMessage(4, msg.encode())
                is OfTestDelay -> writeMessage(5, msg.encode())
                is OfVideoFrame -> writeMessage(6, msg.encode())
                is OfLoginRequest -> writeMessage(7, msg.encode())
                is OfLoginResponse -> writeMessage(8, msg.encode())
                is OfHash -> writeMessage(9, msg.encode())
                is OfMouseEvent -> writeMessage(10, msg.encode())
                is OfKeyEvent -> writeMessage(15, msg.encode())
                is OfClipboard -> writeMessage(16, msg.encode())
                is OfMisc -> writeMessage(19, msg.encode())
                is OfPeerInfo -> writeMessage(25, msg.encode())
                Empty, is Unknown -> Unit
            }
        }

        companion object {
            fun decode(bytes: ByteArray): RustDeskMessage {
                if (bytes.isEmpty()) return Empty
                val r = ProtoReader(bytes)
                var res: RustDeskMessage = Empty
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (val field = tag ushr 3) {
                        3 -> res = OfSignedId(SignedId.decode(r.readBytes()))
                        4 -> res = OfPublicKey(PublicKey.decode(r.readBytes()))
                        5 -> res = OfTestDelay(TestDelay.decode(r.readBytes()))
                        6 -> res = OfVideoFrame(VideoFrame.decode(r.readBytes()))
                        7 -> res = OfLoginRequest(LoginRequest.decode(r.readBytes()))
                        8 -> res = OfLoginResponse(LoginResponse.decode(r.readBytes()))
                        9 -> res = OfHash(Hash.decode(r.readBytes()))
                        10 -> res = OfMouseEvent(MouseEvent.decode(r.readBytes()))
                        15 -> res = OfKeyEvent(KeyEvent.decode(r.readBytes()))
                        16 -> res = OfClipboard(Clipboard.decode(r.readBytes()))
                        19 -> res = OfMisc(Misc.decode(r.readBytes()))
                        25 -> res = OfPeerInfo(PeerInfo.decode(r.readBytes()))
                        else -> {
                            r.skipField(tag and 7)
                            if (res is Empty) res = Unknown(field)
                        }
                    }
                }
                return res
            }
        }
    }
}
