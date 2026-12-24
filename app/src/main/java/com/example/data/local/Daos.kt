package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query(
        """
        SELECT t.id, t.title, t.lastMode, t.modelId, t.updatedAt,
               (SELECT COUNT(*) FROM chat_messages m WHERE m.threadId = t.id) AS messageCount
        FROM chat_threads t
        ORDER BY t.updatedAt DESC
        """
    )
    fun observeThreadSummaries(): Flow<List<ThreadSummaryRow>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC, id ASC")
    fun observeMessagesForThread(threadId: Long): Flow<List<ChatMessageEntity>>

    @Query(
        """
        SELECT * FROM (
            SELECT * FROM chat_messages
            WHERE threadId = :threadId AND isError = 0
            ORDER BY createdAt DESC, id DESC
            LIMIT :limit
        )
        ORDER BY createdAt ASC, id ASC
        """
    )
    suspend fun getRecentContextMessages(threadId: Long, limit: Int): List<ChatMessageEntity>

    @Query("SELECT imagePath FROM chat_messages WHERE threadId = :threadId AND imagePath IS NOT NULL")
    suspend fun getImagePathsForThread(threadId: Long): List<String>

    @Query("SELECT generatedImagePath FROM chat_messages WHERE threadId = :threadId AND generatedImagePath IS NOT NULL")
    suspend fun getGeneratedPathsForThread(threadId: Long): List<String>

    @Query("SELECT attachmentsJson FROM chat_messages WHERE threadId = :threadId")
    suspend fun getAttachmentsJsonForThread(threadId: Long): List<String>

    @Query("SELECT imagePath FROM chat_messages WHERE imagePath IS NOT NULL")
    suspend fun getAllImagePaths(): List<String>

    @Query("SELECT generatedImagePath FROM chat_messages WHERE generatedImagePath IS NOT NULL")
    suspend fun getAllGeneratedPaths(): List<String>

    @Query("SELECT attachmentsJson FROM chat_messages")
    suspend fun getAllAttachmentsJson(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET updatedAt = :updatedAt, lastMode = :mode, modelId = :modelId WHERE id = :threadId")
    suspend fun touchThread(threadId: Long, updatedAt: Long, mode: String, modelId: String)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThreadById(threadId: Long)

    @Query("DELETE FROM chat_threads")
    suspend fun deleteAllThreads()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM local_notes ORDER BY updatedAt DESC, id DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM local_notes ORDER BY updatedAt DESC, id DESC")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query(
        """
        SELECT * FROM local_notes
        WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC, id DESC
        """
    )
    suspend fun searchNotes(query: String): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Query("DELETE FROM local_notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long): Int

    @Query("DELETE FROM local_notes WHERE LOWER(title) = LOWER(:title)")
    suspend fun deleteNoteByExactTitle(title: String): Int
}
