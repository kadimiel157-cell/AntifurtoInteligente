package com.antifurto.app.db

import androidx.room.*

@Entity(tableName = "event_history")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val type: String,          // ATIVACAO, LOCALIZACAO, FALHA, CANCELAMENTO, TESTE
    val mode: String,          // OSTENSIVO, DISCRETO, N/A
    val detail: String,        // texto livre: lat/long, mensagem de erro, etc.
    val synced: Boolean = false // se já foi enviado ao proprietário
)

@Dao
interface EventDao {
    @Insert
    suspend fun insert(event: EventEntity): Long

    @Query("SELECT * FROM event_history ORDER BY timestampMillis DESC LIMIT 200")
    suspend fun recent(): List<EventEntity>

    @Query("SELECT * FROM event_history WHERE synced = 0 ORDER BY timestampMillis ASC")
    suspend fun pendingSync(): List<EventEntity>

    @Query("UPDATE event_history SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: Long)
}

@Database(entities = [EventEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: android.content.Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "antifurto.db"
                ).build().also { instance = it }
            }
    }
}
