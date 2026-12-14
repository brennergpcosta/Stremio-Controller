package io.github.brennergpcosta.stremiocontroller.tv

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Contas, catálogos e fontes: os comandos do celular que não são do player, com as mesmas mensagens do
 * programa do PC (pc/commands.go). Cada comando roda em uma thread própria, porque espera a rede.
 */
class Remote(
    private val app: Context,
    private val broadcast: (JSONObject) -> Unit,
    private val onAccount: () -> Unit,
    private val wakeTv: () -> Boolean,
) {
    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "remote").apply { isDaemon = true } }
    private val accounts = Accounts(app)
    private val api = StremioApi(Http)
    @Volatile private var browser = browserFor(accounts.current)
    @Volatile private var login: StremioApi.Link? = null

    private fun browserFor(a: Accounts.Account?) = a?.let { it.id to Browser(Http, it.authKey, pool) }

    /** O que vai no estado do celular: sem conta, a página oferece o login. */
    fun profile(): JSONObject {
        val a = accounts.current
        return JSONObject().put("profile", a?.id ?: "tv").put("email", a?.email ?: "").put("login", a != null)
    }

    /** Devolve false se o comando não é daqui. */
    fun command(peer: LanServer.Peer, c: JSONObject): Boolean {
        val work: () -> Unit = when (c.optString("c")) {
            "accounts" -> ({ sendAccounts(peer) })
            "accAdd" -> ({ logIn(peer) })
            "accSwitch" -> ({ switchTo(peer, c.text("id")) })
            "accForget" -> ({ forget(c.text("id")) })
            "list" -> ({ list(peer, c.text("which")) })
            "board" -> ({ board(peer) })
            "catalog" -> ({ catalog(peer, c.text("key"), c.optInt("skip")) })
            "search" -> ({ search(peer, c.text("q")) })
            "meta" -> ({ meta(peer, c.text("type"), c.text("id")) })
            "streams" -> ({ streams(peer, c.text("type"), c.text("id"), c.text("videoId")) })
            "play" -> ({ play(peer, c.text("sid")) })
            else -> return false
        }
        background(work)
        return true
    }

    /** Um addon com dados estranhos não pode derrubar o app. O registro leva só o tipo do erro, nunca endereços. */
    private fun background(work: () -> Unit) = pool.execute {
        try { work() } catch (e: RuntimeException) { Log.w("Remote", "comando falhou: ${e.javaClass.simpleName}") }
    }

    private fun toast(key: String, vars: JSONObject = JSONObject()) =
        JSONObject().put("t", "toast").put("key", key).put("vars", vars)

    // ---- Contas ----

    private fun sendAccounts(peer: LanServer.Peer?) {
        val msg = JSONObject().put("t", "accounts").put("list", accounts.forPhone())
        if (peer != null) peer.send(msg) else broadcast(msg)
    }

    private fun changed() {
        browser = browserFor(accounts.current)
        lastCw = ""
        sendAccounts(null)
        onAccount()
    }

    /**
     * Entrar sem digitar nada na TV: a pessoa abre no celular um link do site do Stremio e confirma lá. A
     * senha nunca passa por aqui; o Stremio entrega a sessão direto à TV.
     */
    private fun logIn(peer: LanServer.Peer) {
        val link = try { api.createLink() } catch (e: IOException) {
            peer.send(toast("loginFailed", JSONObject().put("error", e.message)))
            return
        }
        login = link
        peer.send(JSONObject().put("t", "login").put("url", link.url).put("code", link.code))
        val end = System.currentTimeMillis() + LOGIN_WAIT
        while (login === link && System.currentTimeMillis() < end) {
            Thread.sleep(2000)
            val key = try { api.readLink(link.code) } catch (e: IOException) { null } ?: continue
            try {
                val user = api.user(key)
                accounts.add(user, key)
                login = null
                peer.send(JSONObject().put("t", "login").put("done", true))
                changed()
                peer.send(toast("accSwitched", JSONObject().put("name", user.text("email"))))
            } catch (e: IOException) {
                login = null
                peer.send(JSONObject().put("t", "login").put("done", true))
                peer.send(toast("loginFailed", JSONObject().put("error", e.message)))
            }
            return
        }
        if (login === link) { // ninguém confirmou (um login mais novo toma o lugar deste)
            login = null
            peer.send(JSONObject().put("t", "login").put("expired", true))
        }
    }

    private fun switchTo(peer: LanServer.Peer, id: String) {
        val a = accounts.switchTo(id)
        if (a == null) {
            peer.send(toast("accInvalid"))
            return
        }
        changed()
        peer.send(toast("accSwitched", JSONObject().put("name", a.email)))
    }

    /** Sai da conta só nesta TV: encerrar a sessão no servidor poderia sair dela também no navegador do celular. */
    private fun forget(id: String) {
        accounts.forget(id)
        changed()
    }

    // ---- Catálogos ----

    /** Roda com a conta em uso e devolve a mensagem de erro, ou "" se deu certo. */
    private fun withBrowser(work: (Browser) -> Unit): String {
        val (id, b) = browser ?: return "sem conta"
        return try {
            work(b)
            ""
        } catch (e: SessionExpired) {
            accounts.markInvalid(id)
            changed()
            e.message.orEmpty()
        } catch (e: IOException) {
            e.message ?: "erro"
        } catch (e: RuntimeException) {
            "dados inesperados"
        }
    }

    // Trocou de conta enquanto buscava: a resposta é da conta anterior e não vai ao celular (ele pede de novo
    // quando vê a conta nova no estado)
    private fun list(peer: LanServer.Peer, which: String) {
        if (which != "cw" && which != "lib") return
        val asked = browser?.first
        var items = JSONArray()
        val error = withBrowser { items = if (which == "cw") it.continueWatching() else it.libraryList() }
        if (browser?.first != asked) return
        if (which == "cw" && error.isEmpty()) lastCw = items.toString()
        peer.send(JSONObject().put("t", "list").put("which", which).put("items", items).put("error", error))
    }

    private fun board(peer: LanServer.Peer) {
        val asked = browser?.first
        var sections = JSONArray()
        val error = withBrowser { sections = it.board() }
        if (browser?.first != asked) return
        peer.send(JSONObject().put("t", "board").put("sections", sections).put("error", error))
    }

    private fun catalog(peer: LanServer.Peer, key: String, skip: Int) {
        var data: JSONObject? = null
        val error = withBrowser { data = it.catalog(key, skip) }
        peer.send(JSONObject().put("t", "catalog").put("key", key).put("skip", skip).put("data", data).put("error", error))
    }

    private fun search(peer: LanServer.Peer, q: String) {
        var items = JSONArray()
        val error = withBrowser { items = it.search(q.take(100)) }
        peer.send(JSONObject().put("t", "list").put("which", "search").put("q", q).put("items", items).put("error", error))
    }

    private fun meta(peer: LanServer.Peer, type: String, id: String) {
        var meta: JSONObject? = null
        val error = withBrowser { meta = it.meta(type, id) }
        peer.send(JSONObject().put("t", "meta").put("type", type).put("id", id).put("meta", meta).put("error", error))
    }

    /** Fontes: pergunta a cada addon ao mesmo tempo e manda ao celular conforme chegam. */
    private fun streams(peer: LanServer.Peer, type: String, id: String, videoId: String) {
        fun msg(pending: Int) = JSONObject().put("t", "streams").put("videoId", videoId).put("pending", pending)
        val error = withBrowser { b ->
            val addons = b.streamAddons(type, videoId)
            if (addons.isEmpty()) peer.send(msg(0))
            var pending = addons.size
            for ((i, addon) in addons) background {
                val items = try { b.addonStreams(addon, type, id, videoId) } catch (e: Exception) { JSONArray() }
                synchronized(addons) {
                    peer.send(msg(--pending).put("addon", addon.name).put("key", i).put("items", items))
                }
            }
        }
        if (error.isNotEmpty()) peer.send(msg(0).put("error", error))
    }

    /** Abre a fonte no player do próprio Stremio da TV, que cuida do progresso e do Continuar Assistindo. */
    private fun play(peer: LanServer.Peer, sid: String) {
        if (!Settings.canDrawOverlays(app)) { // sem ela, o Android não deixa abrir nada em segundo plano
            peer.send(toast("needOverlay"))
            return
        }
        var target: Browser.Target? = null
        val error = withBrowser { target = it.target(sid) }
        val t = target
        if (t == null) {
            peer.send(toast("playFailed", JSONObject().put("error", error)))
            return
        }
        open(peer, t)
    }

    private fun open(peer: LanServer.Peer, t: Browser.Target) {
        if (!wakeTv()) {
            peer.send(toast("wakeFailed"))
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(t.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Sem isto, repetir o primeiro vídeo desde que o Stremio abriu só o traz para a frente, sem trocar o que toca
        if (Build.VERSION.SDK_INT >= 29) intent.identifier = System.currentTimeMillis().toString()
        // O Stremio da loja; se a TV só tem outra versão dele, a que abrir o link
        val official = Intent(intent).setPackage(STREMIO)
        try {
            app.startActivity(if (official.resolveActivity(app.packageManager) != null) official else intent)
            if (!t.plays) peer.send(toast("openedDetail"))
        } catch (e: ActivityNotFoundException) {
            peer.send(toast("noStremio"))
        }
    }

    // ---- Continuar Assistindo ao vivo ----

    @Volatile private var lastCw = ""
    @Volatile private var checkedAt = 0L

    /** Chamado a cada segundo com celular conectado: de tempos em tempos confere se o Continuar Assistindo mudou. */
    fun tick() {
        val now = System.currentTimeMillis()
        if (lastCw.isEmpty() || now - checkedAt < CW_EVERY) return
        checkedAt = now
        val asked = browser?.first
        background {
            withBrowser {
                val text = it.continueWatching().toString()
                if (browser?.first != asked) return@withBrowser // trocou de conta no meio: isto é da anterior
                if (lastCw.isNotEmpty() && text != lastCw) {
                    broadcast(JSONObject().put("t", "list").put("which", "cw").put("items", JSONArray(text)).put("auto", true))
                }
                lastCw = text
            }
        }
    }

    companion object {
        private const val STREMIO = "com.stremio.one"
        private const val LOGIN_WAIT = 10 * 60_000L
        private const val CW_EVERY = 30_000L
    }
}
