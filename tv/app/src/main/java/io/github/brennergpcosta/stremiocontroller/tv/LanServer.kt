package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.Semaphore
import kotlin.concurrent.thread

/**
 * Serve a página do celular na rede de casa e recebe os comandos por WebSocket, com o mesmo
 * protocolo do programa do PC (pc/server.go). Só atende IPs privados. Sem nada do Android aqui,
 * para os testes rodarem sem TV.
 */
class LanServer(
    private val port: Int,
    private val key: () -> String,
    private val file: (String) -> ByteArray?,
    private val poster: (String) -> ByteArray?,
    private val onCommand: (Peer, JSONObject) -> Unit,
    private val onPeer: (Peer) -> Unit,
) {
    @Volatile var error: String? = null
        private set
    @Volatile private var listening: ServerSocket? = null
    @Volatile private var running = false
    private val peers = CopyOnWriteArrayList<Peer>()
    private val slots = Semaphore(MAX_CONNECTIONS)

    /** Porta em uso (a pedida, ou a que o sistema escolheu se a pedida é 0). */
    val localPort get() = listening?.localPort ?: port
    val hasPeers get() = peers.isNotEmpty()

    @Synchronized fun start() {
        if (running) return
        running = true
        thread(name = "lan-server", isDaemon = true) { listen() }
    }

    @Synchronized fun stop() {
        running = false
        listening?.close()
        dropPeers()
    }

    fun broadcast(msg: JSONObject) {
        val frame = textFrame(msg.toString())
        for (p in peers) p.enqueue(frame)
    }

    fun dropPeers() {
        for (p in peers) p.close()
    }

    private fun listen() {
        while (running) {
            try {
                ServerSocket().use { s ->
                    s.reuseAddress = true
                    s.bind(InetSocketAddress(port))
                    listening = s
                    error = null
                    while (running) accept(s.accept())
                }
            } catch (e: IOException) {
                if (!running) return
                error = e.message ?: e.javaClass.simpleName
                try { Thread.sleep(5000) } catch (e: InterruptedException) { return }
            }
        }
    }

    private fun accept(socket: Socket) {
        if (!isLocal(socket.inetAddress) || !slots.tryAcquire()) {
            socket.close()
            return
        }
        thread(name = "lan-client", isDaemon = true) {
            try {
                socket.use { serve(it) }
            } catch (e: IOException) {
                // celular saiu da rede ou fechou a página
            } finally {
                slots.release()
            }
        }
    }

    private fun serve(socket: Socket) {
        socket.soTimeout = 10_000
        socket.tcpNoDelay = true
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val first = readLine(input).split(' ')
        val headers = HashMap<String, String>()
        while (true) {
            val line = readLine(input)
            if (line.isEmpty()) break
            if (headers.size > 100) return
            headers[line.substringBefore(':').trim().lowercase()] = line.substringAfter(':', "").trim()
        }
        if (first.size < 3 || first[0] != "GET") return respond(socket, "405 Method Not Allowed")
        val path = first[1].substringBefore('?')
        if (path == "/ws") return webSocket(socket, input, headers)
        if (path.startsWith("/poster/")) {
            val b = poster(path.removePrefix("/poster/")) ?: return respond(socket, "404 Not Found")
            return respond(socket, "200 OK", "image/jpeg", b)
        }
        val name = path.trimStart('/').ifEmpty { "index.html" }
        val body = if (Regex("""[\w-]+(/[\w-]+)*(\.[\w-]+)+""").matches(name)) file(name) else null
        if (body == null) return respond(socket, "404 Not Found")
        respond(socket, "200 OK", TYPES[name.substringAfterLast('.')] ?: "application/octet-stream", body)
    }

    private fun respond(socket: Socket, status: String, type: String = "text/plain", body: ByteArray = ByteArray(0)) {
        val head = "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().run {
            write(head.toByteArray() + body)
            flush()
        }
    }

    private fun webSocket(socket: Socket, input: DataInputStream, headers: Map<String, String>) {
        val wsKey = headers["sec-websocket-key"]
        val origin = headers["origin"].orEmpty()
        if (wsKey == null || origin.isNotEmpty() && origin.substringAfter("://") != headers["host"]) {
            return respond(socket, "403 Forbidden")
        }
        val accept = Pairing.base64(MessageDigest.getInstance("SHA-1").digest((wsKey + WS_GUID).toByteArray()))
        val out = socket.getOutputStream()
        out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
            "Sec-WebSocket-Accept: $accept\r\n\r\n").toByteArray())

        val nonce = Pairing.nonce()
        out.write(textFrame(JSONObject().put("t", "challenge").put("nonce", nonce).toString()))
        out.flush()
        val auth = readMessage(input) { out.write(it) }?.let(::parse) ?: return
        if (auth.optString("c") != "auth") return
        if (!Pairing.check(key(), nonce, auth.optString("mac"))) {
            Thread.sleep(1000) // freia tentativas
            out.write(textFrame("""{"t":"denied"}"""))
            out.flush()
            return
        }

        val peer = Peer(socket)
        peers += peer
        try {
            peer.send(JSONObject().put("t", "ok"))
            onPeer(peer)
            // O celular manda "ping" a cada poucos segundos: sem nada por 40 s, a conexão morreu
            socket.soTimeout = 40_000
            while (true) {
                val c = parse(readMessage(input) { peer.enqueue(it) } ?: break) ?: continue
                if (c.optString("c") == "ping") peer.send(JSONObject().put("t", "pong")) else onCommand(peer, c)
            }
        } finally {
            peers -= peer
            peer.close()
        }
    }

    private fun parse(text: String) = try { JSONObject(text) } catch (e: JSONException) { null }

    /** Celular conectado. As mensagens saem por uma thread só, para um celular lento não travar os outros. */
    class Peer internal constructor(private val socket: Socket) {
        private val queue = LinkedBlockingQueue<ByteArray>(64)
        private val writer = thread(start = false, name = "lan-writer", isDaemon = true) {
            try {
                val out = socket.getOutputStream()
                while (true) {
                    out.write(queue.take())
                    out.flush()
                }
            } catch (e: IOException) {
                close()
            } catch (e: InterruptedException) {
                // fechado
            }
        }

        init {
            writer.start()
        }

        fun send(msg: JSONObject) = enqueue(textFrame(msg.toString()))

        internal fun enqueue(frame: ByteArray) {
            if (!queue.offer(frame)) close()
        }

        fun close() {
            try { socket.close() } catch (e: IOException) { }
            writer.interrupt()
        }
    }

    companion object {
        private const val MAX_CONNECTIONS = 48
        private const val MAX_MESSAGE = 64 * 1024
        private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        private val TYPES = mapOf(
            "html" to "text/html; charset=utf-8", "js" to "text/javascript; charset=utf-8",
            "css" to "text/css; charset=utf-8", "png" to "image/png",
            "webmanifest" to "application/manifest+json", "woff2" to "font/woff2", "txt" to "text/plain; charset=utf-8",
        )

        /** Só a rede de casa: loopback, IPs privados e link-local. */
        fun isLocal(a: InetAddress) = a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress ||
            a.address.size == 16 && a.address[0].toInt() and 0xfe == 0xfc

        /** IP da TV na rede: o da interface que sai para a internet (nenhum pacote é enviado), senão o primeiro privado. */
        fun lanIp(): String? {
            val out = try {
                DatagramSocket().use { it.connect(InetAddress.getByName("192.0.2.1"), 9); it.localAddress }
            } catch (e: Exception) {
                null
            }
            if (out is Inet4Address && out.isSiteLocalAddress) return out.hostAddress
            return try {
                NetworkInterface.getNetworkInterfaces().asSequence().filter { it.isUp && !it.isLoopback }
                    .flatMap { it.inetAddresses.asSequence() }
                    .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
            } catch (e: Exception) {
                null
            }
        }

        private fun readLine(input: InputStream): String {
            val b = ByteArrayOutputStream()
            while (true) {
                val c = input.read()
                if (c < 0) throw IOException("fim")
                if (c == '\n'.code) return b.toString("UTF-8").trimEnd('\r')
                if (b.size() > 8192) throw IOException("linha longa")
                b.write(c)
            }
        }

        internal fun textFrame(text: String) = frame(1, text.toByteArray())

        private fun frame(opcode: Int, data: ByteArray): ByteArray {
            val o = ByteArrayOutputStream(data.size + 10)
            o.write(0x80 or opcode)
            when {
                data.size < 126 -> o.write(data.size)
                data.size < 65536 -> { o.write(126); o.write(data.size shr 8); o.write(data.size and 255) }
                else -> { o.write(127); for (s in 56 downTo 0 step 8) o.write((data.size.toLong() shr s).toInt() and 255) }
            }
            o.write(data)
            return o.toByteArray()
        }

        /** Próxima mensagem de texto do celular, ou null se ele fechou. */
        private fun readMessage(input: DataInputStream, reply: (ByteArray) -> Unit): String? {
            val message = ByteArrayOutputStream()
            while (true) {
                val b0 = input.readUnsignedByte()
                val b1 = input.readUnsignedByte()
                val size = when (val n = b1 and 127) {
                    126 -> input.readUnsignedShort().toLong()
                    127 -> input.readLong()
                    else -> n.toLong()
                }
                if (b1 and 128 == 0 || size < 0 || size + message.size() > MAX_MESSAGE) throw IOException("quadro inválido")
                val mask = ByteArray(4).also(input::readFully)
                val data = ByteArray(size.toInt()).also(input::readFully)
                for (i in data.indices) data[i] = (data[i].toInt() xor mask[i and 3].toInt()).toByte()
                when (b0 and 15) {
                    0, 1 -> {
                        message.write(data)
                        if (b0 and 128 != 0) return message.toString("UTF-8")
                    }
                    8 -> return null
                    9 -> reply(frame(10, data))
                }
            }
        }
    }
}
