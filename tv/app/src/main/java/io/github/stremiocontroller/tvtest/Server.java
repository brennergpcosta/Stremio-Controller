package io.github.stremiocontroller.tvtest;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Servidor HTTP mínimo, só para o teste de viabilidade na rede de casa. */
final class Server {
    static final int PORT = 47801;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Thread thread;
    private static Context app;

    private Server() {}

    static synchronized void start(Context context) {
        app = context.getApplicationContext();
        if (thread != null && thread.isAlive()) return;
        thread = new Thread(Server::loop, "http");
        thread.start();
    }

    private static void loop() {
        try (ServerSocket socket = new ServerSocket(PORT)) {
            while (true) {
                Socket client = socket.accept();
                new Thread(() -> serve(client), "http-client").start();
            }
        } catch (Exception e) {
            android.util.Log.e("tvtest", "server", e);
        }
    }

    private static void serve(Socket client) {
        try (Socket c = client) {
            c.setSoTimeout(5000);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            String line = in.readLine();
            if (line == null) return;
            String header;
            while ((header = in.readLine()) != null && !header.isEmpty()) { /* ignora */ }
            JSONObject out;
            try {
                out = route(Uri.parse("http://tv" + line.split(" ")[1]));
            } catch (Throwable t) {
                out = new JSONObject().put("error", t.toString());
            }
            byte[] body = out.toString(1).getBytes(StandardCharsets.UTF_8);
            OutputStream o = c.getOutputStream();
            o.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\n"
                    + "Connection: close\r\nContent-Length: " + body.length + "\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            o.write(body);
            o.flush();
        } catch (Exception e) {
            android.util.Log.w("tvtest", "client", e);
        }
    }

    private static JSONObject route(Uri u) throws Exception {
        switch (String.valueOf(u.getPath())) {
            case "/perm": return perm(app);
            case "/sessions": return Sessions.dumpPlatform(app);
            case "/m3": return Sessions.dumpMedia3(app, pkg(u));
            case "/cmd": return Sessions.command(app, pkg(u), u);
            case "/open": return open(u);
            default: return new JSONObject().put("error", "rota desconhecida");
        }
    }

    private static String pkg(Uri u) {
        String p = u.getQueryParameter("pkg");
        return p == null ? "com.stremio.one" : p;
    }

    static ComponentName listener(Context c) {
        return new ComponentName(c, ListenerService.class);
    }

    static JSONObject perm(Context c) throws Exception {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        ComponentName me = listener(c);
        boolean granted = on != null && (":" + on + ":").contains(":" + me.flattenToString() + ":")
                || on != null && (":" + on + ":").contains(":" + me.flattenToShortString() + ":");
        return new JSONObject()
                .put("listenerEnabled", granted)
                .put("listenerConnected", ListenerService.connected)
                .put("canDrawOverlays", Settings.canDrawOverlays(c))
                .put("activityOpenedInThisProcess", MainActivity.timesOpened)
                .put("pid", Process.myPid())
                .put("processUptimeMs", SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())
                .put("sdk", Build.VERSION.SDK_INT);
    }

    /** Só aceita links stremio:, para a porta de teste não abrir qualquer coisa na TV. */
    private static JSONObject open(Uri u) throws Exception {
        Uri target = Uri.parse(u.getQueryParameter("uri"));
        if (!"stremio".equals(target.getScheme())) {
            return new JSONObject().put("error", "só links stremio:");
        }
        ListenerService service = ListenerService.instance;
        Context from = service != null ? service : app;
        Intent intent = new Intent(Intent.ACTION_VIEW, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .setPackage(pkg(u));
        JSONObject out = new JSONObject()
                .put("from", from.getClass().getSimpleName())
                .put("canDrawOverlays", Settings.canDrawOverlays(app));
        try {
            onMain(() -> { from.startActivity(intent); return null; });
            return out.put("startActivity", "sem exceção");
        } catch (Exception e) {
            return out.put("startActivity", String.valueOf(e));
        }
    }

    static <T> T onMain(Callable<T> call) throws Exception {
        FutureTask<T> task = new FutureTask<>(call);
        MAIN.post(task);
        return task.get(10, TimeUnit.SECONDS);
    }
}
