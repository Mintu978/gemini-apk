package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.model.AppMode
import com.example.data.model.AttachmentType
import com.example.data.model.ChatMessageUi
import com.example.data.model.ChatThreadSummary
import com.example.data.model.GroundingSource
import com.example.data.model.LocalNoteUi
import com.example.data.model.MessageRole
import com.example.data.model.SavedAttachmentMeta
import com.example.data.model.ToolExecutionLog
import com.example.util.ImageCompressor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class ChatRepository(
    private val chatDao: ChatDao,
    private val noteDao: NoteDao
) {
    val threadSummaries: Flow<List<ChatThreadSummary>> =
        chatDao.observeThreadSummaries().map { rows ->
            rows.map { row ->
                ChatThreadSummary(
                    id = row.id,
                    title = row.title,
                    lastMode = runCatching { AppMode.valueOf(row.lastMode) }.getOrDefault(AppMode.CHAT),
                    modelId = row.modelId,
                    updatedAt = row.updatedAt,
                    messageCount = row.messageCount
                )
            }
        }

    val allNotes: Flow<List<LocalNoteUi>> =
        noteDao.observeAllNotes().map { list -> list.map { it.toUi() } }

    fun observeMessages(threadId: Long): Flow<List<ChatMessageUi>> =
        chatDao.observeMessagesForThread(threadId).map { list -> list.map { it.toUi() } }

    suspend fun createThread(firstMessage: String, mode: AppMode, modelId: String): Long {
        return chatDao.insertThread(
            ChatThreadEntity(
                title = buildThreadTitle(firstMessage),
                lastMode = mode.name,
                modelId = modelId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getRecentContextMessages(threadId: Long, limit: Int = MAX_CONTEXT_MESSAGES): List<ChatMessageUi> =
        chatDao.getRecentContextMessages(threadId, limit).map { it.toUi() }

    suspend fun saveUserMessage(
        threadId: Long,
        text: String,
        mode: AppMode,
        modelId: String,
        attachments: List<SavedAttachmentMeta> = emptyList()
    ): Long {
        val now = System.currentTimeMillis()
        chatDao.touchThread(threadId, now, mode.name, modelId)
        val firstImage = attachments.firstOrNull { it.type == AttachmentType.IMAGE }?.filePath
        val firstText = attachments.firstOrNull { it.type == AttachmentType.TEXT_FILE }
        return chatDao.insertMessage(
            ChatMessageEntity(
                threadId = threadId,
                role = MessageRole.USER.name,
                text = text,
                modelId = modelId,
                mode = mode.name,
                imagePath = firstImage,
                attachmentName = firstText?.displayName,
                attachmentText = firstText?.textSnippet,
                attachmentsJson = encodeAttachments(attachments),
                createdAt = now
            )
        )
    }

    suspend fun saveModelMessage(
        threadId: Long,
        text: String,
        thoughtText: String? = null,
        mode: AppMode,
        modelId: String,
        modelBadge: String?,
        toolLogs: List<ToolExecutionLog> = emptyList(),
        sources: List<GroundingSource> = emptyList(),
        followUps: List<String> = emptyList(),
        followUpHeading: String? = null,
        canvasTitle: String? = null,
        isError: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        chatDao.touchThread(threadId, now, mode.name, modelId)
        return chatDao.insertMessage(
            ChatMessageEntity(
                threadId = threadId,
                role = MessageRole.MODEL.name,
                text = text,
                thoughtText = thoughtText,
                modelId = modelId,
                modelBadge = modelBadge,
                mode = mode.name,
                toolLogsJson = encodeToolLogs(toolLogs),
                sourcesJson = encodeSources(sources),
                followUpsJson = encodeFollowUps(followUpHeading, followUps),
                canvasTitle = canvasTitle,
                isError = isError,
                createdAt = now
            )
        )
    }

    suspend fun updateUserPromptAndTruncate(threadId: Long, messageId: Long, newText: String) {
        chatDao.updateMessageText(messageId, newText.trim())
        chatDao.deleteMessagesAfter(threadId, messageId)
    }

    suspend fun deleteMessage(messageId: Long) {
        chatDao.deleteMessageById(messageId)
    }

    suspend fun deleteThread(threadId: Long) {
        chatDao.getImagePathsForThread(threadId).forEach { ImageCompressor.deleteAttachmentFile(it) }
        chatDao.getAttachmentsJsonForThread(threadId).forEach { raw ->
            decodeAttachments(raw).forEach { ImageCompressor.deleteAttachmentFile(it.filePath) }
        }
        chatDao.deleteThreadById(threadId)
    }

    suspend fun clearAllThreads() {
        chatDao.getAllImagePaths().forEach { ImageCompressor.deleteAttachmentFile(it) }
        chatDao.getAllAttachmentsJson().forEach { raw ->
            decodeAttachments(raw).forEach { ImageCompressor.deleteAttachmentFile(it.filePath) }
        }
        chatDao.deleteAllThreads()
    }

    suspend fun createNote(title: String, content: String): LocalNoteUi {
        val safeTitle = title.trim().ifBlank { "Untitled note" }
        val safeContent = content.trim()
        val now = System.currentTimeMillis()
        val id = noteDao.insertNote(NoteEntity(title = safeTitle, content = safeContent, updatedAt = now))
        return LocalNoteUi(id = id, title = safeTitle, content = safeContent, updatedAt = now)
    }

    suspend fun searchOrListNotes(query: String?): List<LocalNoteUi> {
        val rows = if (query.isNullOrBlank()) noteDao.getAllNotes() else noteDao.searchNotes(query.trim())
        return rows.map { it.toUi() }
    }

    suspend fun deleteNoteById(id: Long): Boolean = noteDao.deleteNoteById(id) > 0

    suspend fun deleteNoteByTitleOrId(titleOrId: String): Boolean {
        val asId = titleOrId.trim().toLongOrNull()
        if (asId != null && noteDao.deleteNoteById(asId) > 0) return true
        return noteDao.deleteNoteByExactTitle(titleOrId.trim()) > 0
    }

    private fun buildThreadTitle(firstMessage: String): String {
        val singleLine = firstMessage.replace("\n", " ").trim()
        if (singleLine.isBlank()) return "New chat"
        return if (singleLine.length > 42) singleLine.take(42).trimEnd() + "…" else singleLine
    }

    private fun ChatMessageEntity.toUi(): ChatMessageUi {
        val (heading, items) = decodeFollowUps(followUpsJson)
        return ChatMessageUi(
            id = id,
            threadId = threadId,
            role = if (role == MessageRole.USER.name) MessageRole.USER else MessageRole.MODEL,
            text = text,
            thoughtText = thoughtText,
            modelId = modelId,
            modelBadge = modelBadge,
            mode = runCatching { AppMode.valueOf(mode) }.getOrDefault(AppMode.CHAT),
            imagePath = imagePath,
            attachmentName = attachmentName,
            attachmentText = attachmentText,
            attachments = decodeAttachments(attachmentsJson),
            toolLogs = decodeToolLogs(toolLogsJson),
            sources = decodeSources(sourcesJson),
            followUps = items,
            followUpHeading = heading,
            canvasTitle = canvasTitle,
            isError = isError,
            createdAt = createdAt
        )
    }

    private fun NoteEntity.toUi(): LocalNoteUi = LocalNoteUi(id = id, title = title, content = content, updatedAt = updatedAt)

    private fun encodeAttachments(items: List<SavedAttachmentMeta>): String {
        val arr = JSONArray()
        items.forEach { a ->
            arr.put(
                JSONObject()
                    .put("displayName", a.displayName)
                    .put("type", a.type.name)
                    .put("mimeType", a.mimeType)
                    .put("sizeBytes", a.sizeBytes)
                    .put("filePath", a.filePath ?: "")
                    .put("textSnippet", a.textSnippet?.take(2000) ?: "")
            )
        }
        return arr.toString()
    }

    private fun decodeAttachments(raw: String): List<SavedAttachmentMeta> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            SavedAttachmentMeta(
                displayName = obj.optString("displayName"),
                type = runCatching { AttachmentType.valueOf(obj.optString("type")) }.getOrDefault(AttachmentType.TEXT_FILE),
                mimeType = obj.optString("mimeType", "application/octet-stream"),
                sizeBytes = obj.optLong("sizeBytes", 0L),
                filePath = obj.optString("filePath").takeIf { it.isNotBlank() },
                textSnippet = obj.optString("textSnippet").takeIf { it.isNotBlank() }
            )
        }
    }.getOrDefault(emptyList())

    private fun encodeToolLogs(logs: List<ToolExecutionLog>): String {
        val arr = JSONArray()
        logs.forEach { log ->
            arr.put(
                JSONObject()
                    .put("toolName", log.toolName)
                    .put("summary", log.summary)
                    .put("success", log.success)
                    .put("detail", log.detail)
            )
        }
        return arr.toString()
    }

    private fun decodeToolLogs(raw: String): List<ToolExecutionLog> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            ToolExecutionLog(
                toolName = obj.optString("toolName"),
                summary = obj.optString("summary"),
                success = obj.optBoolean("success", true),
                detail = obj.optString("detail")
            )
        }
    }.getOrDefault(emptyList())

    private fun encodeSources(sources: List<GroundingSource>): String {
        val arr = JSONArray()
        sources.forEach { s -> arr.put(JSONObject().put("title", s.title).put("url", s.url)) }
        return arr.toString()
    }

    private fun decodeSources(raw: String): List<GroundingSource> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            GroundingSource(title = obj.optString("title"), url = obj.optString("url"))
        }
    }.getOrDefault(emptyList())

    private fun encodeFollowUps(heading: String?, items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return if (heading.isNullOrBlank()) {
            arr.toString()
        } else {
            JSONObject()
                .put("heading", heading)
                .put("items", arr)
                .toString()
        }
    }

    private fun decodeFollowUps(raw: String): Pair<String?, List<String>> = runCatching {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            val heading = obj.optString("heading").takeIf { it.isNotBlank() }
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            heading to items
        } else {
            val arr = JSONArray(trimmed)
            val items = (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            null to items
        }
    }.getOrDefault(null to emptyList())

    companion object {
        const val MAX_CONTEXT_MESSAGES = 12
    }
}
