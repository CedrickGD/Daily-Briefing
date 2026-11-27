package com.cedrickgd.morgenbriefing.listen

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The online voices against the real service. Off in the normal test run; start it with
 *
 *     MB_LIVE=1 ./gradlew.bat testDebugUnitTest --tests '*OnlineVoiceLiveTest*' --rerun
 *
 * `MB_VOICE_DIR` (optional) receives one MP3 per voice for listening.
 */
class OnlineVoiceLiveTest {
    private val live: Boolean get() = System.getProperty("live") == "true" || System.getenv("MB_LIVE") == "1"
    private val http = OkHttpClient()

    @Test
    fun `every offered voice is in the service's list with the gender the app shows`() {
        assumeTrue("set MB_LIVE=1", live)
        val request = Request.Builder()
            .url(EdgeEndpoint.voiceListUrl(EdgeToken.generate(System.currentTimeMillis() / 1000)))
            .header("User-Agent", EdgeEndpoint.USER_AGENT)
            .build()
        val body = http.newCall(request).execute().use { response ->
            assertEquals(200, response.code)
            response.body.string()
        }
        val genders = Json.parseToJsonElement(body).jsonArray.associate {
            val voice = it.jsonObject
            voice.getValue("ShortName").jsonPrimitive.content to voice.getValue("Gender").jsonPrimitive.content
        }
        OnlineVoiceCatalog.ALL.forEach { voice ->
            val expected = if (voice.gender == VoiceGender.FEMALE) "Female" else "Male"
            assertEquals("${voice.shortName} in the service's list", expected, genders[voice.shortName])
        }
    }

    @Test
    fun `every offered voice speaks its sample`() {
        assumeTrue("set MB_LIVE=1", live)
        val client = EdgeClient(http)
        val out = System.getenv("MB_VOICE_DIR")?.let(::File)?.also { it.mkdirs() }
        val samples = mapOf(
            "de" to "Guten Morgen! So klingt diese Stimme, wenn sie dir deine Nachrichten vorliest.",
            "en" to "Good morning! This is how this voice sounds when it reads you your news.",
            "fr" to "Bonjour ! Voici comment cette voix te lit tes actualités.",
            "es" to "¡Buenos días! Así suena esta voz cuando te lee tus noticias.",
            "it" to "Buongiorno! Così suona questa voce quando ti legge le notizie.",
        )
        OnlineVoiceCatalog.ALL.forEach { voice ->
            val text = samples[voice.language] ?: "1, 2, 3."
            val ssml = EdgeSsml.build(text, voice.shortName, rate = 1.25f, pitch = 1.1f)
            val started = System.currentTimeMillis()
            val mp3 = client.synthesize(ssml)
            println("${voice.language} ${voice.shortName}: ${mp3.size} bytes in ${System.currentTimeMillis() - started} ms")
            assertTrue("${voice.shortName} answers with MP3", mp3.size > 2_000 && isMp3(mp3))
            out?.let { File(it, "${voice.language}-${voice.shortName}.mp3").writeBytes(mp3) }
        }
    }

    private fun isMp3(bytes: ByteArray): Boolean =
        (bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0) || String(bytes, 0, 3, Charsets.US_ASCII) == "ID3"
}
