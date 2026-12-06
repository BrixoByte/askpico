package com.askpico.pico.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Small offline cache of the conversation list and transcripts (spec O4 cache decision:
 * implemented, behind CachePolicy so it can be switched off).
 * Powers the "Offline. Old chats are showing." banner.
 */
@Entity(tableName = "conversations")
data class CachedConversation(
    @PrimaryKey val id: String,
    val title: String,
    val preview: String,
    val time: String,
    val updatedAt: Long,
    val direction: String,
    val unread: Boolean,
)

@Entity(tableName = "messages")
data class CachedMessage(
    @PrimaryKey val id: String,
    val conversationId: String,
    val fromUser: Boolean,
    val text: String,
    val time: String,
    val createdAt: Long,
    val fromVoice: Boolean,
)

@Dao
interface ChatCacheDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    suspend fun conversations(): List<CachedConversation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putConversations(items: List<CachedConversation>)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("DELETE FROM conversations")
    suspend fun clearConversations()

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun messages(conversationId: String): List<CachedMessage>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMessages(items: List<CachedMessage>)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteMessages(conversationId: String)

    @Query("DELETE FROM messages")
    suspend fun clearMessages()
}

@Database(entities = [CachedConversation::class, CachedMessage::class], version = 1, exportSchema = false)
abstract class ChatCacheDb : RoomDatabase() {
    abstract fun dao(): ChatCacheDao
}

interface ChatCachePolicy {
    val dao: ChatCacheDao?
}

/** Switchable cache policy: pass enabled=false to bypass the cache entirely (spec O4). */
class ChatCache(context: Context, private val enabled: Boolean = true) : ChatCachePolicy {
    private val db = Room.databaseBuilder(context.applicationContext, ChatCacheDb::class.java, "pico-chat.db").build()
    override val dao: ChatCacheDao? get() = if (enabled) db.dao() else null
}
