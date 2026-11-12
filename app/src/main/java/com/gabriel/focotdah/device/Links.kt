package com.gabriel.focotdah.device

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Atalhos que abrem um app já no lugar certo, sem passar pela tela que distrai. */
object Links {
    private const val YOUTUBE = "com.google.android.youtube"

    /** Abre o YouTube direto no resultado da busca (pula o início e os Shorts). */
    fun youtubeSearch(ctx: Context, query: String) {
        try {
            val i = Intent(Intent.ACTION_SEARCH)
                .setPackage(YOUTUBE)
                .putExtra("query", query)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return
        } catch (e: Exception) { }
        try {
            val u = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))
            ctx.startActivity(Intent(Intent.ACTION_VIEW, u).setPackage(YOUTUBE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: Exception) { }
        Device.launch(ctx, YOUTUBE)
    }
}
