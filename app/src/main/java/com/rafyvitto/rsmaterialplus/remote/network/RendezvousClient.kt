package com.rafyvitto.rsmaterialplus.remote.network

import android.media.MediaFormat
import android.util.Log
import com.rafyvitto.rsmaterialplus.BuildConfig
import com.rafyvitto.rsmaterialplus.remote.controller.RemoteVideoDecoder
import com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RendezvousProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RustDeskCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.util.UUID

sealed class ServerStatus {
    data object Idle : ServerStatus()
    data object Connecting : ServerStatus()
    data class Online(val server: String, val latencyMs: Long) : ServerStatus()
    data class Error(val message: String) : ServerStatus()
}

data class HostIdentity(
    val id: String,
    val uuid: ByteArray,
    val signKeyPair: RustDeskCrypto.KeyPair,
)

data class ConnectedControllerSession(
    val stream: FramedTcpSocket,
    val peerInfo: MessageProto.PeerInfo,
    val secured: Boolean,
    val targetId: String,
    val directLan: Boolean = false,
)

/**
 * Native Kotlin RustDesk Rendezvous (`hbbs`), Relay (`hbbr`), and Direct LAN (`:21118`) client:
 * 1. Host registration & incoming relay/direct-LAN session acceptance.
 * 2. Controller direct-LAN or hbbs/hbbr relay connect, E2E NaCl handshake, HEVC/H.264 negotiation,
 *    and challenge-response password authentication.
 */
class RendezvousClient {

    private var hostJob: Job? = null
    private var directLanJob: Job? = null
    @Volatile
    private var udpSocket: DatagramSocket? = null
    @Volatile
    private var directLanServer: ServerSocket? = null

    fun startDirectLanListener(
        scope: CoroutineScope,
        port: Int = RustDeskConfig.DEFAULT_DIRECT_LAN_PORT,
        onIncomingPeerStream: (FramedTcpSocket) -> Unit,
    ) {
        stopDirectLanListener()
        directLanJob = scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(port).apply { reuseAddress = true }
                directLanServer = server
                Log.i(TAG, "Direct LAN listener active on TCP :$port")
                while (isActive && !server.isClosed) {
                    val client = server.accept()
                    val framed = FramedTcpSocket.configureLowLatency(client, readTimeoutMs = 30_000)
                    onIncomingPeerStream(framed)
                }
            } catch (e: Exception) {
                if (isActive) Log.w(TAG, "Direct LAN listener stopped: ${e.message}")
            } finally {
                runCatching { directLanServer?.close() }
                directLanServer = null
            }
        }
    }

    fun stopDirectLanListener() {
        directLanJob?.cancel()
        directLanJob = null
        runCatching { directLanServer?.close() }
        directLanServer = null
    }

    fun startHostRegistration(
        scope: CoroutineScope,
        identityProvider: () -> HostIdentity,
        serverConfigProvider: () -> RustDeskConfig.ServerConfig,
        onStatusChanged: (ServerStatus) -> Unit,
        onIdConflict: suspend () -> Unit,
        onIncomingPeerStream: (FramedTcpSocket) -> Unit,
    ) {
        stopHostRegistration()
        hostJob = scope.launch(Dispatchers.IO) {
            onStatusChanged(ServerStatus.Connecting)
            var keyConfirmed: Boolean
            var lastRegisterSentMs: Long
            var lastPingSentMs = 0L

            while (isActive) {
                val cfg = serverConfigProvider()
                val (host, port) = RustDeskConfig.parseHostPort(
                    cfg.effectiveIdServer,
                    RustDeskConfig.DEFAULT_RENDEZVOUS_PORT,
                )
                try {
                    val serverAddr = InetAddress.getByName(host)
                    val sock = DatagramSocket().apply { soTimeout = 2_000 }
                    udpSocket = sock
                    val recvBuf = ByteArray(16 * 1024)
                    keyConfirmed = false
                    lastRegisterSentMs = 0L

                    while (isActive && !sock.isClosed) {
                        val now = System.currentTimeMillis()
                        val identity = identityProvider()
                        if (now - lastRegisterSentMs >= 15_000L) {
                            lastPingSentMs = now
                            lastRegisterSentMs = now
                            val msg = if (!keyConfirmed) {
                                RendezvousProto.RendezvousMessage.OfRegisterPk(
                                    RendezvousProto.RegisterPk(
                                        id = identity.id,
                                        uuid = identity.uuid,
                                        pk = identity.signKeyPair.publicKey,
                                    ),
                                )
                            } else {
                                RendezvousProto.RendezvousMessage.OfRegisterPeer(
                                    RendezvousProto.RegisterPeer(id = identity.id, serial = 0),
                                )
                            }
                            val bytes = msg.encode()
                            sock.send(DatagramPacket(bytes, bytes.size, serverAddr, port))
                        }

                        val packet = DatagramPacket(recvBuf, recvBuf.size)
                        try {
                            sock.receive(packet)
                        } catch (_: SocketTimeoutException) {
                            continue
                        }
                        val data = packet.data.copyOfRange(packet.offset, packet.offset + packet.length)
                        val incoming = runCatching {
                            RendezvousProto.RendezvousMessage.decode(data)
                        }.getOrNull() ?: continue

                        val rtt = (System.currentTimeMillis() - lastPingSentMs).coerceIn(1L, 9999L)
                        when (incoming) {
                            is RendezvousProto.RendezvousMessage.OfRegisterPeerResponse -> {
                                if (incoming.msg.requestPk) {
                                    keyConfirmed = false
                                    val pkMsg = RendezvousProto.RendezvousMessage.OfRegisterPk(
                                        RendezvousProto.RegisterPk(
                                            id = identity.id,
                                            uuid = identity.uuid,
                                            pk = identity.signKeyPair.publicKey,
                                        ),
                                    ).encode()
                                    sock.send(DatagramPacket(pkMsg, pkMsg.size, serverAddr, port))
                                } else {
                                    onStatusChanged(ServerStatus.Online(cfg.effectiveIdServer, rtt))
                                }
                            }
                            is RendezvousProto.RendezvousMessage.OfRegisterPkResponse -> {
                                when (incoming.msg.result) {
                                    RendezvousProto.RegisterPkResult.OK -> {
                                        keyConfirmed = true
                                        onStatusChanged(ServerStatus.Online(cfg.effectiveIdServer, rtt))
                                    }
                                    RendezvousProto.RegisterPkResult.UUID_MISMATCH,
                                    RendezvousProto.RegisterPkResult.ID_EXISTS -> {
                                        Log.w(TAG, "ID collision (${incoming.msg.result}); rotating device ID")
                                        keyConfirmed = false
                                        onIdConflict()
                                        lastRegisterSentMs = 0L
                                    }
                                    else -> {
                                        onStatusChanged(ServerStatus.Error("Server rejected registration: ${incoming.msg.result.name}"))
                                    }
                                }
                            }
                            is RendezvousProto.RendezvousMessage.OfPunchHole -> {
                                val ph = incoming.msg
                                launch(Dispatchers.IO) {
                                    handleHostPunchHole(ph, identity, cfg, onIncomingPeerStream)
                                }
                            }
                            is RendezvousProto.RendezvousMessage.OfRequestRelay -> {
                                val rr = incoming.msg
                                launch(Dispatchers.IO) {
                                    handleHostRequestRelay(rr, cfg, onIncomingPeerStream)
                                }
                            }
                            else -> Unit
                        }
                    }
                } catch (e: Exception) {
                    if (isActive) {
                        Log.w(TAG, "Rendezvous loop error: ${e.message}")
                        onStatusChanged(ServerStatus.Error(e.message ?: "Unable to reach RustDesk server"))
                        delay(4_000L)
                    }
                } finally {
                    runCatching { udpSocket?.close() }
                    udpSocket = null
                }
            }
        }
    }

    fun stopHostRegistration() {
        hostJob?.cancel()
        hostJob = null
        runCatching { udpSocket?.close() }
        udpSocket = null
    }

    private fun handleHostPunchHole(
        ph: RendezvousProto.PunchHole,
        identity: HostIdentity,
        serverConfig: RustDeskConfig.ServerConfig,
        onIncomingPeerStream: (FramedTcpSocket) -> Unit,
    ) {
        val relayAddr = ph.relayServer.ifBlank { serverConfig.effectiveRelayServer }
        val (relayHost, relayPort) = RustDeskConfig.parseHostPort(relayAddr, RustDeskConfig.DEFAULT_RELAY_PORT)
        val (idHost, idPort) = RustDeskConfig.parseHostPort(serverConfig.effectiveIdServer, RustDeskConfig.DEFAULT_RENDEZVOUS_PORT)
        val uuid = UUID.randomUUID().toString()
        val key = serverConfig.effectivePublicKey

        runCatching {
            val relaySocket = FramedTcpSocket.connect(relayHost, relayPort, connectTimeoutMs = 10_000, readTimeoutMs = 30_000)
            relaySocket.sendRendezvous(
                RendezvousProto.RendezvousMessage.OfRequestRelay(
                    RendezvousProto.RequestRelay(uuid = uuid, licenceKey = key),
                ),
            )
            FramedTcpSocket.connect(idHost, idPort, connectTimeoutMs = 8_000, readTimeoutMs = 8_000).use { rzTcp ->
                rzTcp.sendRendezvous(
                    RendezvousProto.RendezvousMessage.OfRelayResponse(
                        RendezvousProto.RelayResponse(
                            socketAddr = ph.socketAddr,
                            uuid = uuid,
                            relayServer = relayAddr,
                            id = identity.id,
                            version = RustDeskConfig.PROTOCOL_VERSION,
                        ),
                    ),
                )
            }
            onIncomingPeerStream(relaySocket)
        }.onFailure {
            Log.w(TAG, "Failed handling incoming PunchHole: ${it.message}")
        }
    }

    private fun handleHostRequestRelay(
        rr: RendezvousProto.RequestRelay,
        serverConfig: RustDeskConfig.ServerConfig,
        onIncomingPeerStream: (FramedTcpSocket) -> Unit,
    ) {
        val relayAddr = rr.relayServer.ifBlank { serverConfig.effectiveRelayServer }
        val (relayHost, relayPort) = RustDeskConfig.parseHostPort(relayAddr, RustDeskConfig.DEFAULT_RELAY_PORT)
        val key = serverConfig.effectivePublicKey
        runCatching {
            val relaySocket = FramedTcpSocket.connect(relayHost, relayPort, connectTimeoutMs = 10_000, readTimeoutMs = 30_000)
            relaySocket.sendRendezvous(
                RendezvousProto.RendezvousMessage.OfRequestRelay(
                    RendezvousProto.RequestRelay(uuid = rr.uuid, licenceKey = key),
                ),
            )
            onIncomingPeerStream(relaySocket)
        }.onFailure {
            Log.w(TAG, "Failed pairing incoming RequestRelay: ${it.message}")
        }
    }

    /**
     * Controller-side connection supporting BOTH:
     * - Direct LAN TCP (`192.168.x.x` or `host:21118`) for ultra-low latency (<15 ms) & uncapped bitrate
     * - Standard RustDesk `hbbs` + `hbbr` relay lookup for WAN connections across any NAT/cellular network
     */
    suspend fun connectToPeer(
        targetIdRaw: String,
        password: String,
        myId: String,
        myName: String,
        serverConfig: RustDeskConfig.ServerConfig,
        preferHevc: Boolean = true,
        targetFps: Int = 60,
        onProgress: (String) -> Unit,
    ): ConnectedControllerSession = withContext(Dispatchers.IO) {
        val target = RustDeskConfig.sanitizeId(targetIdRaw)
        require(target.isNotEmpty()) { "Enter a valid remote ID or LAN IP" }

        val isDirect = RustDeskConfig.isDirectAddress(target)
        val stream: FramedTcpSocket
        var peerSignPk: ByteArray? = null

        if (isDirect) {
            val (host, port) = RustDeskConfig.parseHostPort(target, RustDeskConfig.DEFAULT_DIRECT_LAN_PORT)
            onProgress("Connecting directly to $host:$port...")
            stream = FramedTcpSocket.connect(host, port, connectTimeoutMs = 6_000, readTimeoutMs = 15_000)
        } else {
            val (idHost, idPort) = RustDeskConfig.parseHostPort(
                serverConfig.effectiveIdServer,
                RustDeskConfig.DEFAULT_RENDEZVOUS_PORT,
            )
            val rsKey = serverConfig.effectivePublicKey
            val rsPubKeyBytes = RustDeskCrypto.decodeBase64Key(rsKey)

            onProgress("Contacting rendezvous server...")
            var signedIdPk = ByteArray(0)
            var relayServer = serverConfig.effectiveRelayServer
            var prepairedUuid: String? = null

            FramedTcpSocket.connect(idHost, idPort, connectTimeoutMs = 10_000, readTimeoutMs = 12_000).use { rz ->
                rz.sendRendezvous(
                    RendezvousProto.RendezvousMessage.OfPunchHoleRequest(
                        RendezvousProto.PunchHoleRequest(
                            id = target,
                            natType = RendezvousProto.NatType.SYMMETRIC,
                            licenceKey = rsKey,
                            connType = RendezvousProto.ConnType.DEFAULT_CONN,
                            version = RustDeskConfig.PROTOCOL_VERSION,
                            forceRelay = true,
                        ),
                    ),
                )

                val resp = readNonKeyExchange(rz)
                    ?: throw IOException("No response from RustDesk server ($idHost:$idPort)")

                when (resp) {
                    is RendezvousProto.RendezvousMessage.OfPunchHoleResponse -> {
                        val ph = resp.msg
                        if (ph.otherFailure.isNotBlank()) throw IOException(ph.otherFailure)
                        if (ph.socketAddr.isEmpty() && ph.relayServer.isEmpty() && ph.failure != null) {
                            val reason = when (ph.failure) {
                                RendezvousProto.PunchHoleFailure.ID_NOT_EXIST -> "Remote ID does not exist"
                                RendezvousProto.PunchHoleFailure.OFFLINE -> "Remote device is offline"
                                RendezvousProto.PunchHoleFailure.LICENSE_MISMATCH -> "Server key mismatch"
                                RendezvousProto.PunchHoleFailure.LICENSE_OVERUSE -> "Server license limit reached"
                            }
                            throw IOException(reason)
                        }
                        signedIdPk = ph.pk
                        if (ph.relayServer.isNotBlank()) relayServer = ph.relayServer
                    }
                    is RendezvousProto.RendezvousMessage.OfRelayResponse -> {
                        val rr = resp.msg
                        if (rr.refuseReason.isNotBlank()) throw IOException(rr.refuseReason)
                        if (rr.pk.isNotEmpty()) signedIdPk = rr.pk
                        if (rr.relayServer.isNotBlank()) relayServer = rr.relayServer
                        if (rr.uuid.isNotBlank()) prepairedUuid = rr.uuid
                    }
                    else -> throw IOException("Unexpected rendezvous response: $resp")
                }
            }

            val relayUuid = prepairedUuid ?: run {
                onProgress("Requesting relay channel...")
                val uuid = UUID.randomUUID().toString()
                FramedTcpSocket.connect(idHost, idPort, connectTimeoutMs = 10_000, readTimeoutMs = 12_000).use { rz ->
                    rz.sendRendezvous(
                        RendezvousProto.RendezvousMessage.OfRequestRelay(
                            RendezvousProto.RequestRelay(
                                id = target,
                                uuid = uuid,
                                relayServer = relayServer,
                                secure = true,
                                licenceKey = rsKey,
                                connType = RendezvousProto.ConnType.DEFAULT_CONN,
                            ),
                        ),
                    )
                    val rr = readNonKeyExchange(rz)
                    if (rr is RendezvousProto.RendezvousMessage.OfRelayResponse) {
                        val resp = rr.msg
                        if (resp.refuseReason.isNotBlank()) throw IOException(resp.refuseReason)
                        if (resp.pk.isNotEmpty() && signedIdPk.isEmpty()) signedIdPk = resp.pk
                        if (resp.relayServer.isNotBlank()) relayServer = resp.relayServer
                    } else {
                        throw IOException("Relay request timed out")
                    }
                }
                uuid
            }

            onProgress("Connecting through relay...")
            val (relayHost, relayPort) = RustDeskConfig.parseHostPort(relayServer, RustDeskConfig.DEFAULT_RELAY_PORT)
            stream = FramedTcpSocket.connect(relayHost, relayPort, connectTimeoutMs = 10_000, readTimeoutMs = 15_000)
            stream.sendRendezvous(
                RendezvousProto.RendezvousMessage.OfRequestRelay(
                    RendezvousProto.RequestRelay(
                        licenceKey = rsKey,
                        id = target,
                        uuid = relayUuid,
                        connType = RendezvousProto.ConnType.DEFAULT_CONN,
                    ),
                ),
            )

            if (signedIdPk.isNotEmpty() && rsPubKeyBytes != null) {
                val opened = RustDeskCrypto.signOpen(signedIdPk, rsPubKeyBytes)
                if (opened != null) {
                    val decoded = RendezvousProto.IdPk.decode(opened)
                    if (decoded.id == target && decoded.pk.size == RustDeskCrypto.SIGN_PUBLIC_KEY_BYTES) {
                        peerSignPk = decoded.pk
                    }
                }
            }
        }

        try {
            onProgress("Securing end-to-end encryption...")
            val firstMsg = stream.readMessage() ?: throw IOException("Remote peer closed connection during handshake")
            if (firstMsg is MessageProto.RustDeskMessage.OfSignedId) {
                val idPkBytes = if (peerSignPk != null) {
                    RustDeskCrypto.signOpen(firstMsg.msg.id, peerSignPk)
                        ?: throw SecurityException("Could not verify remote peer identity signature")
                } else if (firstMsg.msg.id.size > RustDeskCrypto.SIGN_BYTES) {
                    firstMsg.msg.id.copyOfRange(RustDeskCrypto.SIGN_BYTES, firstMsg.msg.id.size)
                } else {
                    firstMsg.msg.id
                }
                val idPk = RendezvousProto.IdPk.decode(idPkBytes)
                if (!isDirect && idPk.id.isNotEmpty() && idPk.id != target) {
                    throw SecurityException("Peer identity mismatch (expected $target, got ${idPk.id})")
                }
                if (idPk.pk.size == RustDeskCrypto.BOX_PUBLIC_KEY_BYTES) {
                    val ourBox = RustDeskCrypto.generateBoxKeyPair()
                    val symKey = RustDeskCrypto.randomBytes(RustDeskCrypto.SECRETBOX_KEY_BYTES)
                    val zeroNonce = ByteArray(RustDeskCrypto.SECRETBOX_NONCE_BYTES)
                    val sealedSym = RustDeskCrypto.boxSeal(symKey, zeroNonce, idPk.pk, ourBox.secretKey)
                    val picked = RustDeskCrypto.kxVersionFor(idPk.kxVersion)
                    stream.sendMessage(
                        MessageProto.RustDeskMessage.OfPublicKey(
                            MessageProto.PublicKey(
                                asymmetricValue = ourBox.publicKey,
                                symmetricValue = sealedSym,
                                kxVersion = picked,
                            ),
                        ),
                    )
                    val transcript = RustDeskCrypto.KxTranscript(
                        initiatorPk = ourBox.publicKey,
                        responderPk = idPk.pk,
                        advertised = idPk.kxVersion,
                        picked = picked,
                    )
                    stream.setEncryption(RustDeskCrypto.StreamEncrypt.negotiated(symKey, isInitiator = true, transcript = transcript))
                } else {
                    stream.sendMessage(MessageProto.RustDeskMessage.Empty)
                }
            }

            onProgress("Authenticating password...")
            val hashMsg = readUntilHashOrLogin(stream)
            val passwordHash = if (hashMsg != null) {
                RustDeskCrypto.hashPassword(password, hashMsg.salt, hashMsg.challenge)
            } else {
                ByteArray(0)
            }

            val canHevc = preferHevc && RemoteVideoDecoder.hasHardwareDecoder(MediaFormat.MIMETYPE_VIDEO_HEVC)
            stream.sendMessage(
                MessageProto.RustDeskMessage.OfLoginRequest(
                    MessageProto.LoginRequest(
                        username = target,
                        password = passwordHash,
                        myId = myId,
                        myName = myName,
                        option = MessageProto.OptionMessage(
                            imageQuality = 4, // Best
                            supportedDecoding = MessageProto.SupportedDecoding(
                                abilityH264 = 1,
                                abilityH265 = if (canHevc) 1 else 0,
                                prefer = if (canHevc) MessageProto.PreferCodec.H265 else MessageProto.PreferCodec.H264,
                            ),
                            customFps = targetFps,
                        ),
                        version = AppVersionCheck.buildWireVersion(BuildConfig.VERSION_NAME),
                        myPlatform = "Android",
                    ),
                ),
            )

            stream.setReadTimeout(35_000)
            var result: ConnectedControllerSession? = null
            while (result == null) {
                val msg = stream.readMessage() ?: throw IOException("Remote device closed connection")
                when (msg) {
                    is MessageProto.RustDeskMessage.OfLoginResponse -> {
                        val lr = msg.msg
                        if (!lr.error.isNullOrBlank()) throw IOException(lr.error)
                        val info = lr.peerInfo ?: MessageProto.PeerInfo(
                            username = target,
                            hostname = target,
                            platform = "Android",
                        )
                        val versionCheck = AppVersionCheck.check(BuildConfig.VERSION_NAME, info.version)
                        if (versionCheck is AppVersionCheck.Result.Mismatch) {
                            runCatching {
                                stream.sendMessage(
                                    MessageProto.RustDeskMessage.OfMisc(
                                        MessageProto.Misc.CloseReason(versionCheck.errorMessage()),
                                    ),
                                )
                            }
                            throw IOException(versionCheck.errorMessage())
                        }
                        stream.setReadTimeout(60_000)
                        stream.sendMessage(MessageProto.RustDeskMessage.OfMisc(MessageProto.Misc.RefreshVideo))
                        result = ConnectedControllerSession(
                            stream = stream,
                            peerInfo = info,
                            secured = stream.isSecured,
                            targetId = target,
                            directLan = isDirect,
                        )
                    }
                    is MessageProto.RustDeskMessage.OfTestDelay -> stream.sendMessage(msg)
                    else -> Unit
                }
            }
            return@withContext result
        } catch (e: Exception) {
            stream.close()
            throw e
        }
    }

    suspend fun testServer(config: RustDeskConfig.ServerConfig): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val (host, port) = RustDeskConfig.parseHostPort(
                config.effectiveIdServer,
                RustDeskConfig.DEFAULT_RENDEZVOUS_PORT,
            )
            val start = System.currentTimeMillis()
            FramedTcpSocket.connect(host, port, connectTimeoutMs = 5_000, readTimeoutMs = 5_000).close()
            (System.currentTimeMillis() - start).coerceAtLeast(1L)
        }
    }

    private fun readNonKeyExchange(rz: FramedTcpSocket): RendezvousProto.RendezvousMessage? {
        repeat(3) {
            val msg = rz.readRendezvous() ?: return null
            if (msg !is RendezvousProto.RendezvousMessage.OfKeyExchange) return msg
        }
        return null
    }

    private fun readUntilHashOrLogin(stream: FramedTcpSocket): MessageProto.Hash? {
        repeat(5) {
            val msg = stream.readMessage() ?: throw IOException("Connection closed before login challenge")
            when (msg) {
                is MessageProto.RustDeskMessage.OfHash -> return msg.msg
                is MessageProto.RustDeskMessage.OfLoginResponse -> {
                    if (!msg.msg.error.isNullOrBlank()) throw IOException(msg.msg.error)
                    return null
                }
                is MessageProto.RustDeskMessage.OfTestDelay -> stream.sendMessage(msg)
                else -> Unit
            }
        }
        return null
    }

    companion object {
        private const val TAG = "RendezvousClient"
    }
}
