package io.github.stremiocontroller.tvtest;

import android.service.notification.NotificationListenerService;

/** Vazio de propósito: só segura a permissão de "Acesso a notificações" e mantém o processo vivo. */
public class ListenerService extends NotificationListenerService {
    static volatile ListenerService instance;
    static volatile boolean connected;

    @Override public void onListenerConnected() {
        instance = this;
        connected = true;
        Server.start(this);
    }

    @Override public void onListenerDisconnected() {
        connected = false;
    }

    @Override public void onDestroy() {
        connected = false;
        instance = null;
        super.onDestroy();
    }
}
