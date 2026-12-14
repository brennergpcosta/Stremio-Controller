package io.github.brennergpcosta.stremiocontroller.tv

import kotlin.math.abs

/**
 * Posição do vídeo em ms. Pausado, o Stremio só informa a posição nova depois de voltar a tocar:
 * até lá (ou até ele confirmar o pulo) vale a posição que o celular pediu.
 */
class PositionTracker {
    private var target = -1L
    private var at = 0L
    private var wasPlaying = false

    fun seek(to: Long, now: Long) {
        target = to
        at = now
    }

    fun clear() {
        target = -1
    }

    /** pos e updated: a última posição que o Stremio informou e quando (mesmo relógio de now). */
    fun position(playing: Boolean, pos: Long, updated: Long, speed: Float, duration: Long, now: Long): Long {
        if (playing && !wasPlaying && target >= 0) at = now // voltou a tocar: conta a partir daqui
        wasPlaying = playing
        val live = if (playing) pos + ((now - updated).coerceAtLeast(0) * speed).toLong() else pos
        if (target >= 0) {
            val wanted = if (playing) target + ((now - at) * speed).toLong() else target
            val confirmed = updated > at && abs(live - wanted) < 3000
            if (confirmed || playing && now - at > 6000) target = -1 else return clamp(wanted, duration)
        }
        return clamp(live, duration)
    }

    private fun clamp(v: Long, duration: Long) =
        if (duration > 0) v.coerceIn(0, duration) else v.coerceAtLeast(0)
}
