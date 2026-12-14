package io.github.brennergpcosta.stremiocontroller.tv

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Áudio, legenda e player pelo celular: abre o menu do próprio Stremio, lê ou aperta a opção e fecha. Se a
 * tela não for a esperada, não aperta nada e o celular avisa. Nunca deixa um menu aberto.
 */
class Menus(
    /** Devolve false se a Acessibilidade está desligada nas configurações. */
    private val connect: () -> Boolean,
    private val bringToFront: (String) -> Unit,
    private val setPlaying: (Boolean) -> Unit,
    private val onReload: (Before) -> Unit,
    /** O último player escolhido pelo celular: continua guardado quando o app reinicia. */
    private val savedPlayer: () -> String?,
    private val savePlayer: (String) -> Unit,
) {
    /** Como o vídeo estava antes de mexer nos menus, para voltar assim. */
    class Before(val time: Double, val speed: Float, val playing: Boolean)

    private class Failed(val key: String) : Exception(key)

    private val thread = Executors.newSingleThreadExecutor { r -> Thread(r, "menus").apply { isDaemon = true } }
    private val busy = AtomicBoolean(false)
    val working get() = busy.get()

    /** O que cada menu mostrou por último e o que o celular escolheu, para o vídeo de agora. */
    private val lists = HashMap<StremioMenu, List<List<ScreenItem>>>()
    private val chosen = HashMap<StremioMenu, MutableMap<Int, String>>()
    private var media = ""

    /**
     * "menu": lê as opções. "menuPick": escolhe uma. A resposta é sempre uma mensagem "menu".
     */
    fun command(c: JSONObject, pkg: String?, mediaKey: String, reloading: Boolean, before: Before, reply: (JSONObject) -> Unit) {
        val menu = StremioMenu.of(c.text("what")) ?: return
        fun fail(key: String) = reply(JSONObject().put("t", "menu").put("what", menu.id).put("error", key))
        if (pkg == null) return fail("nothingPlaying")
        if (reloading || !busy.compareAndSet(false, true)) return fail("menuBusy")
        thread.execute {
            try {
                if (MenuService.instance == null) { // ligado nas configurações, mas a TV ainda não o conectou
                    if (!connect()) throw Failed("needAccess")
                    waitFor(6000) { MenuService.instance } ?: throw Failed("accessStuck")
                }
                if (mediaKey != media) { // outro vídeo: outras faixas (os players são sempre os mesmos)
                    media = mediaKey
                    forgetTracks()
                }
                when (c.text("c")) {
                    "menuPick" -> pick(menu, pkg, before, c.optInt("col"), c.optInt("i"), c.text("key"))
                    else -> if (lists[menu] == null || c.optBoolean("fresh")) open(menu, pkg, before) { s -> lists[menu] = readAll(s, pkg) }
                }
                reply(message(menu))
                if (menu == StremioMenu.PLAYER && c.text("c") == "menuPick") {
                    chosen[menu]?.get(0)?.let { savePlayer(it.substringBefore('|')) }
                    forgetTracks() // cada player dá outros nomes às faixas
                    onReload(before)
                }
            } catch (e: Failed) {
                fail(e.key)
            } catch (e: RuntimeException) { // a tela mudou no meio da leitura
                Log.w("Menus", "menu falhou: ${e.javaClass.simpleName}")
                fail("menuNotFound")
            } finally {
                busy.set(false)
            }
        }
    }

    /**
     * O vídeo voltou só com o som. Depois que o Stremio sai da tela e volta, o MPV e o VLC dele ficam sem imagem até
     * o vídeo recarregar, e escolher de novo o mesmo player não recarrega: passa pelo Exo, que não tem o problema, e
     * volta ao player de antes. Devolve false se não deu.
     */
    fun reloadPicture(pkg: String, before: Before, done: (Boolean) -> Unit) {
        if (!busy.compareAndSet(false, true)) return done(false)
        thread.execute {
            val ok = try {
                val old = chosen[StremioMenu.PLAYER]?.get(0)?.substringBefore('|') ?: savedPlayer()
                usePlayer(SAFE_PLAYER, pkg, before)
                forgetTracks()
                if (old != null && old != SAFE_PLAYER) {
                    Thread.sleep(2500) // o vídeo recarregando: antes disso, a barra do player não abre
                    try {
                        usePlayer(old, pkg, before)
                    } catch (e: Failed) { // fica no Exo, com imagem
                        Log.w("Menus", "não voltou ao player de antes: ${e.key}")
                    }
                }
                onReload(before)
                true
            } catch (e: Failed) {
                Log.w("Menus", "sem imagem: ${e.key}")
                false
            } catch (e: RuntimeException) { // a tela mudou no meio da leitura
                Log.w("Menus", "sem imagem: ${e.javaClass.simpleName}")
                false
            } finally {
                busy.set(false)
            }
            done(ok)
        }
    }

    private fun usePlayer(name: String, pkg: String, before: Before) = open(StremioMenu.PLAYER, pkg, before) { s ->
        val all = readAll(s, pkg)
        val index = all.firstOrNull()?.indexOfFirst { it.name == name } ?: -1
        if (index < 0) throw Failed("menuNotFound")
        val item = find(s, pkg, 0, index, key(all[0][index])) ?: throw Failed("menuChanged")
        if (!item.click()) throw Failed("menuNotFound")
        Thread.sleep(450)
        lists[StremioMenu.PLAYER] = all
        chosen[StremioMenu.PLAYER] = mutableMapOf(0 to key(all[0][index]))
    }

    private fun forgetTracks() = listOf(StremioMenu.AUDIO, StremioMenu.SUBS).forEach { lists.remove(it); chosen.remove(it) }

    private fun message(menu: StremioMenu): JSONObject {
        val cols = JSONArray()
        lists[menu].orEmpty().forEachIndexed { at, col ->
            cols.put(JSONArray(col.map {
                JSONObject().put("name", it.name).put("parts", JSONArray(it.texts.drop(1))).put("on", chosen[menu]?.get(at) == key(it))
            }))
        }
        return JSONObject().put("t", "menu").put("what", menu.id).put("cols", cols)
    }

    private fun key(i: ScreenItem) = i.texts.joinToString("|")

    private fun pick(menu: StremioMenu, pkg: String, before: Before, col: Int, index: Int, key: String) = open(menu, pkg, before) { s ->
        fun click() {
            val item = find(s, pkg, col, index, key) ?: throw Failed("menuChanged")
            if (!item.click()) throw Failed("menuNotFound")
        }
        fun count() = columns(s, pkg)?.size ?: 0
        val on = count() > 1
        click()
        if (menu == StremioMenu.SUBS && col == 0 && index > 0 && on) {
            // No Stremio, o idioma que já estava ligado desliga a legenda, e as outras colunas somem: liga de novo
            if (waitFor(700) { if (count() == 1) true else null } == true) {
                click()
                waitFor(1500) { if (count() > 1) true else null } ?: throw Failed("menuChanged")
            }
        } else Thread.sleep(450)
        val marks = chosen.getOrPut(menu) { mutableMapOf() }
        marks.keys.removeAll { it >= col }
        marks[col] = key
        // Outro idioma mostra outras variantes: só elas são lidas de novo
        if (menu != StremioMenu.PLAYER && columns(s, pkg)?.let { MenuScreen.isMenu(menu, it) } == true) {
            val known = lists[menu].orEmpty().take(col + 1)
            lists[menu] = known + readAll(s, pkg, known.size)
        }
    }

    // ---- Na tela do Stremio ----

    private fun <T : Any> waitFor(ms: Long, find: () -> T?): T? {
        val end = System.currentTimeMillis() + ms
        while (true) {
            find()?.let { return it }
            if (System.currentTimeMillis() > end) return null
            Thread.sleep(80)
        }
    }

    private fun columns(s: MenuService, pkg: String) = s.screen(pkg)?.let { MenuScreen.columns(it.items) }
    private fun menuOpen(s: MenuService, pkg: String) = s.screen(pkg)?.menu == true

    private fun open(menu: StremioMenu, pkg: String, before: Before, work: (MenuService) -> Unit) {
        val s = MenuService.instance ?: throw Failed("needAccess")
        if (!s.isFront(pkg)) {
            bringToFront(pkg)
            waitFor(4000) { if (s.isFront(pkg)) true else null } ?: throw Failed("menuNotFound")
            Thread.sleep(500)
        }
        close(s, pkg) // algum aberto pelo controle remoto
        val bar = bar(s, pkg)
        val button = bar?.get(menu)
        if (button == null) {
            setPlaying(before.playing)
            throw Failed(if (bar != null) "menuNone" else if (s.canShowBar) "menuNotFound" else "menuOldTv")
        }
        try {
            // Já estava pausado: a tecla que mostra a barra o fez tocar, e o Stremio demora a contar que está tocando
            if (!before.playing) repeat(4) { Thread.sleep(100); setPlaying(false) }
            var next: ScreenItem? = button
            val ok = (1..4).any { // com a barra acabando de aparecer, o player às vezes ignora o primeiro
                next?.click()
                val open = waitFor(1200) { if (menuOpen(s, pkg)) true else null } == true
                if (!open) next = s.screen(pkg)?.let { MenuScreen.buttons(it.items, it.width, it.height) }?.get(menu)
                open
            }
            if (!ok) throw Failed("menuNotFound")
            waitFor(1500) { columns(s, pkg)?.takeIf { MenuScreen.isMenu(menu, it) } } ?: throw Failed("menuNotFound")
            work(s)
        } finally {
            close(s, pkg)
            setPlaying(before.playing) // mostrar a barra pausa o vídeo
        }
    }

    private fun close(s: MenuService, pkg: String) {
        repeat(3) {
            if (!menuOpen(s, pkg)) return
            s.back()
            waitFor(1000) { if (menuOpen(s, pkg)) null else true }
        }
    }

    /** A barra do player. Escondida, a tecla de tocar/pausar a mostra (e pausa o vídeo: quem chama o retoma). */
    private fun bar(s: MenuService, pkg: String): Map<StremioMenu, ScreenItem>? {
        fun now() = s.screen(pkg)?.let { MenuScreen.buttons(it.items, it.width, it.height) }
        now()?.let { return it }
        val screen = s.screen(pkg) ?: return null
        if (screen.items.isNotEmpty()) return null // outra tela do Stremio, não o player
        repeat(2) { // a primeira pode se perder com o vídeo ainda carregando
            if (!s.showBar()) return null
            waitFor(1500) { now() }?.let { return it }
        }
        return null
    }

    // ---- Listas, que podem ser mais compridas que a tela ----

    private fun page(s: MenuService, pkg: String, col: Int) = columns(s, pkg)?.let { MenuScreen.choices(it).getOrNull(col) }

    /** A coluna depois de rolar: espera sair de onde estava (a rolagem demora a começar) e parar. */
    private fun settled(s: MenuService, pkg: String, col: Int, from: List<ScreenItem>): List<ScreenItem>? {
        fun places(l: List<ScreenItem>?) = l?.map { key(it) to it.top }
        val start = places(from)
        var old = waitFor(900) { page(s, pkg, col)?.takeIf { places(it) != start } } ?: return page(s, pkg, col)
        repeat(12) {
            Thread.sleep(90)
            val now = page(s, pkg, col) ?: return old
            if (places(old) == places(now)) return now
            old = now
        }
        return old
    }

    private fun scroller(s: MenuService, pkg: String, items: List<ScreenItem>) =
        s.screen(pkg)?.scrollers?.firstOrNull { items.first().left >= it.left && items.first().left < it.right }

    private fun readAll(s: MenuService, pkg: String, from: Int = 0): List<List<ScreenItem>> {
        Thread.sleep(250) // o menu ainda está se montando
        val count = columns(s, pkg)?.let { MenuScreen.choices(it).size } ?: throw Failed("menuNotFound")
        return (from until count).map { col ->
            val all = mutableListOf<ScreenItem>()
            walk(s, pkg, col) { page, start ->
                all += page.drop(all.size - start)
                false
            }
            all
        }
    }

    private fun find(s: MenuService, pkg: String, col: Int, index: Int, key: String): ScreenItem? {
        var found: ScreenItem? = null
        walk(s, pkg, col) { page, start ->
            found = page.getOrNull(index - start)?.takeIf { key(it) == key }
            found != null || index < start
        }
        return found
    }

    /** Passa pela lista do começo ao fim, entregando cada página e a posição dela, até visit devolver true. */
    private fun walk(s: MenuService, pkg: String, col: Int, visit: (List<ScreenItem>, Int) -> Boolean) {
        var items = waitFor(1500) { page(s, pkg, col) } ?: return // as variantes aparecem depois dos idiomas
        val sc = scroller(s, pkg, items)
        if (sc != null) {
            for (i in 0 until MAX_PAGES) {
                if (scroller(s, pkg, items)?.back() != true) break
                items = settled(s, pkg, col, items) ?: return
            }
        }
        var all = items.map(::key)
        if (visit(items, 0) || sc == null) return
        for (i in 0 until MAX_PAGES) {
            if (scroller(s, pkg, items)?.forward() != true) return
            items = settled(s, pkg, col, items) ?: return
            val names = items.map(::key)
            val more = MenuScreen.merge(all, names) ?: return
            if (more.size == all.size && i > 0) return
            all = more
            if (visit(items, all.size - items.size)) return
        }
    }

    private companion object {
        const val MAX_PAGES = 30
        const val SAFE_PLAYER = "Exo"
    }
}
