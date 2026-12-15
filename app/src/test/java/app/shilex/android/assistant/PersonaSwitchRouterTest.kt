package app.shilex.android.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

class PersonaSwitchRouterTest {

    @Test
    fun detectsRafelSummonFromHinglishAndHindi() {
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("bhai Rafel ko bula", AssistantPersona.Jarvis))
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("bhai Raphael ko bulao", AssistantPersona.Jarvis))
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("Rafel se baat karwao please", AssistantPersona.Jarvis))
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("राफेल को बुलाओ", AssistantPersona.Jarvis))
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("भाई रफेल को बुला", AssistantPersona.Jarvis))
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("call Rafel", AssistantPersona.Jarvis))
        assertEquals(AssistantPersona.Rafel, PersonaSwitchRouter.detect("hey Rafel", AssistantPersona.Jarvis))
    }

    @Test
    fun detectsSwitchBackToJarvisFromRafel() {
        assertEquals(AssistantPersona.Jarvis, PersonaSwitchRouter.detect("Jarvis ko bula", AssistantPersona.Rafel))
        assertEquals(AssistantPersona.Jarvis, PersonaSwitchRouter.detect("bhai Jarvis ko bulao", AssistantPersona.Rafel))
        assertEquals(AssistantPersona.Jarvis, PersonaSwitchRouter.detect("जार्विस को बुलाओ", AssistantPersona.Rafel))
        assertEquals(AssistantPersona.Jarvis, PersonaSwitchRouter.detect("switch back to Jarvis", AssistantPersona.Rafel))
        assertEquals(AssistantPersona.Jarvis, PersonaSwitchRouter.detect("hey Jarvis", AssistantPersona.Rafel))
    }

    @Test
    fun ignoresSamePersonaAndDictationOrQuestions() {
        assertNull(PersonaSwitchRouter.detect("bhai Rafel ko bula", AssistantPersona.Rafel))
        assertNull(PersonaSwitchRouter.detect("Jarvis ko bula", AssistantPersona.Jarvis))
        assertNull(PersonaSwitchRouter.detect("send message to Rafel", AssistantPersona.Jarvis))
        assertNull(PersonaSwitchRouter.detect("whatsapp Raphael saying hello", AssistantPersona.Jarvis))
        assertNull(PersonaSwitchRouter.detect("Rafel kaun hai", AssistantPersona.Jarvis))
        assertNull(PersonaSwitchRouter.detect("what is battery percentage", AssistantPersona.Jarvis))
    }

    @Test
    fun instructionsKeepJarvisAndRafelDistinctWhilePreservingToolRules() {
        val now = ZonedDateTime.now()
        val jarvis = Instructions.build("auto", now, persona = AssistantPersona.Jarvis)
        val rafel = Instructions.build("auto", now, persona = AssistantPersona.Rafel)

        assertTrue(jarvis.contains("You are JARVIS"))
        assertTrue(jarvis.contains("main dekh raha hoon"))
        assertFalse(jarvis.contains("RAFEL"))

        assertTrue(rafel.contains("You are RAFEL"))
        assertTrue(rafel.contains("Boss"))
        assertTrue(rafel.contains("main dekh rahi hoon"))
        assertTrue(rafel.contains("Doing things on the phone"))
    }
}
