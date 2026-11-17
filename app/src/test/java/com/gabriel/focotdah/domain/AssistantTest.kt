package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantTest {
    private val apps = listOf(
        "com.google.android.youtube" to "YouTube", "com.mercadolibre" to "Mercado Livre",
        "com.whatsapp" to "WhatsApp", "com.spotify.music" to "Spotify", "com.instagram.android" to "Instagram"
    )
    private val tasks = listOf("ingles" to "Inglês", "mensagens" to "Mensagens e ligações")
    private val quicks = listOf("Ana", "Luz do quarto")
    private fun p(s: String) = Assistant.parse(s, apps, tasks, quicks)

    @Test fun youtubeSearchWithMinutes() =
        assertEquals(Ask.Search("youtube", "culto de hoje", 10), p("YouTube, culto de hoje, 10 minutos"))

    @Test fun buyOnMercadoLivre() =
        assertEquals(Ask.Search("ml", "torneira", null), p("comprar torneira no Mercado Livre"))

    @Test fun ideaWithText() = assertEquals(Ask.Idea("comprar fralda"), p("ideia, comprar fralda"))
    @Test fun ideaAlone() = assertEquals(Ask.IdeaMode, p("ideia"))
    @Test fun notices() = assertEquals(Ask.Go("notices"), p("abrir os avisos"))
    @Test fun startTask() = assertEquals(Ask.StartTask("ingles"), p("começar inglês"))
    @Test fun finish() = assertEquals(Ask.FinishTask, p("terminei"))
    @Test fun nextNotConfusedByAgora() = assertEquals(Ask.Next, p("o que tenho agora"))
    @Test fun babySleeping() = assertEquals(Ask.BabyOff, p("o bebê dormiu"))
    @Test fun openAppWithMinutes() =
        assertEquals(Ask.OpenApp("com.whatsapp", "", 15, false), p("abrir WhatsApp por 15 minutos"))
    @Test fun quickContact() = assertEquals(Ask.QuickOpen("Ana"), p("fala com a Ana"))
    @Test fun mapsRoute() = assertEquals(Ask.Search("maps", "padaria", null), Assistant.parse("como chegar na padaria", apps + ("com.google.android.apps.maps" to "Maps")))
    @Test fun shortAnswers() {
        assertEquals(Ask.Yes, p("sim"))
        assertEquals(Ask.No, p("não"))
        assertEquals(Ask.Minutes(10), p("dez minutos"))
        assertEquals(Ask.Minutes(15), p("quinze"))
    }
    @Test fun unknown() = assertTrue(p("blablabla") is Ask.Unknown)
    @Test fun minutesClamp() {
        assertEquals(5, Assistant.minutes(1))
        assertEquals(10, Assistant.minutes(9))
        assertEquals(20, Assistant.minutes(60))
    }
    @Test fun steps() {
        assertEquals(Step.PURPOSE, Assistant.nextStep(true, "", null))
        assertEquals(Step.MINUTES, Assistant.nextStep(true, "culto", null))
        assertEquals(Step.DONE, Assistant.nextStep(true, "culto", 10))
        assertEquals(Step.DONE, Assistant.nextStep(false, "", null))
    }
    @Test fun phrasesVary() {
        assertTrue(Phrases.count("hello") > 2)
        assertEquals("Abrindo YouTube.", Phrases.say("opening", 0, "YouTube"))
    }

    // ---------- 6.16: falar de forma mais fluida ----------
    @Test fun nicknameZapWithDiminutive() =
        assertEquals(Ask.OpenApp("com.whatsapp", "", 10, false), p("zap por dez minutinhos"))
    @Test fun compoundNumber() = assertEquals(Ask.Minutes(20), p("vinte e cinco minutos"))
    @Test fun numberWithFiller() = assertEquals(Ask.Minutes(5), p("pode ser cinco"))
    @Test fun quarterOfHour() = assertEquals(Ask.Minutes(15), p("um quarto de hora"))
    @Test fun halfHourDiminutive() = assertEquals(Ask.Minutes(20), p("meia horinha"))
    @Test fun leadingBelezaIsDropped() = assertEquals(Ask.OpenApp("com.whatsapp", "", null, false), p("beleza, abre o zap"))
    @Test fun boraTask() = assertEquals(Ask.StartTask("ingles"), p("bora inglês"))
    @Test fun vouFazerTask() = assertEquals(Ask.StartTask("ingles"), p("vou fazer inglês agora"))
    @Test fun finishNamedColloquial() = assertEquals(FinishNamedAsk("ingles"), p("já acabei o inglês"))
    @Test fun finishTaPronto() = assertEquals(Ask.FinishTask, p("tá pronto"))
    @Test fun reminderWithMe() = assertEquals(Ask.Idea("ligar pro médico"), p("me lembra de ligar pro médico"))
    @Test fun reminderDontForget() = assertEquals(Ask.Idea("comprar fralda"), p("não esquece de comprar fralda"))
    @Test fun greetingThenHow() = assertEquals(Ask.Chat("how"), p("opa, tudo bem?"))
    @Test fun struggleHeadFull() = assertEquals(Ask.Chat("struggle"), p("tô com a cabeça cheia"))
    @Test fun praiseZerei() = assertEquals(Ask.Chat("praise"), p("zerei a lista"))
    @Test fun clockVariant() = assertEquals(Ask.Clock, p("que hora é"))
    @Test fun nextVariant() = assertEquals(Ask.Next, p("o que eu preciso fazer"))
    @Test fun openSearchWithFillerMinutes() =
        assertEquals(Ask.Search("youtube", "piano", 10), p("abre o youtube pra ver piano por uns dez minutinhos"))
}
