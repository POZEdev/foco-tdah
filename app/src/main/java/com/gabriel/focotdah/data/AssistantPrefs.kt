package com.gabriel.focotdah.data

import android.content.Context

/** Ajustes do assistente de voz e do desbloqueio. Guardados à parte para não mexer no resto. */
object AssistantPrefs {
    private fun sp(c: Context) = c.getSharedPreferences("assistant", Context.MODE_PRIVATE)

    /** O assistente responde em voz alta (só depois de tocar no botão). */
    fun speaks(c: Context): Boolean = sp(c).getBoolean("speaks", false)
    fun setSpeaks(c: Context, v: Boolean) { sp(c).edit().putBoolean("speaks", v).apply() }

    /** Ao desbloquear a tela, abre o Hoje em vez de voltar ao app que estava aberto. */
    fun homeOnUnlock(c: Context): Boolean = sp(c).getBoolean("homeOnUnlock", true)
    fun setHomeOnUnlock(c: Context, v: Boolean) { sp(c).edit().putBoolean("homeOnUnlock", v).apply() }
}
