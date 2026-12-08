package com.hughdevelopment.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StatsDao {

    @Query("SELECT * FROM playback_stats ORDER BY total_seconds_listened DESC, play_count DESC")
    fun getAllStatsFlow(): Flow<List<StatsEntity>>

    @Query("SELECT * FROM playback_stats")
    suspend fun getAllStatsList(): List<StatsEntity>

    @Query("SELECT * FROM playback_stats WHERE is_favorite = 1")
    fun getFavoriteStatsFlow(): Flow<List<StatsEntity>>

    @Query("SELECT * FROM playback_stats ORDER BY total_seconds_listened DESC, play_count DESC LIMIT :limit")
    fun getTopPlayedTracks(limit: Int): Flow<List<StatsEntity>>

    @Query("SELECT song_id FROM playback_stats WHERE is_hidden = 1")
    fun getHiddenSongIdsFlow(): Flow<List<Long>>

    @Query("SELECT * FROM playback_stats WHERE is_hidden = 1")
    fun getHiddenStatsFlow(): Flow<List<StatsEntity>>

    @Query("UPDATE playback_stats SET is_hidden = :isHidden WHERE song_id = :songId")
    suspend fun updateSongHidden(songId: Long, isHidden: Boolean)

    @Query("UPDATE playback_stats SET is_hidden = 0")
    suspend fun unhideAllSongs()

    @Query("SELECT * FROM playback_stats WHERE song_id = :songId LIMIT 1")
    suspend fun getStatsForSong(songId: Long): StatsEntity?

    @Query("SELECT SUM(total_seconds_listened) FROM playback_stats")
    fun getTotalSecondsListenedFlow(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM playback_stats WHERE play_count > 0")
    fun getUniquePlayedCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM playback_stats WHERE is_favorite = 1")
    fun getFavoriteCountFlow(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(stats: StatsEntity)

    @Transaction
    suspend fun recordTrackStarted(songId: Long, title: String, artist: String) {
        val existing = getStatsForSong(songId)
        if (existing == null) {
            insertOrUpdate(
                StatsEntity(
                    songId = songId,
                    title = title,
                    artist = artist,
                    playCount = 1,
                    totalSecondsListened = 0L,
                    lastPlayedTimestamp = System.currentTimeMillis()
                )
            )
        } else {
            insertOrUpdate(
                existing.copy(
                    playCount = existing.playCount + 1,
                    lastPlayedTimestamp = System.currentTimeMillis()
                )
            )
        }
    }

    @Transaction
    suspend fun addSecondsListened(songId: Long, title: String, artist: String, seconds: Long) {
        if (seconds <= 0) return
        val existing = getStatsForSong(songId)
        if (existing == null) {
            insertOrUpdate(
                StatsEntity(
                    songId = songId,
                    title = title,
                    artist = artist,
                    playCount = 1,
                    totalSecondsListened = seconds,
                    lastPlayedTimestamp = System.currentTimeMillis()
                )
            )
        } else {
            insertOrUpdate(
                existing.copy(
                    totalSecondsListened = existing.totalSecondsListened + seconds
                )
            )
        }
    }

    @Transaction
    suspend fun setSongHidden(songId: Long, title: String, artist: String, isHidden: Boolean) {
        val existing = getStatsForSong(songId)
        if (existing == null) {
            insertOrUpdate(
                StatsEntity(
                    songId = songId,
                    title = title,
                    artist = artist,
                    playCount = 0,
                    totalSecondsListened = 0L,
                    isHidden = isHidden
                )
            )
        } else {
            insertOrUpdate(existing.copy(isHidden = isHidden))
        }
    }

    @Transaction
    suspend fun setSongsHidden(songs: List<StatsEntity>) {
        if (songs.isEmpty()) return
        val existingMap = getAllStatsList().associateBy { it.songId }
        for (input in songs) {
            val existing = existingMap[input.songId]
            insertOrUpdate(existing?.copy(isHidden = input.isHidden) ?: input)
        }
    }

    @Transaction
    suspend fun toggleFavorite(songId: Long, title: String, artist: String): Boolean {
        val existing = getStatsForSong(songId)
        return if (existing == null) {
            insertOrUpdate(
                StatsEntity(
                    songId = songId,
                    title = title,
                    artist = artist,
                    playCount = 0,
                    totalSecondsListened = 0,
                    isFavorite = true
                )
            )
            true
        } else {
            val newFav = !existing.isFavorite
            insertOrUpdate(existing.copy(isFavorite = newFav))
            newFav
        }
    }
}
