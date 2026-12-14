package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.zip.DeflaterOutputStream

/** Conta, addons e biblioteca inventados: nenhum teste usa a internet. */
class BrowserTest {
    private val now = Browser.time("2026-01-10T12:00:00Z")!!
    private val asked = CopyOnWriteArrayList<String>()
    private val answers = HashMap<String, String>()

    private val fetch = Fetch { url, body, _ ->
        asked += url + (body?.let { " $it" } ?: "")
        JSONObject(answers.entries.firstOrNull { url.endsWith(it.key) }?.value ?: throw IOException("HTTP 404"))
    }
    private val browser = Browser(fetch, "chave", Executors.newCachedThreadPool()) { now }

    init {
        answers["/addonCollectionGet"] = """{"result":{"addons":[
            {"transportUrl":"https://fontes.example/segredo/manifest.json","manifest":{"id":"fontes","name":"Fontes",
              "resources":[{"name":"stream","types":["movie","series"],"idPrefixes":["tt"]}],"types":["movie","series"],"catalogs":[]}},
            {"transportUrl":"https://cine.example/manifest.json","manifest":{"id":"com.linvo.cinemeta","name":"Cinemeta",
              "resources":["catalog","meta"],"types":["movie","series"],"idPrefixes":["tt"],"catalogs":[
                {"type":"movie","id":"top","name":"Popular","extra":[{"name":"genre"},{"name":"search"},{"name":"skip"}]},
                {"type":"movie","id":"year","name":"New","extra":[{"name":"genre","isRequired":true}]},
                {"type":"series","id":"top","extraSupported":["search"]},
                {"type":"series","id":"last-videos","extra":[{"name":"lastVideosIds","isRequired":true}]}]}}
        ]}}"""
        answers["cine.example/catalog/movie/top.json"] =
            """{"metas":[{"type":"movie","id":"tt1","name":"Filme A","poster":"https://p.example/1.jpg","releaseInfo":"2020"}]}"""
        answers["cine.example/catalog/series/top.json"] = """{"metas":[{"type":"series","id":"tt2","name":"Série B","poster":null}]}"""
        answers["/datastoreMeta"] = """{"result":[["tt1",1],["tt2",1],["tt3",1],["tt4",1]]}"""
        answers["/datastoreGet"] = """{"result":[
            {"_id":"tt1","type":"movie","name":"Filme A","removed":false,"temp":false,"_mtime":"2026-01-02T00:00:00.000Z",
              "state":{"timeOffset":30,"duration":120,"video_id":"tt1","lastWatched":"2026-01-02T00:00:00Z"}},
            {"_id":"tt2","type":"series","name":"Série B","removed":false,"temp":false,"_mtime":"2026-01-01T00:00:00.000Z",
              "state":{"timeOffset":0,"duration":0,"video_id":"tt2:1:2","lastWatched":"2026-01-05T00:00:00Z"}},
            {"_id":"tt3","type":"movie","name":"Removido","removed":true,"temp":false,"_mtime":"2026-01-09T00:00:00Z",
              "state":{"timeOffset":10,"duration":100}},
            {"_id":"tt4","type":"movie","name":"Só visto","removed":true,"temp":true,"_mtime":"2026-01-03T00:00:00Z",
              "state":{"timeOffset":50,"duration":100}}
        ]}"""
        answers["/lastVideosIds=tt2.json"] = """{"metasDetailed":[{"id":"tt2","videos":[
            {"id":"tt2:1:1","released":"2026-01-01T00:00:00.000Z"},{"id":"tt2:1:2","released":"2026-01-06T00:00:00.000Z"},
            {"id":"tt2:1:3","released":"2026-02-01T00:00:00.000Z"}]}]}"""
    }

    private fun JSONArray.column(key: String) = objects().map { it.text(key) }

    @Test fun painelSegueAOrdemDosAddonsESoTemCatalogosLivres() {
        val b = browser.board().objects()
        assertEquals(listOf("1|movie|top", "1|series|top"), b.map { it.text("key") })
        assertEquals("Filme A", b[0].getJSONArray("items").getJSONObject(0).text("name"))
        assertEquals("", b[1].getJSONArray("items").getJSONObject(0).text("poster")) // null não vira "null"
        assertFalse("o celular não recebe endereço de addon", b.toString().contains("example/manifest"))
    }

    @Test fun catalogoPedeAProximaPagina() {
        answers["/catalog/movie/top/skip=1.json"] = """{"metas":[]}"""
        assertFalse(browser.catalog("1|movie|top", 1).getBoolean("more"))
        assertTrue(browser.catalog("1|movie|top", 0).getBoolean("more"))
    }

    @Test fun continuarAssistindo() {
        val cw = browser.continueWatching()
        // Série B entra pelo episódio novo (6/1), depois Só visto (3/1) e Filme A (2/1); o removido não aparece
        assertEquals(listOf("tt2", "tt4", "tt1"), cw.column("id"))
        assertEquals(1, cw.getJSONObject(0).getInt("badge"))
        assertEquals("1x2", cw.getJSONObject(0).text("info"))
        assertEquals(25.0, cw.getJSONObject(2).getDouble("progress"), 0.01)
    }

    @Test fun bibliotecaPorUltimoAssistido() = assertEquals(listOf("tt2", "tt1"), browser.libraryList().column("id"))

    @Test fun sincronizaSoOQueMudou() {
        browser.sync()
        answers["/datastoreMeta"] = """{"result":[["tt1",1],["tt2",9],["tt3",1],["tt4",1]]}"""
        browser.sync(maxAge = -1)
        val gets = asked.filter { it.contains("datastoreGet") }
        assertEquals(2, gets.size)
        assertTrue(gets[1], gets[1].contains("\"ids\":[\"tt2\"]") && gets[1].contains("\"all\":false"))
    }

    @Test fun sessaoVencida() {
        answers["/datastoreMeta"] = """{"error":{"code":1,"message":"Session does not exist"}}"""
        assertTrue(runCatching { browser.libraryList() }.exceptionOrNull() is SessionExpired)
    }

    @Test fun episodios() {
        browser.sync()
        answers["cine.example/meta/series/tt2.json"] = """{"meta":{"name":"Série B","releaseInfo":"2025-","videos":[
            {"id":"tt2:1:1","season":1,"episode":1,"name":"Um","released":"2026-01-01T00:00:00.000Z"},
            {"id":"tt2:1:3","season":1,"number":3,"name":"Três","released":"2026-02-01T00:00:00.000Z"}]}}"""
        val v = browser.meta("series", "tt2").getJSONArray("videos").objects()
        assertEquals(listOf(1, 3), v.map { it.getInt("episode") })
        assertEquals(listOf(false, true), v.map { it.getBoolean("upcoming") })
        assertEquals("Um", v[0].text("title"))
    }

    @Test fun fontesEscondemOLinkEViramLinkDoPlayer() {
        answers["fontes.example/segredo/stream/movie/tt1.json"] = """{"streams":[
            {"name":"1080p\nrápido","title":"arquivo","url":"https://video.example/token/a.mkv","behaviorHints":{"bingeGroup":"x"}},
            {"name":"site","externalUrl":"https://site.example"}]}"""
        val (index, addon) = browser.streamAddons("movie", "tt1").single()
        assertEquals(0, index)
        val s = browser.addonStreams(addon, "movie", "tt1", "tt1")
        assertEquals("1080p rápido", s.getJSONObject(0).text("name"))
        assertFalse(s.toString().contains("http"))

        val play = browser.target(s.getJSONObject(0).text("sid"))
        assertTrue(play.plays)
        val parts = play.link.removePrefix("stremio:///").split("/").map { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }
        assertEquals(listOf("player", "https://fontes.example/segredo/manifest.json", "https://cine.example/manifest.json", "movie", "tt1", "tt1"),
            listOf(parts[0]) + parts.drop(2))
        val stream = JSONObject(String(java.util.zip.InflaterInputStream(java.util.Base64.getDecoder().decode(parts[1]).inputStream()).readBytes()))
        assertEquals("https://video.example/token/a.mkv", stream.text("url"))

        val other = browser.target(s.getJSONObject(1).text("sid"))
        assertFalse(other.plays)
        assertEquals("stremio:///detail/movie/tt1/tt1", other.link)
        assertTrue(runCatching { browser.target("s99") }.isFailure)
    }

    @Test fun assistidosAcompanhamEpisodiosNovos() {
        fun videos(n: Int, special: Boolean) = (1..n).map { JSONObject().put("id", "tt2:1:$it").put("season", 1).put("episode", it) } +
            if (special) listOf(JSONObject().put("id", "tt2:0:1").put("season", 0).put("episode", 1)) else emptyList()
        val bits = ByteArrayOutputStream().also { o -> DeflaterOutputStream(o).use { it.write(0b101) } } // 1 e 3 vistos
        val field = "tt2:1:3:3:" + Pairing.base64(bits.toByteArray())
        assertEquals(setOf("tt2:1:1", "tt2:1:3"), Browser.watched(field, videos(3, false)))
        // Um especial entrou na frente (a temporada 0 vem antes): os bits andam junto
        assertEquals(setOf("tt2:1:1", "tt2:1:3"), Browser.watched(field, videos(5, true).shuffled()))
        assertEquals(emptySet<String>(), Browser.watched("outro:1:3:3:AAAA".replace("AAAA", Pairing.base64(bits.toByteArray())), videos(3, false)))
        assertEquals(emptySet<String>(), Browser.watched("", videos(3, false)))
    }

    @Test fun datas() {
        assertEquals(0L, Browser.time("1970-01-01T00:00:00Z"))
        assertEquals(951782400123L, Browser.time("2000-02-29T00:00:00.123456Z"))
        assertEquals(951782400000L, Browser.time("2000-02-29T03:00:00+03:00"))
        assertEquals(951782400000L, Browser.time("2000-02-29"))
        assertNull(Browser.time("ontem"))
    }

    @Test fun base64() {
        for (n in 0..40) ByteArray(n) { (it * 37).toByte() }.let { assertTrue(it.contentEquals(Pairing.unbase64(Pairing.base64(it)))) }
    }
}
