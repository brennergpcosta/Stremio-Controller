package io.github.brennergpcosta.stremiocontroller.tv

import kotlin.math.abs

/**
 * Posição do vídeo em ms. O Stremio nem sempre conta logo onde o pulo foi parar: pausado, só conta depois de voltar
 * a tocar; com MPV ou VLC, só na próxima pausa. Até lá ele segue contando a partir do ponto antigo, e vale a posição
 * que o celular pediu. Só um desvio dessa contagem é notícia dele.
 */
class PositionTracker {
    private var target = -1L
    private var at = 0L
    private var wasPlaying = false
    private var news = false
    private var last = -1L // o que o Stremio informou por último, e quando
    private var lastAt = 0L

    fun seek(to: Long, now: Long) {
        target = to
        at = now
        news = false
    }

    fun clear() {
        target = -1
        last = -1
    }

    /** pos e updated: a última posição que o Stremio informou e quando (mesmo relógio de now). */
    fun position(playing: Boolean, pos: Long, updated: Long, speed: Float, duration: Long, now: Long): Long {
        val paused = wasPlaying && !playing
        if (playing && !wasPlaying && target >= 0) at = now // voltou a tocar: conta a partir daqui
        val live = if (playing) pos + ((now - updated).coerceAtLeast(0) * speed).toLong() else pos
        if (last >= 0) {
            val run = if (playing || wasPlaying) ((now - lastAt) * speed).toLong() else 0
            if (live !in last - SLACK..last + run + SLACK || playing && wasPlaying && live < last + run - SLACK) news = true
        }
        last = live
        lastAt = now
        wasPlaying = playing
        if (target >= 0) {
            val wanted = if (playing) target + ((now - at) * speed).toLong() else target
            val since = now - at
            when {
                abs(live - wanted) < 3000 -> target = -1 // confirmado
                paused && since > SLACK -> target = -1 // ao pausar, ele conta a certa
                news && (!playing || since > 6000) -> target = -1
                else -> return clamp(wanted, duration)
            }
        }
        return clamp(live, duration)
    }

    private fun clamp(v: Long, duration: Long) =
        if (duration > 0) v.coerceIn(0, duration) else v.coerceAtLeast(0)

    private companion object { const val SLACK = 1500L }
}
