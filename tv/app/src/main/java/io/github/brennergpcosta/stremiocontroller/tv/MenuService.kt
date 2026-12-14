package io.github.brennergpcosta.stremiocontroller.tv

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * "Acessibilidade": deixa o celular usar os menus de áudio, legenda e player do Stremio, que ele não
 * oferece de outro jeito. Só olha a tela quando o celular pede um menu, e só se a tela for a do Stremio.
 */
class MenuService : AccessibilityService() {
    /** Uma lista que rola. */
    class Scroller(val left: Int, val right: Int, val forward: () -> Boolean, val back: () -> Boolean)
    /** menu: os menus do player abrem numa janela menor que a tela. */
    class Screen(val items: List<ScreenItem>, val scrollers: List<Scroller>, val menu: Boolean, val width: Int, val height: Int)

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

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

    companion object {
        private const val MAX_DEPTH = 60

        @Volatile var instance: MenuService? = null
            private set

        fun enabled(context: Context): Boolean {
            val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val me = ComponentName(context, MenuService::class.java)
            return on.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /**
         * Depois de o app atualizar, a TCL não religa o serviço, mesmo com ele ligado nas configurações. O Android
         * confere os serviços de novo quando um app muda alguma parte dele: aqui muda uma que não serve para mais nada.
         */
        fun rebind(context: Context) {
            if (instance != null || !enabled(context)) return
            val pm = context.packageManager
            val part = ComponentName(context.packageName, "${MenuService::class.java.`package`!!.name}.Rebind")
            val off = pm.getComponentEnabledSetting(part) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            pm.setComponentEnabledSetting(
                part,
                if (off) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
