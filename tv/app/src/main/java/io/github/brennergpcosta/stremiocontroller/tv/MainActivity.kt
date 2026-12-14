package io.github.brennergpcosta.stremiocontroller.tv

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Única tela: o QR code para parear, as permissões e o que o Stremio está fazendo. */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var shownLink: String? = null
    private var offSince = 0L
    private val update = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.main)
        Core.start(this)
        findViewById<Button>(R.id.notifButton).setOnClickListener {
            open(Permission.NOTIFICATIONS)
        }
        findViewById<Button>(R.id.overlayButton).setOnClickListener {
            open(Permission.OVERLAY)
        }
        findViewById<Button>(R.id.accessButton).setOnClickListener {
            open(Permission.ACCESS)
        }
        findViewById<TextView>(R.id.version).text = getString(R.string.version, BuildConfig.VERSION_NAME)
        findViewById<Button>(R.id.updateButton).setOnClickListener {
            if (!Updater.install(this)) Toast.makeText(this, R.string.update_failed, Toast.LENGTH_LONG).show()
        }
        findViewById<Button>(R.id.newQrButton).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.new_qr)
                .setMessage(R.string.new_qr_ask)
                .setPositiveButton(R.string.new_qr) { _, _ -> Core.changeKey(this); render() }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        visible = true
        Updater.check(every = 10 * 60_000L)
        Core.rebind(this)
        handler.post(update)
    }

    override fun onPause() {
        super.onPause()
        visible = false
        handler.removeCallbacks(update)
    }

    private fun open(permission: Permission) {
        if (!permission.open(this)) Toast.makeText(this, R.string.no_settings, Toast.LENGTH_LONG).show()
    }

    private fun render() {
        Core.refresh()
        val ip = LanServer.lanIp()
        val link = ip?.let { "http://$it:${Core.PORT}/#k=${Core.key(this)}&t=tv" }
        if (link != shownLink) {
            shownLink = link
            findViewById<ImageView>(R.id.qr).setImageBitmap(link?.let(::qr))
        }
        findViewById<TextView>(R.id.address).text =
            if (ip == null) getString(R.string.no_network) else "http://$ip:${Core.PORT}"

        findViewById<Button>(R.id.updateButton).run {
            val ready = Updater.ready
            visibility = if (ready == null) View.GONE else View.VISIBLE
            if (ready != null) text = getString(R.string.update, ready.version)
        }

        val notif = Core.listenerEnabled(this)
        val access = MenuService.check(this)
        // Permissão ligada, mas o Android não conectou: o normal é levar um instante. Se passar disso, avisa o
        // que fazer, porque sem a conexão a TV fecha o app logo depois de ele sair da tela.
        val now = SystemClock.elapsedRealtime()
        if (!notif || ListenerService.connected) offSince = 0 else if (offSince == 0L) offSince = now
        val waiting = offSince != 0L
        val stuck = waiting && now - offSince > 6000
        val accessStuck = access == MenuService.State.STUCK

        // "Ligado" só se está funcionando de verdade, não só ligado nas configurações
        permission(R.id.notifState, R.id.notifButton, notif, waiting, stuck)
        permission(R.id.overlayState, R.id.overlayButton, Settings.canDrawOverlays(this))
        permission(
            R.id.accessState, R.id.accessButton, access != MenuService.State.OFF,
            access == MenuService.State.STARTING, accessStuck,
        )

        val status = when {
            Core.serverError != null -> R.string.status_port
            !notif -> R.string.status_permission
            stuck -> R.string.status_stuck
            waiting -> R.string.status_waiting
            accessStuck -> R.string.status_access_stuck
            Core.stremioPlaying -> R.string.status_playing
            Core.stremioActive -> R.string.status_paused
            else -> R.string.status_idle
        }
        findViewById<TextView>(R.id.status).run {
            setText(status)
            setTextColor(getColor(if (stuck || accessStuck || !notif || Core.serverError != null) R.color.warn else R.color.text))
        }
    }

    private fun permission(stateId: Int, buttonId: Int, on: Boolean, waiting: Boolean = false, stuck: Boolean = false) {
        findViewById<TextView>(stateId).run {
            setText(if (!on) R.string.perm_off else if (stuck) R.string.perm_stuck else if (waiting) R.string.perm_waiting else R.string.perm_on)
            setTextColor(getColor(if (on && !stuck) R.color.ok else R.color.warn))
        }
        findViewById<Button>(buttonId).setText(if (on) R.string.perm_change else R.string.perm_enable)
    }

    private fun qr(text: String): Bitmap {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2)
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 720, 720, hints)
        val px = IntArray(m.width * m.height) { if (m[it % m.width, it / m.width]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
    }

    companion object {
        var visible = false
            private set
    }
}
