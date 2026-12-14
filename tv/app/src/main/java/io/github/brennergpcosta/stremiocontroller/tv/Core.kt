package io.github.brennergpcosta.stremiocontroller.tv

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.concurrent.thread

/** Liga o servidor do celular ao Stremio da TV. Vive enquanto o processo viver. */
@SuppressLint("StaticFieldLeak") // só o contexto do aplicativo
object Core {
    const val PORT = 47800
    private val STREMIO = listOf("com.stremio.one", "com.stremio.onf")
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context
    private lateinit var watcher: StremioWatcher
    private lateinit var remote: Remote
    private lateinit var screen: TvScreen
    private val menus = Menus(
        connect = { MenuService.enabled(app).also { if (it) main.post { MenuService.rebind(app) } } },
        bringToFront = { main.post { bringToFront(it) } },
        setPlaying = { main.post { watcher.setPlaying(it) } },
        onReload = { main.post { watcher.afterReload(it) } },
        savedPlayer = { app.getSharedPreferences("stremio", Context.MODE_PRIVATE).getString("player", null) },
        savePlayer = { app.getSharedPreferences("stremio", Context.MODE_PRIVATE).edit().putString("player", it).apply() },
    )
    private var server: LanServer? = null

    val serverError get() = server?.error
    val stremioActive get() = server != null && watcher.active
    val stremioPlaying get() = server != null && watcher.playing

    /** Sempre na thread principal (serviço, tela ou aviso de início da TV). */
    fun start(context: Context) {
        if (server != null) return
        app = context.applicationContext
        screen = TvScreen(app, main)
        watcher = StremioWatcher(app, listener(app), main, ::beforePlay) { push() }
        remote = Remote(app, { server?.broadcast(it) }, { main.post { push() } }, ::wakeToOpen)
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
            private var postponed = 0L

            override fun run() {
                MenuService.check(app)
                if (postponed == 0L || SystemClock.elapsedRealtime() - postponed > Revive.EVERY) {
                    postponed = SystemClock.elapsedRealtime()
                    Revive.postpone(app, listenerEnabled(app))
                }
                // Com um celular conectado, confere mais vezes: é nele que o aviso aparece
                Updater.check(if (server?.hasPeers == true) 15 * 60_000L else Updater.EVERY)
                if (server?.hasPeers == true) {
                    tick()
                    remote.tick()
                }
                watchPicture()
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
                .put("player", watcher.player()?.also { if (playJob != null) it.put("paused", false) } ?: JSONObject.NULL)
                .put("waking", playJob != null || opening > 0)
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
            "close" -> leaveStremio(peer)
            "perm" -> openPermission(peer, c.text("what"))
            "menu", "menuPick" -> {
                watcher.refresh()
                watcher.player() // atualiza qual é o vídeo
                menus.command(c, watcher.pkg, watcher.media, watcher.reloading, watcher.now) { peer.send(it) }
            }
            "toggle", "skip", "seek", "volume", "pset" -> {
                if (c.optString("c") == "toggle" && playJob != null) { // desistiu antes de a TV tocar
                    endPlay()
                    watcher.setPlaying(false)
                    return
                }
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

    // ---- Acordar a TV ----

    /** O play que espera a tela acender, e quantos vídeos esperam por ela para abrir. */
    private var playJob: Any? = null
    private var opening = 0

    private fun endPlay() {
        playJob = null
        push()
    }

    private fun toastAll(key: String) = server?.broadcast(JSONObject().put("t", "toast").put("key", key))

    private fun beforePlay(pkg: String): Boolean {
        if (!screen.off) {
            if (bringToFront(pkg)) pictureDoubt = true
            return false
        }
        if (!Settings.canDrawOverlays(app)) { // sem ela, o Android não deixa acender a TV daqui
            toastAll("needOverlay")
            return true
        }
        val job = Any()
        playJob = job
        push()
        thread(name = "wake", isDaemon = true) {
            val on = screen.wake()
            main.post {
                if (playJob !== job) return@post
                if (on) playAwake(job, pkg) else {
                    endPlay()
                    toastAll("wakeFailed")
                }
            }
        }
        return true
    }

    /**
     * Com a tela recém-acesa, a TV pode mostrar antes a tela inicial, e o player do Stremio ainda está voltando
     * e perde o play: confere e repete até ele tocar.
     */
    private fun playAwake(job: Any, pkg: String) {
        var tries = 0
        var good = 0
        object : Runnable {
            override fun run() {
                if (playJob !== job) return
                watcher.refresh()
                good = if (watcher.playing) good + 1 else 0
                if (good >= 2) return endPlay()
                if (++tries > 12) return endPlay()
                // Sem a Acessibilidade não dá para saber o que está na tela: traz o Stremio uma vez só
                if (tries == 1 || MenuService.instance != null) bringToFront(pkg)
                watcher.setPlaying(true)
                main.postDelayed(this, 1000)
            }
        }.run()
    }

    // ---- Vídeo sem imagem ----

    /** O Stremio saiu da tela, ou a TV apagou, desde a última vez que a imagem foi conferida. */
    private var pictureDoubt = true
    private var pictureJob: Any? = null
    /** Quando o vídeo foi recarregado, até a imagem aparecer. */
    private var pictureFixed = 0L

    /** O Stremio apareceu na tela. Na thread principal. */
    fun stremioShown() { pictureDoubt = true }

    /**
     * Depois de sair da tela (ou de a TV apagar), o Stremio pode voltar a tocar só o som. No primeiro play depois
     * disso, venha do celular ou do controle remoto, confere a imagem e, se não veio, recarrega o vídeo. Só com a
     * Acessibilidade ligada, do Android 11 em diante. A cada segundo.
     */
    private fun watchPicture() {
        if (screen.off) pictureDoubt = true
        val service = MenuService.instance
        if (service == null) { // a olhada que estava no meio não responde mais
            pictureJob = null
            return
        }
        if (!pictureDoubt || pictureJob != null || playJob != null || opening > 0 || screen.off) return
        watcher.refresh()
        val pkg = watcher.pkg ?: return
        if (watcher.playing && !watcher.reloading && !menus.working && service.isFront(pkg)) checkPicture(service, pkg)
    }

    private fun checkPicture(service: MenuService, pkg: String) {
        val check = PictureCheck()
        pictureJob = check
        fun look(): Unit = service.lit(pkg) { lit ->
            main.postDelayed({
                watcher.refresh()
                if (!watcher.playing || watcher.pkg != pkg || screen.off || menus.working) { // confere no próximo play
                    pictureJob = null
                    return@postDelayed
                }
                when (check.look(lit)) {
                    PictureCheck.Result.PICTURE -> {
                        pictureJob = null
                        pictureDoubt = false
                        pictureFixed = 0
                    }
                    PictureCheck.Result.LOOKING -> look()
                    PictureCheck.Result.BLACK -> {
                        pictureJob = null
                        pictureDoubt = false
                        fixPicture(pkg)
                    }
                }
            }, PictureCheck.EVERY)
        }
        look()
    }

    private fun fixPicture(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        // Recarregou há pouco e não adiantou: não fica tentando sem parar
        if (pictureFixed != 0L && now - pictureFixed < 2 * 60_000L) {
            toastAll("pictureFailed")
            return
        }
        pictureFixed = now
        toastAll("pictureFix")
        menus.reloadPicture(pkg, watcher.now) { ok ->
            if (ok) main.post { pictureDoubt = true } // confere se adiantou
            else toastAll("pictureFailed")
        }
    }

    /** Antes de abrir um vídeo, fora da thread principal. Devolve false se a TV não acendeu. */
    private fun wakeToOpen(): Boolean {
        if (!screen.off) return true
        main.post { playJob = null; opening++; push() }
        return screen.wake().also { main.post { opening--; push() } }
    }

    /**
     * Play com o Stremio fora da tela (na tela inicial da TV, por exemplo): sem isto, só o som tocaria. Com
     * SINGLE_TOP, o Android só traz de volta a tela que já estava aberta, com o player como ficou. Devolve false se
     * ele já estava na tela ou não deu para trazer.
     */
    private fun bringToFront(pkg: String): Boolean {
        if (!Settings.canDrawOverlays(app) || MenuService.instance?.isFront(pkg) == true) return false
        val pm = app.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return false
        return try {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            true
        } catch (e: ActivityNotFoundException) { // o play segue mesmo assim
            false
        }
    }

    // ---- Sair do Stremio ----

    /**
     * Para o vídeo e vai para a tela inicial da TV. Encerrar o Stremio daqui não dá: o Android recusa quando um
     * app pede para encerrar outro (do 14 em diante e, com os consertos de segurança, também em TVs com o 12).
     */
    private fun leaveStremio(peer: LanServer.Peer) {
        if (!Settings.canDrawOverlays(app)) { // sem ela, o Android não deixa ir para a tela inicial daqui
            peer.send(JSONObject().put("t", "toast").put("key", "needOverlay"))
            return
        }
        if (playJob != null) endPlay()
        watcher.stop()
        val home = try {
            app.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
        var tries = 0
        main.postDelayed(object : Runnable {
            override fun run() {
                // Sem a Acessibilidade não dá para saber o que está na tela: vale o pedido ter sido aceito
                val out = MenuService.instance?.let { s -> STREMIO.none(s::isFront) } ?: home
                if (!out && ++tries < 10) {
                    main.postDelayed(this, 300)
                    return
                }
                peer.send(JSONObject().put("t", "closed").put("ok", out))
                push()
            }
        }, 500)
    }

    /** Fora da tela, o Android só deixa abrir alguma coisa com a permissão de sobrepor ou com a Acessibilidade. */
    private val canOpen get() = MainActivity.visible || Settings.canDrawOverlays(app) || MenuService.instance != null

    /** Pedido pelo celular: abre na TV a tela de configurações da permissão que falta. */
    private fun openPermission(peer: LanServer.Peer, id: String) {
        val p = Permission.of(id) ?: return
        fun answer(key: String) = peer.send(JSONObject().put("t", "toast").put("key", key))
        if (!canOpen) return answer("permManual")
        fun open() = answer(if (p.open(app)) "permOnTv" else "permManual")
        if (!screen.off) return open()
        thread(name = "wake", isDaemon = true) {
            val on = screen.wake()
            main.post { if (on) open() else answer("wakeFailed") }
        }
    }

    /** Pedido pelo celular: abre o instalador na TV, onde a pessoa confirma. */
    private fun update(peer: LanServer.Peer) {
        val key = when {
            !canOpen -> "needOverlay"
            Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls() -> "needInstall"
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
