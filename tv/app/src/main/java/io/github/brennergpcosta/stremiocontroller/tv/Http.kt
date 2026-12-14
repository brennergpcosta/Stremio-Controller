package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/** Busca um JSON. Com corpo, é um POST. */
fun interface Fetch {
    @Throws(IOException::class)
    fun json(url: String, body: JSONObject?, timeoutMs: Int): JSONObject
}

/**
 * HTTP simples. Os endereços dos addons levam chaves (do debrid, por exemplo): as mensagens de erro
 * daqui nunca trazem o endereço.
 */
object Http : Fetch {
    private const val MAX_JSON = 48 shl 20

    override fun json(url: String, body: JSONObject?, timeoutMs: Int): JSONObject {
        val text = open(url, body, timeoutMs) { c -> String(read(c.inputStream, MAX_JSON)) }
        return try { JSONObject(text) } catch (e: JSONException) { throw IOException("resposta inválida") }
    }

    /** Abre o endereço (seguindo redirecionamentos, também entre http e https) e entrega a conexão a use. */
    fun <T> open(url: String, body: JSONObject?, timeoutMs: Int, use: (HttpURLConnection) -> T): T {
        var at = url
        repeat(6) {
            var c: HttpURLConnection? = null
            try {
                c = URL(at).openConnection() as? HttpURLConnection ?: throw Failed("endereço inválido")
                c.connectTimeout = timeoutMs
                c.readTimeout = timeoutMs
                c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) StremioControllerTV")
                c.setRequestProperty("Accept", "*/*")
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val code = c.responseCode
                val next = c.getHeaderField("Location")
                if (code in 301..308 && next != null && body == null) {
                    at = URL(URL(at), next).toString()
                } else {
                    if (code !in 200..299) throw Failed("HTTP $code")
                    return use(c)
                }
            } catch (e: Failed) {
                throw e
            } catch (e: SocketTimeoutException) {
                throw Failed("demorou demais para responder")
            } catch (e: IOException) {
                throw Failed("sem resposta")
            } finally {
                c?.disconnect()
            }
        }
        throw Failed("redirecionamentos demais")
    }

    private class Failed(message: String) : IOException(message)

    private fun read(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toByteArray()
            out.write(buf, 0, n)
            if (out.size() > max) throw IOException("grande demais")
        }
    }

    /** Como o encodeURIComponent do JavaScript. */
    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("%7E", "~")
        .replace("%21", "!").replace("%27", "'").replace("%28", "(").replace("%29", ")")
}
