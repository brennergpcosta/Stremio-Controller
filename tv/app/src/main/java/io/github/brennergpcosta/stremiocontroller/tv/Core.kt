package io.github.brennergpcosta.stremiocontroller.tv

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** Liga o servidor do celular ao Stremio da TV. Vive enquanto o processo viver. */
@SuppressLint("StaticFieldLeak") // só o contexto do aplicativo
object Core {
    const val PORT = 47800
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context
    private lateinit var watcher: StremioWatcher
    private lateinit var remote: Remote
    private val menus = Menus(
        rebind = { MenuService.rebind(app) },
        bringToFront = { main.post { bringToFront(it) } },
        setPlaying = { main.post { watcher.setPlaying(it) } },
        onReload = { main.post { watcher.afterReload(it) } },
    )
    private var server: LanServer? = null

    val serverError get() = server?.error
    val stremioActive get() = server != null && watcher.active
    val stremioPlaying get() = server != null && watcher.playing

    /** Sempre na thread principal (serviço, tela ou aviso de início da TV). */
    fun start(context: Context) {
        if (server != null) return
        app = context.applicationContext
        watcher = StremioWatcher(app, listener(app), main, ::bringToFront) { push() }
        remote = Remote(app, { server?.broadcast(it) }, { main.post { push() } })
        server = LanServer(
            port = PORT,
            key = { key(app) },
            file = ::page,
            poster = { watcher.posterBytes(it) },
            onCommand = { peer, c -> main.post { command(peer, c) } },
            onPeer = { main.post { tick() } },
        ).also { it.start() }
        Updater.start(app) { main.post { push() } }
        main.post(object : Runnable {
            override fun run() {
                // Com um celular conectado, confere mais vezes: é nele que o aviso aparece
                Updater.check(if (server?.hasPeers == true) 15 * 60_000L else Updater.EVERY)
                if (server?.hasPeers == true) {
                    tick()
                    remote.tick()
                }
                main.postDelayed(this, 1000)
            }
        })
    }

    private fun tick() {
        watcher.refresh()
        push()
    }

    fun refresh() {
        if (server != null) watcher.refresh()
    }

    private fun push() {
        val s = server ?: return
        if (!s.hasPeers) return
        // Sem a permissão não dá para ver o Stremio: a página avisa o que falta
        val stremio = if (listenerEnabled(app)) remote.profile() else JSONObject.NULL
        s.broadcast(
            JSONObject().put("t", "state").put("ver", BuildConfig.VERSION_NAME)
                .put("stremio", stremio)
                .put("player", watcher.player() ?: JSONObject.NULL)
                .put("accounts", JSONArray())
                .put("update", Updater.ready?.version ?: ""),
        )
    }

    private fun command(peer: LanServer.Peer, c: JSONObject) {
        if (remote.command(peer, c)) return
        when (c.optString("c")) {
            "hello" -> tick()
            "popts" -> sendOptions(peer)
            "update" -> update(peer)
            "menu", "menuPick" -> {
                watcher.refresh()
                watcher.player() // atualiza qual é o vídeo
                menus.command(c, watcher.pkg, watcher.media, watcher.reloading, watcher.now) { peer.send(it) }
            }
            "toggle", "skip", "seek", "volume", "pset" -> {
                if (!watcher.command(c)) {
                    peer.send(JSONObject().put("t", "toast").put("key", "nothingPlaying"))
                    return
                }
                main.postDelayed({
                    push()
                    if (c.optString("c") == "pset") sendOptions(peer)
                }, 250)
            }
        }
    }

    /**
     * Play com o Stremio fora da tela (na tela inicial da TV, por exemplo): sem isto, só o som tocaria. Com
     * SINGLE_TOP, o Android só traz de volta a tela que já estava aberta, com o player como ficou.
     */
    private fun bringToFront(pkg: String) {
        if (!Settings.canDrawOverlays(app) || MenuService.instance?.isFront(pkg) == true) return
        val pm = app.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return
        try {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (e: ActivityNotFoundException) {
            // o play segue mesmo assim
        }
    }

    /** Pedido pelo celular: abre o instalador na TV, onde a pessoa confirma. */
    private fun update(peer: LanServer.Peer) {
        val key = when {
            // Fora da tela, o Android só deixa abrir alguma coisa com essa permissão
            !MainActivity.visible && !Settings.canDrawOverlays(app) -> "needOverlay"
            Updater.install(app) -> "updateOnTv"
            else -> "updateFailed"
        }
        peer.send(JSONObject().put("t", "toast").put("key", key))
    }

    private fun sendOptions(peer: LanServer.Peer) =
        peer.send(JSONObject().put("t", "popts").put("data", watcher.options()))

    /** A página é a do PC (pc/web), com a versão e o aparelho preenchidos aqui. */
    private fun page(name: String): ByteArray? = try {
        val b = app.assets.open(name).use { it.readBytes() }
        if (name == "app.js" || name == "index.html") {
            String(b).replace("__VERSION__", BuildConfig.VERSION_NAME).replace("__DEVICE__", "tv").toByteArray()
        } else {
            b
        }
    } catch (e: IOException) {
        null
    }

    // ---- Pareamento ----

    private fun prefs(c: Context) = c.getSharedPreferences("pairing", Context.MODE_PRIVATE)

    @Synchronized
    fun key(c: Context): String =
        prefs(c).getString("key", null) ?: Pairing.newKey().also { prefs(c).edit().putString("key", it).apply() }

    /** "Trocar QR code": os celulares antigos param de funcionar. */
    @Synchronized
    fun changeKey(c: Context) {
        prefs(c).edit().putString("key", Pairing.newKey()).apply()
        server?.dropPeers()
    }

    // ---- Permissões ----

    fun listener(c: Context) = ComponentName(c, ListenerService::class.java)

    fun listenerEnabled(c: Context): Boolean {
        val on = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
        return on.split(':').any { ComponentName.unflattenFromString(it) == listener(c) }
    }

    /**
     * Ligado nas configurações mas sem conexão: acontece quando o processo morreu e a TV bloqueou o início
     * automático. Sem a conexão, a TV congela o app segundos depois de ele sair da tela. Pede a conexão de
     * novo e, se não vier, desliga e liga o componente, o que faz o Android refazê-la.
     */
    fun rebind(c: Context) {
        if (!listenerEnabled(c) || ListenerService.connected) return
        NotificationListenerService.requestRebind(listener(c))
        main.removeCallbacks(forceRebind)
        main.postDelayed(forceRebind, 1500)
    }

    private val forceRebind = Runnable {
        if (listenerEnabled(app) && !ListenerService.connected) {
            for (state in intArrayOf(
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            )) app.packageManager.setComponentEnabledSetting(listener(app), state, PackageManager.DONT_KILL_APP)
        }
    }
}
