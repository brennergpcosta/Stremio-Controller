package io.github.brennergpcosta.stremiocontroller.tv

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import org.json.JSONObject

/** SÓ PARA TESTE, não vai para o main: comandos pelo adb (a permissão DUMP é só do shell). */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Core.start(context)
        fun state() = Log.i("StrcDebug", "acess=${MenuService.check(context)} conectado=${MenuService.instance != null} notif=${ListenerService.connected} manual=${MenuService.debug(context).getBoolean("manual", false)}")
        state()
        when (intent.getStringExtra("do")) {
            "auto", "manual" -> MenuService.debug(context).edit().putBoolean("manual", intent.getStringExtra("do") == "manual").commit()
            "app" -> MenuService.rebind(context)
            "alias" -> {
                val part = ComponentName(context.packageName, "${MenuService::class.java.`package`!!.name}.Rebind")
                val off = context.packageManager.getComponentEnabledSetting(part) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                context.packageManager.setComponentEnabledSetting(part, if (off) 1 else 2, PackageManager.DONT_KILL_APP)
            }
            "cmd" -> Core.debugCommand(JSONObject(intent.getStringExtra("json")!!))
        }
    }
}
