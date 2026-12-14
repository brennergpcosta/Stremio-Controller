package io.github.brennergpcosta.stremiocontroller.tv

/**
 * Decide se o vídeo voltou sem imagem, por várias olhadas na tela seguidas. Uma só não basta: o vídeo pode estar
 * numa cena escura, e os controles do player ficam por cima da tela preta por alguns segundos.
 */
class PictureCheck {
    enum class Result { LOOKING, PICTURE, BLACK }

    private var black = 0
    private var bright = 0
    private var looks = 0

    /** lit: quanto da tela está aceso, de 0 a 1; null se não deu para olhar. */
    fun look(lit: Float?): Result {
        looks++
        when {
            lit == null -> Unit
            lit > PICTURE -> { // duas vezes: a primeira pode ser a tela de carregamento
                black = 0
                if (++bright >= 2) return Result.PICTURE
            }
            lit < DARK -> {
                bright = 0
                if (++black >= TIMES) return Result.BLACK
            }
            else -> {
                black = 0
                bright = 0
            }
        }
        return if (looks >= MAX) Result.PICTURE else Result.LOOKING // na dúvida, não mexe no vídeo
    }

    companion object {
        private const val PICTURE = 0.15f
        private const val DARK = 0.002f
        private const val TIMES = 4
        private const val MAX = 14
        const val EVERY = 1200L // o Android não deixa olhar mais de uma vez por segundo

        /** Quanto da imagem está aceso: os pixels que não são pretos. */
        fun lit(pixels: IntArray) = if (pixels.isEmpty()) 0f else pixels.count { p ->
            maxOf(p shr 16 and 255, p shr 8 and 255, p and 255) > 16
        } / pixels.size.toFloat()
    }
}
