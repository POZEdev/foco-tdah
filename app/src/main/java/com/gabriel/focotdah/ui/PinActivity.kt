package com.gabriel.focotdah.ui

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Quick

/**
 * Um app pediu para fixar um atalho na tela inicial (ex.: uma luz ou uma cena do app da casa).
 * Como o Foco é a tela inicial, o atalho vira um atalho rápido na tela Hoje.
 */
class PinActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val la = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
            val req = la.getPinItemRequest(intent)
            val info = req?.shortcutInfo
            if (req != null && info != null && req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT && req.accept()) {
                val label = (info.shortLabel ?: info.longLabel ?: "Atalho").toString()
                Store(this).addQuick(Quick("atalho", info.getPackage(), info.id, label))
                Toast.makeText(this, "Atalho no Foco: " + label, Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) { }
        finish()
    }
}
