package io.github.volt997.healthcenter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingDao {
    @Query("SELECT * FROM readings ORDER BY recordedAt DESC, id DESC")
    fun observeAll(): Flow<List<ReadingEntity>>

    @Query("SELECT * FROM readings ORDER BY recordedAt DESC, id DESC")
    suspend fun all(): List<ReadingEntity>

    @Insert
    suspend fun insert(reading: ReadingEntity): Long

    @Update
    suspend fun update(reading: ReadingEntity): Int

    @Insert
    suspend fun insertAll(readings: List<ReadingEntity>)

    @Query("DELETE FROM readings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM readings")
    suspend fun deleteAll()
}
