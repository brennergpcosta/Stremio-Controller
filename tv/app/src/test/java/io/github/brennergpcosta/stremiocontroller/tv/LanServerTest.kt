package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.WebSocket
import java.util.concurrent.CompletionStage
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class LanServerTest {
    private val key = Pairing.newKey()
    private val commands = LinkedBlockingQueue<JSONObject>()
    private val server = LanServer(
        port = 0, key = { key },
        file = { if (it == "index.html") "página".toByteArray() else null },
        poster = { if (it == "abc") byteArrayOf(1, 2) else null },
        onCommand = { _, c -> commands += c }, onPeer = {},
    ).also { it.start() }
    private val http = HttpClient.newHttpClient()

    private fun base(): String {
        repeat(50) { if (server.localPort == 0) Thread.sleep(20) }
        return "127.0.0.1:${server.localPort}"
    }

    private fun get(path: String) =
        http.send(HttpRequest.newBuilder(URI("http://${base()}$path")).build(), HttpResponse.BodyHandlers.ofString())

    private class Phone : WebSocket.Listener {
        val got = LinkedBlockingQueue<JSONObject>()
        private val text = StringBuilder()

        override fun onText(ws: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
            text.append(data)
            if (last) {
                got += JSONObject(text.toString())
                text.setLength(0)
            }
            ws.request(1)
            return null
        }

        fun next(): JSONObject = got.poll(5, TimeUnit.SECONDS) ?: error("sem resposta")
    }

    private fun connect(phone: Phone, origin: String = "http://${base()}") = http.newWebSocketBuilder()
        .header("Origin", origin).buildAsync(URI("ws://${base()}/ws"), phone).get(5, TimeUnit.SECONDS)

    @After fun stop() = server.stop()

    @Test fun servePagina() {
        assertEquals("página", get("/").body())
        assertEquals("no-store", get("/index.html").headers().firstValue("cache-control").get())
        assertEquals(404, get("/../segredo").statusCode())
        assertEquals(404, get("/poster/outro").statusCode())
        assertEquals(200, get("/poster/abc").statusCode())
    }

    @Test fun pareiaERecebeComandos() {
        val phone = Phone()
        val ws = connect(phone)
        val nonce = phone.next().getString("nonce")
        ws.sendText(JSONObject().put("c", "auth").put("mac", Pairing.mac(key, nonce)).toString(), true).join()
        assertEquals("ok", phone.next().getString("t"))
        ws.sendText("""{"c":"ping"}""", true).join()
        assertEquals("pong", phone.next().getString("t"))
        ws.sendText("""{"c":"se""", false).join()
        ws.sendText("""ek","time":12.5}""", true).join()
        assertEquals(12.5, commands.poll(5, TimeUnit.SECONDS)!!.getDouble("time"), 0.0)
        val long = "x".repeat(70_000)
        server.broadcast(JSONObject().put("t", "state").put("x", long))
        assertEquals(long, phone.next().getString("x"))
    }

    @Test fun recusaChaveErrada() {
        val phone = Phone()
        val ws = connect(phone)
        val nonce = phone.next().getString("nonce")
        ws.sendText(JSONObject().put("c", "auth").put("mac", Pairing.mac("outra", nonce)).toString(), true).join()
        assertEquals("denied", phone.next().getString("t"))
        assertFalse(server.hasPeers)
        assertTrue(commands.isEmpty())
    }

    @Test(expected = Exception::class)
    fun recusaOutraOrigem() {
        connect(Phone(), "http://outro.exemplo")
    }

    @Test fun soRedeDeCasa() {
        for (ip in listOf("127.0.0.1", "10.0.0.2", "172.16.3.4", "192.168.0.9", "169.254.1.1", "::1", "fd00::1", "fe80::1")) {
            assertTrue(ip, LanServer.isLocal(InetAddress.getByName(ip)))
        }
        for (ip in listOf("8.8.8.8", "172.32.0.1", "100.64.0.1", "2001:db8::1")) {
            assertFalse(ip, LanServer.isLocal(InetAddress.getByName(ip)))
        }
    }

    @Test fun hmacEBase64() {
        // Caso 2 da RFC 4231
        assertEquals(
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            Pairing.mac("Jefe", "what do ya want for nothing?"),
        )
        assertEquals("Zg==", Pairing.base64("f".toByteArray()))
        assertEquals("Zm9vYg==", Pairing.base64("foob".toByteArray()))
        assertTrue(Regex("[\\w-]{43}").matches(Pairing.newKey()))
    }
}
