package io.github.brennergpcosta.stremiocontroller.tv

import io.github.brennergpcosta.stremiocontroller.tv.PictureCheck.Result.BLACK
import io.github.brennergpcosta.stremiocontroller.tv.PictureCheck.Result.LOOKING
import io.github.brennergpcosta.stremiocontroller.tv.PictureCheck.Result.PICTURE
import org.junit.Assert.assertEquals
import org.junit.Test

class PictureCheckTest {
    private fun run(vararg lit: Float?) = PictureCheck().let { c -> lit.map(c::look) }

    @Test fun telaPretaSoDepoisDeVariasOlhadas() =
        assertEquals(listOf(LOOKING, LOOKING, LOOKING, BLACK), run(0f, 0f, 0f, 0f))

    @Test fun controlesPorCimaDaTelaPretaNaoContamComoImagem() =
        assertEquals(listOf(LOOKING, LOOKING, LOOKING, LOOKING, LOOKING, BLACK), run(0.04f, 0.04f, 0f, 0f, 0f, 0f))

    @Test fun imagemEncerraNaSegundaOlhada() = assertEquals(listOf(LOOKING, LOOKING, PICTURE), run(0f, 0.6f, 0.6f))

    @Test fun telaDeCarregamentoNaoContaComoImagem() =
        assertEquals(listOf(LOOKING, LOOKING, LOOKING, LOOKING, BLACK), run(0.6f, 0f, 0f, 0f, 0f))

    @Test fun cenaEscuraNaoRecarregaOVideo() {
        val c = PictureCheck()
        val all = (1..20).map { c.look(if (it % 3 == 0) 0.01f else 0f) }
        assertEquals(false, BLACK in all)
        assertEquals(PICTURE, all[13])
    }

    @Test fun semConseguirOlharNaoMexe() {
        val c = PictureCheck()
        assertEquals(PICTURE, (1..14).map { c.look(null) }.last())
    }

    @Test fun medeOsPixelsAcesos() {
        val black = 0xff000000.toInt()
        val almost = 0xff0a0a0a.toInt() // o preto do vídeo nem sempre é zero
        assertEquals(0f, PictureCheck.lit(intArrayOf(black, almost)), 0f)
        assertEquals(0.5f, PictureCheck.lit(intArrayOf(black, 0xff400000.toInt())), 0f)
    }
}
