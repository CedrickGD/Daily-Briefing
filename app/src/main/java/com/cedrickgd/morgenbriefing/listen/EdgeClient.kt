package com.cedrickgd.morgenbriefing.listen

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.SecureRandom
import java.util.Date
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Why an online voice did not answer; the caller reads on with an offline voice. */
internal class OnlineVoiceException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Speaks to Microsoft Edge's "Read Aloud" service ([EdgeEndpoint]): one WebSocket per request,
 * the format and the text go up, an MP3 comes back piece by piece while the service is still
 * speaking. The service refuses a token made with a wrong clock (HTTP 403); the client then takes
 * the time from the answer's `Date` header and asks once more.
 */
internal class EdgeClient(
    http: OkHttpClient,
    private val now: () -> Long = System::currentTimeMillis,
    /** Builds the address (tests point it at a local server). */
    private val url: (connectionId: String, token: String) -> String = EdgeEndpoint::socketUrl,
    /** How long the service may stay silent, before the first piece and between pieces. */
    private val timeoutMs: Long = TIMEOUT_MS,
) {
    private val client: OkHttpClient = http.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val random = SecureRandom()

    /** Seconds the server's clock is ahead of the phone's, learned from a refused request. */
    @Volatile private var skewSeconds = 0L

    /** Asks for [ssml] ([EdgeSsml.build]); the audio is read from the returned stream. Returns at once. */
    fun open(ssml: String, cancelled: () -> Boolean = { false }): EdgeStream = Stream(ssml, cancelled)

    /** The whole MP3 for [ssml]; blocks until the service has finished. Throws [OnlineVoiceException]. */
    fun synthesize(ssml: String, cancelled: () -> Boolean = { false }): ByteArray {
        val stream = open(ssml, cancelled)
        val audio = ByteArrayOutputStream(64 * 1024)
        while (true) audio.write(stream.read() ?: break)
        return audio.toByteArray()
    }

    /** The answer to one request. Read from one thread; [cancel] from any. */
    interface EdgeStream {
        /**
         * The next piece of the MP3, waiting for it; null once the service has sent everything.
         * Throws [OnlineVoiceException] without network, on a refusal, on silence longer than the
         * time limit, when cancelled, or when the service ends without any audio.
         */
        fun read(): ByteArray?

        /** Hangs up; a waiting [read] fails. */
        fun cancel()
    }

    private sealed interface Event {
        class Audio(val data: ByteArray) : Event
        data object End : Event
        class Failed(val reason: String, val cause: Throwable? = null, val refused: Boolean = false, val serverSeconds: Long? = null) : Event
    }

    private inner class Stream(private val ssml: String, private val cancelled: () -> Boolean) : EdgeStream {
        private val events = LinkedBlockingQueue<Event>()
        @Volatile private var socket: WebSocket? = null
        @Volatile private var hungUp = false
        private var retried = false
        private var received = false
        private var finished = false
        private var lastEvent = System.nanoTime()

        init {
            connect()
        }

        override fun read(): ByteArray? {
            if (finished) return null
            while (true) {
                val event = events.poll(POLL_MS, TimeUnit.MILLISECONDS)
                if (event == null) {
                    if (hungUp || cancelled()) fail("cancelled")
                    if (System.nanoTime() - lastEvent > TimeUnit.MILLISECONDS.toNanos(timeoutMs)) fail("no answer within ${timeoutMs / 1000} s")
                    continue
                }
                lastEvent = System.nanoTime()
                when (event) {
                    is Event.Audio -> {
                        received = true
                        return event.data
                    }
                    Event.End -> {
                        if (!received) fail("the service sent no audio")
                        finished = true
                        return null
                    }
                    is Event.Failed -> {
                        // A refused token is most often a wrong clock: correct it once from the server's own time.
                        if (event.refused && event.serverSeconds != null && !retried && !received) {
                            retried = true
                            skewSeconds = event.serverSeconds - now() / 1000
                            connect()
                            continue
                        }
                        fail(event.reason, event.cause)
                    }
                }
            }
        }

        override fun cancel() {
            hungUp = true
            socket?.cancel()
        }

        private fun fail(reason: String, cause: Throwable? = null): Nothing {
            finished = true
            socket?.cancel()
            throw OnlineVoiceException(reason, cause)
        }

        private fun connect() {
            val token = EdgeToken.generate(now() / 1000 + skewSeconds)
            val request = Request.Builder()
                .url(url(hex(16), token))
                .header("Pragma", "no-cache")
                .header("Cache-Control", "no-cache")
                .header("Origin", EdgeEndpoint.ORIGIN)
                .header("User-Agent", EdgeEndpoint.USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Cookie", "muid=${hex(16)};")
                .build()
            lastEvent = System.nanoTime()
            socket = client.newWebSocket(request, Listener())
        }

        private inner class Listener : WebSocketListener() {
            /** Only the socket of the latest attempt speaks for the stream. */
            private fun current(webSocket: WebSocket) = webSocket === socket || socket == null

            override fun onOpen(webSocket: WebSocket, response: Response) {
                val time = Date(now() + skewSeconds * 1000)
                webSocket.send(EdgeFrames.config(time))
                webSocket.send(EdgeFrames.ssml(hex(16).lowercase(), time, ssml))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (EdgeFrames.textPath(text) == "turn.end") {
                    events += Event.End
                    webSocket.close(NORMAL_CLOSURE, null)
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                when (val frame = EdgeFrames.binary(bytes.toByteArray())) {
                    is EdgeFrames.Binary.Audio -> events += Event.Audio(frame.data.copyOfRange(frame.offset, frame.offset + frame.length))
                    EdgeFrames.Binary.End -> Unit
                    is EdgeFrames.Binary.Invalid -> {
                        events += Event.Failed("unexpected answer: ${frame.reason}")
                        webSocket.cancel()
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                // After "turn.end" this is the service's goodbye; before it, the service gave up.
                events += Event.Failed("closed early ($code $reason)")
                webSocket.close(NORMAL_CLOSURE, null)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!current(webSocket)) return
                val code = response?.code
                events += Event.Failed(
                    reason = if (code != null) "HTTP $code" else t.javaClass.simpleName + ": " + t.message.orEmpty(),
                    cause = t,
                    refused = code == 403,
                    serverSeconds = response?.headers?.getDate("Date")?.time?.div(1000),
                )
            }
        }
    }

    private fun hex(bytes: Int): String {
        val buffer = ByteArray(bytes).also(random::nextBytes)
        return buffer.joinToString("") { "%02X".format(it) }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 6_000L

        /** The first piece comes within a second on a good line; after this long the line is as good as dead. */
        const val TIMEOUT_MS = 8_000L
        const val POLL_MS = 100L
        const val NORMAL_CLOSURE = 1000
    }
}
