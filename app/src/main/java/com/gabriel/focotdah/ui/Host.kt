package com.gabriel.focotdah.ui

import android.app.Activity
import android.view.View
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.DayState
import com.gabriel.focotdah.domain.Mode
import com.gabriel.focotdah.domain.Planner
import com.gabriel.focotdah.domain.Rules
import com.gabriel.focotdah.domain.Todo
import java.time.LocalDateTime
import java.time.ZoneId

/** O que cada tela pode pedir à janela principal. Assim as telas não dependem da Activity. */
interface Host {
    val ui: Ui
    val store: Store
    val activity: Activity
    fun open(screen: String)
    fun back()
    /** Reconstrói a tela atual sem animação. */
    fun reload()
    fun toast(message: String)
    fun voice(onText: (String) -> Unit)
}

/** Uma tela. Para criar uma nova, implemente build() e registre o nome em MainActivity.create(). */
abstract class Screen(protected val host: Host) {
    protected val ui: Ui get() = host.ui
    protected val store: Store get() = host.store
    abstract fun build(animate: Boolean): View
}

/** Fotografia do momento: hora, horário de trabalho, modo e fila do dia. */
class Today(private val store: Store) {
    val zone: ZoneId = ZoneId.systemDefault()

    fun now(): LocalDateTime = LocalDateTime.now(zone)
    fun ms(): Long = System.currentTimeMillis()
    fun work(): Boolean = Rules.isWorkTime(now(), store.workStartHour, store.workEndHour)
    fun baby(): Boolean = ms() < store.babyUntil
    fun mode(): Mode = Rules.effectiveMode(store.mode, work(), baby())
    fun state(): DayState = Planner.stateFrom(store.log(), store.skips(), now(), zone)
    fun queue(): List<Todo> = Planner.queue(store.todos(), now(), state(), ms(), work())

    fun modeLine(): String {
        if (baby()) return "Pausa do bebê: tudo liberado"
        val m = store.mode
        return if (m == Mode.AUTO) "Modo automático · agora: " + mode().label.lowercase() else "Modo " + m.label.lowercase()
    }
}
