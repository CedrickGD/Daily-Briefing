package com.cedrickgd.morgenbriefing.listen

import com.cedrickgd.morgenbriefing.data.model.ListenSettings
import com.cedrickgd.morgenbriefing.data.model.VoicePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which voice reads, and what takes over: online, stored on the phone, the phone's own. */
class VoiceRoutesTest {
    private val thorsten = "de_DE-thorsten-high"
    private val linda = "en_US-ljspeech-medium"
    private val norman = "en_US-norman-medium"

    private fun means(online: Boolean = true, installed: Set<String> = setOf(thorsten), device: Boolean = true, slow: Boolean = false, broken: Set<String> = emptySet()) =
        VoiceMeans(online = online, installed = installed, deviceVoices = device, slowPhone = slow, broken = broken)

    private fun kinds(plan: VoicePlan) = plan.routes.map { it.kind }

    private fun names(plan: VoicePlan) = plan.routes.map {
        when (it) {
            is VoiceRoute.Online -> it.voice.shortName
            is VoiceRoute.Device -> it.voice.id
            is VoiceRoute.Phone -> it.voiceName ?: "phone"
        }
    }

    @Test
    fun `nothing chosen reads online, then with the stored voice, then with the phone`() {
        val plan = VoiceRoutes.plan("de", ListenSettings(), means(), "DE")
        assertEquals(listOf("de-DE-TanjaNeural", thorsten, "phone"), names(plan))
        assertFalse(plan.onlineMissed)
    }

    @Test
    fun `without a connection the stored voice reads and the plan says an online voice was missed`() {
        val plan = VoiceRoutes.plan("de", ListenSettings(), means(online = false), "DE")
        assertEquals(listOf(thorsten, "phone"), names(plan))
        assertTrue(plan.onlineMissed)
    }

    @Test
    fun `offline only takes every online voice out, also a chosen one, and misses nothing`() {
        val auto = VoiceRoutes.plan("de", ListenSettings(offlineOnly = true), means(), "DE")
        assertEquals(listOf(VoiceKind.DEVICE, VoiceKind.PHONE), kinds(auto))
        assertFalse(auto.onlineMissed)
        val chosen = ListenSettings(offlineOnly = true).withVoice("de", OnlineVoiceIds.choice("de-DE-ChristophNeural"))
        val plan = VoiceRoutes.plan("de", chosen, means(), "DE")
        assertEquals(listOf(thorsten, "phone"), names(plan))
        assertFalse(plan.onlineMissed)
    }

    @Test
    fun `a chosen online voice reads, and hands over to offline voices when it cannot`() {
        val settings = ListenSettings().withVoice("de", OnlineVoiceIds.choice("de-DE-ChristophNeural"))
        assertEquals(listOf("de-DE-ChristophNeural", thorsten, "phone"), names(VoiceRoutes.plan("de", settings, means(), "DE")))
        val offline = VoiceRoutes.plan("de", settings, means(online = false), "DE")
        assertEquals(listOf(thorsten, "phone"), names(offline))
        assertTrue(offline.onlineMissed)
    }

    @Test
    fun `an online voice the app no longer offers falls back to automatic offline reading`() {
        val settings = ListenSettings().withVoice("de", OnlineVoiceIds.choice("de-DE-KatjaNeural"))
        val plan = VoiceRoutes.plan("de", settings, means(), "DE")
        assertEquals(listOf(thorsten, "phone"), names(plan))
        assertFalse(plan.onlineMissed)
        // A voice of another language is not this language's voice either.
        val wrong = ListenSettings().withVoice("de", OnlineVoiceIds.choice("en-US-AvaNeural"))
        assertEquals(listOf(thorsten, "phone"), names(VoiceRoutes.plan("de", wrong, means(), "DE")))
    }

    @Test
    fun `a chosen stored voice reads without asking the network`() {
        val settings = ListenSettings().withVoice("en", NeuralVoiceIds.choice(norman))
        val plan = VoiceRoutes.plan("en", settings, means(installed = setOf(thorsten, linda, norman)), "US")
        assertEquals(listOf(norman, "phone"), names(plan))
        assertFalse(plan.onlineMissed)
    }

    @Test
    fun `a chosen stored voice that is deleted, broken or unsupported hands over`() {
        val settings = ListenSettings().withVoice("en", NeuralVoiceIds.choice(norman))
        // Deleted: the other stored voice of the language.
        assertEquals(listOf(linda, "phone"), names(VoiceRoutes.plan("en", settings, means(installed = setOf(linda)), "US")))
        // Did not load in this process.
        assertEquals(
            listOf(linda, "phone"),
            names(VoiceRoutes.plan("en", settings, means(installed = setOf(linda, norman), broken = setOf(norman)), "US")),
        )
        // No speech library for this phone: only the phone's own voice is left.
        assertEquals(listOf("phone"), names(VoiceRoutes.plan("en", settings, means(installed = setOf(linda, norman), device = false), "US")))
    }

    @Test
    fun `a stored voice an earlier version offered reads like automatic`() {
        for (gone in listOf("de_DE-kerstin-low", "de_DE-thorsten-medium")) {
            val settings = ListenSettings().withVoice("de", NeuralVoiceIds.choice(gone))
            assertEquals(listOf("de-DE-TanjaNeural", thorsten, "phone"), names(VoiceRoutes.plan("de", settings, means(), "DE")))
            assertEquals(listOf("de-DE-TanjaNeural", "phone"), names(VoiceRoutes.plan("de", settings, means(slow = true), "DE")))
        }
    }

    @Test
    fun `a chosen voice of the phone reads alone`() {
        val settings = ListenSettings().withVoice("de", "de-de-x-deb-local")
        val plan = VoiceRoutes.plan("de", settings, means(), "DE")
        assertEquals(listOf("de-de-x-deb-local"), names(plan))
        assertFalse(plan.onlineMissed)
    }

    @Test
    fun `automatic follows the preferred gender in every kind`() {
        val male = ListenSettings(voicePreference = VoicePreference.MALE)
        assertEquals("de-DE-ChristophNeural", names(VoiceRoutes.plan("de", male, means(), "DE")).first())
        val female = ListenSettings(voicePreference = VoicePreference.FEMALE, offlineOnly = true)
        assertEquals(linda, names(VoiceRoutes.plan("en", female, means(installed = setOf(linda, norman)), "US")).first())
        assertEquals(norman, names(VoiceRoutes.plan("en", male.copy(offlineOnly = true), means(installed = setOf(linda, norman)), "US")).first())
    }

    @Test
    fun `automatic prefers an online voice of the edition's country`() {
        assertEquals("en-GB-SoniaNeural", names(VoiceRoutes.plan("en", ListenSettings(), means(), "GB")).first())
        assertEquals("en-US-AvaNeural", names(VoiceRoutes.plan("en", ListenSettings(), means(), "US")).first())
        assertEquals("de-AT-IngridNeural", names(VoiceRoutes.plan("de", ListenSettings(), means(), "AT")).first())
        // A country without voices of its own: the first one listed.
        assertEquals("de-DE-TanjaNeural", names(VoiceRoutes.plan("de", ListenSettings(), means(), "CH")).first())
    }

    @Test
    fun `a slow phone never picks a stored voice by itself, but reads with a chosen one`() {
        assertEquals(listOf("phone"), names(VoiceRoutes.plan("de", ListenSettings(), means(online = false, slow = true), "DE")))
        val chosen = ListenSettings().withVoice("de", NeuralVoiceIds.choice(thorsten))
        assertEquals(listOf(thorsten, "phone"), names(VoiceRoutes.plan("de", chosen, means(online = false, slow = true), "DE")))
    }

    @Test
    fun `a language without online or stored voices reads with the phone`() {
        val plan = VoiceRoutes.plan("fi", ListenSettings(), means(), "FI")
        assertEquals(listOf("phone"), names(plan))
        assertFalse(plan.onlineMissed)
    }

    @Test
    fun `the online catalog has a few voices per language, each named once, female and male`() {
        val all = OnlineVoiceCatalog.ALL
        assertEquals(all.size, all.map { it.language to it.shortName }.distinct().size)
        listOf("de", "en", "fr", "es", "it").forEach { language ->
            val voices = OnlineVoiceCatalog.forLanguage(language)
            assertTrue("$language: ${voices.size}", voices.size in 2..4)
            assertEquals(setOf(VoiceGender.FEMALE, VoiceGender.MALE), voices.map { it.gender }.toSet())
        }
        all.forEach { voice ->
            assertTrue(voice.shortName, Regex("""[a-z]{2}-[A-Z]{2}-[A-Za-z]+Neural""").matches(voice.shortName))
            // A voice reads its own language: the slow multilingual voices stay out.
            assertTrue(voice.shortName.startsWith(voice.language + "-"))
            assertFalse(voice.shortName.contains("Multilingual"))
            assertTrue(voice.name.isNotBlank())
        }
        assertEquals("online:de-DE-TanjaNeural", OnlineVoiceIds.choice("de-DE-TanjaNeural"))
        assertEquals("de-DE-TanjaNeural", OnlineVoiceIds.nameOf("online:de-DE-TanjaNeural"))
        assertNull(OnlineVoiceIds.nameOf("neural:de_DE-thorsten-high"))
        assertNull(OnlineVoiceIds.nameOf("online:"))
        assertNull(OnlineVoiceIds.nameOf(null))
        assertEquals("AT", OnlineVoiceCatalog.find("de", "de-AT-JonasNeural")?.country)
    }
}
