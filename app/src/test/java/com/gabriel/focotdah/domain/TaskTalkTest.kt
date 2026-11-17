package com.gabriel.focotdah.domain

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskTalkTest {
    private val apps = listOf("com.google.android.youtube" to "YouTube")
    private val tasks = listOf("ingles" to "Inglês", "piano" to "Piano")
    private fun p(s: String) = Assistant.parse(s, apps, tasks, emptyList())

    @Test fun createWithTitleAndMinutes() {
        val a = p("criar tarefa ligar para o médico, 15 minutos") as NewTaskAsk
        assertEquals("ligar para o médico", a.title)
        assertEquals(15, a.minutes)
        assertNull(a.sched)
    }

    @Test fun createTomorrowAtHour() {
        val a = TaskTalk.create("criar tarefa comprar fralda amanhã às 15h".split(" "), DayOfWeek.MONDAY) as NewTaskAsk
        assertEquals("comprar fralda", a.title)
        assertEquals(Sched(true, setOf(DayOfWeek.TUESDAY), 900, "amanhã"), a.sched)
    }

    @Test fun createDaily() {
        val a = TaskTalk.create("adicionar tarefa estudar python todo dia 30 minutos".split(" "), DayOfWeek.MONDAY) as NewTaskAsk
        assertEquals("estudar python", a.title)
        assertEquals(30, a.minutes)
        assertEquals(7, a.sched!!.days.size)
        assertTrue(!a.sched!!.once)
    }

    @Test fun createWeekly() {
        val a = TaskTalk.create("cria uma tarefa treinar toda segunda".split(" "), DayOfWeek.WEDNESDAY) as NewTaskAsk
        assertEquals(setOf(DayOfWeek.MONDAY), a.sched!!.days)
        assertTrue(!a.sched!!.once)
    }

    @Test fun bareNewTaskAsksEverything() {
        val a = p("nova tarefa") as NewTaskAsk
        assertEquals("", a.title)
        assertNull(a.minutes)
    }

    @Test fun slotAnswers() {
        assertEquals(30, TaskTalk.parseMinutes("meia hora"))
        assertEquals(15, TaskTalk.parseMinutes("quinze minutos"))
        assertEquals("todo dia", TaskTalk.parseWhen("todo dia", DayOfWeek.MONDAY)!!.label)
        assertEquals(480, TaskTalk.parseWhen("amanhã às 8", DayOfWeek.MONDAY)!!.startMin)
    }

    @Test fun finishByName() = assertEquals(FinishNamedAsk("ingles"), p("terminei o inglês"))
    @Test fun finishActive() = assertEquals(Ask.FinishTask, p("terminei"))

    @Test fun cleanSearchDropsFiller() = assertEquals("Python", TaskTalk.cleanSearch("eu quero pesquisar sobre Python"))

    // ---------- 6.16: horários e números falados ----------
    @Test fun createAtNightHour() {
        val a = TaskTalk.create("criar tarefa estudar inglês às 8 da noite".split(" "), DayOfWeek.MONDAY) as NewTaskAsk
        assertEquals("estudar inglês", a.title)
        assertEquals(Sched(true, setOf(DayOfWeek.MONDAY), 1200, "hoje"), a.sched)
    }

    @Test fun createTomorrowMorningCompoundMinutes() {
        val a = TaskTalk.create("criar tarefa ler amanhã de manhã vinte e cinco minutos".split(" "), DayOfWeek.MONDAY) as NewTaskAsk
        assertEquals("ler", a.title)
        assertEquals(25, a.minutes)
        assertEquals(Sched(true, setOf(DayOfWeek.TUESDAY), 480, "amanhã"), a.sched)
    }

    @Test fun halfPastHour() = assertEquals(510, TaskTalk.parseWhen("hoje às 8 e meia", DayOfWeek.MONDAY)!!.startMin)

    @Test fun weeklyMorning() {
        val s = TaskTalk.parseWhen("toda segunda de manhã", DayOfWeek.WEDNESDAY)!!
        assertEquals(480, s.startMin)
        assertEquals("toda segunda", s.label)
    }

    @Test fun quarterHourAnswer() = assertEquals(15, TaskTalk.parseMinutes("um quarto de hora"))
}
