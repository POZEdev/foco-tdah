package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskEditTest {
    private val tasks = listOf("ingles" to "Inglês", "piano" to "Piano")

    private fun p(text: String): Ask = Assistant.parse(text, emptyList(), tasks, emptyList())

    @Test fun postponeToTomorrow() {
        assertEquals(PostponeAsk("ingles", Postpone.TOMORROW), p("adiar o inglês para amanhã"))
    }

    @Test fun postponeLaterByDefault() {
        assertEquals(PostponeAsk("piano", Postpone.LATER), p("adiar o piano"))
    }

    @Test fun postponeAfterTomorrow() {
        assertEquals(PostponeAsk("piano", Postpone.OTHER_DAY), p("adiar o piano para depois de amanhã"))
    }

    @Test fun deleteNeedsTask() {
        assertEquals(DeleteTaskAsk("piano"), p("apagar a tarefa piano"))
        assertFalse(p("apagar a luz") is DeleteTaskAsk)
    }

    @Test fun editMinutes() {
        assertEquals(EditTaskAsk("ingles", 30, null), p("mudar o inglês para 30 minutos"))
    }

    @Test fun editHour() {
        assertEquals(EditTaskAsk("piano", null, 20 * 60), p("mudar o piano para às 20h"))
    }

    @Test fun undo() {
        assertEquals(UndoAsk(null), p("desfazer"))
        assertTrue(p("desfazer o inglês") is UndoAsk)
    }

    @Test fun hourParsing() {
        assertEquals(15 * 60 + 30, TaskEdit.hour(listOf("as", "15", "horas", "e", "meia")))
        assertEquals(20 * 60, TaskEdit.hour(listOf("as", "8", "da", "noite")))
        assertEquals(null, TaskEdit.hour(listOf("para", "2", "horas")))
    }
}
