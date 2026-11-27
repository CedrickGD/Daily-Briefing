package com.cedrickgd.morgenbriefing.listen

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The download of a stored voice from tap to "installed", and every way it can fail: each one with its reason and a second try. */
class VoiceDownloadTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var root: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val id = "de_DE-test-medium"

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
        root = temp.newFolder("neural-voices")
    }

    @After
    fun stop() {
        scope.cancel()
        server.shutdown()
    }

    private fun archive(model: String = "model", withData: Boolean = true): ByteArray {
        val files = buildMap {
            put("$id.onnx", model)
            put("tokens.txt", "_ 0")
            if (withData) put("espeak-ng-data/phontab", "phonemes")
        }
        val bytes = ByteArrayOutputStream()
        TarArchiveOutputStream(BZip2CompressorOutputStream(bytes)).use { tar ->
            files.forEach { (name, content) ->
                val data = content.toByteArray()
                val entry = TarArchiveEntry("vits-piper-$id-int8/$name")
                entry.size = data.size.toLong()
                tar.putArchiveEntry(entry)
                tar.write(data)
                tar.closeArchiveEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun voice(bytes: ByteArray, sha: String = sha256(bytes)) =
        NeuralVoice(id, "de", "DE", "Test", VoiceGender.MALE, bytes.size.toLong(), sha, "Test", "CC0")

    private fun store(voice: NeuralVoice, freeSpace: () -> Long = { Long.MAX_VALUE }) = NeuralVoices(
        root,
        OkHttpClient.Builder().readTimeout(2, TimeUnit.SECONDS).build(),
        scope,
        release = server.url("/tts-models").toString().trimEnd('/'),
        catalog = listOf(voice),
        freeSpace = freeSpace,
        retryDelayMs = 10,
    )

    private suspend fun NeuralVoices.failure(): NeuralFailure = withTimeout(15_000) { state.first { id in it.failed } }.failed.getValue(id)

    private fun assertNothingLeft() {
        assertFalse(File(root, id).exists())
        assertTrue(File(root, ".partial").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a tap shows the download at once, then its progress, then the voice`() = runBlocking {
        val bytes = archive(model = "m".repeat(600_000))
        val voice = voice(bytes)
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        val store = store(voice)
        assertEquals(NeuralStatus.Available(), store.state.value.statusOf(voice))
        store.download(voice)
        // Before a single byte has arrived the row already shows the download.
        assertTrue(store.state.value.statusOf(voice) is NeuralStatus.Downloading)
        val done = withTimeout(15_000) { store.state.first { id in it.installed } }
        assertEquals(NeuralStatus.Installed(bundled = false), done.statusOf(voice))
        assertTrue(done.downloads.isEmpty() && done.failed.isEmpty())
        assertTrue(File(root, "$id/$id.onnx").isFile)
    }

    @Test
    fun `a file the server does not have fails as a server problem, without a second request`() = runBlocking {
        val voice = voice(archive())
        server.enqueue(MockResponse().setResponseCode(404))
        val store = store(voice)
        store.download(voice) { fail("must not install") }
        assertEquals(NeuralFailure.SERVER, store.failure())
        assertEquals(1, server.requestCount)
        assertEquals(NeuralStatus.Available(NeuralFailure.SERVER), store.state.value.statusOf(voice))
        assertNothingLeft()
    }

    @Test
    fun `a connection that keeps breaking is tried three times, then fails as no connection`() = runBlocking {
        val voice = voice(archive())
        repeat(3) { server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)) }
        val store = store(voice)
        store.download(voice) { fail("must not install") }
        assertEquals(NeuralFailure.NO_CONNECTION, store.failure())
        assertEquals(3, server.requestCount)
        assertNothingLeft()
    }

    @Test
    fun `a connection that breaks mid-file recovers on the next try`() = runBlocking {
        val bytes = archive(model = "m".repeat(400_000))
        val voice = voice(bytes)
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        val store = store(voice)
        var installed = false
        store.download(voice) { installed = true }
        val done = withTimeout(15_000) { store.state.first { id in it.installed || id in it.failed } }
        assertTrue(id in done.installed)
        assertTrue(installed)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `no server at all fails as no connection`() = runBlocking {
        val voice = voice(archive())
        val store = store(voice)
        server.shutdown()
        store.download(voice) { fail("must not install") }
        assertEquals(NeuralFailure.NO_CONNECTION, store.failure())
    }

    @Test
    fun `too little free storage fails before anything is downloaded`() = runBlocking {
        val voice = voice(archive())
        val store = store(voice) { 100 }
        store.download(voice) { fail("must not install") }
        assertEquals(NeuralFailure.NO_SPACE, store.failure())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `an archive that is no archive, or lacks the phoneme data, fails as damaged`() = runBlocking {
        val garbage = "this is not bzip2".toByteArray()
        server.enqueue(MockResponse().setBody(Buffer().write(garbage)))
        val broken = store(voice(garbage))
        broken.download(voice(garbage)) { fail("must not install") }
        assertEquals(NeuralFailure.DAMAGED, broken.failure())
        assertNothingLeft()

        val incomplete = archive(withData = false)
        server.enqueue(MockResponse().setBody(Buffer().write(incomplete)))
        val half = store(voice(incomplete))
        half.download(voice(incomplete)) { fail("must not install") }
        assertEquals(NeuralFailure.DAMAGED, half.failure())
        assertNothingLeft()
    }

    @Test
    fun `a second try after a failure clears the reason and installs`() = runBlocking {
        val bytes = archive()
        val voice = voice(bytes)
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        val store = store(voice)
        store.download(voice)
        assertEquals(NeuralFailure.SERVER, store.failure())
        store.download(voice)
        // The old reason is gone the moment the new try starts.
        assertNull(store.state.value.failed[id])
        withTimeout(15_000) { store.state.first { id in it.installed } }
        assertTrue(store.state.value.failed.isEmpty())
    }

    @Test
    fun `stopping a download leaves no voice, no leftovers and no failure`() = runBlocking {
        val bytes = archive(model = "m".repeat(2_000_000))
        val voice = voice(bytes)
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).throttleBody(64 * 1024, 200, TimeUnit.MILLISECONDS))
        val store = store(voice)
        store.download(voice) { fail("must not install") }
        withTimeout(15_000) { store.state.first { (it.downloads[id]?.done ?: 0) > 0 } }
        store.cancel(id)
        assertEquals(NeuralStatus.Available(), store.state.value.statusOf(voice))
        withTimeout(10_000) { while (File(root, ".partial").listFiles().orEmpty().isNotEmpty()) Thread.sleep(20) }
        Thread.sleep(200)
        assertEquals(NeuralStatus.Available(), store.state.value.statusOf(voice))
        assertNothingLeft()
    }

    @Test
    fun `a download outlives the screen that started it and a new observer sees where it is`() = runBlocking {
        val bytes = archive(model = "m".repeat(1_500_000))
        val voice = voice(bytes)
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).throttleBody(256 * 1024, 100, TimeUnit.MILLISECONDS))
        val store = store(voice)
        // Nobody collects the state while it runs: the store's own scope carries the download.
        store.download(voice)
        Thread.sleep(300)
        val late = store.state.value
        assertTrue(late.statusOf(voice) is NeuralStatus.Downloading || id in late.installed)
        val done = withTimeout(20_000) { store.state.first { id in it.installed } }
        assertEquals(NeuralStatus.Installed(bundled = false), done.statusOf(voice))
    }

    @Test
    fun `two taps start one download`() = runBlocking {
        val bytes = archive()
        val voice = voice(bytes)
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).setBodyDelay(200, TimeUnit.MILLISECONDS))
        val store = store(voice)
        store.download(voice)
        store.download(voice)
        withTimeout(15_000) { store.state.first { id in it.installed } }
        assertEquals(1, server.requestCount)
        // Installed: a third tap does nothing.
        store.download(voice) { fail("already installed") }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `the phoneme data of the bundled voice unpacks from its zip and nothing escapes the folder`() {
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { out ->
            listOf("phontab" to "phonemes", "de_dict" to "deutsch", "lang/gmw/de" to "lang").forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        val target = File(root, "de_DE-thorsten-high/espeak-ng-data")
        BundledVoice.unzip(zip.toByteArray().inputStream(), target)
        assertEquals("phonemes", File(target, "phontab").readText())
        assertEquals("lang", File(target, "lang/gmw/de").readText())

        val evil = ByteArrayOutputStream()
        ZipOutputStream(evil).use { out ->
            out.putNextEntry(ZipEntry("../../outside.txt"))
            out.write("boom".toByteArray())
            out.closeEntry()
        }
        try {
            BundledVoice.unzip(evil.toByteArray().inputStream(), File(root, "evil/espeak-ng-data"))
            fail("an entry outside the folder must be refused")
        } catch (e: java.io.IOException) {
            assertFalse(File(root, "outside.txt").exists())
        }
    }
}
