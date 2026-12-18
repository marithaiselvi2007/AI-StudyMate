package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "documents",
    indices = [Index("userId")]
)
data class LocalDocumentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val subject: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val chunkCount: Int,
    val status: String, // PROCESSING, READY, ERROR, EMPTY, PASSWORD_PROTECTED
    val errorMessage: String = "",
    val uploadedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "document_chunks",
    indices = [Index("userId"), Index("documentId")]
)
data class DocumentChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val documentId: String,
    val documentTitle: String,
    val pageNumber: Int,
    val chunkIndex: Int,
    val content: String,
    val keywords: String,
)

@Entity(
    tableName = "chat_conversations",
    indices = [Index("userId")]
)
data class ChatConversationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "chat_messages",
    indices = [Index("userId"), Index("conversationId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val conversationId: String = "default",
    val subject: String = "",
    val documentFilterId: String, // "" means all documents
    val role: String, // "user" or "model"
    val message: String,
    val supported: Boolean = true,
    val citationsJson: String = "[]",
    val suggestedSwitchSubject: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "summary_notes",
    indices = [Index("userId")]
)
data class SummaryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val documentId: String,
    val documentTitle: String,
    val topic: String,
    val mode: String,
    val difficulty: String,
    val length: String,
    val content: String,
    val citationsJson: String = "[]",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "quiz_attempts",
    indices = [Index("userId")]
)
data class QuizAttemptEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val documentId: String,
    val documentTitle: String,
    val topic: String,
    val difficulty: String,
    val questionType: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val scorePercent: Int,
    val questionsJson: String,
    val weakTopicsCsv: String,
    val durationSeconds: Int,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "flashcards",
    indices = [Index("userId"), Index("documentId")]
)
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val documentId: String,
    val documentTitle: String,
    val topic: String,
    val question: String,
    val answer: String,
    val sourcePage: Int,
    val masteryStatus: String = "NEW", // NEW, UNDERSTOOD, NEEDS_REVISION
    val favorite: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "study_tasks",
    indices = [Index("userId")]
)
data class StudyTaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val subject: String,
    val topic: String,
    val targetDateEpochDay: Long,
    val durationMinutes: Int,
    val completed: Boolean = false,
    val completedAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "study_sessions",
    indices = [Index("userId"), Index("epochDay")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val subject: String,
    val topic: String,
    val durationMinutes: Int,
    val activityType: String, // PDF_READ, AI_CHAT, SUMMARY, QUIZ, FLASHCARDS, PLANNER_TASK
    val epochDay: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface StudyDao {
    // Documents
    @Query("SELECT * FROM documents WHERE userId = :userId ORDER BY uploadedAtMs DESC")
    fun observeDocuments(userId: String): Flow<List<LocalDocumentEntity>>

    @Query("SELECT * FROM documents WHERE userId = :userId AND id = :docId LIMIT 1")
    suspend fun getDocumentById(userId: String, docId: String): LocalDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: LocalDocumentEntity)

    @Query("DELETE FROM documents WHERE userId = :userId AND id = :docId")
    suspend fun deleteDocument(userId: String, docId: String)

    // Chunks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<DocumentChunkEntity>)

    @Query("SELECT * FROM document_chunks WHERE userId = :userId AND documentId = :docId ORDER BY pageNumber ASC, chunkIndex ASC")
    suspend fun getChunksForDocument(userId: String, docId: String): List<DocumentChunkEntity>

    @Query("SELECT * FROM document_chunks WHERE userId = :userId ORDER BY documentId ASC, pageNumber ASC, chunkIndex ASC")
    suspend fun getAllChunksForUser(userId: String): List<DocumentChunkEntity>

    @Query("DELETE FROM document_chunks WHERE userId = :userId AND documentId = :docId")
    suspend fun deleteChunksForDocument(userId: String, docId: String)

    // Chat Conversations & Messages
    @Query("SELECT * FROM chat_conversations WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeConversations(userId: String): Flow<List<ChatConversationEntity>>

    @Query("SELECT * FROM chat_conversations WHERE userId = :userId AND id = :conversationId LIMIT 1")
    suspend fun getConversationById(userId: String, conversationId: String): ChatConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ChatConversationEntity)

    @Query("DELETE FROM chat_conversations WHERE userId = :userId AND id = :conversationId")
    suspend fun deleteConversation(userId: String, conversationId: String)

    @Query("DELETE FROM chat_conversations WHERE userId = :userId")
    suspend fun clearAllConversations(userId: String)

    @Query("SELECT * FROM chat_messages WHERE userId = :userId ORDER BY createdAtMs ASC, id ASC")
    fun observeChatMessages(userId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE userId = :userId AND conversationId = :conversationId ORDER BY createdAtMs ASC, id ASC")
    fun observeChatMessagesForConversation(userId: String, conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE userId = :userId AND conversationId = :conversationId ORDER BY createdAtMs ASC, id ASC")
    suspend fun getChatMessagesForConversation(userId: String, conversationId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(msg: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE userId = :userId AND conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(userId: String, conversationId: String)

    @Query("DELETE FROM chat_messages WHERE userId = :userId")
    suspend fun clearChatHistory(userId: String)

    // Summaries
    @Query("SELECT * FROM summary_notes WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeSummaries(userId: String): Flow<List<SummaryNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSummary(note: SummaryNoteEntity)

    @Query("DELETE FROM summary_notes WHERE userId = :userId AND id = :id")
    suspend fun deleteSummary(userId: String, id: Long)

    // Quizzes
    @Query("SELECT * FROM quiz_attempts WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeQuizAttempts(userId: String): Flow<List<QuizAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizAttempt(attempt: QuizAttemptEntity)

    // Flashcards
    @Query("SELECT * FROM flashcards WHERE userId = :userId ORDER BY createdAtMs DESC, id DESC")
    fun observeFlashcards(userId: String): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcards(cards: List<FlashcardEntity>)

    @Query("UPDATE flashcards SET masteryStatus = :status WHERE userId = :userId AND id = :cardId")
    suspend fun updateFlashcardStatus(userId: String, cardId: Long, status: String)

    @Query("UPDATE flashcards SET favorite = :favorite WHERE userId = :userId AND id = :cardId")
    suspend fun updateFlashcardFavorite(userId: String, cardId: Long, favorite: Boolean)

    @Query("DELETE FROM flashcards WHERE userId = :userId AND documentId = :docId")
    suspend fun deleteFlashcardsForDocument(userId: String, docId: String)

    // Study Tasks
    @Query("SELECT * FROM study_tasks WHERE userId = :userId ORDER BY completed ASC, targetDateEpochDay ASC, createdAtMs DESC")
    fun observeStudyTasks(userId: String): Flow<List<StudyTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyTask(task: StudyTaskEntity)

    @Query("DELETE FROM study_tasks WHERE userId = :userId AND id = :taskId")
    suspend fun deleteStudyTask(userId: String, taskId: String)

    // Study Sessions
    @Query("SELECT * FROM study_sessions WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeStudySessions(userId: String): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(session: StudySessionEntity)

    // Cleanup on user request
    @Query("DELETE FROM summary_notes WHERE userId = :userId")
    suspend fun clearSummaries(userId: String)

    @Query("DELETE FROM quiz_attempts WHERE userId = :userId")
    suspend fun clearQuizAttempts(userId: String)

    @Query("DELETE FROM flashcards WHERE userId = :userId")
    suspend fun clearFlashcards(userId: String)
}

@Database(
    entities = [
        LocalDocumentEntity::class,
        DocumentChunkEntity::class,
        ChatConversationEntity::class,
        ChatMessageEntity::class,
        SummaryNoteEntity::class,
        QuizAttemptEntity::class,
        FlashcardEntity::class,
        StudyTaskEntity::class,
        StudySessionEntity::class,
    ],
    version = 2,
    exportSchema = false
)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_conversations` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_conversations_userId` ON `chat_conversations` (`userId`)")
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `conversationId` TEXT NOT NULL DEFAULT 'default'")
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `subject` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `suggestedSwitchSubject` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_conversationId` ON `chat_messages` (`conversationId`)")
            }
        }

        @Volatile
        private var INSTANCE: StudyDatabase? = null

        fun getInstance(context: Context): StudyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyDatabase::class.java,
                    "ai_studymate.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
