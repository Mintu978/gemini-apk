package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chat_threads",
    indices = [Index(value = ["updatedAt"])]
)
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val lastMode: String = "CHAT",
    val modelId: String = "gemini-helium",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["threadId", "createdAt"])]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String,
    val text: String,
    val thoughtText: String? = null,
    val modelId: String? = null,
    val modelBadge: String? = null,
    val mode: String = "CHAT",
    val imagePath: String? = null,
    val generatedImagePath: String? = null,
    val attachmentName: String? = null,
    val attachmentText: String? = null,
    val attachmentsJson: String = "[]",
    val toolLogsJson: String = "[]",
    val sourcesJson: String = "[]",
    val followUpsJson: String = "[]",
    val canvasTitle: String? = null,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "local_notes",
    indices = [Index(value = ["updatedAt"])]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ThreadSummaryRow(
    val id: Long,
    val title: String,
    val lastMode: String,
    val modelId: String,
    val updatedAt: Long,
    val messageCount: Int
)
