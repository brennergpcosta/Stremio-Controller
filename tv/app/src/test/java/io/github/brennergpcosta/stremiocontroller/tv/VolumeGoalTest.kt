package io.github.brennergpcosta.stremiocontroller.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VolumeGoalTest {
    private val goal = VolumeGoal()

    /** Soundbar: a TV mostra o valor pedido, e no tick seguinte o de verdade (só 1 ponto a mais). */
    private class Soundbar(var real: Int, val stuck: Boolean = false) {
        var shown = real
        private var pending = false

        fun tick(goal: VolumeGoal) {
            if (pending) { shown = real; pending = false }
            goal.next(shown)?.let {
                if (!stuck) real += if (it > real) 1 else if (it < real) -1 else 0
                shown = it
                pending = true
            }
        }
    }

    private fun run(bar: Soundbar): Int {
        var ticks = 0
        while (goal.target != null) {
            bar.tick(goal)
            check(++ticks < 300) { "não termina" }
        }
        return ticks
    }

    @Test fun soundbarChegaNoValorPedido() {
        val bar = Soundbar(4)
        goal.aim(12, 4)
        run(bar)
        assertEquals(12, bar.real)
        goal.aim(0, 12)
        run(bar)
        assertEquals(0, bar.real)
    }

    @Test fun valeOUltimoPedido() {
        val bar = Soundbar(2)
        goal.aim(30, 2)
        repeat(4) { bar.tick(goal) }
        goal.aim(0, bar.shown)
        run(bar)
        assertEquals(0, bar.real)
    }

    @Test fun tvComumVaiDireto() {
        var volume = 10
        goal.aim(25, volume)
        goal.next(volume)?.let { volume = it }
        assertEquals(25, volume)
        goal.aim(3, volume) // arrastando: novo pedido antes de confirmar o anterior
        goal.next(volume)?.let { volume = it }
        assertEquals(3, volume)
        repeat(3) { assertNull(goal.next(volume)) }
        assertNull(goal.target)
    }

    @Test fun desisteSeOAparelhoNaoResponde() {
        val bar = Soundbar(5, stuck = true)
        goal.aim(9, 5)
        run(bar)
        assertEquals(5, bar.real)
    }
}
