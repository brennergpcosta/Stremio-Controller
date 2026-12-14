package io.github.brennergpcosta.stremiocontroller.tv

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.Executors

/**
 * "Acessibilidade": deixa o celular usar os menus de áudio, legenda e player do Stremio, que ele não
 * oferece de outro jeito. Só olha a tela do Stremio: quando o celular pede um menu, e para conferir se a imagem
 * do vídeo voltou depois que ele saiu da tela.
 */
class MenuService : AccessibilityService() {
    /** STUCK: ligada nas configurações, mas o Android não a conecta nem quando o app pede. */
    enum class State { OFF, STARTING, ON, STUCK }

    /** Uma lista que rola. */
    class Scroller(val left: Int, val right: Int, val forward: () -> Boolean, val back: () -> Boolean)
    /** menu: os menus do player abrem numa janela menor que a tela. */
    class Screen(val items: List<ScreenItem>, val scrollers: List<Scroller>, val menu: Boolean, val width: Int, val height: Int)

    override fun onServiceConnected() { instance = this }
    /** A tela principal do Stremio apareceu: ele acabou de abrir ou de voltar de outro app. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.className?.endsWith("Activity") == true) Core.stremioShown()
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun isFront(pkg: String) = rootInActiveWindow?.packageName?.toString() == pkg

    /** A tela, se for a do app pedido. A de qualquer outro app não é lida. */
    fun screen(pkg: String): Screen? {
        val root = rootInActiveWindow?.takeIf { it.packageName?.toString() == pkg && it.refresh() } ?: return null
        val size = resources.displayMetrics
        val items = mutableListOf<ScreenItem>()
        val scrollers = mutableListOf<Scroller>()
        fun walk(n: AccessibilityNodeInfo, depth: Int) {
            if (depth > MAX_DEPTH || !n.isVisibleToUser) return
            val b = Rect().also { n.getBoundsInScreen(it) }
            if (n.isScrollable) {
                scrollers += Scroller(b.left, b.right,
                    { n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) },
                    { n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) })
            }
            if (n.isClickable) {
                items += ScreenItem(texts(n, depth), b.left, b.top, b.right, b.bottom) { n.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
                return
            }
            for (i in 0 until n.childCount) child(n, i)?.let { walk(it, depth + 1) }
        }
        walk(root, 0)
        val window = Rect().also { root.getBoundsInScreen(it) }
        return Screen(items, scrollers, window.height() < size.heightPixels, size.widthPixels, size.heightPixels)
    }

    /** O Android guarda a tela em cache e às vezes entrega a de antes: refresh() traz a de agora. */
    private fun child(n: AccessibilityNodeInfo, i: Int) = n.getChild(i)?.takeIf { it.refresh() }

    private fun texts(n: AccessibilityNodeInfo, depth: Int): List<String> {
        val own = n.text?.toString()?.trim().orEmpty()
        val inside = if (depth > MAX_DEPTH) emptyList() else (0 until n.childCount).flatMap { i -> child(n, i)?.let { texts(it, depth + 1) }.orEmpty() }
        return (if (own.isEmpty()) emptyList() else listOf(own)) + inside
    }

    /** O Android cancela toques simulados em TV sem tela de toque; a tecla do fone, do 12 em diante, chega ao player. */
    val canShowBar get() = Build.VERSION.SDK_INT >= 31

    fun showBar() = Build.VERSION.SDK_INT >= 31 && performGlobalAction(GLOBAL_ACTION_KEYCODE_HEADSETHOOK)

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)

    /**
     * Quanto da tela está aceso, de 0 a 1, ou null se não deu para olhar (a tela não é a do app pedido, ou a TV é
     * anterior ao Android 11). A imagem só serve para essa conta: não é guardada nem sai daqui. done pode vir em
     * qualquer thread.
     */
    fun lit(pkg: String, done: (Float?) -> Unit) {
        if (Build.VERSION.SDK_INT < 30 || !isFront(pkg)) return done(null)
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, shots, object : TakeScreenshotCallback {
                override fun onSuccess(shot: ScreenshotResult) {
                    done(shot.hardwareBuffer.use { b ->
                        Bitmap.wrapHardwareBuffer(b, shot.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)?.let { full ->
                            val small = Bitmap.createScaledBitmap(full, 160, 90, true)
                            val px = IntArray(small.width * small.height)
                            small.getPixels(px, 0, small.width, 0, 0, small.width, small.height)
                            PictureCheck.lit(px)
                        }
                    })
                }

                override fun onFailure(error: Int) = done(null)
            })
        } catch (e: SecurityException) { // a TV ainda não deu ao serviço a permissão nova
            done(null)
        }
    }

    companion object {
        private const val MAX_DEPTH = 60
        private val shots = Executors.newSingleThreadExecutor { r -> Thread(r, "picture").apply { isDaemon = true } }

        @Volatile var instance: MenuService? = null
            private set

        fun enabled(context: Context): Boolean {
            val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val me = ComponentName(context, MenuService::class.java)
            return on.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        private var waitingSince = 0L
        private var asked = 0

        /**
         * Só diz ON se o Android conectou o serviço de verdade. Ligado nas configurações mas sem conexão, pede a
         * conexão de novo algumas vezes. Na thread principal, a cada segundo.
         */
        fun check(context: Context): State {
            if (instance != null || !enabled(context)) {
                waitingSince = 0
                asked = 0
                return if (instance != null) State.ON else State.OFF
            }
            val now = SystemClock.elapsedRealtime()
            if (waitingSince == 0L) waitingSince = now
            val waited = now - waitingSince
            if (asked < 3 && waited > 1500 + asked * 5000L) { // antes disso, o Android às vezes conecta sozinho
                asked++
                rebind(context)
            }
            return if (waited > 8000) State.STUCK else State.STARTING
        }

        /**
         * Quando o app atualiza (ou a TV reinicia), o Android tenta conectar o serviço com o app ainda fechado, a
         * TCL proíbe, e ninguém tenta de novo: a chave fica ligada com o serviço parado. O Android confere os
         * serviços outra vez quando um app muda de estado: aqui o nosso passa de "padrão" a "ligado" ou volta, que
         * dão no mesmo.
         */
        fun rebind(context: Context) {
            if (instance != null || !enabled(context)) return
            val pm = context.packageManager
            val on = pm.getApplicationEnabledSetting(context.packageName) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            pm.setApplicationEnabledSetting(
                context.packageName,
                if (on) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
