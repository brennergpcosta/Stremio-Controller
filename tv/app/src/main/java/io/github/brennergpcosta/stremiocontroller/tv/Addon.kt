package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONObject

/** Um addon da conta: o endereço (pode levar chaves, nunca vai para o celular) e o que ele oferece. */
class Addon(descriptor: JSONObject) {
    val url: String = descriptor.text("transportUrl")
    private val base = url.removeSuffix("/manifest.json")
    private val manifest: JSONObject = descriptor.optJSONObject("manifest") ?: JSONObject()
    val id: String = manifest.text("id")
    val name: String = manifest.text("name")
    val catalogs = manifest.optJSONArray("catalogs").objects().map(::Catalog)
    private val types = manifest.optJSONArray("types").strings()
    private val prefixes = manifest.optJSONArray("idPrefixes")?.strings()

    private class Resource(val name: String, val types: List<String>?, val prefixes: List<String>?)

    private val resources = manifest.optJSONArray("resources").let { list ->
        (0 until (list?.length() ?: 0)).mapNotNull { i ->
            when (val r = list!!.opt(i)) {
                is String -> Resource(r, types, prefixes)
                is JSONObject -> Resource(
                    r.text("name"), r.optJSONArray("types")?.strings(), r.optJSONArray("idPrefixes")?.strings(),
                )
                else -> null
            }
        }
    }

    class Catalog(json: JSONObject) {
        val type = json.text("type")
        val id = json.text("id")
        val name = json.text("name")

        /** Nome do parâmetro e se ele é obrigatório, nos dois formatos que os addons usam. */
        private val extras: Map<String, Boolean> =
            json.optJSONArray("extra")?.objects()?.associate { it.text("name") to it.optBoolean("isRequired") }
                ?: (json.optJSONArray("extraSupported").strings().associateWith { false } +
                    json.optJSONArray("extraRequired").strings().associateWith { true })

        fun accepts(extra: String) = extra in extras
        val needsExtra get() = extras.containsValue(true)
        fun needsOnly(extra: String) = extras.all { !it.value || it.key == extra }
    }

    fun has(resource: String) = resources.any { it.name == resource }

    /** Regra do stremio-core: o tipo tem que estar na lista e o id começar com um dos prefixos, se houver. */
    fun supports(resource: String, type: String, id: String): Boolean {
        val r = resources.firstOrNull { it.name == resource } ?: return false
        return r.types.orEmpty().contains(type) && matches(r.prefixes, id)
    }

    fun ownsId(type: String, id: String) = type in types && matches(prefixes, id)

    private fun matches(prefixes: List<String>?, id: String) =
        prefixes.isNullOrEmpty() || prefixes.any { id.startsWith(it) }

    fun resourceUrl(resource: String, type: String, id: String, extra: String = "") =
        "$base/$resource/${Http.enc(type)}/${Http.enc(id)}${if (extra.isEmpty()) "" else "/$extra"}.json"
}
