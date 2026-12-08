package com.hughdevelopment.player.stress

import android.content.ContextWrapper
import com.hughdevelopment.player.audio.WaveformExtractor
import com.hughdevelopment.player.data.db.DailyListeningEntity
import com.hughdevelopment.player.data.db.StatsEntity
import com.hughdevelopment.player.data.model.Song
import com.hughdevelopment.player.data.repository.MusicRepository
import com.hughdevelopment.player.data.settings.TimeDisplayFormat
import com.hughdevelopment.player.data.settings.formatListeningTime
import com.hughdevelopment.player.data.source.MediaStoreScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random
import kotlin.system.measureTimeMillis

/**
 * Large-scale (10,000 - 15,000+ songs) simulation & performance stress tests
 * for MusicRepository, WaveformExtractor, and Settings formatters.
 */
class LargeScaleLibraryStressTest {

    private fun createRepo(
        statsDao: FakeStatsDao = FakeStatsDao(),
        playlistDao: FakePlaylistDao = FakePlaylistDao(),
        dailyDao: FakeDailyListeningDao = FakeDailyListeningDao()
    ): MusicRepository {
        val ctx = ContextWrapper(null)
        return MusicRepository(
            scanner = MediaStoreScanner(ctx),
            statsDao = statsDao,
            playlistDao = playlistDao,
            dailyListeningDao = dailyDao,
            context = ctx
        )
    }

    @Test
    fun stressMusicRepository_15000SongsFlowsAndSearch() = runBlocking {
        val statsDao = FakeStatsDao()
        val playlistDao = FakePlaylistDao()
        val repo = createRepo(statsDao = statsDao, playlistDao = playlistDao)

        val songs15k = generateSongs(15_000, includeEdgeCases = true)

        // Seed 2,000 favorites and 1,000 hidden songs
        val seededStats = (1L..3000L).map { id ->
            StatsEntity(
                songId = id,
                title = "Track Title #$id",
                artist = "Artist",
                playCount = (id % 50).toInt(),
                totalSecondsListened = id * 10L,
                isFavorite = id <= 2000L,
                isHidden = id in 2001L..3000L
            )
        }
        statsDao.seed(seededStats)

        val injectTime = measureTimeMillis {
            repo.setRawSongsForTest(songs15k)
        }

        var visibleCount = 0
        var hiddenCount = 0
        val flowCollectTime = measureTimeMillis {
            val allWithHidden = repo.allSongsWithHidden.first()
            assertEquals(15_000, allWithHidden.size)
            val visible = repo.songs.first()
            val hidden = repo.hiddenSongs.first()
            visibleCount = visible.size
            hiddenCount = hidden.size
            assertEquals(14_000, visibleCount)
            assertEquals(1_000, hiddenCount)
        }

        val searchTime = measureTimeMillis {
            // 100 consecutive searches across 15,000 songs
            for (q in 0 until 100) {
                val query = when (q % 4) {
                    0 -> "Aline"
                    1 -> "Playback"
                    2 -> "NONEXISTENT_QUERY_XYZ_$q"
                    else -> "1499"
                }
                repo.searchSongs(query)
            }
        }

        println("[STRESS] 15,000 songs: inject=${injectTime}ms, flows=${flowCollectTime}ms (visible=$visibleCount, hidden=$hiddenCount), 100 searches=${searchTime}ms")
        assertTrue("15k flow collection too slow: ${flowCollectTime}ms", flowCollectTime < 5000)
        assertTrue("100 searches across 15k songs too slow: ${searchTime}ms", searchTime < 5000)
    }

    @Test
    fun stressMusicRepository_autoOrganize10000Songs_measuresNPlusOneDaoPattern() = runBlocking {
        val playlistDao = FakePlaylistDao()
        val repo = createRepo(playlistDao = playlistDao)
        val songs10k = generateSongs(10_000, includeEdgeCases = true)
        repo.setRawSongsForTest(songs10k)

        var counts: Map<String, Int> = emptyMap()
        val elapsed = measureTimeMillis {
            counts = repo.autoOrganizeWithAiPresets(songs10k)
        }

        val totalAssigned = counts.values.sum()
        assertEquals(10_000, totalAssigned)
        println(
            "[STRESS] autoOrganizeWithAiPresets(10,000 songs): ${elapsed}ms, " +
                "singleCrossRefInserts=${playlistDao.singleCrossRefInserts.get()}, " +
                "batchCrossRefInserts=${playlistDao.batchCrossRefInserts.get()}, " +
                "distribution=$counts"
        )
        // Document N+1 pattern if singleCrossRefInserts == 10_000
        if (playlistDao.singleCrossRefInserts.get() == 10_000 && playlistDao.batchCrossRefInserts.get() == 0) {
            println("[PERF FINDING] autoOrganizeWithAiPresets performs 10,000 individual insertSongCrossRef calls instead of batch insertSongCrossRefs!")
        }
    }

    @Test
    fun stressMusicRepository_getListeningOverview15000StatsAnd3650Days() = runBlocking {
        val statsDao = FakeStatsDao()
        val dailyDao = FakeDailyListeningDao()
        val repo = createRepo(statsDao = statsDao, dailyDao = dailyDao)

        // 15,000 stats rows
        val stats = (1L..15_000L).map { id ->
            StatsEntity(
                songId = id,
                title = "Song $id",
                artist = "Artist ${id % 200}",
                playCount = (id % 100).toInt() + 1,
                totalSecondsListened = id * 3L,
                isFavorite = id % 5L == 0L
            )
        }
        statsDao.seed(stats)

        // 3,650 consecutive days (10-year streak!)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        val dailyRecords = (0 until 3650).map { daysAgo ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -daysAgo)
            DailyListeningEntity(
                dateKey = sdf.format(c.time),
                totalSecondsListened = 600L,
                songsPlayedCount = 5,
                hasValidStreakDay = true
            )
        }
        dailyDao.seed(dailyRecords)

        val elapsed = measureTimeMillis {
            val overview = repo.getListeningOverview().first()
            assertEquals(10, overview.topSongs.size)
            assertEquals(3650, overview.streakInfo.currentStreak)
            assertTrue(overview.streakInfo.isTodayCompleted)
            assertEquals(15_000, overview.uniqueTracksListened)
        }
        println("[STRESS] getListeningOverview(15,000 stats + 3,650 daily records): ${elapsed}ms")
        assertTrue("getListeningOverview too slow: ${elapsed}ms", elapsed < 5000)
    }

    @Test
    fun stressMusicRepository_hideSongs5000Batch() = runBlocking {
        val statsDao = FakeStatsDao()
        val repo = createRepo(statsDao = statsDao)
        val songs5k = generateSongs(5_000, includeEdgeCases = false)
        repo.setRawSongsForTest(songs5k)

        val elapsed = measureTimeMillis {
            repo.hideSongs(songs5k)
        }
        val hidden = repo.hiddenSongs.first()
        assertEquals(5_000, hidden.size)
        println("[STRESS] hideSongs(5,000 songs): ${elapsed}ms, daoWrites=${statsDao.writeCount.get()}")
    }

    @Test
    fun stressWaveformExtractor_filesAnd64ConcurrentCoroutines() = runBlocking {
        val tempDir = createTempDir("waveform_stress")
        try {
            val waveformDao = FakeWaveformDao()
            val db = FakePlayerDatabase(waveform = waveformDao)

            // Create test files of edge-case sizes: 0B, 100B, 8192B (boundary), 8193B, 256KB
            val f0 = File(tempDir, "empty.mp3").apply { writeBytes(ByteArray(0)) }
            val f100 = File(tempDir, "tiny.mp3").apply { writeBytes(ByteArray(100) { 42 }) }
            val f8192 = File(tempDir, "boundary_8192.mp3").apply { writeBytes(ByteArray(8192) { 55 }) }
            val f8193 = File(tempDir, "boundary_8193.mp3").apply { writeBytes(ByteArray(8193) { (it % 127).toByte() }) }
            val f256k = File(tempDir, "large.mp3").apply {
                val rng = Random(7)
                writeBytes(ByteArray(256 * 1024) { rng.nextInt().toByte() })
            }

            val edgeSongs = listOf(
                Song(90001L, "Empty", "A", "B", 10000, testUri("content://1"), null, f0.absolutePath, 0, 0),
                Song(90002L, "Tiny", "A", "B", 10000, testUri("content://2"), null, f100.absolutePath, 100, 0),
                Song(90003L, "B8192", "A", "B", 10000, testUri("content://3"), null, f8192.absolutePath, 8192, 0),
                Song(90004L, "B8193", "A", "B", 10000, testUri("content://4"), null, f8193.absolutePath, 8193, 0),
                Song(90005L, "Large", "A", "B", 10000, testUri("content://5"), null, f256k.absolutePath, 256 * 1024, 0),
                Song(90006L, "Missing", "A", "B", 10000, testUri("content://6"), null, File(tempDir, "nope.mp3").absolutePath, 0, 0),
                Song(90007L, "Dir", "A", "B", 10000, testUri("content://7"), null, tempDir.absolutePath, 0, 0)
            )

            for (s in edgeSongs) {
                val wf = WaveformExtractor.getWaveformForSong(s, db)
                assertEquals(WaveformExtractor.BAR_COUNT, wf.size)
                for (p in wf) {
                    assertFalse(p.isNaN())
                    assertTrue("Point out of range: $p", p in 0.15f..1.0f)
                }
            }

            // 64 concurrent coroutines requesting 200 distinct + overlapping songs
            val concurrentSongs = (91000L until 91200L).map { id ->
                Song(id, "Concurrent $id", "A", "B", 180000, testUri("content://$id"), null, f256k.absolutePath, 256 * 1024, 0)
            }

            val elapsed = measureTimeMillis {
                val jobs = (0 until 64).map { worker ->
                    async(Dispatchers.Default) {
                        for (k in 0 until 20) {
                            val song = concurrentSongs[(worker * 7 + k) % concurrentSongs.size]
                            val wf = WaveformExtractor.getWaveformForSong(song, db)
                            assertEquals(WaveformExtractor.BAR_COUNT, wf.size)
                        }
                    }
                }
                jobs.awaitAll()
            }
            println("[STRESS] WaveformExtractor 64 coroutines x 20 lookups: ${elapsed}ms, dbReads=${waveformDao.dbReads.get()}, dbWrites=${waveformDao.dbWrites.get()}")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun fuzzFormatListeningTime_extremeValues() {
        val values = listOf(Long.MIN_VALUE, -1000L, -1L, 0L, 1L, 59L, 60L, 3599L, 3600L, 86400L, Long.MAX_VALUE / 2, Long.MAX_VALUE)
        for (v in values) {
            for (fmt in TimeDisplayFormat.entries) {
                val formatted = formatListeningTime(v, fmt)
                assertTrue("Blank formatted time for $v / $fmt", formatted.isNotBlank())
            }
        }
    }
}
