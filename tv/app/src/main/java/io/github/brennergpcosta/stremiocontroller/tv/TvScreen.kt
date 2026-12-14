package io.github.brennergpcosta.stremiocontroller.tv

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display

/**
 * A tela da TV. "Desligada" no controle remoto, a TV fica em espera: os apps continuam rodando, mas o Stremio
 * não toca nada com a tela apagada. Os tipos de wake lock que acendem a tela são antigos, mas são o único jeito
 * de um app em segundo plano fazer isso sem abrir uma tela própria.
 */
@Suppress("DEPRECATION")
class TvScreen(context: Context) {
    private val power = context.getSystemService(PowerManager::class.java)
    private val displays = context.getSystemService(DisplayManager::class.java)
    private val lock = power.newWakeLock(
        PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
        "StremioControllerTV:play",
    ).apply { setReferenceCounted(false) }

    val off get() = !power.isInteractive

    /** Acende a tela (ou tira a proteção de tela). Com ela já acesa, não faz nada. */
    fun wake() = lock.acquire(HOLD)

    /** Acende e espera a imagem aparecer. Fora da thread principal. Devolve false se a TV não acendeu. */
    fun wakeAndWait(): Boolean {
        wake()
        val end = SystemClock.elapsedRealtime() + WAIT
        while (off || displays.getDisplay(Display.DEFAULT_DISPLAY)?.state != Display.STATE_ON) {
            if (SystemClock.elapsedRealtime() > end) return false
            Thread.sleep(100)
        }
        Thread.sleep(SETTLE)
        return true
    }

    private companion object {
        const val HOLD = 20_000L // até o vídeo tocar: daí em diante, quem segura a tela acesa é o Stremio
        const val WAIT = 8_000L
        const val SETTLE = 500L
    }
}
