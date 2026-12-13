package io.github.stremiocontroller.tvtest;

import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.session.CommandButton;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionResult;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class Sessions {
    private static final class Cached {
        android.media.session.MediaSession.Token platformToken;
        SessionToken token;
        MediaController controller;
        volatile boolean gone;
    }

    private static final Map<String, Cached> CACHE = new HashMap<>();

    private Sessions() {}

    private static List<android.media.session.MediaController> active(Context c) {
        return c.getSystemService(MediaSessionManager.class).getActiveSessions(Server.listener(c));
    }

    private static android.media.session.MediaController find(Context c, String pkg) {
        for (android.media.session.MediaController m : active(c)) {
            if (pkg.equals(m.getPackageName())) return m;
        }
        throw new IllegalStateException("sem sessão ativa de " + pkg);
    }

    // ---- sessão da plataforma ----

    static JSONObject dumpPlatform(Context c) throws Exception {
        JSONArray all = new JSONArray();
        for (android.media.session.MediaController m : active(c)) all.put(platform(m));
        return new JSONObject().put("sessions", all);
    }

    private static JSONObject platform(android.media.session.MediaController m) throws Exception {
        JSONObject o = new JSONObject().put("package", m.getPackageName());
        PlaybackState s = m.getPlaybackState();
        if (s != null) {
            JSONArray custom = new JSONArray();
            for (PlaybackState.CustomAction a : s.getCustomActions()) {
                custom.put(new JSONObject().put("action", a.getAction())
                        .put("name", String.valueOf(a.getName())).put("extras", bundle(a.getExtras())));
            }
            JSONArray actions = new JSONArray();
            for (Field f : PlaybackState.class.getFields()) {
                if (f.getName().startsWith("ACTION_") && f.getType() == long.class
                        && (s.getActions() & f.getLong(null)) != 0) {
                    actions.put(f.getName().substring(7));
                }
            }
            o.put("state", name(PlaybackState.class, "STATE_", s.getState()))
                    .put("position", s.getPosition()).put("buffered", s.getBufferedPosition())
                    .put("speed", s.getPlaybackSpeed())
                    .put("error", s.getErrorMessage())
                    .put("actions", actions).put("customActions", custom)
                    .put("stateExtras", bundle(s.getExtras()));
        }
        MediaMetadata md = m.getMetadata();
        if (md != null) {
            JSONObject j = new JSONObject();
            for (String k : md.keySet()) {
                CharSequence t = null;
                try { t = md.getText(k); } catch (RuntimeException ignored) { }
                j.put(k, t != null ? t.toString() : (Object) md.getLong(k));
            }
            o.put("metadata", j);
        }
        android.media.session.MediaController.PlaybackInfo p = m.getPlaybackInfo();
        o.put("extras", bundle(m.getExtras()))
                .put("sessionActivity", m.getSessionActivity() != null)
                .put("queueSize", m.getQueue() == null ? 0 : m.getQueue().size());
        if (p != null) {
            o.put("playbackInfo", new JSONObject().put("type", p.getPlaybackType())
                    .put("volumeControl", p.getVolumeControl())
                    .put("volume", p.getCurrentVolume()).put("max", p.getMaxVolume()));
        }
        return o;
    }

    // ---- Media3 ----

    private static Cached connect(Context c, String pkg) throws Exception {
        android.media.session.MediaController m = find(c, pkg);
        synchronized (CACHE) {
            Cached old = CACHE.get(pkg);
            if (old != null && !old.gone && old.platformToken.equals(m.getSessionToken())) {
                boolean ok = Server.onMain(() -> old.controller.isConnected());
                if (ok) return old;
            }
            if (old != null) Server.onMain(() -> { old.controller.release(); return null; });
            CACHE.remove(pkg);
            Cached n = new Cached();
            n.platformToken = m.getSessionToken();
            ListenableFuture<SessionToken> tf = Server.onMain(
                    () -> SessionToken.createSessionToken(c, n.platformToken));
            n.token = tf.get(8, TimeUnit.SECONDS);
            ListenableFuture<MediaController> cf = Server.onMain(
                    () -> new MediaController.Builder(c, n.token)
                            .setListener(new MediaController.Listener() {
                                @Override public void onDisconnected(MediaController x) { n.gone = true; }
                            }).buildAsync());
            n.controller = cf.get(10, TimeUnit.SECONDS);
            CACHE.put(pkg, n);
            return n;
        }
    }

    static JSONObject dumpMedia3(Context c, String pkg) throws Exception {
        Cached k = connect(c, pkg);
        return Server.onMain(() -> media3(k));
    }

    private static JSONObject media3(Cached k) throws Exception {
        MediaController p = k.controller;
        SessionToken t = k.token;
        Player.Commands cmds = p.getAvailableCommands();
        JSONArray commands = new JSONArray();
        for (int i = 0; i < cmds.size(); i++) commands.put(name(Player.class, "COMMAND_", cmds.get(i)));
        JSONArray sessionCommands = new JSONArray();
        for (SessionCommand sc : p.getAvailableSessionCommands().commands) {
            sessionCommands.put(sc.commandCode == SessionCommand.COMMAND_CODE_CUSTOM
                    ? "custom:" + sc.customAction + " " + bundle(sc.customExtras)
                    : name(SessionCommand.class, "COMMAND_CODE_", sc.commandCode));
        }
        JSONObject o = new JSONObject()
                .put("token", new JSONObject()
                        .put("type", name(SessionToken.class, "TYPE_", t.getType()))
                        .put("raw", t.toString())
                        .put("sessionVersion", t.getSessionVersion())
                        .put("interfaceVersion", t.getInterfaceVersion())
                        .put("service", t.getServiceName())
                        .put("extras", bundle(t.getExtras())))
                .put("connected", p.isConnected())
                .put("availableCommands", commands)
                .put("availableSessionCommands", sessionCommands)
                .put("customLayout", buttons(p.getCustomLayout()))
                .put("mediaButtonPreferences", buttons(p.getMediaButtonPreferences()))
                .put("sessionExtras", bundle(p.getSessionExtras()))
                .put("sessionActivity", p.getSessionActivity() != null)
                .put("playbackState", name(Player.class, "STATE_", p.getPlaybackState()))
                .put("isPlaying", p.isPlaying()).put("playWhenReady", p.getPlayWhenReady())
                .put("duration", p.getDuration()).put("currentPosition", p.getCurrentPosition())
                .put("bufferedPosition", p.getBufferedPosition())
                .put("speed", p.getPlaybackParameters().speed)
                .put("error", p.getPlayerError() == null ? null : p.getPlayerError().toString())
                .put("mediaItemCount", p.getMediaItemCount())
                .put("hasNext", p.hasNextMediaItem())
                .put("videoSize", p.getVideoSize().width + "x" + p.getVideoSize().height)
                .put("playerVolume", p.getVolume())
                .put("deviceVolume", p.getDeviceVolume()).put("deviceMuted", p.isDeviceMuted())
                .put("deviceVolumeRange", p.getDeviceInfo().minVolume + ".." + p.getDeviceInfo().maxVolume)
                .put("cues", p.getCurrentCues().cues.size())
                .put("mediaMetadata", bundle(p.getMediaMetadata().toBundle()))
                .put("metadataTitle", String.valueOf(p.getMediaMetadata().title));
        MediaItem item = p.getCurrentMediaItem();
        if (item != null) {
            o.put("mediaItem", new JSONObject().put("mediaId", item.mediaId)
                    .put("hasUri", item.localConfiguration != null)
                    .put("requestMetadataUri", item.requestMetadata.mediaUri != null)
                    .put("metadataExtras", bundle(item.mediaMetadata.extras)));
        }
        return o.put("tracks", tracks(p.getCurrentTracks()))
                .put("trackSelection", selection(p.getTrackSelectionParameters()));
    }

    private static JSONArray tracks(Tracks tracks) throws Exception {
        JSONArray out = new JSONArray();
        int g = 0;
        for (Tracks.Group group : tracks.getGroups()) {
            JSONArray formats = new JSONArray();
            for (int i = 0; i < group.length; i++) {
                Format f = group.getTrackFormat(i);
                formats.put(new JSONObject().put("track", i)
                        .put("id", f.id).put("label", f.label).put("language", f.language)
                        .put("sampleMimeType", f.sampleMimeType).put("containerMimeType", f.containerMimeType)
                        .put("codecs", f.codecs)
                        .put("roleFlags", f.roleFlags).put("selectionFlags", f.selectionFlags)
                        .put("channels", f.channelCount).put("size", f.width + "x" + f.height)
                        .put("selected", group.isTrackSelected(i)).put("supported", group.isTrackSupported(i)));
            }
            out.put(new JSONObject().put("group", g++)
                    .put("type", name(C.class, "TRACK_TYPE_", group.getType()))
                    .put("selected", group.isSelected()).put("formats", formats));
        }
        return out;
    }

    private static JSONObject selection(TrackSelectionParameters s) throws Exception {
        JSONArray disabled = new JSONArray();
        for (int t : s.disabledTrackTypes) disabled.put(name(C.class, "TRACK_TYPE_", t));
        JSONArray overrides = new JSONArray();
        for (TrackSelectionOverride v : s.overrides.values()) {
            overrides.put(new JSONObject().put("type", name(C.class, "TRACK_TYPE_", v.getType()))
                    .put("groupId", v.mediaTrackGroup.id).put("tracks", v.trackIndices.toString()));
        }
        return new JSONObject()
                .put("preferredAudioLanguages", s.preferredAudioLanguages.toString())
                .put("preferredTextLanguages", s.preferredTextLanguages.toString())
                .put("disabledTrackTypes", disabled).put("overrides", overrides);
    }

    // ---- comandos ----

    static JSONObject command(Context c, String pkg, Uri u) throws Exception {
        String what = String.valueOf(u.getQueryParameter("do"));
        JSONObject out = new JSONObject().put("do", what);
        if ("platform".equals(u.getQueryParameter("via"))) {
            android.media.session.MediaController m = find(c, pkg);
            android.media.session.MediaController.TransportControls t = m.getTransportControls();
            switch (what) {
                case "play": t.play(); break;
                case "pause": t.pause(); break;
                case "stop": t.stop(); break;
                case "seekTo": t.seekTo(num(u, "v")); break;
                case "next": t.skipToNext(); break;
                case "custom": t.sendCustomAction(u.getQueryParameter("action"), new Bundle()); break;
                default: return out.put("error", "comando desconhecido");
            }
            Thread.sleep(500);
            return out.put("after", platform(m));
        }
        Cached k = connect(c, pkg);
        MediaController p = k.controller;
        if ("custom".equals(what)) {
            ListenableFuture<SessionResult> f = Server.onMain(() -> p.sendCustomCommand(
                    new SessionCommand(u.getQueryParameter("action"), Bundle.EMPTY), Bundle.EMPTY));
            SessionResult r = f.get(5, TimeUnit.SECONDS);
            out.put("resultCode", r.resultCode).put("resultExtras", bundle(r.extras));
        } else {
            Server.onMain(() -> { run(p, what, u); return null; });
        }
        Thread.sleep(500);
        return out.put("after", Server.onMain(() -> media3(k)));
    }

    private static void run(MediaController p, String what, Uri u) {
        switch (what) {
            case "play": p.play(); return;
            case "pause": p.pause(); return;
            case "stop": p.stop(); return;
            case "seekTo": p.seekTo(num(u, "v")); return;
            case "seekBy": p.seekTo(Math.max(0, p.getCurrentPosition() + num(u, "v"))); return;
            case "speed": p.setPlaybackSpeed(Float.parseFloat(u.getQueryParameter("v"))); return;
            case "next": p.seekToNext(); return;
            case "volume": p.setDeviceVolume((int) num(u, "v"), 0); return;
            case "textOff":
                p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
                return;
            case "textOn":
                p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build());
                return;
            case "track": {
                Tracks.Group g = p.getCurrentTracks().getGroups().get((int) num(u, "group"));
                p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon()
                        .setTrackTypeDisabled(g.getType(), false)
                        .setOverrideForType(new TrackSelectionOverride(
                                g.getMediaTrackGroup(), (int) num(u, "track")))
                        .build());
                return;
            }
            case "clearOverrides":
                p.setTrackSelectionParameters(
                        p.getTrackSelectionParameters().buildUpon().clearOverrides().build());
                return;
            default: throw new IllegalArgumentException("comando desconhecido");
        }
    }

    // ---- utilidades ----

    private static long num(Uri u, String key) {
        String v = u.getQueryParameter(key);
        return v == null ? 0 : Long.parseLong(v);
    }

    private static JSONArray buttons(List<CommandButton> list) throws Exception {
        JSONArray out = new JSONArray();
        for (CommandButton b : list) {
            out.put(new JSONObject().put("name", String.valueOf(b.displayName)).put("enabled", b.isEnabled)
                    .put("playerCommand", b.playerCommand)
                    .put("sessionCommand", b.sessionCommand == null ? null : b.sessionCommand.customAction));
        }
        return out;
    }

    @SuppressWarnings("deprecation")
    private static JSONObject bundle(Bundle b) throws Exception {
        JSONObject o = new JSONObject();
        if (b == null) return o;
        try {
            for (String k : b.keySet()) {
                Object v = b.get(k);
                if (v instanceof byte[]) v = "byte[" + ((byte[]) v).length + "]";
                o.put(k, v instanceof Bundle ? bundle((Bundle) v) : String.valueOf(v));
            }
        } catch (RuntimeException e) {
            o.put("_error", e.toString());
        }
        return o;
    }

    private static String name(Class<?> type, String prefix, int value) {
        for (Field f : type.getFields()) {
            try {
                if (f.getType() == int.class && f.getName().startsWith(prefix) && f.getInt(null) == value) {
                    return f.getName().substring(prefix.length());
                }
            } catch (IllegalAccessException ignored) { }
        }
        return String.valueOf(value);
    }
}
