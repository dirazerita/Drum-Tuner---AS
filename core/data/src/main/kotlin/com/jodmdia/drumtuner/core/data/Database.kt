package com.jodmdia.drumtuner.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface KitDao {
    @Transaction
    @Query("SELECT * FROM kits ORDER BY created_at DESC, id DESC")
    fun kits(): Flow<List<KitWithDrums>>

    @Transaction
    @Query("SELECT * FROM kits WHERE id = :id")
    fun kit(id: Long): Flow<KitWithDrums?>

    @Query("SELECT * FROM drums WHERE id = :id")
    fun drum(id: Long): Flow<Drum?>

    @Query("SELECT COUNT(*) FROM kits")
    suspend fun count(): Int

    @Insert
    suspend fun insert(kit: Kit): Long

    @Insert
    suspend fun insert(drums: List<Drum>)

    @Update
    suspend fun update(drum: Drum)

    @Query("UPDATE kits SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE drums SET saved_hz = :hz, saved_at = :at, checked_hz = NULL, checked_at = NULL WHERE id = :id")
    suspend fun saveTuning(id: Long, hz: Double, at: Long)

    @Query("UPDATE drums SET checked_hz = :hz, checked_at = :at WHERE id = :id")
    suspend fun saveCheck(id: Long, hz: Double, at: Long)

    @Query("DELETE FROM kits WHERE id = :id")
    suspend fun delete(id: Long)

    @Transaction
    suspend fun insertWithDrums(kit: Kit, drums: List<Drum>): Long {
        val id = insert(kit)
        insert(drums.mapIndexed { index, drum -> drum.copy(id = 0, kitId = id, position = index) })
        return id
    }
}

@Dao
internal interface LugRoundDao {
    @Query("SELECT * FROM lug_rounds ORDER BY taken_at DESC, id DESC")
    fun all(): Flow<List<LugRound>>

    @Query("SELECT * FROM lug_rounds WHERE drum_id = :drumId ORDER BY taken_at DESC, id DESC")
    fun forDrum(drumId: Long): Flow<List<LugRound>>

    @Insert
    suspend fun insert(round: LugRound): Long

    @Query("DELETE FROM lug_rounds WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Kit::class, Drum::class, LugRound::class], version = 1)
@TypeConverters(Converters::class)
internal abstract class DrumDatabase : RoomDatabase() {
    abstract fun kits(): KitDao
    abstract fun rounds(): LugRoundDao
}
