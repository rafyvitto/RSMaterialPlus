package com.rafyvitto.rsmaterialplus.remote.protocol

/**
 * Exact Protobuf v3 bindings for `github.com/rustdesk/hbb_common/protos/rendezvous.proto`.
 */
object RendezvousProto {

    enum class ConnType(val value: Int) {
        DEFAULT_CONN(0),
        FILE_TRANSFER(1),
        PORT_FORWARD(2),
        RDP(3),
        VIEW_CAMERA(4),
        TERMINAL(5);

        companion object {
            fun fromValue(v: Int): ConnType = entries.firstOrNull { it.value == v } ?: DEFAULT_CONN
        }
    }

    enum class NatType(val value: Int) {
        UNKNOWN_NAT(0),
        ASYMMETRIC(1),
        SYMMETRIC(2);

        companion object {
            fun fromValue(v: Int): NatType = entries.firstOrNull { it.value == v } ?: UNKNOWN_NAT
        }
    }

    enum class RegisterPkResult(val value: Int) {
        OK(0),
        UUID_MISMATCH(2),
        ID_EXISTS(3),
        TOO_FREQUENT(4),
        INVALID_ID_FORMAT(5),
        NOT_SUPPORT(6),
        SERVER_ERROR(7),
        NOT_DEPLOYED(8);

        companion object {
            fun fromValue(v: Int): RegisterPkResult = entries.firstOrNull { it.value == v } ?: SERVER_ERROR
        }
    }

    enum class PunchHoleFailure(val value: Int) {
        ID_NOT_EXIST(0),
        OFFLINE(2),
        LICENSE_MISMATCH(3),
        LICENSE_OVERUSE(4);

        companion object {
            fun fromValue(v: Int): PunchHoleFailure = entries.firstOrNull { it.value == v } ?: ID_NOT_EXIST
        }
    }

    data class IdPk(
        val id: String = "",
        val pk: ByteArray = ByteArray(0),
        val dtlsFingerprint: String = "",
        val kxVersion: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, id)
            writeBytes(2, pk)
            writeString(3, dtlsFingerprint)
            writeUInt32(4, kxVersion)
        }

        companion object {
            fun decode(bytes: ByteArray): IdPk {
                val r = ProtoReader(bytes)
                var id = ""
                var pk = ByteArray(0)
                var fp = ""
                var kx = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> id = r.readString()
                        2 -> pk = r.readBytes()
                        3 -> fp = r.readString()
                        4 -> kx = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return IdPk(id, pk, fp, kx)
            }
        }
    }

    data class RegisterPeer(val id: String = "", val serial: Int = 0) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, id)
            writeInt32(2, serial)
        }
    }

    data class RegisterPeerResponse(val requestPk: Boolean = false) {
        companion object {
            fun decode(bytes: ByteArray): RegisterPeerResponse {
                val r = ProtoReader(bytes)
                var reqPk = false
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        2 -> reqPk = r.readBool()
                        else -> r.skipField(tag and 7)
                    }
                }
                return RegisterPeerResponse(reqPk)
            }
        }
    }

    data class RegisterPk(
        val id: String = "",
        val uuid: ByteArray = ByteArray(0),
        val pk: ByteArray = ByteArray(0),
        val oldId: String = "",
        val noRegisterDevice: Boolean = false,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, id)
            writeBytes(2, uuid)
            writeBytes(3, pk)
            writeString(4, oldId)
            writeBool(5, noRegisterDevice)
        }
    }

    data class RegisterPkResponse(
        val result: RegisterPkResult = RegisterPkResult.OK,
        val keepAlive: Int = 0,
    ) {
        companion object {
            fun decode(bytes: ByteArray): RegisterPkResponse {
                val r = ProtoReader(bytes)
                var result = RegisterPkResult.OK
                var keepAlive = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> result = RegisterPkResult.fromValue(r.readVarint32())
                        2 -> keepAlive = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return RegisterPkResponse(result, keepAlive)
            }
        }
    }

    data class PunchHoleRequest(
        val id: String = "",
        val natType: NatType = NatType.SYMMETRIC,
        val licenceKey: String = "",
        val connType: ConnType = ConnType.DEFAULT_CONN,
        val token: String = "",
        val version: String = "1.4.0",
        val udpPort: Int = 0,
        val forceRelay: Boolean = true,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, id)
            writeInt32(2, natType.value)
            writeString(3, licenceKey)
            writeInt32(4, connType.value)
            writeString(5, token)
            writeString(6, version)
            writeInt32(7, udpPort)
            writeBool(8, forceRelay)
        }
    }

    data class PunchHole(
        val socketAddr: ByteArray = ByteArray(0),
        val relayServer: String = "",
        val natType: NatType = NatType.UNKNOWN_NAT,
        val udpPort: Int = 0,
        val forceRelay: Boolean = false,
    ) {
        companion object {
            fun decode(bytes: ByteArray): PunchHole {
                val r = ProtoReader(bytes)
                var addr = ByteArray(0)
                var relay = ""
                var nat = NatType.UNKNOWN_NAT
                var udpPort = 0
                var forceRelay = false
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> addr = r.readBytes()
                        2 -> relay = r.readString()
                        3 -> nat = NatType.fromValue(r.readVarint32())
                        4 -> udpPort = r.readVarint32()
                        5 -> forceRelay = r.readBool()
                        else -> r.skipField(tag and 7)
                    }
                }
                return PunchHole(addr, relay, nat, udpPort, forceRelay)
            }
        }
    }

    data class PunchHoleResponse(
        val socketAddr: ByteArray = ByteArray(0),
        val pk: ByteArray = ByteArray(0),
        val failure: PunchHoleFailure? = null,
        val relayServer: String = "",
        val otherFailure: String = "",
        val feedback: Int = 0,
    ) {
        companion object {
            fun decode(bytes: ByteArray): PunchHoleResponse {
                val r = ProtoReader(bytes)
                var addr = ByteArray(0)
                var pk = ByteArray(0)
                var failure: PunchHoleFailure? = null
                var relay = ""
                var otherFailure = ""
                var feedback = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> addr = r.readBytes()
                        2 -> pk = r.readBytes()
                        3 -> failure = PunchHoleFailure.fromValue(r.readVarint32())
                        4 -> relay = r.readString()
                        7 -> otherFailure = r.readString()
                        8 -> feedback = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return PunchHoleResponse(addr, pk, failure, relay, otherFailure, feedback)
            }
        }
    }

    data class RequestRelay(
        val id: String = "",
        val uuid: String = "",
        val socketAddr: ByteArray = ByteArray(0),
        val relayServer: String = "",
        val secure: Boolean = false,
        val licenceKey: String = "",
        val connType: ConnType = ConnType.DEFAULT_CONN,
        val token: String = "",
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeString(1, id)
            writeString(2, uuid)
            writeBytes(3, socketAddr)
            writeString(4, relayServer)
            writeBool(5, secure)
            writeString(6, licenceKey)
            writeInt32(7, connType.value)
            writeString(8, token)
        }

        companion object {
            fun decode(bytes: ByteArray): RequestRelay {
                val r = ProtoReader(bytes)
                var id = ""
                var uuid = ""
                var addr = ByteArray(0)
                var relay = ""
                var secure = false
                var key = ""
                var connType = ConnType.DEFAULT_CONN
                var token = ""
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> id = r.readString()
                        2 -> uuid = r.readString()
                        3 -> addr = r.readBytes()
                        4 -> relay = r.readString()
                        5 -> secure = r.readBool()
                        6 -> key = r.readString()
                        7 -> connType = ConnType.fromValue(r.readVarint32())
                        8 -> token = r.readString()
                        else -> r.skipField(tag and 7)
                    }
                }
                return RequestRelay(id, uuid, addr, relay, secure, key, connType, token)
            }
        }
    }

    data class RelayResponse(
        val socketAddr: ByteArray = ByteArray(0),
        val uuid: String = "",
        val relayServer: String = "",
        val id: String = "",
        val pk: ByteArray = ByteArray(0),
        val refuseReason: String = "",
        val version: String = "",
        val feedback: Int = 0,
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            writeBytes(1, socketAddr)
            writeString(2, uuid)
            writeString(3, relayServer)
            if (id.isNotEmpty()) writeString(4, id)
            else if (pk.isNotEmpty()) writeBytes(5, pk)
            writeString(6, refuseReason)
            writeString(7, version)
            writeInt32(9, feedback)
        }

        companion object {
            fun decode(bytes: ByteArray): RelayResponse {
                val r = ProtoReader(bytes)
                var addr = ByteArray(0)
                var uuid = ""
                var relay = ""
                var id = ""
                var pk = ByteArray(0)
                var refuse = ""
                var version = ""
                var feedback = 0
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> addr = r.readBytes()
                        2 -> uuid = r.readString()
                        3 -> relay = r.readString()
                        4 -> id = r.readString()
                        5 -> pk = r.readBytes()
                        6 -> refuse = r.readString()
                        7 -> version = r.readString()
                        9 -> feedback = r.readVarint32()
                        else -> r.skipField(tag and 7)
                    }
                }
                return RelayResponse(addr, uuid, relay, id, pk, refuse, version, feedback)
            }
        }
    }

    data class ConfigUpdate(
        val serial: Int = 0,
        val rendezvousServers: List<String> = emptyList(),
    ) {
        companion object {
            fun decode(bytes: ByteArray): ConfigUpdate {
                val r = ProtoReader(bytes)
                var serial = 0
                val servers = mutableListOf<String>()
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> serial = r.readVarint32()
                        2 -> servers.add(r.readString())
                        else -> r.skipField(tag and 7)
                    }
                }
                return ConfigUpdate(serial, servers)
            }
        }
    }

    data class KeyExchange(
        val keys: List<ByteArray> = emptyList(),
        val version: Int = 0,
        val signedParams: ByteArray = ByteArray(0),
    ) {
        fun encode(): ByteArray = ProtoWriter.build {
            keys.forEach { writeBytes(1, it, force = true) }
            writeUInt32(2, version)
            writeBytes(3, signedParams)
        }

        companion object {
            fun decode(bytes: ByteArray): KeyExchange {
                val r = ProtoReader(bytes)
                val keys = mutableListOf<ByteArray>()
                var version = 0
                var signedParams = ByteArray(0)
                while (r.hasNext()) {
                    val tag = r.readTag()
                    when (tag ushr 3) {
                        1 -> keys.add(r.readBytes())
                        2 -> version = r.readVarint32()
                        3 -> signedParams = r.readBytes()
                        else -> r.skipField(tag and 7)
                    }
                }
                return KeyExchange(keys, version, signedParams)
            }
        }
    }

    sealed class RendezvousMessage {
        data class OfRegisterPeer(val msg: RegisterPeer) : RendezvousMessage()
        data class OfRegisterPeerResponse(val msg: RegisterPeerResponse) : RendezvousMessage()
        data class OfPunchHoleRequest(val msg: PunchHoleRequest) : RendezvousMessage()
        data class OfPunchHole(val msg: PunchHole) : RendezvousMessage()
        data class OfPunchHoleResponse(val msg: PunchHoleResponse) : RendezvousMessage()
        data class OfConfigUpdate(val msg: ConfigUpdate) : RendezvousMessage()
        data class OfRegisterPk(val msg: RegisterPk) : RendezvousMessage()
        data class OfRegisterPkResponse(val msg: RegisterPkResponse) : RendezvousMessage()
        data class OfRequestRelay(val msg: RequestRelay) : RendezvousMessage()
        data class OfRelayResponse(val msg: RelayResponse) : RendezvousMessage()
        data class OfKeyExchange(val msg: KeyExchange) : RendezvousMessage()
        data class Unknown(val fieldNumber: Int) : RendezvousMessage()

        fun encode(): ByteArray = ProtoWriter.build {
            when (this@RendezvousMessage) {
                is OfRegisterPeer -> writeMessage(6, msg.encode())
                is OfPunchHoleRequest -> writeMessage(8, msg.encode())
                is OfRegisterPk -> writeMessage(15, msg.encode())
                is OfRequestRelay -> writeMessage(18, msg.encode())
                is OfRelayResponse -> writeMessage(19, msg.encode())
                is OfKeyExchange -> writeMessage(25, msg.encode())
                else -> Unit
            }
        }

        companion object {
            fun decode(bytes: ByteArray): RendezvousMessage {
                val r = ProtoReader(bytes)
                var result: RendezvousMessage = Unknown(0)
                while (r.hasNext()) {
                    val tag = r.readTag()
                    val field = tag ushr 3
                    when (field) {
                        7 -> result = OfRegisterPeerResponse(RegisterPeerResponse.decode(r.readBytes()))
                        9 -> result = OfPunchHole(PunchHole.decode(r.readBytes()))
                        11 -> result = OfPunchHoleResponse(PunchHoleResponse.decode(r.readBytes()))
                        14 -> result = OfConfigUpdate(ConfigUpdate.decode(r.readBytes()))
                        16 -> result = OfRegisterPkResponse(RegisterPkResponse.decode(r.readBytes()))
                        18 -> result = OfRequestRelay(RequestRelay.decode(r.readBytes()))
                        19 -> result = OfRelayResponse(RelayResponse.decode(r.readBytes()))
                        25 -> result = OfKeyExchange(KeyExchange.decode(r.readBytes()))
                        else -> {
                            r.skipField(tag and 7)
                            if (result is Unknown) result = Unknown(field)
                        }
                    }
                }
                return result
            }
        }
    }
}
