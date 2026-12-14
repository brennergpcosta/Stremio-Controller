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
        if (intent.hasExtra("act")) context.applicationContext.startActivity(
            Intent(context, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
        intent.getIntExtra("global", 0).takeIf { it > 0 }?.let { Log.i("StrcDebug", "global $it: ${MenuService.instance?.performGlobalAction(it)}") }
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
