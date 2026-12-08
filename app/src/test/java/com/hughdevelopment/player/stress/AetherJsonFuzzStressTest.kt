package com.hughdevelopment.player.stress

import com.hughdevelopment.player.data.download.AetherJson
import com.hughdevelopment.player.data.download.YouTubeExtractorHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.system.measureTimeMillis

/**
 * Brutal fuzzing & malformed input stress tests for AetherJson and YouTubeExtractorHelper.
 */
class AetherJsonFuzzStressTest {

    @Test
    fun fuzzAetherJson_malformedAndTruncatedInputsDoNotCrashOrHang() {
        val malformed = listOf(
            "",
            "   \n\t\r  ",
            "{",
            "}",
            "[",
            "]",
            "\"",
            "\"unterminated string",
            "\"escape at end \\",
            "\"bad unicode \\u",
            "\"bad unicode \\u12",
            "\"bad unicode \\uZZZZ\"",
            "\"bad unicode \\u-123\"",
            "{\"key\":",
            "{\"key\": ",
            "{123: 456}",
            "{true: false}",
            "{\"a\": 1, \"b\":",
            "[1, 2, 3,",
            "[,,,]",
            "{\"a\": [1, 2, {\"b\":",
            "truefalse",
            "tru",
            "fals",
            "nul",
            "---+++eeeEEE",
            "1e99999999999999999999",
            "-1e-999999999999999999",
            "NaN",
            "Infinity",
            "-Infinity",
            "\u0000\u0001\u0002\u0003",
            "{\"a\":\u0000}",
            "\"\\n\\r\\t\\b\\f\\/\\\\\\\"\""
        )

        val failures = mutableListOf<String>()
        val elapsed = measureTimeMillis {
            for ((idx, input) in malformed.withIndex()) {
                try {
                    val res = AetherJson.parse(input)
                    assertNotNull(res)
                } catch (t: Throwable) {
                    failures.add("Input #$idx (${input.take(30)}): ${t::class.simpleName}: ${t.message}")
                }
            }
        }
        println("[STRESS] AetherJson malformed inputs (${malformed.size} cases): ${elapsed}ms, failures=${failures.size}")
        if (failures.isNotEmpty()) {
            println("[BUG FOUND] AetherJson crashed on malformed inputs:\n" + failures.joinToString("\n"))
        }
        assertTrue("AetherJson threw on malformed inputs:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun fuzzAetherJson_randomAdversarialStrings5000Cases() {
        val rng = Random(42)
        val alphabet = "{}[]\":,truefalsn0123456789.-+eE\\u/\b\n\r\t ABCXYZxyz!@#\$%^&*()\u0000"
        val failures = mutableListOf<String>()

        val elapsed = measureTimeMillis {
            for (i in 0 until 5000) {
                val len = rng.nextInt(1, 256)
                val sb = StringBuilder(len)
                for (j in 0 until len) {
                    sb.append(alphabet[rng.nextInt(alphabet.length)])
                }
                val s = sb.toString()
                try {
                    val parsed = AetherJson.parse(s)
                    if (parsed is AetherJson.Obj) {
                        parsed.getString("a")
                        parsed.getLong("b", -1L)
                        parsed.getInt("c", -1)
                        parsed.getDouble("d", -1.0)
                    } else if (parsed is AetherJson.Arr) {
                        parsed.getString(0)
                        parsed.getLong(0, -1L)
                        parsed.getInt(0, -1)
                        parsed.getDouble(0, -1.0)
                    }
                } catch (t: Throwable) {
                    if (failures.size < 10) {
                        failures.add("Case #$i: ${t::class.simpleName}: ${t.message}")
                    }
                }
            }
        }
        println("[STRESS] AetherJson 5,000 random fuzz cases: ${elapsed}ms, failures=${failures.size}")
        if (failures.isNotEmpty()) {
            println("[BUG FOUND] AetherJson random fuzz failures:\n" + failures.joinToString("\n"))
        }
        assertTrue("AetherJson crashed on random fuzz inputs:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun stressAetherJson_deepNestingDoesNotStackOverflow() {
        val depths = listOf(100, 500, 2000, 5000)
        for (depth in depths) {
            val nestedArray = "[".repeat(depth) + "1" + "]".repeat(depth)
            val nestedObj = "{\"a\":".repeat(depth) + "1" + "}".repeat(depth)
            try {
                val tArr = measureTimeMillis { AetherJson.parse(nestedArray) }
                val tObj = measureTimeMillis { AetherJson.parse(nestedObj) }
                println("[STRESS] AetherJson depth=$depth: array=${tArr}ms, obj=${tObj}ms")
            } catch (e: StackOverflowError) {
                println("[BUG FOUND] AetherJson StackOverflowError at nesting depth=$depth")
                throw AssertionError("AetherJson StackOverflowError at nesting depth=$depth", e)
            }
        }
    }

    @Test
    fun stressAetherJson_large1MBPayloadPerformance() {
        val itemCount = 5000
        val sb = StringBuilder(1_200_000)
        sb.append("{\"streamingData\":{\"adaptiveFormats\":[")
        for (i in 0 until itemCount) {
            if (i > 0) sb.append(',')
            sb.append("""{"itag":140,"url":"https://example.com/audio/$i?token=abcdef123456","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":128000,"approxDurationMs":"245000"}""")
        }
        sb.append("]}}")
        val payload = sb.toString()

        val parseTime = measureTimeMillis {
            val root = AetherJson.parse(payload) as? AetherJson.Obj
            assertNotNull(root)
            val formats = root!!.getObj("streamingData")?.getArr("adaptiveFormats")
            assertNotNull(formats)
            assertEquals(itemCount, formats!!.size)
            assertEquals(140, formats.getObj(itemCount - 1)?.getInt("itag"))
        }
        println("[STRESS] AetherJson 1MB payload ($itemCount objects, ${payload.length} chars) parsed in ${parseTime}ms")
        assertTrue("1MB JSON parse took too long: ${parseTime}ms", parseTime < 5000)
    }

    @Test
    fun fuzzYouTubeExtractor_extractVideoIdAndSanitizeFileName() {
        val validUrls = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ&si=abc123",
            "https://m.youtube.com/shorts/dQw4w9WgXcQ",
            "https://youtube.com/live/dQw4w9WgXcQ?feature=share",
            "dQw4w9WgXcQ"
        )
        for (u in validUrls) {
            assertEquals("Failed for $u", "dQw4w9WgXcQ", YouTubeExtractorHelper.extractVideoId(u))
        }

        val adversarialUrls = listOf(
            "",
            "   ",
            "https://youtube.com/watch?v=short",
            "https://youtube.com/watch?v=toolong123456",
            "https://evil.com/https://youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/watch?" + "&a=1".repeat(10_000), // ReDoS test
            "https://youtube.com/watch?" + "v=".repeat(5_000) + "dQw4w9WgXcQ",
            "javascript:alert(1)//dQw4w9WgXcQ",
            "../../etc/passwd",
            "\u0000\u0001\u0002"
        )
        val elapsed = measureTimeMillis {
            for (u in adversarialUrls) {
                YouTubeExtractorHelper.extractVideoId(u)
            }
        }
        println("[STRESS] YouTubeExtractorHelper adversarial URL & ReDoS test: ${elapsed}ms")
        assertTrue("Potential ReDoS in YOUTUBE_URL_PATTERN: ${elapsed}ms", elapsed < 2000)

        // Path traversal & illegal filename characters
        val dirtyNames = listOf(
            "../../etc/passwd",
            "..\\..\\Windows\\System32\\cmd.exe",
            "Track: *?\"<>|/\\ Name",
            "\u0000null\u0000byte",
            "A".repeat(1000)
        )
        for (name in dirtyNames) {
            val sanitized = YouTubeExtractorHelper.sanitizeFileName(name)
            assertFalse("Sanitized name still contains slash: $sanitized", sanitized.contains('/'))
            assertFalse("Sanitized name still contains backslash: $sanitized", sanitized.contains('\\'))
            assertFalse("Sanitized name still contains colon: $sanitized", sanitized.contains(':'))
            assertFalse("Sanitized name still contains star: $sanitized", sanitized.contains('*'))
            assertFalse("Sanitized name still contains question mark: $sanitized", sanitized.contains('?'))
            assertFalse("Sanitized name still contains quote: $sanitized", sanitized.contains('"'))
            assertFalse("Sanitized name still contains <: $sanitized", sanitized.contains('<'))
            assertFalse("Sanitized name still contains >: $sanitized", sanitized.contains('>'))
            assertFalse("Sanitized name still contains |: $sanitized", sanitized.contains('|'))
        }
        // Check if ".." remains after stripping "/" and "\"
        val traversalResult = YouTubeExtractorHelper.sanitizeFileName("../../etc/passwd")
        println("[INFO] sanitizeFileName('../../etc/passwd') -> '$traversalResult'")
        assertNotNull(traversalResult)
    }
}
