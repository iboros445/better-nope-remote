package com.monuk7735.nope.remote.cursor

import java.io.Closeable
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPrivateCrtKey
import java.security.interfaces.RSAPrivateKey
import java.security.spec.RSAKeyGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/**
 * The RSA key the app identifies itself with to the TV's ADB daemon. The TV asks once
 * ("Allow network debugging?"); with "Always allow" it remembers this key.
 */
class AdbKey private constructor(private val privateKey: RSAPrivateKey) {
    val modulus: BigInteger get() = privateKey.modulus

    /** Keys are generated with e = 65537; some providers don't expose it on a loaded key. */
    val publicExponent: BigInteger
        get() = (privateKey as? RSAPrivateCrtKey)?.publicExponent ?: RSAKeyGenParameterSpec.F4

    /** Signs a 20-byte AUTH token the way adbd checks it (RSA PKCS#1 v1.5 over a SHA-1 DigestInfo). */
    fun sign(token: ByteArray): ByteArray {
        val sig = Signature.getInstance("NONEwithRSA")
        sig.initSign(privateKey)
        sig.update(SHA1_DIGEST_INFO_PREFIX)
        sig.update(token)
        return sig.sign()
    }

    /** AUTH(RSAPUBLICKEY) payload: base64 of Android's RSAPublicKey struct, a name, and a NUL. */
    fun publicKeyPayload(name: String): ByteArray {
        val b64 = base64(androidPublicKey(modulus, publicExponent.toInt()))
        return "$b64 $name\u0000".toByteArray(Charsets.UTF_8)
    }

    fun encoded(): ByteArray = privateKey.encoded

    companion object {
        private val SHA1_DIGEST_INFO_PREFIX = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14,
        )
        private const val KEY_BITS = 2048
        private const val B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        /** Standard padded base64 (java.util.Base64 needs API 26; minSdk is 23). */
        internal fun base64(data: ByteArray): String {
            val sb = StringBuilder((data.size + 2) / 3 * 4)
            var i = 0
            while (i < data.size) {
                val b0 = data[i].toInt() and 0xFF
                val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
                sb.append(B64[b0 shr 2])
                sb.append(B64[((b0 and 3) shl 4) or (b1 shr 4)])
                sb.append(if (i + 1 < data.size) B64[((b1 and 15) shl 2) or (b2 shr 6)] else '=')
                sb.append(if (i + 2 < data.size) B64[b2 and 63] else '=')
                i += 3
            }
            return sb.toString()
        }

        fun generate(): AdbKey {
            val gen = KeyPairGenerator.getInstance("RSA")
            gen.initialize(RSAKeyGenParameterSpec(KEY_BITS, RSAKeyGenParameterSpec.F4))
            return AdbKey(gen.generateKeyPair().private as RSAPrivateKey)
        }

        fun fromPkcs8(bytes: ByteArray): AdbKey =
            AdbKey(KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(bytes)) as RSAPrivateKey)

        /** Loads the key from [file], creating it on first use. */
        fun loadOrCreate(file: File): AdbKey {
            if (file.exists()) {
                try {
                    return fromPkcs8(file.readBytes())
                } catch (e: Exception) {
                    // Corrupt: make a new one (the TV will ask again).
                }
            }
            val key = generate()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeBytes(key.encoded())
            tmp.renameTo(file)
            return key
        }

        /**
         * Android's mincrypt RSAPublicKey layout (all little-endian 32-bit words):
         * len, n0inv, n[len], rr[len], exponent.
         */
        fun androidPublicKey(n: BigInteger, e: Int): ByteArray {
            val words = KEY_BITS / 32
            val r32 = BigInteger.ONE.shiftLeft(32)
            val n0inv = n.mod(r32).modInverse(r32).negate().mod(r32)
            val rr = BigInteger.ONE.shiftLeft(KEY_BITS * 2).mod(n)
            val buf = ByteBuffer.allocate(4 + 4 + words * 4 * 2 + 4).order(ByteOrder.LITTLE_ENDIAN)
            buf.putInt(words)
            buf.putInt(n0inv.toInt())
            putWords(buf, n, words)
            putWords(buf, rr, words)
            buf.putInt(e)
            return buf.array()
        }

        private fun putWords(buf: ByteBuffer, value: BigInteger, words: Int) {
            val mask = BigInteger.valueOf(0xFFFFFFFFL)
            var v = value
            repeat(words) {
                buf.putInt(v.and(mask).toInt())
                v = v.shiftRight(32)
            }
        }
    }
}

/** Thrown when the TV's ADB port isn't reachable (network debugging off). */
class AdbUnreachableException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Thrown when the TV didn't approve this app's key in time (or said no). */
class AdbNotAllowedException(message: String) : IOException(message)

/**
 * Minimal ADB client over TCP (the classic "adb connect host:5555" transport, no TLS):
 * connect + RSA auth, then one stream at a time. Enough to run a command on the TV and feed
 * its stdin. Blocking API; call it off the main thread.
 */
class AdbConnection private constructor(private val socket: Socket) : Closeable {
    private val input = DataInputStream(socket.getInputStream().buffered())
    private val output: OutputStream = socket.getOutputStream()
    private val writeLock = Any()
    private var maxPayload = 4096

    @Volatile private var closed = false
    private var reader: Thread? = null
    private var stream: AdbStream? = null
    private var nextLocalId = 1

    /** An open service stream (e.g. "exec:cmd"): write to its stdin. */
    inner class AdbStream internal constructor(val localId: Int) : Closeable {
        @Volatile internal var remoteId = 0

        @Volatile var isClosed = false
            internal set
        internal val opened = Semaphore(0)
        internal val acked = Semaphore(0)

        /** Writes [data]; blocks until the TV acknowledges it. */
        fun write(data: ByteArray) {
            var off = 0
            while (off < data.size) {
                if (isClosed || closed) throw IOException("Stream closed")
                val n = minOf(maxPayload, data.size - off)
                send(A_WRTE, localId, remoteId, data.copyOfRange(off, off + n))
                if (!acked.tryAcquire(WRITE_ACK_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                    throw IOException("TV stopped responding")
                }
                off += n
            }
        }

        override fun close() {
            if (!isClosed) {
                isClosed = true
                try {
                    send(A_CLSE, localId, remoteId, ByteArray(0))
                } catch (_: IOException) {
                }
            }
        }
    }

    /** Opens [service] (e.g. "exec:hid -"). */
    fun open(service: String): AdbStream {
        val s = AdbStream(nextLocalId++)
        stream = s
        send(A_OPEN, s.localId, 0, (service + "\u0000").toByteArray(Charsets.UTF_8))
        if (!s.opened.tryAcquire(OPEN_TIMEOUT_MS, TimeUnit.MILLISECONDS) || s.isClosed) {
            throw IOException("The TV refused to run \"$service\"")
        }
        return s
    }

    val isOpen: Boolean get() = !closed

    override fun close() {
        closed = true
        try {
            socket.close()
        } catch (_: IOException) {
        }
        stream?.let {
            it.isClosed = true
            it.opened.release()
            it.acked.release()
        }
    }

    private fun send(command: Int, arg0: Int, arg1: Int, data: ByteArray) {
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(command)
        header.putInt(arg0)
        header.putInt(arg1)
        header.putInt(data.size)
        header.putInt(checksum(data))
        header.putInt(command.inv())
        synchronized(writeLock) {
            output.write(header.array())
            if (data.isNotEmpty()) output.write(data)
            output.flush()
        }
    }

    private class Message(val command: Int, val arg0: Int, val arg1: Int, val data: ByteArray)

    private fun read(): Message {
        val header = ByteArray(24)
        input.readFully(header)
        val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val command = b.int
        val arg0 = b.int
        val arg1 = b.int
        val len = b.int
        b.int // checksum (not checked: newer adbd sends 0)
        val magic = b.int
        if (magic != command.inv()) throw IOException("Bad ADB message")
        if (len < 0 || len > 1024 * 1024) throw IOException("Bad ADB payload size")
        val data = ByteArray(len)
        input.readFully(data)
        return Message(command, arg0, arg1, data)
    }

    private fun handshake(key: AdbKey, keyName: String, approvalTimeoutMs: Int, onWaitingForApproval: () -> Unit) {
        send(A_CNXN, A_VERSION, MAX_PAYLOAD, "host::\u0000".toByteArray())
        var sentSignature = false
        var sentPublicKey = false
        while (true) {
            val msg = try {
                read()
            } catch (e: SocketTimeoutException) {
                if (sentPublicKey) {
                    throw AdbNotAllowedException("Debugging wasn't allowed on the TV")
                }
                throw AdbUnreachableException("The TV's debugging port didn't answer", e)
            } catch (e: EOFException) {
                if (sentPublicKey) throw AdbNotAllowedException("The TV declined the connection")
                throw AdbUnreachableException("The TV closed the debugging connection", e)
            }
            when (msg.command) {
                A_AUTH -> {
                    if (msg.arg0 != AUTH_TOKEN) continue
                    if (!sentSignature) {
                        sentSignature = true
                        send(A_AUTH, AUTH_SIGNATURE, 0, key.sign(msg.data))
                    } else if (!sentPublicKey) {
                        sentPublicKey = true
                        send(A_AUTH, AUTH_RSAPUBLICKEY, 0, key.publicKeyPayload(keyName))
                        onWaitingForApproval()
                        socket.soTimeout = approvalTimeoutMs
                    } else {
                        throw AdbNotAllowedException("The TV declined the connection")
                    }
                }
                A_CNXN -> {
                    maxPayload = minOf(MAX_PAYLOAD, msg.arg1.takeIf { it > 0 } ?: 4096)
                    return
                }
                A_STLS -> throw AdbUnreachableException(
                    "The TV only offers TLS (wireless) debugging; turn on \"ADB over network\" instead",
                )
            }
        }
    }

    private fun startReader() {
        socket.soTimeout = 0
        reader = Thread({
            try {
                while (!closed) {
                    val msg = read()
                    val s = stream ?: continue
                    when (msg.command) {
                        A_OKAY -> if (msg.arg1 == s.localId) {
                            if (s.remoteId == 0) {
                                s.remoteId = msg.arg0
                                s.opened.release()
                            } else {
                                s.acked.release()
                            }
                        }
                        A_WRTE -> if (msg.arg1 == s.localId) {
                            // Output from the command: acknowledge and drop it.
                            send(A_OKAY, s.localId, msg.arg0, ByteArray(0))
                        }
                        A_CLSE -> if (msg.arg1 == s.localId || s.remoteId == 0) {
                            s.isClosed = true
                            s.opened.release()
                            s.acked.release()
                        }
                    }
                }
            } catch (_: IOException) {
            } finally {
                close()
            }
        }, "adb-reader").apply {
            isDaemon = true
            start()
        }
    }

    companion object {
        const val DEFAULT_PORT = 5555
        private const val A_CNXN = 0x4e584e43
        private const val A_AUTH = 0x48545541
        private const val A_OPEN = 0x4e45504f
        private const val A_OKAY = 0x59414b4f
        private const val A_CLSE = 0x45534c43
        private const val A_WRTE = 0x45545257
        private const val A_STLS = 0x534c5453
        private const val A_VERSION = 0x01000001
        private const val MAX_PAYLOAD = 256 * 1024
        private const val AUTH_TOKEN = 1
        private const val AUTH_SIGNATURE = 2
        private const val AUTH_RSAPUBLICKEY = 3
        private const val OPEN_TIMEOUT_MS = 10_000L
        private const val WRITE_ACK_TIMEOUT_MS = 5_000L

        internal fun checksum(data: ByteArray): Int {
            var sum = 0
            for (b in data) sum += b.toInt() and 0xFF
            return sum
        }

        /**
         * Connects and authenticates. [onWaitingForApproval] runs (on this thread) when the TV
         * is showing its "Allow debugging?" prompt for this key.
         */
        fun connect(
            host: String,
            port: Int,
            key: AdbKey,
            keyName: String,
            connectTimeoutMs: Int = 4_000,
            approvalTimeoutMs: Int = 90_000,
            onWaitingForApproval: () -> Unit = {},
        ): AdbConnection {
            val socket = Socket()
            try {
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
                socket.soTimeout = 10_000
            } catch (e: IOException) {
                try {
                    socket.close()
                } catch (_: IOException) {
                }
                throw AdbUnreachableException("Can't reach $host:$port", e)
            }
            val conn = AdbConnection(socket)
            try {
                conn.handshake(key, keyName, approvalTimeoutMs, onWaitingForApproval)
            } catch (e: Exception) {
                conn.close()
                throw e
            }
            conn.startReader()
            return conn
        }
    }
}
