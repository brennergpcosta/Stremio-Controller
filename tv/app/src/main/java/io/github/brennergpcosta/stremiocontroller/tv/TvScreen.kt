package io.github.brennergpcosta.stremiocontroller.tv

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display

/**
 * A tela da TV. "Desligada" no controle remoto, a TV fica em espera: os apps continuam rodando, mas o Stremio não
 * toca nada com a tela apagada. Quem acende é uma tela vazia nossa (WakeActivity): o outro jeito, um wake lock que
 * acende a tela, a TCL aceita e ignora.
 */
class TvScreen(private val app: Context, private val main: Handler) {
    private val power = app.getSystemService(PowerManager::class.java)
    private val displays = app.getSystemService(DisplayManager::class.java)

    val off get() = !power.isInteractive

    /**
     * Acende e espera a imagem aparecer. Fora da thread principal e com a permissão de sobrepor a outros apps.
     * Devolve false se a TV não acendeu.
     */
    fun wake(): Boolean {
        app.startActivity(
            Intent(app, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
        val end = SystemClock.elapsedRealtime() + WAIT
        while (off || displays.getDisplay(Display.DEFAULT_DISPLAY)?.state != Display.STATE_ON) {
            if (SystemClock.elapsedRealtime() > end) return false
            Thread.sleep(100)
        }
        Thread.sleep(SETTLE)
        main.post { WakeActivity.close() }
        return true
    }

    private companion object {
        const val WAIT = 8_000L
        const val SETTLE = 500L
    }
}
