package io.github.brennergpcosta.stremiocontroller.tv

import android.service.notification.NotificationListenerService

/** Não lê notificações: o "Acesso a notificações" deixa ver a sessão do Stremio e mantém o app vivo. */
class ListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        connected = true
        Core.start(this)
    }

    override fun onListenerDisconnected() {
        connected = false
    }

    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    companion object {
        @Volatile var connected = false
            private set
    }
}
