package io.github.brennergpcosta.stremiocontroller.tv

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Pareamento, igual ao do programa do PC (pc/server.go): a chave vai no QR code e nunca passa pela
 * rede. O servidor manda um desafio e o celular responde com HMAC-SHA256(chave, desafio).
 */
object Pairing {
    private val random = SecureRandom()

    fun bytes(n: Int) = ByteArray(n).also { random.nextBytes(it) }

    fun newKey() = base64(bytes(32), url = true)

    fun nonce() = hex(bytes(16))

    fun mac(key: String, nonce: String): String {
        val m = Mac.getInstance("HmacSHA256")
        m.init(SecretKeySpec(key.toByteArray(), "HmacSHA256"))
        return hex(m.doFinal(nonce.toByteArray()))
    }

    fun check(key: String, nonce: String, mac: String) =
        MessageDigest.isEqual(mac(key, nonce).toByteArray(), mac.lowercase().toByteArray())

    fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    // O java.util.Base64 só existe a partir do Android 8
    fun base64(b: ByteArray, url: Boolean = false): String {
        val abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789" + if (url) "-_" else "+/"
        val out = StringBuilder()
        for (i in b.indices step 3) {
            val n = (b[i].toInt() and 255 shl 16) or
                ((b.getOrElse(i + 1) { 0 }).toInt() and 255 shl 8) or
                ((b.getOrElse(i + 2) { 0 }).toInt() and 255)
            val chars = minOf(3, b.size - i) + 1
            for (c in 0 until 4) when {
                c < chars -> out.append(abc[n shr (18 - 6 * c) and 63])
                !url -> out.append('=')
            }
        }
        return out.toString()
    }

    fun unbase64(text: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        var bits = 0
        var n = 0
        for (c in text) {
            val v = ABC.indexOf(c)
            if (v < 0) continue // "=" e quebras de linha
            bits = bits shl 6 or v
            n += 6
            if (n >= 8) {
                n -= 8
                out.write(bits shr n)
                bits = bits and ((1 shl n) - 1)
            }
        }
        return out.toByteArray()
    }

    private const val ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
}
