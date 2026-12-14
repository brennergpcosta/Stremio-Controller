package io.github.brennergpcosta.stremiocontroller.tv

/** Algo que dá para apertar na tela do Stremio: os textos dentro dele e onde está, em pixels. */
class ScreenItem(val texts: List<String>, val left: Int, val top: Int, val right: Int, val bottom: Int, val click: () -> Boolean = { false }) {
    val name get() = texts.firstOrNull().orEmpty()
    val extra get() = texts.drop(1).joinToString(" · ")
}

/** Os menus do player que o celular usa. */
enum class StremioMenu(val id: String) {
    SUBS("subs"), AUDIO("audio"), PLAYER("player");

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } }
}

/**
 * Entende a tela do player do Stremio da TV pelo desenho dela, porque os botões não têm nome. Na dúvida,
 * devolve null: melhor o celular avisar do que apertar o botão errado.
 */
object MenuScreen {
    /**
     * Botões da barra de baixo, separados em grupos por um risco: [tocar, do começo] [legendas, áudio,
     * velocidade, tela] [player]. Em séries, o primeiro grupo tem também o próximo e o último, os episódios.
     * Sem legenda no vídeo, o botão dela some. Só aceita esses desenhos.
     */
    fun buttons(items: List<ScreenItem>, width: Int, height: Int): Map<StremioMenu, ScreenItem>? {
        val bar = items.filter { i ->
            val w = i.right - i.left
            val h = i.bottom - i.top
            i.texts.isEmpty() && i.top > height * 3 / 4 && w > 0 && w < width / 8 && w * 10 in h * 8..h * 12
        }.sortedBy { it.left }
        if (bar.size < 3 || bar.any { it.top != bar[0].top }) return null
        val size = bar[0].right - bar[0].left
        val groups = mutableListOf(mutableListOf(bar[0]))
        for ((a, b) in bar.zipWithNext()) {
            if (b.left - a.right > size / 3) groups += mutableListOf(b) else groups.last() += b
        }
        if (groups.size != 3 || groups[0].size !in 2..3 || groups[1].size !in 3..4 || groups[2].size !in 1..2) return null
        val (subs, audio) = if (groups[1].size == 4) groups[1][0] to groups[1][1] else null to groups[1][0]
        return listOfNotNull(
            subs?.let { StremioMenu.SUBS to it }, StremioMenu.AUDIO to audio, StremioMenu.PLAYER to groups[2][0],
        ).toMap()
    }

    /** As colunas do menu aberto, ou null se não há menu na tela. */
    fun columns(items: List<ScreenItem>): List<List<ScreenItem>>? = items.filter { it.texts.isNotEmpty() }
        .groupBy { it.left }.toSortedMap().values.map { c -> c.sortedBy { it.top } }.takeIf { it.isNotEmpty() }

    private val VALUE = Regex("""[-+]?[\d.,]+ ?(s|%)""")
    private val SPEED = Regex("""\d+([.,]\d+)?x""")
    private fun adjusts(column: List<ScreenItem>) = column.isNotEmpty() && column.all { it.texts.size == 2 && VALUE.matches(it.texts[1]) }

    /**
     * Confere se o menu aberto pode ser o pedido, pelo que ele mostra. Áudio e legenda mudam com o player: o áudio
     * tem uma ou duas colunas (no MPV, também o atraso), e a legenda desligada não tem os ajustes.
     */
    fun isMenu(menu: StremioMenu, columns: List<List<ScreenItem>>): Boolean {
        val choices = choices(columns)
        if (choices.isEmpty() || choices.any { c -> c.any { SPEED.matches(it.name) } }) return false
        val player = columns.size == 1 && columns[0].map { it.name }.containsAll(listOf("Exo", "VLC"))
        val adjustments = columns.firstOrNull(::adjusts)?.size ?: 0
        return when (menu) {
            StremioMenu.PLAYER -> player
            StremioMenu.SUBS -> !player && adjustments != 1
            StremioMenu.AUDIO -> !player && adjustments <= 1
        }
    }

    /** As colunas de escolha: sem os ajustes da legenda (atraso, tamanho, posição). */
    fun choices(columns: List<List<ScreenItem>>) = columns.filterNot(::adjusts)

    /**
     * Junta o que apareceu depois de rolar uma lista comprida: a página nova repete o fim da anterior.
     * Devolve null se elas não se encaixam.
     */
    fun merge(list: List<String>, page: List<String>): List<String>? {
        for (n in minOf(list.size, page.size) downTo 1) {
            if (list.takeLast(n) == page.take(n)) return list + page.drop(n)
        }
        return null
    }
}
