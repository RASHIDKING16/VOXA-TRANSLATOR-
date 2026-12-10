package com.voxa.translator

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val src: String,
    val tgt: String,
    val input: String,
    val output: String,
    val time: Long = System.currentTimeMillis()
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history WHERE input LIKE '%' || :q || '%' OR output LIKE '%' || :q || '%' ORDER BY time DESC")
    fun search(q: String): Flow<List<HistoryItem>>

    @Insert
    suspend fun insert(item: HistoryItem)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history")
    suspend fun clear()
}

@Database(entities = [HistoryItem::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun dao(): HistoryDao

    companion object {
        @Volatile private var inst: Db? = null
        fun get(c: Context): Db = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "voxa.db").build().also { inst = it }
        }
    }
}
