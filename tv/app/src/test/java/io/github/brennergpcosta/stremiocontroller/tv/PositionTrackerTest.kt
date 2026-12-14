package io.github.brennergpcosta.stremiocontroller.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class PositionTrackerTest {
    private val t = PositionTracker()

    @Test fun tocandoAvancaComAVelocidade() {
        assertEquals(13_000, t.position(true, 10_000, 1_000, 1.5f, 60_000, 3_000))
        assertEquals(60_000, t.position(true, 59_000, 0, 1f, 60_000, 9_000))
    }

    @Test fun pausadoMostraOPuloPedido() {
        assertEquals(5_000, t.position(false, 5_000, 0, 1f, 600_000, 100))
        t.seek(300_000, 200)
        // O Stremio continua informando a posição antiga enquanto está pausado
        assertEquals(300_000, t.position(false, 5_000, 0, 1f, 600_000, 20_000))
        // Volta a tocar: a posição antiga ainda aparece por um instante e não pode valer
        assertEquals(300_000, t.position(true, 5_000, 20_000, 1f, 600_000, 20_100))
        assertEquals(301_000, t.position(true, 5_000, 20_000, 1f, 600_000, 21_100))
        // Confirmado: vale de novo a do Stremio
        assertEquals(302_500, t.position(true, 301_500, 21_200, 1f, 600_000, 22_200))
        assertEquals(303_500, t.position(true, 301_500, 21_200, 1f, 600_000, 23_200))
    }

    @Test fun puloQueNaoAconteceuPerdeAValidade() {
        t.position(true, 10_000, 0, 1f, 600_000, 0)
        t.seek(400_000, 0)
        assertEquals(402_000, t.position(true, 10_000, 1, 1f, 600_000, 2_000))
        assertEquals(17_000, t.position(true, 10_000, 0, 1f, 600_000, 7_000))
    }
}
