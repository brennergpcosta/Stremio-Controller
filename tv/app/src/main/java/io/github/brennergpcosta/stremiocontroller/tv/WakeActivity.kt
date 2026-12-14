package io.github.brennergpcosta.stremiocontroller.tv

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager

/** Tela transparente que só existe para acender a TV (TvScreen) e se fecha em seguida. */
class WakeActivity : Activity() {
    private val close = Runnable { finish() }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        instance = this
        window.decorView.postDelayed(close, 10_000) // se ninguém a fechar antes
    }

    override fun onDestroy() {
        window.decorView.removeCallbacks(close)
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private var instance: WakeActivity? = null

        /** Na thread principal. */
        fun close() { instance?.finish() }
    }
}
