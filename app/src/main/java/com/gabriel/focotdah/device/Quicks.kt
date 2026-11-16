package com.gabriel.focotdah.device

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Quick

/**
 * Atalhos rápidos da tela Hoje: abrem direto, sem objetivo e sem contar tempo.
 * Conversa abre o WhatsApp na conversa da pessoa. Os atalhos dos apps (luz, cena, câmera)
 * vêm do próprio app: os que ele oferece ou os que ele pede para fixar na tela inicial.
 */
object Quicks {
    const val WHATSAPP = "com.whatsapp"
    const val ALEXA = "com.amazon.dee.app"

    private fun la(c: Context): LauncherApps = c.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    /** O Android só deixa usar os atalhos dos outros apps quando o Foco é a tela inicial padrão. */
    fun canUseShortcuts(c: Context): Boolean = try { la(c).hasShortcutHostPermission() } catch (e: Exception) { false }

    /** Atalhos que um app oferece (inclusive os que ele pediu para fixar). */
    fun shortcutsOf(c: Context, pkg: String): List<ShortcutInfo> {
        if (!canUseShortcuts(c)) return emptyList()
        return try {
            val q = LauncherApps.ShortcutQuery()
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            q.setPackage(pkg)
            la(c).getShortcuts(q, Process.myUserHandle()) ?: emptyList()
        } catch (e: Exception) { emptyList() }
    }

    fun icon(c: Context, q: Quick): Drawable? {
        if (q.kind == "atalho") {
            try {
                val info = shortcutsOf(c, q.pkg).firstOrNull { it.id == q.id }
                if (info != null) {
                    val d = la(c).getShortcutIconDrawable(info, c.resources.displayMetrics.densityDpi)
                    if (d != null) return d
                }
            } catch (e: Exception) { }
        }
        return Device.appIcon(c, q.pkg)
    }

    /** Abre o atalho. A sessão fica marcada como aberta pelo Foco: não pede objetivo nem conta tempo. */
    fun open(c: Context, store: Store, q: Quick): Boolean {
        store.sessionApp = q.label
        store.sessionPkg = q.pkg
        store.sessionGoal = q.label
        store.sessionStart = System.currentTimeMillis()
        store.sessionNext = null
        store.sessionEnd = 0L
        // conversa: passe curto de 10 min no WhatsApp; ao acabar o tempo (ou ao sair para outro app) a trava volta
        if (q.kind == "conversa") {
            store.sessionEnd = System.currentTimeMillis() + 10 * 60_000L
            Device.scheduleTimeUp(c, q.label, 10)
            Live.show(c, q.pkg, q.label, q.label, 10)
        }
        return try {
            if (q.kind == "conversa") {
                val u = Uri.parse("https://wa.me/" + q.id)
                try {
                    c.startActivity(Intent(Intent.ACTION_VIEW, u).setPackage(WHATSAPP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                    c.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            } else if (q.kind == "atalho") {
                la(c).startShortcut(q.pkg, q.id, null, null, Process.myUserHandle())
            } else {
                Device.launch(c, q.pkg)
            }
            true
        } catch (e: Exception) {
            Device.launch(c, q.pkg)
        }
    }

    /** Número só com dígitos e com o 55 do Brasil quando faltar. */
    fun phone(raw: String): String {
        val d = raw.filter { it.isDigit() }.trimStart('0')
        return if (d.length in 10..11) "55" + d else d
    }
}
