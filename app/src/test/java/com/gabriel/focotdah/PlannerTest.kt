package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Defaults
import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Mode
import com.gabriel.focotdah.domain.Planner
import com.gabriel.focotdah.domain.Postpone
import com.gabriel.focotdah.domain.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PlannerTest {
    private val zone: ZoneId = ZoneId.of("America/Sao_Paulo")
    private val todos = Defaults.todos()

    private fun ms(t: LocalDateTime): Long = t.atZone(zone).toInstant().toEpochMilli()

    private fun ids(
        now: LocalDateTime,
        log: List<DoneEntry> = emptyList(),
        skip: Map<String, Long> = emptyMap()
    ): List<String> {
        val work = Rules.isWorkTime(now, 8, 17)
        val st = Planner.stateFrom(log, skip, now, zone)
        return Planner.queue(todos, now, st, ms(now), work).map { it.id }
    }

    private val quinta9h = LocalDateTime.of(2026, 11, 12, 9, 0)
    private val quinta20h = LocalDateTime.of(2026, 11, 12, 20, 0)

    @Test
    fun quintaDeManha_mostraSoAsTarefasUrgentes() {
        assertEquals(listOf("avo_forro", "valdilene"), ids(quinta9h))
    }

    @Test
    fun lajeSoAparece_depoisDaValdilene() {
        assertFalse(ids(quinta9h).contains("laje"))
        val log = listOf(DoneEntry("valdilene", ms(quinta9h), 20))
        assertTrue(ids(quinta9h, log).contains("laje"))
    }

    @Test
    fun tarefaFeitaUmaVez_naoVoltaMais() {
        val log = listOf(DoneEntry("avo_forro", ms(quinta9h), 10))
        assertFalse(ids(quinta9h.plusDays(3), log).contains("avo_forro"))
    }

    @Test
    fun forroSoApareceNaTerca() {
        assertFalse(ids(quinta9h).contains("forro_inicio"))
        val terca14h = LocalDateTime.of(2026, 11, 17, 14, 0)
        val log = listOf(DoneEntry("avo_forro", ms(quinta9h), 10))
        assertEquals("forro_inicio", ids(terca14h, log).first())
    }

    @Test
    fun estudosNaoAparecemNoHorarioDeTrabalho() {
        val q = ids(quinta9h)
        assertFalse(q.contains("ingles"))
        assertFalse(q.contains("fotos"))
    }

    @Test
    fun pianoEPython_dependemDoIngles() {
        assertTrue(ids(quinta20h).contains("ingles"))
        assertFalse(ids(quinta20h).contains("piano"))
        assertFalse(ids(quinta20h).contains("python"))
        val log = listOf(DoneEntry("ingles", ms(quinta20h), 15))
        val q = ids(quinta20h, log)
        assertTrue(q.contains("piano"))
        assertTrue(q.contains("python"))
        assertFalse(q.contains("ingles"))
    }

    @Test
    fun tarefaSemanal_somePorUmaSemana() {
        val sabado10h = LocalDateTime.of(2026, 11, 14, 10, 0)
        assertTrue(ids(sabado10h).contains("pais"))
        val feitaHoje = listOf(DoneEntry("pais", ms(sabado10h.minusMinutes(30)), 30))
        assertFalse(ids(sabado10h, feitaHoje).contains("pais"))
        val feitaSemanaPassada = listOf(DoneEntry("pais", ms(LocalDateTime.of(2026, 11, 8, 10, 0)), 30))
        assertTrue(ids(sabado10h, feitaSemanaPassada).contains("pais"))
    }

    @Test
    fun remarcarParaMaisTarde_voltaDepoisde90Minutos() {
        val ate = Planner.skipUntil(Postpone.LATER, quinta9h, zone)
        val skip = mapOf("valdilene" to ate)
        assertFalse(ids(quinta9h, skip = skip).contains("valdilene"))
        assertTrue(ids(quinta9h.plusMinutes(91), skip = skip).contains("valdilene"))
    }

    @Test
    fun remarcarParaAmanha_voltaNoDiaSeguinte() {
        val ate = Planner.skipUntil(Postpone.TOMORROW, quinta9h, zone)
        val skip = mapOf("valdilene" to ate)
        assertFalse(ids(quinta9h.plusHours(10), skip = skip).contains("valdilene"))
        assertTrue(ids(quinta9h.plusDays(1), skip = skip).contains("valdilene"))
    }

    @Test
    fun ligarParaAvos_somePassadaAJanela() {
        assertTrue(ids(LocalDateTime.of(2026, 11, 12, 18, 0)).contains("avos_ligacao"))
        assertFalse(ids(quinta20h).contains("avos_ligacao"))
    }

    @Test
    fun modoAutomatico_segueOHorarioDeTrabalho() {
        assertEquals(Mode.FOCUS, Rules.effectiveMode(Mode.AUTO, true, false))
        assertEquals(Mode.FREE, Rules.effectiveMode(Mode.AUTO, false, false))
        assertEquals(Mode.FREE, Rules.effectiveMode(Mode.FOCUS, true, true))
    }

    @Test
    fun foco_escondeOQueDistrai_mantemBancos() {
        assertTrue(Rules.isHidden(Group.VIDEO, Mode.FOCUS, true))
        assertTrue(Rules.isHidden(Group.SHOP, Mode.FOCUS, true))
        assertTrue(Rules.isHidden(Group.OTHER, Mode.FOCUS, true))
        assertFalse(Rules.isHidden(Group.BANK, Mode.FOCUS, true))
        assertFalse(Rules.isHidden(Group.COMM, Mode.FOCUS, true))
        assertTrue(Rules.isHidden(Group.WORK, Mode.FREE, false))
        assertFalse(Rules.isHidden(Group.WORK, Mode.FREE, true))
    }

    @Test
    fun horarioDeTrabalho_soEmDiaUtil() {
        assertTrue(Rules.isWorkTime(quinta9h, 8, 17))
        assertFalse(Rules.isWorkTime(quinta20h, 8, 17))
        assertFalse(Rules.isWorkTime(LocalDateTime.of(2026, 11, 14, 10, 0), 8, 17))
    }

    @Test
    fun classificacaoInicialDosApps() {
        assertEquals(Group.VIDEO, Rules.classify("com.google.android.youtube"))
        assertEquals(Group.COMM, Rules.classify("com.whatsapp"))
        assertEquals(Group.BANK, Rules.classify("com.nu.production"))
        assertEquals(Group.OTHER, Rules.classify("com.instagram.android"))
        assertEquals(Group.OTHER, Rules.classify("com.android.chrome"))
    }
}
