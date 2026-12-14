package io.github.brennergpcosta.stremiocontroller.tv

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager

/** Tela vazia que só existe para acender a TV. */
class WakeActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        android.util.Log.i("StrcDebug", "WakeActivity criada")
    }
    override fun onResume() { super.onResume(); android.util.Log.i("StrcDebug", "WakeActivity resumida"); window.decorView.postDelayed({ finish() }, 6000) }
}
