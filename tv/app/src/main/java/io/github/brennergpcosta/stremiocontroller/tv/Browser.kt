package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/**
 * Os catálogos, a biblioteca e as fontes de uma conta, buscados direto no Stremio e nos addons dela, com as
 * mesmas regras do stremio-core e os mesmos formatos que o pc/page.js devolve ao celular. As fontes, com os
 * links e as chaves dos addons, ficam aqui: o celular só recebe nome e id.
 *
 * Sem nada do Android, para os testes rodarem sem TV. Tudo aqui espera a rede: nunca na thread principal.
 */
class Browser(
    private val fetch: Fetch,
    private val authKey: String,
    private val pool: ExecutorService,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val api = StremioApi(fetch)

    // ---- Addons da conta ----

    private val addonsLock = Any()
    private var addonsAt = 0L
    private var addonList = emptyList<Addon>()

    fun addons(): List<Addon> = synchronized(addonsLock) {
        if (addonList.isEmpty() || now() - addonsAt > 10 * MINUTE) {
            try {
                addonList = api.addons(authKey).objects().map(::Addon)
                addonsAt = now()
            } catch (e: SessionExpired) {
                throw e
            } catch (e: IOException) {
                if (addonList.isEmpty()) throw e // sem internet agora: fica a lista de antes
            }
        }
        addonList
    }

    private fun cinemeta() = addons().firstOrNull { it.id == CINEMETA }

    // ---- Biblioteca e Continuar Assistindo ----

    private val libraryLock = Any()
    private val stamps = HashMap<String, Long>()
    private val items = HashMap<String, JSONObject>()
    private var syncedAt = 0L

    /** Traz da conta o que mudou desde a última vez; maxAge evita perguntar de novo logo em seguida. */
    fun sync(maxAge: Long = 5_000) = synchronized(libraryLock) {
        if (syncedAt > 0 && now() - syncedAt < maxAge) return@synchronized
        val remote = HashMap<String, Long>()
        val list = api.libraryStamps(authKey)
        for (i in 0 until list.length()) list.optJSONArray(i)?.let { remote[it.optString(0)] = it.optLong(1) }
        val changed = remote.filter { (id, at) -> stamps[id] != at }.keys
        if (changed.isNotEmpty()) {
            for (item in api.libraryItems(authKey, changed.takeIf { it.size <= 100 }).objects()) items[item.text("_id")] = item
        }
        stamps.clear()
        stamps.putAll(remote)
        syncedAt = now()
    }

    private fun library(): List<JSONObject> = synchronized(libraryLock) { items.values.toList() }

    fun continueWatching(): JSONArray {
        sync()
        val news = try { newVideos() } catch (e: SessionExpired) { throw e } catch (e: IOException) { emptyMap() }
        return library().mapNotNull { item ->
            val fresh = news[item.text("_id")].orEmpty()
            when {
                item.text("type").let { it == "other" || it == "tv" } -> null
                fresh.isNotEmpty() -> Triple(item, fresh.size, fresh.max())
                (!item.optBoolean("removed") || item.optBoolean("temp")) && state(item).optLong("timeOffset") > 0 ->
                    Triple(item, 0, time(item.text("_mtime")) ?: 0)
                else -> null
            }
        }.sortedByDescending { it.third }.take(100).map { (item, badge) -> shapeItem(item, badge) }.toJson()
    }

    fun libraryList(): JSONArray {
        sync()
        return library().filter { !it.optBoolean("removed") && it.text("type") != "other" }
            .sortedByDescending { time(state(it).text("lastWatched")) ?: Long.MIN_VALUE }
            .map { shapeItem(it, 0) }.toJson()
    }

    private fun state(item: JSONObject) = item.optJSONObject("state") ?: JSONObject()

    private fun shapeItem(item: JSONObject, badge: Int): JSONObject {
        val st = state(item)
        val video = st.text("video_id")
        return JSONObject().put("type", item.text("type")).put("id", item.text("_id")).put("name", item.text("name"))
            .put("poster", item.text("poster")).put("progress", progress(st)).put("videoId", video)
            .put("info", if (item.text("type") == "series") episode(video) else "").put("badge", badge)
    }

    private fun progress(st: JSONObject): Double {
        val duration = st.optLong("duration")
        if (duration <= 0) return 0.0
        return Math.round(minOf(100.0, st.optLong("timeOffset") * 100.0 / duration) * 10) / 10.0
    }

    /** "1x2", como no título do player do Stremio. */
    private fun episode(videoId: String) =
        Regex(""":(\d+):(\d+)$""").find(videoId)?.let { "${it.groupValues[1]}x${it.groupValues[2]}" }.orEmpty()

    // ---- Episódios novos das séries da biblioteca (o número em cima da capa) ----

    private val videosLock = Any()
    private var videosAt = 0L
    private var released = emptyMap<String, List<Long>>() // série → datas de lançamento

    private fun newVideos(): Map<String, List<Long>> {
        val series = library().filter {
            !it.optBoolean("removed") && !it.optBoolean("temp") && !state(it).optBoolean("noNotif") &&
                it.text("type") !in listOf("movie", "other", "tv") &&
                it.optJSONObject("behaviorHints")?.text("defaultVideoId").isNullOrEmpty()
        }
        synchronized(videosLock) {
            if (videosAt == 0L || now() - videosAt > 6 * 60 * MINUTE) {
                released = lastVideos(series.sortedByDescending { time(it.text("_mtime")) ?: 0 })
                videosAt = now()
            }
        }
        return series.associate { item ->
            val seen = time(state(item).text("lastWatched"))
            item.text("_id") to released[item.text("_id")].orEmpty().filter { seen != null && it > seen && it <= now() }
        }
    }

    private fun lastVideos(series: List<JSONObject>): Map<String, List<Long>> {
        val urls = addons().filter { it.has("catalog") }.flatMap { a ->
            a.catalogs.filter { it.accepts(LAST_VIDEOS) && it.needsOnly(LAST_VIDEOS) }.mapNotNull { c ->
                val ids = series.filter { it.text("type") == c.type && a.ownsId(c.type, it.text("_id")) }
                    .take(100).map { it.text("_id") }.sorted()
                if (ids.isEmpty()) null
                else a.resourceUrl("catalog", c.type, c.id, "$LAST_VIDEOS=${Http.enc(ids.joinToString(","))}")
            }
        }
        val out = HashMap<String, List<Long>>()
        for (r in parallel(urls) { fetch.json(it, null, 15_000) }) {
            for (m in r.getOrNull()?.let { it.optJSONArray("metasDetailed") ?: it.optJSONArray("metas") }.objects()) {
                val dates = m.optJSONArray("videos").objects().mapNotNull { time(it.text("released")) }
                if (dates.isNotEmpty()) out.putIfAbsent(m.text("id"), dates)
            }
        }
        return out
    }

    // ---- Painel, catálogos e busca ----

    private val boardLock = Any()
    private var boardAt = 0L
    private var board: JSONArray? = null

    /** As seções do painel, na ordem do Stremio: os catálogos de cada addon que não pedem nada. */
    fun board(): JSONArray = synchronized(boardLock) {
        board?.let { if (now() - boardAt < 10 * MINUTE) return it }
        val sections = addons().withIndex().filter { (_, a) -> a.has("catalog") || a.has("meta") }.flatMap { (i, a) ->
            a.catalogs.filter { !it.needsExtra && !it.accepts(LAST_VIDEOS) && !it.accepts(CALENDAR) }.map { Triple(i, a, it) }
        }
        val results = parallel(sections) { (_, a, c) ->
            fetch.json(a.resourceUrl("catalog", c.type, c.id), null, 10_000).optJSONArray("metas").objects().take(30).map(::shapeMeta)
        }
        val out = sections.zip(results).filter { it.second.isSuccess }.map { (s, r) ->
            val (i, a, c) = s
            // O celular monta o título, no idioma dele: "Populares - Filmes"
            JSONObject().put("key", "$i|${c.type}|${c.id}").put("addon", a.id).put("catalog", c.id)
                .put("name", c.name.ifEmpty { c.id }).put("type", c.type).put("items", r.getOrThrow().toJson())
        }.toJson()
        if (sections.isNotEmpty() && out.length() == 0) throw IOException("os addons não responderam")
        board = out
        // Faltou algum catálogo: tenta de novo mais cedo
        boardAt = if (results.all { it.isSuccess }) now() else now() - 9 * MINUTE
        out
    }

    /** "Ver tudo" de uma seção: skip = quantos já vieram. */
    fun catalog(key: String, skip: Int): JSONObject {
        val parts = key.split("|", limit = 3)
        val addon = parts.firstOrNull()?.toIntOrNull()?.let { addons().getOrNull(it) }
        if (addon == null || parts.size < 3) throw IOException("addon não encontrado")
        val url = addon.resourceUrl("catalog", parts[1], parts[2], if (skip > 0) "skip=$skip" else "")
        val metas = fetch.json(url, null, 15_000).optJSONArray("metas").objects().map(::shapeMeta)
        return JSONObject().put("items", metas.toJson()).put("more", metas.isNotEmpty())
    }

    fun search(query: String): JSONArray {
        val addon = cinemeta() ?: throw IOException("Cinemeta não está instalado")
        val found = parallel(listOf("movie", "series")) { type ->
            fetch.json(addon.resourceUrl("catalog", type, "top", "search=${Http.enc(query)}"), null, 15_000)
                .optJSONArray("metas").objects().map(::shapeMeta)
        }
        if (found.all { it.isFailure }) throw IOException("o Cinemeta não respondeu")
        val (movies, series) = found.map { it.getOrDefault(emptyList()) }
        return (0 until maxOf(movies.size, series.size))
            .flatMap { listOfNotNull(movies.getOrNull(it), series.getOrNull(it)) }.take(60).toJson()
    }

    private fun shapeMeta(m: JSONObject) = JSONObject().put("type", m.text("type")).put("id", m.text("id"))
        .put("name", m.text("name")).put("poster", m.text("poster")).put("info", m.text("releaseInfo"))

    // ---- Título: temporadas e episódios ----

    fun meta(type: String, id: String): JSONObject {
        val sources = addons().filter { it.supports("meta", type, id) }.sortedByDescending { it.id == CINEMETA }
        var error = IOException("nenhum addon de dados para esse título")
        for (a in sources) {
            try {
                val m = fetch.json(a.resourceUrl("meta", type, id), null, 15_000).optJSONObject("meta") ?: continue
                return shapeVideos(m, id)
            } catch (e: IOException) {
                error = e
            }
        }
        throw error
    }

    private fun shapeVideos(m: JSONObject, id: String): JSONObject {
        val st = synchronized(libraryLock) { items[id] }?.let(::state) ?: JSONObject()
        val videos = m.optJSONArray("videos").objects()
        val watched = try { watched(st.text("watched"), videos) } catch (e: Exception) { emptySet() } // registro estragado
        val out = videos.filter { !it.isNull("season") }.map { v ->
            val vid = v.text("id")
            val date = v.text("released")
            JSONObject().put("id", vid).put("season", v.optInt("season"))
                .put("episode", if (v.isNull("episode")) v.optInt("number") else v.optInt("episode"))
                .put("title", v.text("title").ifEmpty { v.text("name") }).put("thumbnail", v.text("thumbnail"))
                .put("released", date).put("watched", vid in watched)
                .put("progress", if (vid == st.text("video_id")) progress(st) else 0.0)
                .put("upcoming", (time(date) ?: 0) > now())
        }
        return JSONObject().put("name", m.text("name")).put("poster", m.text("poster"))
            .put("background", m.text("background")).put("year", m.text("releaseInfo").ifEmpty { m.text("year") })
            .put("videos", out.toJson())
    }

    // ---- Fontes ----

    private class Stream(val json: JSONObject, val addonUrl: String, val metaUrl: String, val type: String, val id: String, val videoId: String)

    private val streams = LinkedHashMap<String, Stream>()
    private var streamSeq = 0

    /** Addons com fontes para esse vídeo, com a posição de cada um. */
    fun streamAddons(type: String, videoId: String): List<Pair<Int, Addon>> =
        addons().withIndex().filter { it.value.supports("stream", type, videoId) }.map { it.index to it.value }

    fun addonStreams(addon: Addon, type: String, id: String, videoId: String): JSONArray {
        val found = fetch.json(addon.resourceUrl("stream", type, videoId), null, 25_000).optJSONArray("streams").objects().take(150)
        val metaUrl = (cinemeta()?.takeIf { it.supports("meta", type, id) }
            ?: addons().firstOrNull { it.supports("meta", type, id) } ?: cinemeta())?.url.orEmpty()
        return synchronized(streams) {
            if (streams.size > 3000) streams.clear()
            found.map { s ->
                val sid = "s${++streamSeq}"
                streams[sid] = Stream(s, addon.url, metaUrl, type, id, videoId)
                JSONObject().put("sid", sid).put("name", s.text("name").replace(Regex("""\s*\n\s*"""), " "))
                    .put("title", s.text("title").ifEmpty { s.text("description") })
            }.toJson()
        }
    }

    /** Link que o Stremio da TV abre: no player, ou só a página do título se ele não toca essa fonte. */
    class Target(val link: String, val plays: Boolean)

    fun target(sid: String): Target {
        val s = synchronized(streams) { streams[sid] } ?: throw IOException("fonte expirada, abra as fontes de novo")
        val path = listOf(s.type, s.id, s.videoId)
        val plays = PLAYABLE.any { s.json.has(it) && !s.json.isNull(it) }
        val link = when {
            !plays -> listOf("detail") + path
            s.metaUrl.isEmpty() -> listOf("player", encodeStream(s.json))
            else -> listOf("player", encodeStream(s.json), s.addonUrl, s.metaUrl) + path
        }
        return Target("stremio:///" + link.joinToString("/", transform = Http::enc), plays)
    }

    /** Faz cada tarefa ao mesmo tempo (no máximo 10 por vez), sem deixar uma falha atrapalhar as outras. */
    private fun <T, R> parallel(tasks: List<T>, work: (T) -> R): List<Result<R>> {
        val slots = Semaphore(10)
        val jobs = tasks.map { t ->
            Callable {
                slots.acquire()
                try { work(t) } finally { slots.release() }
            }
        }
        return pool.invokeAll(jobs, 25, TimeUnit.SECONDS).map { f -> runCatching { f.get() } }
    }

    companion object {
        private const val CINEMETA = "com.linvo.cinemeta"
        private const val LAST_VIDEOS = "lastVideosIds"
        private const val CALENDAR = "calendarVideosIds"
        private const val MINUTE = 60_000L

        /** Tipos de fonte que o player do Stremio toca; as outras (site, outro app) abrem fora dele. */
        private val PLAYABLE = listOf("url", "infoHash", "ytId", "nzbUrl", "rarUrls", "zipUrls", "7zipUrls", "tarUrls", "tgzUrls")

        private fun List<JSONObject>.toJson() = JSONArray(this)

        /** A fonte como o Stremio põe nos links dele: JSON comprimido (zlib) em base64. */
        fun encodeStream(stream: JSONObject): String {
            val out = ByteArrayOutputStream()
            DeflaterOutputStream(out, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(stream.toString().toByteArray()) }
            return Pairing.base64(out.toByteArray())
        }

        /**
         * Episódios assistidos, do registro que o Stremio guarda na biblioteca: "id do último assistido:posição
         * dele:bits", um bit por vídeo na ordem de temporada e episódio. Se a lista de vídeos cresceu, a posição
         * do último assistido diz quanto os bits andaram.
         */
        fun watched(field: String, videos: List<JSONObject>): Set<String> {
            val bitsAt = field.lastIndexOf(':')
            val lengthAt = field.lastIndexOf(':', bitsAt - 1)
            if (bitsAt < 0 || lengthAt < 0) return emptySet()
            val ids = videos.sortedWith(
                compareBy<JSONObject>({ if (it.isNull("season")) -1 else it.optInt("season") })
                    .thenBy { if (it.isNull("episode")) it.optInt("number", -1) else it.optInt("episode") }
                    .thenBy { time(it.text("released")) ?: Long.MIN_VALUE },
            ).map { it.text("id") }
            val anchor = ids.indexOf(field.substring(0, lengthAt))
            if (anchor < 0) return emptySet()
            val offset = field.substring(lengthAt + 1, bitsAt).toInt() - 1 - anchor
            val bits = InflaterInputStream(Pairing.unbase64(field.substring(bitsAt + 1)).inputStream()).readBytes()
            return ids.filterIndexedTo(HashSet()) { i, _ ->
                val j = i + offset
                j >= 0 && j < bits.size * 8 && bits[j shr 3].toInt() shr (j and 7) and 1 == 1
            }
        }

        private val ISO = Regex("""(\d{4})-(\d\d)-(\d\d)(?:[T ](\d\d):(\d\d)(?::(\d\d)(?:\.(\d{1,9}))?)?(?:Z|([+-])(\d\d):?(\d\d))?)?""")

        /** Data ISO em ms. (O java.time só existe a partir do Android 8.) */
        fun time(iso: String): Long? {
            val g = ISO.matchEntire(iso.trim())?.groupValues ?: return null
            fun n(i: Int) = g[i].toLongOrNull() ?: 0
            // Dias desde 1970, com o ano começando em março
            val y = n(1) - if (n(2) <= 2) 1 else 0
            val era = Math.floorDiv(y, 400L)
            val yoe = y - era * 400
            val doy = (153 * (n(2) + if (n(2) > 2) -3 else 9) + 2) / 5 + n(3) - 1
            val days = era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
            val zone = (n(9) * 60 + n(10)) * if (g[8] == "-") -1 else 1
            return (((days * 24 + n(4)) * 60 + n(5) - zone) * 60 + n(6)) * 1000 + g[7].padEnd(3, '0').take(3).toLong()
        }
    }
}
