package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** A sessão dessa conta não vale mais: precisa entrar de novo. */
class SessionExpired : IOException("a sessão do Stremio não vale mais")

/**
 * Servidor de contas do próprio Stremio, com os mesmos pedidos do aplicativo dele (stremio-core):
 * entrar por link, addons da conta e biblioteca.
 */
class StremioApi(private val fetch: Fetch) {
    class Link(val code: String, val url: String)

    /** Código para entrar pelo celular: a pessoa abre o link, do site do Stremio, e confirma lá. */
    fun createLink(): Link {
        val r = fetch.json("$LINK/create?type=Create", null, TIMEOUT).optJSONObject("result")
        val code = r?.text("code").orEmpty()
        if (!Regex("""\w{2,16}""").matches(code)) throw IOException("o Stremio não criou o código")
        return Link(code, "https://link.stremio.com/$code")
    }

    /** A chave da sessão, ou null enquanto a pessoa não confirma. */
    fun readLink(code: String): String? =
        fetch.json("$LINK/read?type=Read&code=${Http.enc(code)}", null, TIMEOUT)
            .optJSONObject("result")?.text("authKey")?.takeIf { it.isNotEmpty() }

    fun user(authKey: String): JSONObject =
        call("getUser", JSONObject().put("type", "GetUser").put("authKey", authKey)) as? JSONObject
            ?: throw IOException("resposta inválida")

    fun addons(authKey: String): JSONArray =
        (call("addonCollectionGet", JSONObject().put("type", "AddonCollectionGet").put("authKey", authKey).put("update", true))
            as? JSONObject)?.optJSONArray("addons") ?: throw IOException("resposta inválida")

    /** [[id, modificado em ms], …] de toda a biblioteca. */
    fun libraryStamps(authKey: String): JSONArray =
        call("datastoreMeta", datastore(authKey)) as? JSONArray ?: throw IOException("resposta inválida")

    /** Itens da biblioteca; sem ids, todos. */
    fun libraryItems(authKey: String, ids: Collection<String>?): JSONArray =
        call("datastoreGet", datastore(authKey).put("ids", JSONArray(ids ?: emptyList<String>())).put("all", ids == null), 40_000)
            as? JSONArray ?: throw IOException("resposta inválida")

    private fun datastore(authKey: String) = JSONObject().put("authKey", authKey).put("collection", "libraryItem")

    private fun call(path: String, body: JSONObject, timeoutMs: Int = TIMEOUT): Any? {
        val r = fetch.json("$API/$path", body, timeoutMs)
        val error = r.optJSONObject("error")
        if (error != null) {
            if (error.optInt("code") == 1) throw SessionExpired()
            throw IOException("erro ${error.optInt("code")} do Stremio")
        }
        return r.opt("result")
    }

    companion object {
        private const val API = "https://api.strem.io/api"
        private const val LINK = "https://link.stremio.com/api/v2"
        private const val TIMEOUT = 20_000
    }
}

/** Como optString, mas null do JSON vira "". */
internal fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { opt(it) as? String }
