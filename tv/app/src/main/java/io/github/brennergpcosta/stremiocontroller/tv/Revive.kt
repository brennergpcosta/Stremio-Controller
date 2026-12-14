package io.github.brennergpcosta.stremiocontroller.tv

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock

/**
 * Volta sozinho depois de atualizar. O Android encerra o app ao instalar a versão nova, e a TCL proíbe que ele
 * recomece em segundo plano: o celular ficava sem achar a TV até alguém abrir o app nela. Uma tela pode abrir, e um
 * alarme marcado antes continua valendo depois da atualização. Por isso, enquanto vive, o app adia sem parar um
 * alarme que abre uma tela vazia dele (ReviveActivity): o alarme só toca se o app morreu.
 */
object Revive {
    const val EVERY = 15_000L
    private const val AFTER = 40_000L

    /** Adia o alarme. Sem a permissão, não há o que manter vivo: cancela. */
    fun postpone(c: Context, on: Boolean) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, ReviveActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Sem WAKEUP: com a TV suspensa, espera ela voltar
        if (on) alarms.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + AFTER, open) else alarms.cancel(open)
    }
}

/** Não mostra nada: liga o app e se fecha. */
class ReviveActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Core.start(this)
        Core.rebind(this)
        finish()
    }
}
