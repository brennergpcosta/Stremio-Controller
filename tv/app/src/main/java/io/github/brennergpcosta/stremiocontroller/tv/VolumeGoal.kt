package io.github.brennergpcosta.stremiocontroller.tv

import kotlin.math.abs

/**
 * Leva o volume até o valor pedido no celular. Com soundbar ou receiver no HDMI (ARC), a TV não manda o
 * valor: cada comando vira um toque de volume, que muda 1 ponto, e o volume de verdade chega depois.
 * Então confere e repete até chegar, sempre atrás do último pedido.
 */
class VolumeGoal {
    /** Valor pedido que ainda não foi alcançado. */
    var target: Int? = null
        private set
    private var stepByStep = false
    private var lastSet: Int? = null
    private var reached = 0
    private var attempts = 0

    fun aim(level: Int, current: Int) {
        target = level
        reached = 0
        attempts = abs(level - current) * 2 + 12
    }

    fun clear() {
        target = null
        lastSet = null
    }

    /** Chamado a cada TICK enquanto houver target: o volume a pôr agora, ou null se é só esperar. */
    fun next(current: Int): Int? {
        val goal = target ?: return null
        if (lastSet != null && lastSet != current) stepByStep = true
        if (current == goal) {
            // Espera confirmar: a TV mostra o valor pedido por um instante, antes de o aparelho responder
            if (++reached > 2) clear()
            return null
        }
        reached = 0
        if (attempts-- <= 0) { // o aparelho não chega lá: fica o volume de verdade
            clear()
            return null
        }
        return (if (stepByStep) current + (if (goal > current) 1 else -1) else goal).also { lastSet = it }
    }

    companion object {
        const val TICK = 300L
    }
}
