package io.github.brennergpcosta.stremiocontroller.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import org.json.JSONObject

/** SÓ PARA TESTE, não vai para o main: comandos pelo adb (a permissão DUMP é só do shell). */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Core.start(context)
        val json = intent.getStringExtra("json")
        val url = intent.getStringExtra("url")
        Thread {
            val began = System.currentTimeMillis()
            if (json != null) Core.debugCommand(JSONObject(json))
            if (url != null) Core.debugOpen(url)
            repeat(60) {
                Core.debugState { s -> Log.i("StrcDebug", "${System.currentTimeMillis() - began}ms $s") }
                Thread.sleep(400)
            }
        }.start()
    }
}
