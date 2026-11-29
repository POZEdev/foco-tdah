package com.gabriel.aprumo.device

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock

/** Atalhos que abrem algo já no lugar certo (rota, pesquisa, conversa, timer). Cada um devolve se conseguiu. */
object Go {
    private fun view(ctx: Context, uri: String, pkg: String?): Boolean {
        return try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pkg != null) i.setPackage(pkg)
            ctx.startActivity(i)
            true
        } catch (e: Exception) { false }
    }

    /** Número só com dígitos e com o 55 do Brasil quando faltar. */
    fun phone(raw: String): String {
        val d = raw.filter { it.isDigit() }.trimStart('0')
        return if (d.length in 10..11) "55" + d else d
    }

    /** Abre a conversa da pessoa no WhatsApp com o texto já na caixa. Você só toca em enviar. */
    fun whatsapp(ctx: Context, phone: String, text: String): Boolean {
        val uri = "https://wa.me/" + phone + (if (text.isNotEmpty()) "?text=" + Uri.encode(text) else "")
        if (Device.has(ctx, "com.whatsapp") && view(ctx, uri, "com.whatsapp")) return true
        if (Device.has(ctx, "com.whatsapp.w4b") && view(ctx, uri, "com.whatsapp.w4b")) return true
        return view(ctx, uri, null)
    }

    /** Rota no Waze (ou no app de mapas, se não tiver Waze). */
    fun route(ctx: Context, dest: String): Boolean {
        if (Device.has(ctx, "com.waze") && view(ctx, "waze://?q=" + Uri.encode(dest) + "&navigate=yes", "com.waze")) return true
        return view(ctx, "geo:0,0?q=" + Uri.encode(dest), null)
    }

    fun timer(ctx: Context, seconds: Int, label: String): Boolean {
        return try {
            val i = Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, label)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            true
        } catch (e: Exception) { false }
    }

    /** Pesquisa dentro de um app: where = youtube, ml, google, maps, waze, spotify ou play. */
    fun search(ctx: Context, where: String, query: String): Boolean {
        return when (where) {
            "youtube" -> { com.gabriel.focotdah.device.Links.youtubeSearch(ctx, query); true }
            "ml" -> { com.gabriel.focotdah.device.Links.mlSearch(ctx, query); true }
            "google" -> try {
                ctx.startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (e: Exception) { view(ctx, "https://www.google.com/search?q=" + Uri.encode(query), null) }
            "maps", "waze" -> route(ctx, query)
            "spotify" -> view(ctx, "spotify:search:" + Uri.encode(query), "com.spotify.music")
            "play" -> view(ctx, "market://search?q=" + Uri.encode(query), "com.android.vending")
            else -> false
        }
    }
}
