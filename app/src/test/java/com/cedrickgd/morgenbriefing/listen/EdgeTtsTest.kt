package com.cedrickgd.morgenbriefing.listen

import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.ByteString.Companion.toByteString
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.Date

/** The wire format of the online voices: token, request text, message framing, chunking, and the client against a fake service. */
class EdgeTtsTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ---- Token ----

    @Test
    fun `the token matches edge-tts for fixed clock values`() {
        // Reference values from edge-tts 7.3.1 (drm.generate_sec_ms_gec_v2).
        assertEquals(
            "2CD23A2CA0B2595A-F3C846C370E05F9CC83ACC5F995C5F5D87A4D0F14CE8936A0F902E64099E38A2",
            EdgeToken.generate(1_700_000_000),
        )
        assertEquals(
            "BFE6188A7896C4F9-B03F014DB7BFE797F98351CA3A0ECFA29FE7968D33F06C7F658085A66E837104",
            EdgeToken.generate(1_763_980_000),
        )
        assertEquals(
            "6521DCC55F99AAD7-6D04852628E3DF4D0EF33213239BDC3C48750FE37FE5E4591F28C209CE0A3FA2",
            EdgeToken.generate(1_795_000_123),
        )
    }

    @Test
    fun `the token stays the same within five minutes and changes after`() {
        val start = 1_763_980_200L // a multiple of 300 past the Windows epoch offset
        assertEquals(EdgeToken.generate(start), EdgeToken.generate(start + 299))
        assertFalse(EdgeToken.generate(start) == EdgeToken.generate(start + 300))
        assertTrue(Regex("[0-9A-F]{16}-[0-9A-F]{64}").matches(EdgeToken.generate(start)))
    }

    @Test
    fun `the socket address carries the client token, a connection id and the token version`() {
        val url = EdgeEndpoint.socketUrl("ABCDEF", "TOKEN")
        assertTrue(url.startsWith("https://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?"))
        assertTrue("TrustedClientToken=6A5AA1D4EAFF4E9FB37E23D68491D6F4" in url)
        assertTrue("ConnectionId=ABCDEF" in url)
        assertTrue("Sec-MS-GEC=TOKEN" in url)
        assertTrue("Sec-MS-GEC-Version=2-143.0.3650.75" in url)
    }

    // ---- Request text ----

    @Test
    fun `the request names the voice the way the browser does`() {
        assertEquals("Microsoft Server Speech Text to Speech Voice (de-DE, TanjaNeural)", EdgeSsml.voiceName("de-DE-TanjaNeural"))
        assertEquals(
            "Microsoft Server Speech Text to Speech Voice (en-US, AvaMultilingualNeural)",
            EdgeSsml.voiceName("en-US-AvaMultilingualNeural"),
        )
        // A voice of a region inside a country keeps the region with the locale.
        assertEquals("Microsoft Server Speech Text to Speech Voice (zh-CN-liaoning, XiaobeiNeural)", EdgeSsml.voiceName("zh-CN-liaoning-XiaobeiNeural"))
    }

    @Test
    fun `speed and pitch of the settings become relative prosody`() {
        assertEquals("+0%", EdgeSsml.percent(1f))
        assertEquals("+25%", EdgeSsml.percent(1.25f))
        assertEquals("+100%", EdgeSsml.percent(2f))
        assertEquals("-50%", EdgeSsml.percent(0.5f))
        assertEquals("-20%", EdgeSsml.percent(0.8f))
        assertEquals("+10%", EdgeSsml.percent(1.1f))
        // Out of range is clamped, never sent.
        assertEquals("+100%", EdgeSsml.percent(9f))
        val ssml = EdgeSsml.build("Hallo", "de-DE-TanjaNeural", rate = 1.5f, pitch = 0.9f)
        assertTrue("<prosody pitch='-10%' rate='+50%' volume='+0%'>Hallo</prosody>" in ssml)
        assertTrue(ssml.startsWith("<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='en-US'>"))
        assertTrue(ssml.endsWith("</voice></speak>"))
    }

    @Test
    fun `text is escaped and control characters become spaces`() {
        val ssml = EdgeSsml.build("AT&T <b>sagt</b> \"nein\" – 'doch'\u000B!", "de-DE-TanjaNeural", 1f, 1f)
        assertTrue("AT&amp;T &lt;b&gt;sagt&lt;/b&gt; &quot;nein&quot; – &apos;doch&apos; !" in ssml)
        assertEquals("a b\nc\td", EdgeSsml.clean("a\u0001b\nc\td"))
    }

    // ---- Framing ----

    @Test
    fun `the two messages the app sends look like the browser's`() {
        val time = Date(1_795_511_702_000L)
        val stamp = EdgeFrames.timestamp(time)
        assertTrue(Regex("""[A-Z][a-z]{2} [A-Z][a-z]{2} \d{2} \d{4} \d{2}:\d{2}:\d{2} GMT\+0000 \(Coordinated Universal Time\)""").matches(stamp))
        val config = EdgeFrames.config(time)
        assertTrue(config.startsWith("X-Timestamp:$stamp\r\nContent-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n{"))
        assertTrue(""""outputFormat":"audio-24khz-48kbitrate-mono-mp3"""" in config)
        assertEquals("speech.config", EdgeFrames.textPath(config))
        val request = EdgeFrames.ssml("abc123", time, "<speak/>")
        assertEquals("X-RequestId:abc123\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${stamp}Z\r\nPath:ssml\r\n\r\n<speak/>", request)
        assertEquals("ssml", EdgeFrames.textPath(request))
    }

    @Test
    fun `text messages are told apart by their path`() {
        assertEquals("turn.start", EdgeFrames.textPath("X-RequestId:1\r\nContent-Type:application/json; charset=utf-8\r\nPath:turn.start\r\n\r\n{}"))
        assertEquals("turn.end", EdgeFrames.textPath("X-RequestId:1\r\nPath:turn.end\r\n\r\n{}"))
        assertNull(EdgeFrames.textPath("no headers here"))
    }

    @Test
    fun `a binary message is its header length, headers and audio`() {
        val audio = byteArrayOf(-1, -13, 100, 0, 5, 6)
        val parsed = EdgeFrames.binary(audioFrame(audio))
        assertTrue(parsed is EdgeFrames.Binary.Audio)
        parsed as EdgeFrames.Binary.Audio
        assertArrayEquals(audio, parsed.data.copyOfRange(parsed.offset, parsed.offset + parsed.length))
        assertEquals(EdgeFrames.Binary.End, EdgeFrames.binary(frame("X-RequestId:1\r\nPath:audio\r\n", ByteArray(0))))
    }

    @Test
    fun `broken binary messages are refused`() {
        assertTrue(EdgeFrames.binary(byteArrayOf(0)) is EdgeFrames.Binary.Invalid)
        assertTrue(EdgeFrames.binary(byteArrayOf(0, 50, 1, 2)) is EdgeFrames.Binary.Invalid)
        assertTrue(EdgeFrames.binary(frame("Path:turn.start\r\n", byteArrayOf(1))) is EdgeFrames.Binary.Invalid)
        assertTrue(EdgeFrames.binary(frame("Path:audio\r\nContent-Type:audio/mpeg\r\n", ByteArray(0))) is EdgeFrames.Binary.Invalid)
        assertTrue(EdgeFrames.binary(frame("Path:audio\r\n", byteArrayOf(1))) is EdgeFrames.Binary.Invalid)
        assertTrue(EdgeFrames.binary(frame("Path:audio\r\nContent-Type:audio/webm\r\n", byteArrayOf(1))) is EdgeFrames.Binary.Invalid)
    }

    // ---- Chunking ----

    @Test
    fun `a part is requested sentence by sentence, the first one alone`() {
        val text = "Erster Satz. Zweiter Satz ist hier. Dritter Satz folgt. Und noch ein vierter."
        val ranges = EdgeChunks.ranges(text)
        assertEquals("Erster Satz. ", text.substring(ranges[0].first, ranges[0].second))
        assertEquals(2, ranges.size)
        // Nothing is lost and nothing is read twice.
        assertEquals(0, ranges.first().first)
        assertEquals(text.length, ranges.last().second)
        ranges.zipWithNext().forEach { (a, b) -> assertEquals(a.second, b.first) }
    }

    @Test
    fun `sentences are joined up to the target length, long ones cut at a space`() {
        val sentence = "Dies ist ein Satz mit genau so vielen Wörtern, dass er rund hundert Zeichen lang wird, ungefähr. "
        val text = sentence.repeat(9).trim()
        val ranges = EdgeChunks.ranges(text)
        assertTrue(ranges.size >= 4)
        ranges.forEach { (start, end) -> assertTrue(end - start <= EdgeChunks.TARGET + sentence.length) }
        val endless = "wort ".repeat(700).trim()
        val cut = EdgeChunks.ranges(endless)
        assertTrue(cut.size >= 3)
        cut.forEach { (start, end) -> assertTrue(end - start <= EdgeChunks.LIMIT) }
        assertEquals(endless, cut.joinToString("") { endless.substring(it.first, it.second) })
        assertTrue(EdgeChunks.ranges("   ").isEmpty())
    }

    // ---- Client against a fake service ----

    @Test
    fun `the client sends format and text and collects the audio until the turn ends`() {
        val received = mutableListOf<String>()
        server.enqueue(
            MockResponse().withWebSocketUpgrade(
                object : Service() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        synchronized(received) { received += text }
                        if (EdgeFrames.textPath(text) != "ssml") return
                        webSocket.send("X-RequestId:1\r\nPath:turn.start\r\n\r\n{}")
                        webSocket.send(audioFrame(byteArrayOf(1, 2, 3)).toByteString())
                        webSocket.send(audioFrame(byteArrayOf(4, 5)).toByteString())
                        webSocket.send(frame("X-RequestId:1\r\nPath:audio\r\n", ByteArray(0)).toByteString())
                        webSocket.send("X-RequestId:1\r\nPath:turn.end\r\n\r\n{}")
                    }
                },
            ),
        )
        val audio = client().synthesize("<speak>Hallo</speak>")
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), audio)
        val request = server.takeRequest()
        assertTrue(request.path!!.contains("Sec-MS-GEC=" + EdgeToken.generate(NOW / 1000)))
        assertEquals(EdgeEndpoint.ORIGIN, request.getHeader("Origin"))
        assertTrue(request.getHeader("Cookie")!!.startsWith("muid="))
        synchronized(received) {
            assertEquals("speech.config", EdgeFrames.textPath(received[0]))
            assertTrue(received[1].endsWith("<speak>Hallo</speak>"))
        }
    }

    @Test
    fun `a refusal corrects the clock from the answer and tries once more`() {
        val serverTime = Date(NOW + 3_600_000L)
        server.enqueue(MockResponse().setResponseCode(403).setHeader("Date", httpDate(serverTime)))
        server.enqueue(
            MockResponse().withWebSocketUpgrade(
                object : Service() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        if (EdgeFrames.textPath(text) != "ssml") return
                        webSocket.send(audioFrame(byteArrayOf(9)).toByteString())
                        webSocket.send("Path:turn.end\r\n\r\n{}")
                    }
                },
            ),
        )
        assertArrayEquals(byteArrayOf(9), client().synthesize("<speak/>"))
        server.takeRequest()
        val second = server.takeRequest()
        assertTrue(second.path!!.contains("Sec-MS-GEC=" + EdgeToken.generate(serverTime.time / 1000)))
    }

    @Test
    fun `refusals, silence and a turn without audio fail with a reason`() {
        server.enqueue(MockResponse().setResponseCode(403))
        expectFailure("HTTP 403") { client().synthesize("<speak/>") }

        server.enqueue(
            MockResponse().withWebSocketUpgrade(
                object : Service() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        if (EdgeFrames.textPath(text) == "ssml") webSocket.send("Path:turn.end\r\n\r\n{}")
                    }
                },
            ),
        )
        expectFailure("no audio") { client().synthesize("<speak/>") }

        server.enqueue(MockResponse().withWebSocketUpgrade(Service()))
        expectFailure("no answer") { client(timeoutMs = 400).synthesize("<speak/>") }

        server.enqueue(MockResponse().withWebSocketUpgrade(Service()))
        expectFailure("cancelled") { client().synthesize("<speak/>") { true } }

        server.enqueue(
            MockResponse().withWebSocketUpgrade(
                object : Service() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        webSocket.close(1011, "busy")
                    }
                },
            ),
        )
        expectFailure("closed early") { client().synthesize("<speak/>") }
    }

    @Test
    fun `without a server the client fails instead of waiting`() {
        val gone = server.url("/").toString()
        server.shutdown()
        val client = EdgeClient(OkHttpClient(), now = { NOW }, url = { _, _ -> gone })
        expectFailure("") { client.synthesize("<speak/>") }
    }

    /** The fake service's side of a socket: answers the client's goodbye, so the server can shut down. */
    private open class Service : WebSocketListener() {
        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
        }
    }

    private fun client(timeoutMs: Long = 5_000) = EdgeClient(
        OkHttpClient(),
        now = { NOW },
        url = { id, token -> server.url("/edge/v1?ConnectionId=$id&Sec-MS-GEC=$token").toString() },
        timeoutMs = timeoutMs,
    )

    private fun expectFailure(reason: String, block: () -> Unit) {
        try {
            block()
            fail("expected a failure with \"$reason\"")
        } catch (e: OnlineVoiceException) {
            assertTrue("${e.message} should contain $reason", e.message.orEmpty().contains(reason))
        }
    }

    private fun audioFrame(audio: ByteArray): ByteArray =
        frame("X-RequestId:1\r\nContent-Type:audio/mpeg\r\nX-StreamId:7\r\nPath:audio\r\n", audio)

    private fun frame(headers: String, body: ByteArray): ByteArray {
        val head = headers.toByteArray(Charsets.US_ASCII)
        return byteArrayOf((head.size shr 8).toByte(), head.size.toByte()) + head + body
    }

    private fun httpDate(date: Date): String =
        java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("GMT") }.format(date)

    private companion object {
        const val NOW = 1_795_511_702_000L
    }
}
