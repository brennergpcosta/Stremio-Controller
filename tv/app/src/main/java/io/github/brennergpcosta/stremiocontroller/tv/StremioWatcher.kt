package io.github.brennergpcosta.stremiocontroller.tv

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * O que o Stremio da TV está tocando, pela sessão de mídia dele (precisa do "Acesso a notificações").
 * Tudo aqui roda na thread principal, menos posterBytes.
 */
class StremioWatcher(
    context: Context,
    private val component: ComponentName,
    private val main: Handler,
    /** Antes do play. Devolve true se quem vai mandar tocar é quem recebe (a tela está apagada). */
    private val onPlay: (String) -> Boolean,
    private val onChange: () -> Unit,
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val tracker = PositionTracker()
    private val volumeGoal = VolumeGoal()
    private var controller: MediaController? = null
    private var speed = 1f
    private var mediaKey = ""
    private var posterId = ""
    @Volatile private var posterFile: Pair<String, ByteArray>? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = onChange()
        override fun onMetadataChanged(metadata: MediaMetadata?) = onChange()
        override fun onSessionDestroyed() = onChange()
    }

    val playing get() = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
    val active get() = controller != null
    val pkg get() = controller?.packageName

    /** Muda quando começa outro vídeo. */
    val media get() = mediaKey

    /** Procura a sessão do Stremio: a que está tocando, senão a do Stremio da loja, senão a de outra versão dele. */
    fun refresh() {
        val all = try {
            manager.getActiveSessions(component).filter { it.packageName.startsWith(PACKAGE_PREFIX) && alive(it) }
        } catch (e: SecurityException) {
            emptyList() // sem a permissão
        }
        val best = all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: all.firstOrNull { it.packageName == OFFICIAL } ?: all.firstOrNull()
        if (best?.sessionToken == controller?.sessionToken) return
        controller?.unregisterCallback(callback)
        controller = best
        best?.registerCallback(callback, main)
        tracker.clear()
        volumeGoal.clear()
        speed = 1f
    }

    private fun alive(c: MediaController) = when (c.playbackState?.state) {
        null, PlaybackState.STATE_NONE, PlaybackState.STATE_STOPPED, PlaybackState.STATE_ERROR -> false
        else -> true
    }

    private fun position(c: MediaController): Long {
        val s = c.playbackState ?: return 0
        if (s.playbackSpeed > 0) speed = s.playbackSpeed
        return tracker.position(
            s.state == PlaybackState.STATE_PLAYING, s.position, s.lastPositionUpdateTime, speed,
            duration(c), SystemClock.elapsedRealtime(),
        )
    }

    private fun duration(c: MediaController) =
        c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0) ?: 0

    /** Mesmo formato do estado do player do PC, mais o volume máximo da TV. */
    fun player(): JSONObject? {
        val c = controller ?: return null
        val md = c.metadata
        val title = text(md, MediaMetadata.METADATA_KEY_TITLE)
            .ifEmpty { text(md, MediaMetadata.METADATA_KEY_DISPLAY_TITLE) }
        val artist = text(md, MediaMetadata.METADATA_KEY_ARTIST)
        val key = "$title|$artist|${duration(c)}"
        if (key != mediaKey) { // outro vídeo
            mediaKey = key
            tracker.clear()
            posterId = ""
            posterFile = null
        }
        val state = c.playbackState?.state
        val volume = c.playbackInfo?.takeIf { it.volumeControl != 0 && it.maxVolume > 0 } // 0: volume fixo
        return JSONObject()
            .put("title", listOf(title, artist).filter { it.isNotEmpty() }.joinToString(" · "))
            .put("poster", poster(md))
            .put("time", position(c) / 1000.0)
            .put("duration", duration(c) / 1000.0)
            .put("paused", state != PlaybackState.STATE_PLAYING && state != PlaybackState.STATE_BUFFERING)
            .put("volume", volume?.let { volumeGoal.target ?: it.currentVolume } ?: JSONObject.NULL)
            .put("volNow", volume?.currentVolume ?: JSONObject.NULL) // enquanto não chega no pedido
            .put("volMax", volume?.maxVolume ?: 100)
            .put("fs", false)
    }

    /** As opções do player que a TV aceita: por enquanto, só a velocidade. */
    fun options(): Any = if (controller == null) JSONObject.NULL else JSONObject()
        .put("subs", JSONArray()).put("subSel", -1)
        .put("audio", JSONArray()).put("audioSel", -1)
        .put("speed", speed.toDouble())
        .put("scale", "").put("next", JSONObject.NULL)
        .put("can", JSONObject().put("speed", Build.VERSION.SDK_INT >= 29))

    /** Comando do celular. Devolve false se não há nada tocando. */
    fun command(c: JSONObject): Boolean {
        stopReload() // quem manda agora é a pessoa
        refresh()
        val m = controller ?: return false
        val t = m.transportControls
        when (c.optString("c")) {
            "toggle" -> if (m.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause()
            else if (!onPlay(m.packageName)) t.play()
            "skip" -> seek(m, position(m) + (number(c, "by") * 1000).toLong())
            "seek" -> seek(m, (number(c, "time") * 1000).toLong())
            "volume" -> m.playbackInfo?.let {
                val running = volumeGoal.target != null
                volumeGoal.aim(number(c, "level").toInt().coerceIn(0, it.maxVolume), it.currentVolume)
                if (!running) volumeTick.run()
            }
            "pset" -> if (c.optString("what") == "speed" && Build.VERSION.SDK_INT >= 29) {
                t.setPlaybackSpeed(number(c, "value").toFloat().coerceIn(0.1f, 4f))
            }
        }
        return true
    }

    private val volumeTick = object : Runnable {
        override fun run() {
            main.removeCallbacks(this)
            val m = controller ?: return
            val current = m.playbackInfo?.currentVolume ?: return
            // Sem FLAG_SHOW_UI: nada aparece na tela da TV
            volumeGoal.next(current)?.let { m.setVolumeTo(it, 0) }
            onChange()
            if (volumeGoal.target != null) main.postDelayed(this, VolumeGoal.TICK)
        }
    }

    private fun seek(m: MediaController, to: Long) {
        val end = duration(m)
        val target = if (end > 0) to.coerceIn(0, end) else to.coerceAtLeast(0)
        tracker.seek(target, SystemClock.elapsedRealtime())
        m.transportControls.seekTo(target)
    }

    /** Como o vídeo está agora, e a volta a isso depois que o player do Stremio troca. */
    val now get() = Menus.Before(controller?.let { position(it) / 1000.0 } ?: 0.0, speed, playing)

    private var reload: Runnable? = null
    val reloading get() = reload != null

    /**
     * Trocar o player recarrega o vídeo, às vezes do começo e em 1x: devolve ao ponto, à velocidade e à pausa de
     * antes. O player perde os pedidos que chegam antes de ele carregar, por isso confere e repete. MPV e VLC só
     * contam a posição nova ao pausar ou voltar a tocar, por isso o pulo é feito com o vídeo pausado.
     */
    fun afterReload(b: Menus.Before) {
        stopReload()
        val old = controller?.sessionToken
        var tries = 0
        val step = object : Runnable {
            override fun run() {
                if (++tries > 20) return stopReload()
                main.postDelayed(this, 1800)
                refresh()
                val m = controller ?: return
                val s = m.playbackState ?: return
                val on = s.state == PlaybackState.STATE_PLAYING
                if (!on && s.state != PlaybackState.STATE_PAUSED || duration(m) <= 0) return
                val passed = if (on) (SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed else 0f
                when {
                    b.time - (s.position + passed) / 1000 > 8 -> if (tries % 2 == 0) { // com folga: pausar atrasa o carregamento
                        m.transportControls.pause()
                        seek(m, (b.time * 1000).toLong())
                        main.postDelayed({ m.transportControls.play() }, 300)
                    }
                    m.sessionToken == old && tries < 3 -> Unit // pode ser ainda o vídeo de antes da troca
                    b.speed != 1f && s.playbackSpeed > 0 && s.playbackSpeed != b.speed && Build.VERSION.SDK_INT >= 29 ->
                        m.transportControls.setPlaybackSpeed(b.speed)
                    else -> { setPlaying(b.playing); stopReload(); onChange() }
                }
            }
        }
        reload = step
        main.postDelayed(step, 1500)
    }

    private fun stopReload() {
        reload?.let(main::removeCallbacks)
        reload = null
    }

    /** Para de vez: nada do que estava em andamento manda tocar depois. */
    fun stop() {
        stopReload()
        setPlaying(false)
    }

    fun setPlaying(on: Boolean) {
        refresh()
        val m = controller ?: return
        if (playing != on) if (on) m.transportControls.play() else m.transportControls.pause()
        onChange()
    }

    private fun number(c: JSONObject, key: String) = c.optDouble(key, 0.0).takeIf { it.isFinite() } ?: 0.0

    private fun text(md: MediaMetadata?, key: String) =
        try { md?.getText(key)?.toString()?.trim().orEmpty() } catch (e: RuntimeException) { "" }

    /** Capa: o endereço, se o Stremio informa um; senão a imagem da sessão, servida com um nome aleatório. */
    private fun poster(md: MediaMetadata?): String {
        for (k in URI_KEYS) text(md, k).let { if (it.startsWith("https://")) return it }
        if (posterId.isEmpty()) {
            val bitmap = BITMAP_KEYS.firstNotNullOfOrNull { md?.getBitmap(it) } ?: return ""
            val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            posterId = Pairing.nonce()
            posterFile = posterId to jpeg.toByteArray()
        }
        return "/poster/$posterId"
    }

    fun posterBytes(id: String) = posterFile?.takeIf { it.first == id }?.second

    companion object {
        private const val PACKAGE_PREFIX = "com.stremio."
        private const val OFFICIAL = "com.stremio.one"
        private val URI_KEYS = listOf(
            MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
        )
        private val BITMAP_KEYS = listOf(
            MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON,
        )
    }
}
