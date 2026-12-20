package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val intentType: String,
    val engineUsed: String,
    val actionStatus: String,
    val timestamp: Long,
)

@Entity(tableName = "settings")
data class AssistantSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Dao
interface NegmDao {
    @Query("SELECT * FROM messages ORDER BY timestamp ASC, id ASC")
    fun observeMessages(): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(entity: ConversationMessageEntity): Long

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM settings")
    fun observeAllSettings(): Flow<List<AssistantSettingEntity>>

    @Query("SELECT * FROM settings")
    suspend fun getAllSettings(): List<AssistantSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AssistantSettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: List<AssistantSettingEntity>)
}

@Database(
    entities = [ConversationMessageEntity::class, AssistantSettingEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class NegmDatabase : RoomDatabase() {
    abstract fun negmDao(): NegmDao

    companion object {
        @Volatile
        private var INSTANCE: NegmDatabase? = null

        fun getInstance(context: Context): NegmDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NegmDatabase::class.java,
                    "negm_ai_local.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
