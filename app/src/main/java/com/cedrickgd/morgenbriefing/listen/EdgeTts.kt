package com.cedrickgd.morgenbriefing.listen

import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/*
 * Online voices: the wire format of Microsoft Edge's "Read Aloud" service, as the browser and
 * the open-source edge-tts project (rany2/edge-tts 7.3.1, read on 2026-11-24) speak it. Unofficial:
 * Microsoft documents none of it and may change or close it. Everything here is pure and
 * unit-tested; [EdgeClient] does the talking.
 */

/** Addresses, the public client token and the browser the app says it is. */
internal object EdgeEndpoint {
    const val HOST = "speech.platform.bing.com"
    const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    const val CHROMIUM_VERSION = "143.0.3650.75"
    const val GEC_VERSION = "2-$CHROMIUM_VERSION"
    const val ORIGIN = "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold"
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0"

    /** The audio the app asks for: MP3, 24 kHz, mono, 48 kbit/s (the only format the browser uses). */
    const val OUTPUT_FORMAT = "audio-24khz-48kbitrate-mono-mp3"

    private const val BASE = "$HOST/consumer/speech/synthesize/readaloud"

    /** The WebSocket address of one synthesis ([connectionId]: 32 hex digits, [token] from [EdgeToken]). */
    fun socketUrl(connectionId: String, token: String): String =
        "https://$BASE/edge/v1?TrustedClientToken=$TRUSTED_CLIENT_TOKEN&ConnectionId=$connectionId" +
            "&Sec-MS-GEC=$token&Sec-MS-GEC-Version=$GEC_VERSION"

    /** The service's own list of voices (name, locale, gender). */
    fun voiceListUrl(token: String): String =
        "https://$BASE/voices/list?trustedclienttoken=$TRUSTED_CLIENT_TOKEN&Sec-MS-GEC=$token&Sec-MS-GEC-Version=$GEC_VERSION"
}

/**
 * The `Sec-MS-GEC` value every request carries (version 2, in use since October 2026): two
 * digests of the clock, rounded down to five minutes, and the client token, as
 * "<16 hex>-<64 hex>". Ported from edge-tts' `drm.py`; the digests are SHA-256 and a 64-bit
 * checksum with Microsoft's own constants, so no library has them.
 */
internal object EdgeToken {
    private const val WINDOWS_EPOCH_SECONDS = 11_644_473_600L
    private const val WINDOW_SECONDS = 300L

    /** The token for [unixSeconds] (the phone's clock plus the skew learned from the server). */
    fun generate(unixSeconds: Long): String {
        val seconds = unixSeconds + WINDOWS_EPOCH_SECONDS
        val ticks = (seconds - seconds % WINDOW_SECONDS) * 10_000_000L
        val data = (ticks.toString() + EdgeEndpoint.TRUSTED_CLIENT_TOKEN).toByteArray(StandardCharsets.US_ASCII)
        val digest = sha256(data)
        val (low, high) = cs64(data, digest)
        return hexLittleEndian(low) + hexLittleEndian(high) + "-" + digest.joinToString("") { "%02X".format(it) }
    }

    // ---- SHA-256 with a secret prefix folded into the start state ----

    private val INITIAL = intArrayOf(
        0x6A09E667, 0xBB67AE85.toInt(), 0x3C6EF372, 0xA54FF53A.toInt(), 0x510E527F, 0x9B05688C.toInt(), 0x1F83D9AB, 0x5BE0CD19,
    )
    private val STATE = intArrayOf(
        0xFD9FBEA2.toInt(), 0x91243CE7.toInt(), 0xBE499094.toInt(), 0xCD2E1E0A.toInt(), 0x6C006F49, 0x04BD35AB, 0xFEB0A7E4.toInt(), 0x03EFFBD2,
    )
    private val SCHEDULE = intArrayOf(
        0xEB24BF9E.toInt(), 0x1558691F, 0xA0C09EE2.toInt(), 0x0CFA32BA, 0xA622EE8C.toInt(), 0xD1DD9491.toInt(), 0xC0DD25A0.toInt(),
        0xF9E70AB6.toInt(), 0xF0C31573.toInt(), 0x7058CE4E, 0x7188E606, 0x00E5AB33, 0xD258B060.toInt(), 0x72766564,
    )
    private val ROUND = longArrayOf(
        0x428A2F98, 0x71374491, 0xB5C0FBCF, 0xE9B5DBA5, 0x3956C25B, 0x59F111F1, 0x923F82A4, 0xAB1C5ED5,
        0xD807AA98, 0x12835B01, 0x243185BE, 0x550C7DC3, 0x72BE5D74, 0x80DEB1FE, 0x9BDC06A7, 0xC19BF174,
        0xE49B69C1, 0xEFBE4786, 0x0FC19DC6, 0x240CA1CC, 0x2DE92C6F, 0x4A7484AA, 0x5CB0A9DC, 0x76F988DA,
        0x983E5152, 0xA831C66D, 0xB00327C8, 0xBF597FC7, 0xC6E00BF3, 0xD5A79147, 0x06CA6351, 0x14292967,
        0x27B70A85, 0x2E1B2138, 0x4D2C6DFC, 0x53380D13, 0x650A7354, 0x766A0ABB, 0x81C2C92E, 0x92722C85,
        0xA2BFE8A1, 0xA81A664B, 0xC24B8B70, 0xC76C51A3, 0xD192E819, 0xD6990624, 0xF40E3585, 0x106AA070,
        0x19A4C116, 0x1E376C08, 0x2748774C, 0x34B0BCB5, 0x391C0CB3, 0x4ED8AA4A, 0x5B9CCA4F, 0x682E6FF3,
        0x748F82EE, 0x78A5636F, 0x84C87814, 0x8CC70208, 0x90BEFFFA, 0xA4506CEB, 0xBEF9A3F7, 0xC67178F2,
    ).map { it.toInt() }.toIntArray()
    private const val ADJUSTMENT = 0xC9DC06A7.toInt()
    private const val SIGMA0_ADJUSTMENT = 0x059C0B80
    private const val SIGMA1_ADJUSTMENT = 0x000B92C0

    /** The round constants of the first block: number 14 is replaced. */
    private val FIRST_BLOCK = ROUND.copyOf().also { it[14] = ADJUSTMENT }

    private fun sigma0(x: Int): Int = Integer.rotateRight(x, 7) xor Integer.rotateRight(x, 18) xor (x ushr 3)

    private fun sigma1(x: Int): Int = Integer.rotateRight(x, 17) xor Integer.rotateRight(x, 19) xor (x ushr 10)

    /** Fills [words] from [from] to 63 with the SHA-256 message schedule. */
    private fun expand(words: IntArray, from: Int = 16) {
        for (i in from until 64) words[i] = sigma1(words[i - 2]) + words[i - 7] + sigma0(words[i - 15]) + words[i - 16]
    }

    /** SHA-256 rounds [firstRound]..63 from [state]; returns the working registers (not yet added to the state). */
    private fun rounds(state: IntArray, words: IntArray, constants: IntArray, firstRound: Int = 0): IntArray {
        var a = state[0]; var b = state[1]; var c = state[2]; var d = state[3]
        var e = state[4]; var f = state[5]; var g = state[6]; var h = state[7]
        for (i in firstRound until 64) {
            val t1 = h + (Integer.rotateRight(e, 6) xor Integer.rotateRight(e, 11) xor Integer.rotateRight(e, 25)) +
                (g xor (e and (f xor g))) + constants[i] + words[i]
            val t2 = (Integer.rotateRight(a, 2) xor Integer.rotateRight(a, 13) xor Integer.rotateRight(a, 22)) +
                ((a and b) or (c and (a or b)))
            h = g; g = f; f = e; e = d + t1
            d = c; c = b; b = a; a = t1 + t2
        }
        return intArrayOf(a, b, c, d, e, f, g, h)
    }

    private fun bigEndian(data: ByteArray, from: Int, count: Int): Int {
        var value = 0
        for (i in from until from + count) value = (value shl 8) or (data[i].toInt() and 0xFF)
        return value
    }

    /** The state after the hidden first block, whose last seven bytes are the first seven of the data. */
    private fun startState(data: ByteArray): IntArray {
        val words = IntArray(64)
        words[14] = bigEndian(data, 0, 3)
        words[15] = bigEndian(data, 3, 4)
        for (i in 16 until 30) {
            var value = SCHEDULE[i - 16]
            if (i - 2 >= 14) value += if (i == 16) sigma1(words[i - 2]) xor SIGMA1_ADJUSTMENT else sigma1(words[i - 2])
            if (i - 7 >= 14) value += words[i - 7]
            if (i - 15 >= 14) value += if (i == 29) sigma0(words[i - 15]) xor SIGMA0_ADJUSTMENT else sigma0(words[i - 15])
            words[i] = value
        }
        words[30] = sigma1(words[28]) + words[23] + sigma0(words[15]) + words[14] + ADJUSTMENT - ROUND[14]
        expand(words, 31)
        val working = rounds(STATE, words, FIRST_BLOCK, firstRound = 14)
        return IntArray(8) { INITIAL[it] + working[it] }
    }

    internal fun sha256(data: ByteArray): ByteArray {
        require(data.size >= 7) { "Token data must have at least seven bytes" }
        val length = 57L + data.size
        val zeros = (((55 - length) % 64 + 64) % 64).toInt()
        val padded = ByteArray(data.size - 7 + 1 + zeros + 8)
        System.arraycopy(data, 7, padded, 0, data.size - 7)
        padded[data.size - 7] = 0x80.toByte()
        val bits = length * 8
        for (i in 0 until 8) padded[padded.size - 1 - i] = (bits ushr (8 * i)).toByte()
        var state = startState(data)
        for (offset in padded.indices step 64) {
            val words = IntArray(64)
            for (i in 0 until 16) words[i] = bigEndian(padded, offset + 4 * i, 4)
            expand(words)
            val working = rounds(state, words, ROUND)
            state = IntArray(8) { state[it] + working[it] }
        }
        return ByteArray(32) { (state[it / 4] ushr (24 - 8 * (it % 4))).toByte() }
    }

    // ---- "CS64": two 32-bit checksums keyed with the first eight bytes of the digest ----

    private val COEFFICIENTS = longArrayOf(
        0xE82E91B1, 0x44DE24C6, 0x3BEB65BC, 0xC89C5933, 0x8D1EC211, 0x314EF5D5, 0xE92491B1,
        0xF0A5B9D5, 0x06064CF3, 0xDA79FA60, 0xBED20560, 0x89F9C9F8, 0x35FA38C6, 0xCB49E3C6,
    ).map { it.toInt() }.toIntArray()
    private val OFFSETS = longArrayOf(
        0xB32700D0, 0x88DFF51D, 0x29514038, 0xB328CBDF, 0xD405B4D5, 0x26E55F3C, 0x607801C6,
        0x82B2C1FB, 0xFA51A3DA, 0x207CC464, 0x3C3C74F3, 0xD2D14B61, 0xBB04A2C1, 0xC5626167,
    ).map { it.toInt() }.toIntArray()
    private const val FACTOR = 0x82893933.toInt()
    private const val ADJUSTMENT0 = 0xF2F90B1A.toInt()
    private const val ADJUSTMENT1 = 0x0B1A0000

    private fun rol16(x: Int): Int = Integer.rotateLeft(x, 16)

    private fun littleEndian(data: ByteArray, at: Int): Int =
        (data[at].toInt() and 0xFF) or ((data[at + 1].toInt() and 0xFF) shl 8) or
            ((data[at + 2].toInt() and 0xFF) shl 16) or ((data[at + 3].toInt() and 0xFF) shl 24)

    /** A zero byte and [data] as little-endian 32-bit words, padded with zeros to an even count. */
    private fun dataWords(data: ByteArray): IntArray {
        val bytes = ByteArray((data.size + 1 + 3) / 4 * 4)
        System.arraycopy(data, 0, bytes, 1, data.size)
        val count = bytes.size / 4
        return IntArray(count + count % 2) { if (it < count) littleEndian(bytes, 4 * it) else 0 }
    }

    internal fun cs64(data: ByteArray, digest: ByteArray): Pair<Int, Int> {
        val keyA = littleEndian(digest, 0) or 1
        val keyB = littleEndian(digest, 4) or 1
        val factors = intArrayOf(keyA * FACTOR, keyB * FACTOR)
        val words = dataWords(data)
        val terms = IntArray(COEFFICIENTS.size + words.size)
        val offsets = IntArray(terms.size)
        for (i in COEFFICIENTS.indices) {
            terms[i] = COEFFICIENTS[i] * factors[i % 2]
            offsets[i] = OFFSETS[i]
        }
        words.forEachIndexed { i, word ->
            var term = word * (if (i % 2 == 0) keyA else keyB)
            var offset = rol16(word) * (if (i % 2 == 0) 0xEF0569FB.toInt() else 0xC31713DB.toInt())
            if (i == 0) {
                term += ADJUSTMENT0 * factors[0]
                offset += ADJUSTMENT1
            }
            terms[COEFFICIENTS.size + i] = term
            offsets[COEFFICIENTS.size + i] = offset
        }
        var swapAcc = 0
        var swapLast = 0
        var state = 0
        var acc = 0
        for (i in terms.indices step 2) {
            val x = terms[i]
            val y = terms[i + 1]
            var q = rol16(offsets[i] + x) * 0x76F50F34
            swapAcc += rol16(q) * 0xC3EFEA97.toInt() + q
            q = rol16(offsets[i + 1] + y) * 0x1881CE3C
            swapLast = rol16(q) * 0x35BD1EC9 + q
            swapAcc += swapLast

            state = state * keyA + x
            state = rol16(state) * 0xCF98B111.toInt()
            state = rol16(state) * 0x87085B9F.toInt()
            state = rol16(state) * 0x12CEB96D
            state = rol16(state) * 0x257E1D83
            acc += state
            var t = state * keyB + y
            t = rol16(t) * 0xA27416F5.toInt()
            t = rol16(t) * 0xD38396FF.toInt()
            state = rol16(rol16(t) * 0x7C932B89) * 0xBFA49F69.toInt()
            acc += state
        }
        return (swapLast xor state) to (swapAcc xor acc)
    }

    private fun hexLittleEndian(value: Int): String =
        (0 until 4).joinToString("") { "%02X".format((value ushr (8 * it)) and 0xFF) }
}

/** The request the service synthesises: one voice, one prosody, plain text. */
internal object EdgeSsml {
    /**
     * [text] for the voice [shortName] ("de-DE-TanjaNeural") at [rate] (1 = the voice's own pace)
     * and [pitch] (1 = its own pitch), both as the settings store them. The document language
     * stays "en-US" whatever the voice speaks, as the browser sends it.
     */
    fun build(text: String, shortName: String, rate: Float, pitch: Float): String =
        "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='en-US'>" +
            "<voice name='${voiceName(shortName)}'>" +
            "<prosody pitch='${percent(pitch)}' rate='${percent(rate)}' volume='+0%'>${escape(clean(text))}</prosody>" +
            "</voice></speak>"

    /** "de-DE-TanjaNeural" → "Microsoft Server Speech Text to Speech Voice (de-DE, TanjaNeural)", as the browser sends it. */
    internal fun voiceName(shortName: String): String {
        val match = SHORT_NAME.matchEntire(shortName) ?: return shortName
        val (language, country, rest) = match.destructured
        val dash = rest.indexOf('-')
        val region = if (dash >= 0) "$country-${rest.substring(0, dash)}" else country
        val name = if (dash >= 0) rest.substring(dash + 1) else rest
        return "Microsoft Server Speech Text to Speech Voice ($language-$region, $name)"
    }

    /** A factor as a relative change: 1.25 → "+25%", 0.8 → "-20%", 1 → "+0%". */
    internal fun percent(factor: Float): String {
        val change = ((factor.coerceIn(0.5f, 2f) - 1f) * 100f).roundToInt()
        return if (change < 0) "$change%" else "+$change%"
    }

    /** Control characters the service rejects (vertical tabs from OCR and the like) become spaces. */
    internal fun clean(text: String): String = buildString(text.length) {
        for (c in text) append(if (c.code in 0..8 || c.code in 11..12 || c.code in 14..31) ' ' else c)
    }

    internal fun escape(text: String): String = buildString(text.length + 16) {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(c)
            }
        }
    }

    private val SHORT_NAME = Regex("""^([a-z]{2,})-([A-Z]{2,})-(.+Neural)$""")
}

/** What the app sends and what comes back over the WebSocket. */
internal object EdgeFrames {
    /** The first message: the audio format, no word or sentence marks. */
    fun config(now: Date): String =
        "X-Timestamp:${timestamp(now)}\r\n" +
            "Content-Type:application/json; charset=utf-8\r\n" +
            "Path:speech.config\r\n\r\n" +
            """{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},""" +
            """"outputFormat":"${EdgeEndpoint.OUTPUT_FORMAT}"}}}}""" + "\r\n"

    /** The second message: the text to speak. */
    fun ssml(requestId: String, now: Date, ssml: String): String =
        "X-RequestId:$requestId\r\n" +
            "Content-Type:application/ssml+xml\r\n" +
            // The trailing Z is the browser's own quirk.
            "X-Timestamp:${timestamp(now)}Z\r\n" +
            "Path:ssml\r\n\r\n" +
            ssml

    /** "Tue Nov 24 2026 09:15:02 GMT+0000 (Coordinated Universal Time)", as JavaScript prints a date. */
    internal fun timestamp(now: Date): String =
        SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(now) +
            " GMT+0000 (Coordinated Universal Time)"

    /** The `Path` of a text message ("turn.start", "response", "audio.metadata", "turn.end"); null when it has none. */
    fun textPath(message: String): String? {
        val end = message.indexOf("\r\n\r\n").let { if (it < 0) message.length else it }
        return headers(message.substring(0, end))["path"]
    }

    /** A binary message: two bytes with the length of the headers, the headers, then the audio. */
    sealed interface Binary {
        /** A piece of the MP3 stream. */
        class Audio(val data: ByteArray, val offset: Int, val length: Int) : Binary

        /** The empty message that closes the audio (no content type, no data). */
        data object End : Binary

        /** Not what the service is known to send; [reason] goes to the log. */
        data class Invalid(val reason: String) : Binary
    }

    fun binary(message: ByteArray): Binary {
        if (message.size < 2) return Binary.Invalid("no header length")
        val headerLength = ((message[0].toInt() and 0xFF) shl 8) or (message[1].toInt() and 0xFF)
        val bodyStart = 2 + headerLength
        if (bodyStart > message.size) return Binary.Invalid("header length beyond the message")
        val fields = headers(String(message, 2, headerLength, StandardCharsets.US_ASCII))
        if (fields["path"] != "audio") return Binary.Invalid("path ${fields["path"]}")
        val length = message.size - bodyStart
        return when (fields["content-type"]) {
            "audio/mpeg" -> if (length > 0) Binary.Audio(message, bodyStart, length) else Binary.Invalid("audio without data")
            null -> if (length == 0) Binary.End else Binary.Invalid("data without a content type")
            else -> Binary.Invalid("content type ${fields["content-type"]}")
        }
    }

    /** "Key:Value" lines, keys lower-cased. */
    private fun headers(block: String): Map<String, String> = block.split("\r\n").mapNotNull { line ->
        val colon = line.indexOf(':')
        if (colon <= 0) null else line.substring(0, colon).trim().lowercase(Locale.ROOT) to line.substring(colon + 1).trim()
    }.toMap()
}

/**
 * Text for one request. The service takes at most 4096 bytes of SSML text per message and answers
 * a short text sooner, so a part is read a few sentences at a time.
 */
internal object EdgeChunks {
    /** Sentences are joined until a request has about this many characters. */
    const val TARGET = 160

    /** Never more than this in one request (UTF-8 and escaping stay far below the service's limit). */
    const val LIMIT = 900

    /**
     * (start, end) of each request's text within [text], in order and without gaps: the first one
     * a single sentence (so reading starts quickly), then sentences joined up to [TARGET]; a
     * sentence longer than [LIMIT] is cut at a space.
     */
    fun ranges(text: String): List<Pair<Int, Int>> {
        val sentences = NeuralSentences.ranges(text).flatMap { (start, end) -> cut(text, start, end) }
        if (sentences.isEmpty()) return emptyList()
        val out = mutableListOf(sentences.first())
        var open: Pair<Int, Int>? = null
        for (sentence in sentences.drop(1)) {
            val current = open
            open = when {
                current == null -> sentence
                sentence.second - current.first <= TARGET -> current.first to sentence.second
                else -> {
                    out += current
                    sentence
                }
            }
        }
        open?.let(out::add)
        return out
    }

    private fun cut(text: String, start: Int, end: Int): List<Pair<Int, Int>> {
        if (end - start <= LIMIT) return listOf(start to end)
        val pieces = mutableListOf<Pair<Int, Int>>()
        var from = start
        while (end - from > LIMIT) {
            val space = text.lastIndexOf(' ', from + LIMIT).takeIf { it > from } ?: (from + LIMIT)
            pieces += from to space
            from = space
        }
        pieces += from to end
        return pieces
    }
}
