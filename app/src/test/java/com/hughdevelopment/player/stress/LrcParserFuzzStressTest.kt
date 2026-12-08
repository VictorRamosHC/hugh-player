package com.hughdevelopment.player.stress

import com.hughdevelopment.player.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.Charset
import kotlin.random.Random
import kotlin.system.measureTimeMillis

/**
 * Fuzzing, encoding, and large-scale performance stress tests for the real LrcParser.
 */
class LrcParserFuzzStressTest {

    @Test
    fun fuzzLrcParser_malformedTimestampsAndOffsets() {
        val malformedInputs = listOf(
            "",
            "   \n\r\t  ",
            "[offset:abc]",
            "[offset:99999999999999999999999999]",
            "[offset:-99999999999999999999999999]",
            "[00:00.00]",
            "[999:99.999]Extreme timestamp",
            "[9999:00.00]Four digit minute",
            "[-01:00.00]Negative minute",
            "[00:-10.00]Negative second",
            "[00:10.-5]Negative fraction",
            "[00:10.123456]Long fraction",
            "[][][][]Empty brackets",
            "[[[[00:10.00]]]]Nested brackets",
            "[05:00.00][00:01.00][02:30.50]Out of order multi-timestamp",
            "[00:10.00]Line with [embedded] brackets and [00:20.00] second timestamp",
            "[ti:Title][ar:Artist][al:Album]",
            "\u0000\u0001\u0002[00:01.00]Null bytes\u0000",
            "No timestamps at all\nJust plain text\nLine 3"
        )

        val elapsed = measureTimeMillis {
            for (input in malformedInputs) {
                val full = LrcParser.parseFull(input)
                assertNotNull(full)
                for (line in full.lines) {
                    assertTrue("Negative timeMs: ${line.timeMs}", line.timeMs >= 0L)
                }
                // Verify chronological sorting invariant
                for (i in 1 until full.lines.size) {
                    assertTrue(
                        "Lines not sorted at $i: ${full.lines[i - 1].timeMs} > ${full.lines[i].timeMs}",
                        full.lines[i - 1].timeMs <= full.lines[i].timeMs
                    )
                }
            }
        }
        println("[STRESS] LrcParser malformed inputs (${malformedInputs.size} cases): ${elapsed}ms")
    }

    @Test
    fun fuzzLrcParser_random2000Inputs() {
        val rng = Random(12345)
        val chars = "[]0123456789.:+-offsetialby \n\r\tABCDEFabcdef!@#\u0000"
        val elapsed = measureTimeMillis {
            for (i in 0 until 2000) {
                val len = rng.nextInt(1, 512)
                val sb = StringBuilder(len)
                for (j in 0 until len) {
                    sb.append(chars[rng.nextInt(chars.length)])
                }
                val parsed = LrcParser.parse(sb.toString())
                for (k in 1 until parsed.size) {
                    assertTrue(parsed[k - 1].timeMs <= parsed[k].timeMs)
                    assertTrue(parsed[k].timeMs >= 0L)
                }
            }
        }
        println("[STRESS] LrcParser 2,000 random fuzz inputs: ${elapsed}ms")
        assertTrue("LrcParser random fuzz took too long: ${elapsed}ms", elapsed < 5000)
    }

    @Test
    fun stressLrcParser_10000LinesParseAndActiveLineLookup() {
        val sb = StringBuilder(600_000)
        sb.append("[ti:Stress Symphony]\n[ar:Aether Vault]\n[offset:-500]\n")
        for (i in 0 until 10_000) {
            val totalSec = i * 2
            val min = totalSec / 60
            val sec = totalSec % 60
            val cs = (i * 17) % 100
            sb.append("[%02d:%02d.%02d]Lyric line number %d with some extra text for realism\n".format(min, sec, cs, i))
        }
        val content = sb.toString()

        var linesCount = 0
        val parseTime = measureTimeMillis {
            val parsed = LrcParser.parseFull(content)
            linesCount = parsed.lines.size
            assertEquals(10_000, linesCount)
            assertEquals(-500L, parsed.offsetMs)
            assertEquals("Stress Symphony", parsed.title)
        }

        val parsedLines = LrcParser.parse(content)
        val lookupTime = measureTimeMillis {
            // Simulate 5,000 playback position queries (e.g. UI scrubber / 60fps ticker)
            for (q in 0 until 5_000) {
                val posMs = (q * 4000L)
                val idx = LrcParser.getActiveLineIndex(parsedLines, posMs)
                if (posMs < parsedLines.first().timeMs) {
                    assertEquals(-1, idx)
                } else {
                    assertTrue(idx in parsedLines.indices)
                }
            }
        }
        println("[STRESS] LrcParser 10,000 lines parse=${parseTime}ms, 5,000 activeLine lookups=${lookupTime}ms")
        assertTrue("10,000-line LRC parse too slow: ${parseTime}ms", parseTime < 3000)
        assertTrue("5,000 activeLine lookups too slow: ${lookupTime}ms", lookupTime < 3000)
    }

    @Test
    fun fuzzLrcParser_fileEdgeCasesAndEncodings() {
        val tempDir = createTempDir("lrc_stress")
        try {
            // 1. Non-existent file
            assertNull(LrcParser.parseFileFull(File(tempDir, "does_not_exist.lrc")))

            // 2. Directory instead of file
            assertNull(LrcParser.parseFileFull(tempDir))

            // 3. Empty 0-byte file
            val emptyFile = File(tempDir, "empty.lrc").apply { writeText("") }
            assertNull(LrcParser.parseFileFull(emptyFile))

            // 4. Windows-1252 encoded file with Portuguese accents
            val win1252File = File(tempDir, "win1252.lrc")
            val text = "[00:05.00]Canção do coração cristão — bênção\n[00:10.00]Glória ao Rei"
            win1252File.writeBytes(text.toByteArray(Charset.forName("windows-1252")))
            val parsedWin = LrcParser.parseFileFull(win1252File)
            assertNotNull(parsedWin)
            assertEquals(2, parsedWin!!.lines.size)

            // 5. Binary garbage file (50KB)
            val binFile = File(tempDir, "garbage.lrc")
            val rng = Random(99)
            binFile.writeBytes(ByteArray(50_000) { rng.nextInt().toByte() })
            val parsedBin = LrcParser.parseFile(binFile)
            assertNotNull(parsedBin)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
