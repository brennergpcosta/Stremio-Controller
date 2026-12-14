package io.github.brennergpcosta.stremiocontroller.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** As medidas são as do Stremio 1.14 numa TV de 1920x1080. */
class MenuScreenTest {
    private fun button(left: Int) = ScreenItem(emptyList(), left, 940, left + 96, 1036)
    private fun row(left: Int, top: Int, vararg texts: String) = ScreenItem(texts.toList(), left, top, left + 365, top + 84)
    private val bar = listOf(44, 158, 306, 420, 534, 648, 796).map(::button)

    private val audio = listOf(row(524, 494, "English"), row(909, 494, "Faixa 1", "AAC"), row(909, 578, "Faixa 2", "AAC"))
    private val player = listOf("Exo", "VLC", "MPV", "External").mapIndexed { i, n -> row(764, 410 + i * 84, n) }
    private val subs = listOf(
        row(332, 368, "Disabled"), row(332, 452, "English"), row(717, 368, "English", "VTT"),
        row(1223, 368, "Delay", "0.0s"), row(1223, 452, "Size", "100%"), row(1223, 536, "Vertical Offset", "5%"),
    )

    @Test fun achaOsBotoesPeloDesenho() {
        val b = MenuScreen.buttons(bar.shuffled(), 1920, 1080)!!
        assertEquals(306, b[StremioMenu.SUBS]!!.left)
        assertEquals(420, b[StremioMenu.AUDIO]!!.left)
        assertEquals(796, b[StremioMenu.PLAYER]!!.left)
    }

    @Test fun desenhoDiferenteNaoServe() {
        assertNull(MenuScreen.buttons(emptyList(), 1920, 1080))
        assertNull(MenuScreen.buttons(bar.dropLast(1), 1920, 1080))
        assertNull(MenuScreen.buttons(bar - bar[3], 1920, 1080))
        assertNull(MenuScreen.buttons(bar + button(910) + button(1024), 1920, 1080))
        // Os botões do lado da tela inicial do Stremio não são a barra do player
        assertNull(MenuScreen.buttons((0..6).map { ScreenItem(emptyList(), 37, 162 + it * 110, 133, 258 + it * 110) }, 1920, 1080))
    }

    @Test fun semLegendaOBotaoDelaSome() {
        val b = MenuScreen.buttons(listOf(44, 158, 306, 420, 534, 682).map(::button), 1920, 1080)!!
        assertNull(b[StremioMenu.SUBS])
        assertEquals(listOf(306, 682), listOf(StremioMenu.AUDIO, StremioMenu.PLAYER).map { b[it]!!.left })
    }

    @Test fun emSeriesABarraTemProximoEEpisodios() {
        val b = MenuScreen.buttons(listOf(44, 158, 272, 420, 534, 648, 762, 910, 1024).map(::button), 1920, 1080)!!
        assertEquals(listOf(420, 534, 910), listOf(StremioMenu.SUBS, StremioMenu.AUDIO, StremioMenu.PLAYER).map { b[it]!!.left })
    }

    @Test fun reconheceCadaMenu() {
        fun fits(items: List<ScreenItem>) = StremioMenu.entries.filter { MenuScreen.isMenu(it, MenuScreen.columns(items)!!) }
        fun column(left: Int, vararg names: String) = names.mapIndexed { i, n -> ScreenItem(n.split('|'), left, 368 + i * 84, left + 365, 452 + i * 84) }
        assertEquals(listOf(StremioMenu.PLAYER), fits(player))
        assertEquals(listOf(StremioMenu.SUBS), fits(subs))
        assertEquals(listOf(StremioMenu.SUBS, StremioMenu.AUDIO), fits(audio))
        // MPV: o áudio tem o atraso ao lado
        assertEquals(listOf(StremioMenu.AUDIO), fits(column(332, "English") + column(717, "A", "B") + column(1223, "Audio delay|0.0s")))
        // Legenda desligada, ou o áudio no VLC: uma coluna só
        assertEquals(listOf(StremioMenu.SUBS, StremioMenu.AUDIO), fits(column(332, "Disabled", "English")))
        // Velocidade
        assertEquals(emptyList<StremioMenu>(), fits(column(332, "0.75x", "1.0x", "1.25x")))
        assertNull(MenuScreen.columns(bar))
    }

    @Test fun separaAjustesDaLegenda() {
        val c = MenuScreen.columns(subs)!!
        assertEquals(listOf(listOf("Disabled", "English"), listOf("English")), MenuScreen.choices(c).map { col -> col.map { it.name } })
    }

    @Test fun juntaPaginasDaLista() {
        assertEquals(listOf("a", "b", "c", "d"), MenuScreen.merge(listOf("a", "b", "c"), listOf("b", "c", "d")))
        assertEquals(listOf("a", "b"), MenuScreen.merge(listOf("a", "b"), listOf("a", "b")))
        assertNull(MenuScreen.merge(listOf("a", "b"), listOf("x", "y")))
        assertFalse(MenuScreen.merge(listOf("a", "a"), listOf("a", "b")) == null)
    }
}
