package io.github.stremiocontroller.tvtest;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

public class MainActivity extends Activity {
    static volatile int timesOpened;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        timesOpened++;
        Server.start(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(96, 96, 96, 96);
        status = new TextView(this);
        status.setTextSize(20);
        box.addView(status);
        box.addView(button("Acesso a notificações",
                new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        box.addView(button("Sobrepor a outros apps",
                new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION",
                        Uri.parse("package:" + getPackageName()))));
        setContentView(box);
    }

    @Override protected void onResume() {
        super.onResume();
        try {
            JSONObject perm = Server.perm(this);
            // Se o processo morreu, o sistema não religa o serviço sozinho (a TV pode bloquear).
            // Ao abrir o app, pede para ligar de novo.
            if (perm.getBoolean("listenerEnabled") && !ListenerService.connected) {
                NotificationListenerService.requestRebind(Server.listener(this));
            }
            status.setText(perm.toString(2));
        } catch (Exception e) {
            status.setText(e.toString());
        }
    }

    private Button button(String text, Intent intent) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> {
            try {
                startActivity(intent);
            } catch (Exception e) {
                status.setText(e.toString());
            }
        });
        return b;
    }
}
