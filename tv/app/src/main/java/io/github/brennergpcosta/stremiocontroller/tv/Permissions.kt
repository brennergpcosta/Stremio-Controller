package io.github.brennergpcosta.stremiocontroller.tv

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** As permissões que a pessoa liga na TV, cada uma com a tela de configurações dela. */
enum class Permission(val id: String) {
    NOTIFICATIONS("notif"), OVERLAY("overlay"), ACCESS("access"), INSTALL("install");

    /** Da tela mais direta para a mais geral: nem toda TV tem todas. */
    private fun screens(c: Context): List<Intent> {
        val me = Uri.parse("package:${c.packageName}")
        return when (this) {
            NOTIFICATIONS -> listOfNotNull(
                if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, Core.listener(c).flattenToString()) else null,
                Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"),
            )
            OVERLAY -> listOf(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me), Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            // A tela só do nosso serviço existe no Android, mas só os apps do sistema podem abrir
            ACCESS -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            INSTALL -> if (Build.VERSION.SDK_INT >= 26) listOf(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, me)) else emptyList()
        } + Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me)
    }

    /** Abre na TV. Devolve false se ela não tem nenhuma das telas. */
    fun open(c: Context): Boolean = screens(c).any {
        try {
            c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) { // a tela existe, mas não é para apps comuns
            false
        }
    }

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}
