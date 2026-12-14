package io.github.brennergpcosta.stremiocontroller.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** TV ligada ou app atualizado: volta sozinho, nas TVs que deixam (algumas bloqueiam o início automático). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Core.start(context)
        Core.rebind(context)
    }
}
