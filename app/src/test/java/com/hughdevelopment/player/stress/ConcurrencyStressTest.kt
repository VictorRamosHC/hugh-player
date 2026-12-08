package com.hughdevelopment.player.stress

import android.content.ContextWrapper
import com.hughdevelopment.player.data.download.AetherJson
import com.hughdevelopment.player.data.repository.MusicRepository
import com.hughdevelopment.player.data.source.MediaStoreScanner
import com.hughdevelopment.player.lyrics.LrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.system.measureTimeMillis

/**
 * Multi-threaded and multi-coroutine concurrency stress tests.
 */
class ConcurrencyStressTest {

    @Test
    fun stressMusicRepository_concurrentMutationsAndCollectors() = runBlocking {
        val statsDao = FakeStatsDao()
        val playlistDao = FakePlaylistDao()
        val dailyDao = FakeDailyListeningDao()
        val ctx = ContextWrapper(null)
        val repo = MusicRepository(
            scanner = MediaStoreScanner(ctx),
            statsDao = statsDao,
            playlistDao = playlistDao,
            dailyListeningDao = dailyDao,
            context = ctx
        )

        val songs = generateSongs(2000, includeEdgeCases = false)
        repo.setRawSongsForTest(songs)

        val elapsed = measureTimeMillis {
            val mutators = (0 until 12).map { workerId ->
                async(Dispatchers.Default) {
                    for (step in 0 until 50) {
                        val song = songs[(workerId * 31 + step) % songs.size]
                        when (step % 5) {
                            0 -> repo.toggleFavorite(song)
                            1 -> repo.hideSong(song)
                            2 -> repo.unhideSong(song.id)
                            3 -> repo.recordSongStarted(song)
                            4 -> repo.recordSongProgress(song, 1L)
                        }
                    }
                }
            }
            val readers = (0 until 4).map {
                async(Dispatchers.Default) {
                    repeat(25) {
                        val visible = repo.songs.first()
                        val hidden = repo.hiddenSongs.first()
                        assertEquals(2000, visible.size + hidden.size)
                        repo.searchSongs("Track")
                    }
                }
            }
            (mutators + readers).awaitAll()
        }
        println("[STRESS] MusicRepository 12 mutators + 4 readers concurrent run: ${elapsed}ms, daoWrites=${statsDao.writeCount.get()}")
    }

    @Test
    fun stressAetherJsonAndLrcParser_concurrent16Threads() = runBlocking {
        val jsonSample = """{"videoDetails":{"videoId":"dQw4w9WgXcQ","title":"Test Track","lengthSeconds":"213"},"streamingData":{"adaptiveFormats":[{"itag":140,"url":"https://example.com/140","bitrate":128000}]}}"""
        val lrcSample = (0 until 200).joinToString("\n") { i ->
            "[%02d:%02d.50]Line $i".format(i / 60, i % 60)
        }

        val elapsed = measureTimeMillis {
            val jobs = (0 until 16).map {
                async(Dispatchers.Default) {
                    repeat(200) {
                        val parsedJson = AetherJson.parse(jsonSample) as? AetherJson.Obj
                        assertNotNull(parsedJson)
                        assertEquals("dQw4w9WgXcQ", parsedJson?.getObj("videoDetails")?.getString("videoId"))

                        val parsedLrc = LrcParser.parse(lrcSample)
                        assertEquals(200, parsedLrc.size)
                        assertTrue(LrcParser.getActiveLineIndex(parsedLrc, 65_000L) >= 0)
                    }
                }
            }
            jobs.awaitAll()
        }
        println("[STRESS] Concurrent 16 coroutines x 200 AetherJson+LrcParser parses: ${elapsed}ms")
    }
}
