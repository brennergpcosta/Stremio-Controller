package io.github.brennergpcosta.stremiocontroller.tv

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Contas do Stremio deste app. A sessão de cada uma fica só na TV, criptografada com uma chave do Android
 * Keystore (que não sai do aparelho). O celular só recebe e-mail e foto.
 */
class Accounts(context: Context) {
    class Account(val id: String, val email: String, val avatar: String, val authKey: String, val invalid: Boolean)

    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    private var list = emptyList<Account>()
    private var currentId = ""

    init {
        val saved = prefs.getString("data", null)?.let(::decrypt)?.let(::JSONObject)
        if (saved != null) {
            currentId = saved.text("current")
            list = saved.optJSONArray("list").objects().map {
                Account(it.text("id"), it.text("email"), it.text("avatar"), it.text("key"), it.optBoolean("invalid"))
            }
        }
    }

    /** A conta em uso, se a sessão dela ainda vale. */
    @get:Synchronized
    val current get() = list.firstOrNull { it.id == currentId && !it.invalid }

    @Synchronized
    fun forPhone(): JSONArray = JSONArray(
        list.map {
            JSONObject().put("id", it.id).put("email", it.email).put("avatar", it.avatar)
                .put("current", it.id == currentId).put("invalid", it.invalid)
        },
    )

    /** Conta que acabou de entrar: passa a ser a conta em uso. */
    @Synchronized
    fun add(user: JSONObject, authKey: String) {
        val a = Account(user.text("_id"), user.text("email"), user.text("avatar"), authKey, false)
        list = list.filter { it.id != a.id } + a
        currentId = a.id
        save()
    }

    @Synchronized
    fun switchTo(id: String): Account? {
        val a = list.firstOrNull { it.id == id && !it.invalid } ?: return null
        currentId = id
        save()
        return a
    }

    @Synchronized
    fun forget(id: String) {
        list = list.filter { it.id != id }
        save()
    }

    @Synchronized
    fun markInvalid(id: String) {
        list = list.map { if (it.id == id) Account(it.id, it.email, it.avatar, it.authKey, true) else it }
        save()
    }

    private fun save() {
        val all = list.map {
            JSONObject().put("id", it.id).put("email", it.email).put("avatar", it.avatar)
                .put("key", it.authKey).put("invalid", it.invalid)
        }
        prefs.edit().putString("data", encrypt(JSONObject().put("current", currentId).put("list", JSONArray(all)).toString())).apply()
    }

    private fun encrypt(text: String): String {
        val c = Cipher.getInstance(CIPHER)
        c.init(Cipher.ENCRYPT_MODE, secret())
        return Base64.encodeToString(c.iv + c.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    /** null se a chave do aparelho mudou ou o registro estragou: é só entrar de novo. */
    private fun decrypt(text: String): String? = try {
        val b = Base64.decode(text, Base64.NO_WRAP)
        val c = Cipher.getInstance(CIPHER)
        c.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, b, 0, IV))
        String(c.doFinal(b, IV, b.size - IV))
    } catch (e: GeneralSecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
            generateKey()
        }
    }

    companion object {
        private const val ALIAS = "stremio-accounts"
        private const val CIPHER = "AES/GCM/NoPadding"
        private const val IV = 12
    }
}
