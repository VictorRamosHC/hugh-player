package com.hughdevelopment.player.stress

import android.content.Context
import android.net.TestUri
import android.net.Uri
import androidx.room.DatabaseConfiguration
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.hughdevelopment.player.data.db.DailyListeningDao
import com.hughdevelopment.player.data.db.DailyListeningEntity
import com.hughdevelopment.player.data.db.DownloadDao
import com.hughdevelopment.player.data.db.DownloadEntity
import com.hughdevelopment.player.data.db.PlayerDatabase
import com.hughdevelopment.player.data.db.PlaylistDao
import com.hughdevelopment.player.data.db.PlaylistEntity
import com.hughdevelopment.player.data.db.PlaylistSongCrossRef
import com.hughdevelopment.player.data.db.StatsDao
import com.hughdevelopment.player.data.db.StatsEntity
import com.hughdevelopment.player.data.db.WaveformDao
import com.hughdevelopment.player.data.db.WaveformEntity
import com.hughdevelopment.player.data.model.Song
import com.hughdevelopment.player.data.repository.MusicRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

fun testUri(path: String): Uri = TestUri(path)

fun generateSongs(count: Int, includeEdgeCases: Boolean = true): List<Song> {
    val artists = listOf(
        "Aline Barros", "Fernandinho", "Anderson Freire", "Damares",
        "Metallica", "Pink Floyd", "Miles Davis", "Bach", "Desconhecido", "Artist 🔥"
    )
    val albums = listOf("Louvor", "Acoustic", "Live 2025", "Greatest Hits", "Reuniões")
    return List(count) { i ->
        val id = (i + 1).toLong()
        val title = when {
            includeEdgeCases && i % 1000 == 0 -> "" // empty title edge case
            includeEdgeCases && i % 777 == 0 -> "Hino de Adoração #${i} " + "A".repeat(200)
            includeEdgeCases && i % 50 == 0 -> "Canção Playback Instrumental #$i"
            includeEdgeCases && i % 70 == 0 -> "Ata Reunião Mensal #$i"
            else -> "Track Title #$i"
        }
        val artist = artists[i % artists.size]
        val album = albums[i % albums.size]
        val path = when {
            i % 70 == 0 -> "/storage/emulated/0/Music/4 - audios de reunioes/meeting_$i.mp3"
            i % 50 == 0 -> "/storage/emulated/0/Music/2 - cristas (playback)/pb_$i.mp3"
            i % 10 == 0 -> "/storage/emulated/0/Music/1 - cristas (cantado)/hino_$i.mp3"
            else -> "/storage/emulated/0/Music/All/track_$i.mp3"
        }
        Song(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = 180_000L + (i % 300) * 1000L,
            contentUri = testUri("content://media/external/audio/media/$id"),
            albumArtUri = if (i % 3 == 0) testUri("content://media/external/audio/albumart/$id") else null,
            dataPath = path,
            sizeBytes = 4_500_000L + (i % 10) * 512_000L,
            dateAdded = 1_700_000_000L + i
        )
    }
}

@Suppress("UNCHECKED_CAST")
fun MusicRepository.setRawSongsForTest(songs: List<Song>) {
    val field = MusicRepository::class.java.getDeclaredField("_rawSongs")
    field.isAccessible = true
    val flow = field.get(this) as MutableStateFlow<List<Song>>
    flow.value = songs
}

class FakeStatsDao : StatsDao {
    private val store = ConcurrentHashMap<Long, StatsEntity>()
    private val flow = MutableStateFlow<List<StatsEntity>>(emptyList())
    val writeCount = AtomicInteger(0)

    private fun publish() {
        flow.value = store.values.sortedWith(
            compareByDescending<StatsEntity> { it.totalSecondsListened }
                .thenByDescending { it.playCount }
        )
    }

    fun seed(entities: List<StatsEntity>) {
        for (e in entities) store[e.songId] = e
        publish()
    }

    override fun getAllStatsFlow(): Flow<List<StatsEntity>> = flow
    override suspend fun getAllStatsList(): List<StatsEntity> = store.values.toList()
    override fun getFavoriteStatsFlow(): Flow<List<StatsEntity>> = flow.map { list -> list.filter { it.isFavorite } }
    override fun getTopPlayedTracks(limit: Int): Flow<List<StatsEntity>> = flow.map { it.take(limit) }
    override fun getHiddenSongIdsFlow(): Flow<List<Long>> = flow.map { list -> list.filter { it.isHidden }.map { it.songId } }
    override fun getHiddenStatsFlow(): Flow<List<StatsEntity>> = flow.map { list -> list.filter { it.isHidden } }

    override suspend fun updateSongHidden(songId: Long, isHidden: Boolean) {
        writeCount.incrementAndGet()
        store.computeIfPresent(songId) { _, existing -> existing.copy(isHidden = isHidden) }
        publish()
    }

    override suspend fun unhideAllSongs() {
        writeCount.incrementAndGet()
        for ((k, v) in store) {
            if (v.isHidden) store[k] = v.copy(isHidden = false)
        }
        publish()
    }

    override suspend fun getStatsForSong(songId: Long): StatsEntity? = store[songId]
    override fun getTotalSecondsListenedFlow(): Flow<Long?> = flow.map { list -> list.sumOf { it.totalSecondsListened } }
    override fun getUniquePlayedCountFlow(): Flow<Int> = flow.map { list -> list.count { it.playCount > 0 } }
    override fun getFavoriteCountFlow(): Flow<Int> = flow.map { list -> list.count { it.isFavorite } }

    override suspend fun insertOrUpdate(stats: StatsEntity) {
        writeCount.incrementAndGet()
        store[stats.songId] = stats
        publish()
    }
}

class FakePlaylistDao : PlaylistDao {
    private val nextId = AtomicLong(1L)
    private val playlists = ConcurrentHashMap<Long, PlaylistEntity>()
    private val crossRefs = ConcurrentHashMap<Pair<Long, Long>, PlaylistSongCrossRef>()
    private val playlistsFlow = MutableStateFlow<List<PlaylistEntity>>(emptyList())
    private val crossRefsFlow = MutableStateFlow<List<PlaylistSongCrossRef>>(emptyList())
    val singleCrossRefInserts = AtomicInteger(0)
    val batchCrossRefInserts = AtomicInteger(0)

    private fun publishPlaylists() {
        playlistsFlow.value = playlists.values.sortedBy { it.id }
    }

    private fun publishRefs() {
        crossRefsFlow.value = crossRefs.values.sortedBy { it.addedAt }
    }

    override fun getAllPlaylistsFlow(): Flow<List<PlaylistEntity>> = playlistsFlow
    override suspend fun getAllPlaylistsList(): List<PlaylistEntity> = playlists.values.sortedBy { it.id }
    override suspend fun getPlaylistById(id: Long): PlaylistEntity? = playlists[id]
    override suspend fun getPlaylistByName(name: String): PlaylistEntity? = playlists.values.firstOrNull { it.name == name }

    override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
        val id = if (playlist.id == 0L) nextId.getAndIncrement() else playlist.id
        playlists[id] = playlist.copy(id = id)
        publishPlaylists()
        return id
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        playlists.remove(playlistId)
        publishPlaylists()
    }

    override suspend fun deleteSongsForPlaylist(playlistId: Long) {
        crossRefs.keys.filter { it.first == playlistId }.forEach { crossRefs.remove(it) }
        publishRefs()
    }

    override fun getSongIdsForPlaylistFlow(playlistId: Long): Flow<List<Long>> =
        crossRefsFlow.map { list -> list.filter { it.playlistId == playlistId }.map { it.songId } }

    override suspend fun getSongIdsForPlaylist(playlistId: Long): List<Long> =
        crossRefs.values.filter { it.playlistId == playlistId }.map { it.songId }

    override fun getAllPlaylistSongsFlow(): Flow<List<PlaylistSongCrossRef>> = crossRefsFlow

    override suspend fun insertSongCrossRef(ref: PlaylistSongCrossRef) {
        singleCrossRefInserts.incrementAndGet()
        crossRefs.putIfAbsent(ref.playlistId to ref.songId, ref)
        // Note: only publish occasionally if huge, or publish every time like Room invalidation
        publishRefs()
    }

    override suspend fun insertSongCrossRefs(refs: List<PlaylistSongCrossRef>) {
        batchCrossRefInserts.incrementAndGet()
        for (ref in refs) {
            crossRefs.putIfAbsent(ref.playlistId to ref.songId, ref)
        }
        publishRefs()
    }

    override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        crossRefs.remove(playlistId to songId)
        publishRefs()
    }

    override suspend fun getPlaylistCount(): Int = playlists.size
}

class FakeDailyListeningDao : DailyListeningDao {
    private val store = ConcurrentHashMap<String, DailyListeningEntity>()
    private val flow = MutableStateFlow<List<DailyListeningEntity>>(emptyList())

    private fun publish() {
        flow.value = store.values.sortedByDescending { it.dateKey }
    }

    fun seed(records: List<DailyListeningEntity>) {
        for (r in records) store[r.dateKey] = r
        publish()
    }

    override fun getAllDailyRecordsFlow(): Flow<List<DailyListeningEntity>> = flow
    override suspend fun getAllDailyRecordsList(): List<DailyListeningEntity> = store.values.sortedBy { it.dateKey }
    override fun getRecordsForMonthFlow(monthPrefix: String): Flow<List<DailyListeningEntity>> =
        flow.map { list -> list.filter { it.dateKey.startsWith(monthPrefix.removeSuffix("%")) } }
    override suspend fun getRecentDays(limit: Int): List<DailyListeningEntity> =
        store.values.sortedByDescending { it.dateKey }.take(limit)
    override suspend fun getRecordForDate(dateKey: String): DailyListeningEntity? = store[dateKey]
    override fun getTotalActiveDaysFlow(): Flow<Int> = flow.map { list -> list.count { it.hasValidStreakDay } }

    override suspend fun insertOrUpdate(record: DailyListeningEntity) {
        store[record.dateKey] = record
        publish()
    }
}

class FakeWaveformDao : WaveformDao {
    val store = ConcurrentHashMap<Long, String>()
    val dbReads = AtomicInteger(0)
    val dbWrites = AtomicInteger(0)

    override suspend fun getWaveformPoints(songId: Long): String? {
        dbReads.incrementAndGet()
        return store[songId]
    }

    override suspend fun insertWaveform(waveform: WaveformEntity) {
        dbWrites.incrementAndGet()
        store[waveform.songId] = waveform.points
    }
}

class FakeDownloadDao : DownloadDao {
    override fun getAllDownloads(): Flow<List<DownloadEntity>> = MutableStateFlow(emptyList())
    override fun getDownloadsByStatus(status: String): Flow<List<DownloadEntity>> = MutableStateFlow(emptyList())
    override fun getActiveDownloads(): Flow<List<DownloadEntity>> = MutableStateFlow(emptyList())
    override fun getCompletedDownloads(): Flow<List<DownloadEntity>> = MutableStateFlow(emptyList())
    override suspend fun getDownload(videoId: String): DownloadEntity? = null
    override fun observeDownload(videoId: String): Flow<DownloadEntity?> = MutableStateFlow(null)
    override suspend fun insertDownload(entity: DownloadEntity) {}
    override suspend fun updateProgress(videoId: String, bytesDownloaded: Long, totalBytes: Long, status: String) {}
    override suspend fun updateStatus(videoId: String, status: String, errorMessage: String?) {}
    override suspend fun deleteDownload(videoId: String) {}
    override suspend fun clearCompleted() {}
    override suspend fun deleteAll() {}
}

class FakePlayerDatabase(
    private val stats: StatsDao = FakeStatsDao(),
    private val playlists: PlaylistDao = FakePlaylistDao(),
    private val daily: DailyListeningDao = FakeDailyListeningDao(),
    private val waveform: WaveformDao = FakeWaveformDao(),
    private val download: DownloadDao = FakeDownloadDao()
) : PlayerDatabase() {
    override fun statsDao(): StatsDao = stats
    override fun playlistDao(): PlaylistDao = playlists
    override fun dailyListeningDao(): DailyListeningDao = daily
    override fun waveformDao(): WaveformDao = waveform
    override fun downloadDao(): DownloadDao = download

    override fun createOpenHelper(config: DatabaseConfiguration): SupportSQLiteOpenHelper {
        throw UnsupportedOperationException("Not needed in FakePlayerDatabase")
    }

    override fun createInvalidationTracker(): InvalidationTracker {
        return InvalidationTracker(this, emptyMap(), emptyMap(), "playback_stats")
    }

    override fun clearAllTables() {}
}
