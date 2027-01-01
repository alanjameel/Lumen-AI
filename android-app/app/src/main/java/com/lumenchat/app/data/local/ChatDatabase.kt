package com.lumenchat.app.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lumenchat.app.data.model.AttachmentMeta
import com.lumenchat.app.data.model.AttachmentType
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Account this chat belongs to, or "" for a guest chat that is only on this phone */
    @ColumnInfo(defaultValue = "") val ownerId: String = "",
    /** True once the account has received this chat */
    @ColumnInfo(defaultValue = "0") val inCloud: Boolean = false
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatEntity::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("chatId")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val role: String,
    val content: String,
    val attachments: List<AttachmentMeta>,
    val isError: Boolean,
    val createdAt: Long
)

class AttachmentConverters {
    @TypeConverter
    fun fromAttachmentList(list: List<AttachmentMeta>): String {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("type", item.type.name)
            obj.put("displayName", item.displayName)
            obj.put("sizeBytes", item.sizeBytes)
            obj.put("mimeType", item.mimeType)
            if (item.localFilePath != null) {
                obj.put("localFilePath", item.localFilePath)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toAttachmentList(raw: String?): List<AttachmentMeta> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AttachmentMeta(
                            id = obj.optString("id"),
                            type = runCatching {
                                AttachmentType.valueOf(obj.optString("type", "IMAGE"))
                            }.getOrDefault(AttachmentType.IMAGE),
                            displayName = obj.optString("displayName", "Attachment"),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            localFilePath = obj.optString("localFilePath").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface ChatDao {
    // Includes guest chats, which are moved to the account right after signing in
    @Query("SELECT * FROM chats WHERE ownerId IN ('', :ownerId) ORDER BY updatedAt DESC")
    fun observeChats(ownerId: String): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats WHERE ownerId IN ('', :ownerId)")
    suspend fun getChats(ownerId: String): List<ChatEntity>

    @Query("SELECT * FROM chats WHERE id = :chatId")
    suspend fun getChat(chatId: String): ChatEntity?

    @Query("SELECT * FROM chats WHERE id = :chatId")
    fun observeChat(chatId: String): Flow<ChatEntity?>

    @Query("UPDATE chats SET ownerId = :ownerId WHERE id = :chatId")
    suspend fun setOwner(chatId: String, ownerId: String)

    @Query("DELETE FROM chats WHERE inCloud = 1 AND ownerId NOT IN ('', :ownerId)")
    suspend fun deleteSyncedChatsOfOthers(ownerId: String)

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC")
    fun observeMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC")
    suspend fun getMessagesOnce(chatId: String): List<MessageEntity>

    @Query("SELECT MAX(createdAt) FROM messages WHERE chatId = :chatId")
    suspend fun lastMessageTime(chatId: String): Long?

    @Query("SELECT COUNT(*) FROM messages WHERE chatId = :chatId")
    suspend fun countMessages(chatId: String): Int

    // Not REPLACE: that deletes the old row first, and its messages with it
    @Upsert
    suspend fun upsertChat(chat: ChatEntity)

    @Query("UPDATE chats SET title = :title, updatedAt = :updatedAt WHERE id = :chatId")
    suspend fun renameChat(chatId: String, title: String, updatedAt: Long)

    @Query("UPDATE chats SET updatedAt = :updatedAt WHERE id = :chatId")
    suspend fun touchChat(chatId: String, updatedAt: Long)

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun deleteChat(chatId: String)

    @Upsert
    suspend fun upsertMessages(messages: List<MessageEntity>)

    @Query("UPDATE messages SET content = :content, isError = :isError WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: String, content: String, isError: Boolean)
}

@Database(
    entities = [ChatEntity::class, MessageEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(AttachmentConverters::class)
abstract class LumenDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var INSTANCE: LumenDatabase? = null

        private val ADD_ACCOUNTS = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN ownerId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chats ADD COLUMN inCloud INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): LumenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LumenDatabase::class.java,
                    "lumen_chat.db"
                ).addMigrations(ADD_ACCOUNTS).build().also { INSTANCE = it }
            }
        }
    }
}
