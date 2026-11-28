package com.cedrickgd.morgenbriefing.listen

import com.cedrickgd.morgenbriefing.data.model.ListenSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one voice picker of the settings: all kinds in one list, the right one marked, and MP3 framing for the online ones. */
class VoicePickerTest {
    private val thorsten = "de_DE-thorsten-high"
    private val linda = "en_US-ljspeech-medium"
    private val norman = "en_US-norman-medium"

    private val phone = listOf(
        VoiceInfo("de-de-x-deb-local", "de", "DE", quality = 400),
        VoiceInfo("de-de-x-nfh-local", "de", "DE", quality = 400),
        VoiceInfo("de-at-x-abc-local", "de", "AT", quality = 300),
        VoiceInfo("en-us-x-sfg-local", "en", "US", quality = 400),
    )

    private fun means(online: Boolean = true, installed: Set<String> = setOf(thorsten), device: Boolean = true) =
        VoiceMeans(online = online, installed = installed, deviceVoices = device)

    private fun stored(installed: Set<String> = setOf(thorsten), downloads: Map<String, NeuralDownload> = emptyMap(), failed: Map<String, NeuralFailure> = emptyMap()) =
        NeuralVoicesState(installed = installed, downloads = downloads, failed = failed, loaded = true)

    private fun build(language: String = "de", settings: ListenSettings = ListenSettings(), means: VoiceMeans = means(), state: NeuralVoicesState = stored()) =
        VoicePicker.build(language, settings, means, phone, state, if (language == "de") "DE" else "US")

    @Test
    fun `one list holds online voices, then stored ones, and the phone's own apart`() {
        val model = build()
        assertEquals(listOf(VoiceKind.ONLINE, VoiceKind.ONLINE, VoiceKind.ONLINE, VoiceKind.ONLINE, VoiceKind.DEVICE), model.voices.map { it.kind })
        assertEquals(listOf("de-de-x-deb-local", "de-de-x-nfh-local"), model.phone.map { it.key })
        assertEquals(listOf("de-at-x-abc-local"), model.phoneElsewhere.map { it.key })
        assertEquals(3, model.phoneCount)
        assertEquals(PickerVoice.Auto, model.selected)
        assertFalse(model.chosenMissing)
        assertEquals(VoiceKind.ONLINE, model.reading.kind)
        assertEquals(setOf(VoiceGender.FEMALE, VoiceGender.MALE), model.genders)
        assertFalse(model.empty)
    }

    @Test
    fun `the chosen voice of each kind is the marked one`() {
        val online = build(settings = ListenSettings().withVoice("de", "online:de-DE-ChristophNeural"))
        assertEquals("online:de-DE-ChristophNeural", online.selected.key)
        val device = build(settings = ListenSettings().withVoice("de", "neural:$thorsten"))
        assertEquals(VoiceKind.DEVICE, device.selected.kind)
        assertEquals(VoiceKind.DEVICE, device.reading.kind)
        // "Automatisch" would still read online: the row under it says so.
        assertEquals(VoiceKind.ONLINE, device.auto.kind)
        // The engine's "-network" twin of a listed voice is the same choice.
        val phoneChoice = build(settings = ListenSettings().withVoice("de", "de-de-x-nfh-network"))
        assertEquals("de-de-x-nfh-local", phoneChoice.selected.key)
        assertEquals("de-de-x-nfh-local", phoneChoice.readingPhone?.key)
    }

    @Test
    fun `offline only hides the online voices and a chosen one waits behind automatic`() {
        val model = build(settings = ListenSettings(offlineOnly = true).withVoice("de", "online:de-DE-TanjaNeural"))
        assertEquals(listOf(VoiceKind.DEVICE), model.voices.map { it.kind })
        assertEquals(PickerVoice.Auto, model.selected)
        // Hidden, not gone: no warning.
        assertFalse(model.chosenMissing)
        assertEquals(VoiceKind.DEVICE, model.reading.kind)
        assertFalse(model.onlineMissed)
    }

    @Test
    fun `a chosen voice that is gone is said to be missing and automatic is marked`() {
        val deleted = build(language = "en", settings = ListenSettings().withVoice("en", "neural:$norman"), state = stored(setOf(thorsten)))
        assertEquals(PickerVoice.Auto, deleted.selected)
        assertTrue(deleted.chosenMissing)
        // A voice an earlier version offered falls back to automatic without a warning.
        val retired = build(settings = ListenSettings().withVoice("de", "neural:de_DE-kerstin-low"))
        assertEquals(PickerVoice.Auto, retired.selected)
        assertFalse(retired.chosenMissing)
        assertFalse(build(settings = ListenSettings().withVoice("de", "neural:de_DE-thorsten-medium")).chosenMissing)
        assertTrue(build(settings = ListenSettings().withVoice("de", "de-de-x-gone-local")).chosenMissing)
    }

    @Test
    fun `without a connection the picker says who reads instead`() {
        val model = build(settings = ListenSettings().withVoice("de", "online:de-DE-TanjaNeural"), means = means(online = false))
        // The choice stays marked; the stored voice reads until the connection is back.
        assertEquals("online:de-DE-TanjaNeural", model.selected.key)
        assertTrue(model.onlineMissed)
        assertEquals(VoiceRoute.Device(NeuralVoiceCatalog.byId(thorsten)!!), model.reading)
    }

    @Test
    fun `stored voices show where their download stands`() {
        val coming = NeuralDownload(done = 8_000_000, total = 21_000_000)
        val model = build(
            language = "en",
            means = means(installed = setOf(thorsten)),
            state = stored(setOf(thorsten), downloads = mapOf(linda to coming), failed = mapOf(norman to NeuralFailure.NO_CONNECTION)),
        )
        val device = model.voices.filterIsInstance<PickerVoice.Device>().associateBy { it.voice.id }
        assertEquals(NeuralStatus.Downloading(coming), device.getValue(linda).status)
        assertEquals(NeuralStatus.Available(NeuralFailure.NO_CONNECTION), device.getValue(norman).status)
        assertFalse(device.getValue(linda).ready)
        // Neither can be chosen yet: only online voices and the phone's own have a gender to prefer.
        assertEquals(VoiceKind.ONLINE, model.reading.kind)
        val german = build().voices.filterIsInstance<PickerVoice.Device>().single()
        assertEquals(NeuralStatus.Installed(bundled = true), german.status)
        assertTrue(german.ready)
    }

    @Test
    fun `a download in progress outranks an old failure, and installed outranks both`() {
        val voice = NeuralVoiceCatalog.byId(linda)!!
        val download = NeuralDownload(1, 2)
        assertEquals(NeuralStatus.Available(), NeuralVoicesState().statusOf(voice))
        assertEquals(NeuralStatus.Available(NeuralFailure.SERVER), NeuralVoicesState(failed = mapOf(linda to NeuralFailure.SERVER)).statusOf(voice))
        assertEquals(
            NeuralStatus.Downloading(download),
            NeuralVoicesState(downloads = mapOf(linda to download), failed = mapOf(linda to NeuralFailure.SERVER)).statusOf(voice),
        )
        assertEquals(
            NeuralStatus.Installed(bundled = false),
            NeuralVoicesState(installed = setOf(linda), downloads = mapOf(linda to download)).statusOf(voice),
        )
        // The voice in the APK is installed whatever the disk says.
        assertEquals(NeuralStatus.Installed(bundled = true), NeuralVoicesState().statusOf(NeuralVoiceCatalog.byId(thorsten)!!))
        assertEquals(0.5f, download.fraction, 0.001f)
    }

    @Test
    fun `a phone without the speech library lists no stored voices`() {
        val model = build(means = means(device = false))
        assertTrue(model.voices.none { it.kind == VoiceKind.DEVICE })
        val alone = VoicePicker.build("fi", ListenSettings(), means(device = false), emptyList(), stored(), "FI")
        assertTrue(alone.empty)
        assertNull(alone.readingPhone)
    }

    // ---- MP3 framing (what the decoder is fed) ----

    /** One MPEG-2 Layer III frame at 24 kHz, 48 kbit/s, mono: 144 bytes, as the service sends them. */
    private fun frame(fill: Int): ByteArray = ByteArray(144) { fill.toByte() }.also {
        it[0] = 0xFF.toByte()
        it[1] = 0xF3.toByte()
        it[2] = 0x64
        it[3] = 0xC4.toByte()
    }

    @Test
    fun `the header of the service's audio is read correctly`() {
        val header = Mp3Header.parse(frame(0), 0)!!
        assertEquals(24_000, header.sampleRate)
        assertEquals(1, header.channels)
        assertEquals(144, header.frameBytes)
        assertEquals(576, header.samples)
        // MPEG-1, 128 kbit/s, 44.1 kHz, stereo.
        val cd = Mp3Header.parse(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00), 0)!!
        assertEquals(44_100, cd.sampleRate)
        assertEquals(2, cd.channels)
        assertEquals(417, cd.frameBytes)
        assertEquals(1152, cd.samples)
        assertNull(Mp3Header.parse(byteArrayOf(0x49, 0x44, 0x33, 0x04), 0))
        assertNull(Mp3Header.parse(byteArrayOf(0xFF.toByte(), 0xF3.toByte()), 0))
    }

    @Test
    fun `pieces of any size come out as whole frames`() {
        val stream = frame(1) + frame(2) + frame(3)
        listOf(1, 7, 100, 144, 145, 300, 1000).forEach { size ->
            val frames = Mp3Frames()
            var out = ByteArray(0)
            stream.toList().chunked(size).forEach { piece ->
                val whole = frames.add(piece.toByteArray())
                assertEquals("whole frames only (pieces of $size)", 0, whole.size % 144)
                out += whole
            }
            assertEquals("pieces of $size", stream.toList(), out.toList())
            assertEquals(24_000, frames.header?.sampleRate)
        }
    }

    @Test
    fun `a tag before the audio and stray bytes are skipped`() {
        val tag = byteArrayOf(0x49, 0x44, 0x33, 0x04, 0, 0, 0, 0, 0, 20) + ByteArray(20) { 0x55 }
        val frames = Mp3Frames()
        var out = frames.add(tag.copyOfRange(0, 12))
        out += frames.add(tag.copyOfRange(12, tag.size) + frame(1) + byteArrayOf(1, 2, 3))
        out += frames.add(frame(2))
        assertEquals((frame(1) + frame(2)).toList(), out.toList())
        assertTrue(Mp3Frames().add(ByteArray(0)).isEmpty())
    }
}
