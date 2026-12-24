package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AppMode
import com.example.data.model.AttachmentType
import com.example.data.model.ChatMessageUi
import com.example.data.model.GeminiModelOption
import com.example.data.model.GroundingSource
import com.example.data.model.MessageRole
import com.example.data.model.PendingAttachment
import com.example.data.model.ThinkingBudgetOption
import com.example.data.model.ToolExecutionLog
import com.example.data.repository.ChatRepository
import com.example.util.ImageCompressor
import com.example.util.IntentActions
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.json.JSONObject

private const val TAG = "GeminiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val CARBON_PRIMARY_TIMEOUT_MS = 38_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val CARBON_FALLBACK_TIMEOUT_MS = 25_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val MAX_AGENT_STEPS = 4

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GenerationOutcome(
    val text: String,
    val thoughtText: String? = null,
    val modelUsed: GeminiModelOption,
    val badge: String,
    val generatedImagePath: String? = null,
    val toolLogs: List<ToolExecutionLog> = emptyList(),
    val sources: List<GroundingSource> = emptyList(),
    val canvasTitle: String? = null
)

class GeminiRepository(
    private val context: Context,
    private val chatRepository: ChatRepository
) {
    private val followUpSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "suggestions" to Schema.array(
                    items = Schema.string(description = "Short natural follow-up question under 8 words"),
                    description = "2 or 3 helpful next-step questions"
                )
            )
        )
    }

    private val followUpModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GeminiModelOption.FLASH_LITE.id,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = followUpSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val imageGenModel by lazy {
        // Minimal safe baseline using ResponseModality.IMAGE + TEXT for interleaved caption + artwork.
        Firebase.ai.generativeModel(
            modelName = GeminiModelOption.IMAGE_NANO.id,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE, ResponseModality.TEXT)
            }
        )
    }

    private val taskTools by lazy {
        listOf(
            Tool.functionDeclarations(
                listOf(
                    FunctionDeclaration(
                        name = "create_note",
                        description = "Save a quick note locally on the user's Android device.",
                        parameters = mapOf(
                            "title" to Schema.string(description = "Short title for the note"),
                            "content" to Schema.string(description = "Full body text of the note")
                        )
                    ),
                    FunctionDeclaration(
                        name = "read_notes",
                        description = "Read or search saved local notes on the user's device.",
                        parameters = mapOf(
                            "query" to Schema.string(
                                description = "Optional keyword to search notes. Leave blank to list all notes.",
                                nullable = true
                            )
                        ),
                        optionalParameters = listOf("query")
                    ),
                    FunctionDeclaration(
                        name = "delete_note",
                        description = "Delete a saved local note by its numeric ID or exact title.",
                        parameters = mapOf(
                            "title_or_id" to Schema.string(description = "Numeric note ID or exact title")
                        )
                    ),
                    FunctionDeclaration(
                        name = "set_alarm",
                        description = "Open the Android Clock app to set an alarm.",
                        parameters = mapOf(
                            "hour" to Schema.integer(description = "Hour in 24-hour format (0 to 23)"),
                            "minute" to Schema.integer(description = "Minute (0 to 59)"),
                            "label" to Schema.string(description = "Short label for the alarm")
                        )
                    ),
                    FunctionDeclaration(
                        name = "open_dialer",
                        description = "Open the Android phone dialer pre-filled with a phone number.",
                        parameters = mapOf(
                            "phone_number" to Schema.string(description = "Phone number digits to dial")
                        )
                    ),
                    FunctionDeclaration(
                        name = "open_url",
                        description = "Open a public http or https URL in the device web browser.",
                        parameters = mapOf(
                            "url" to Schema.string(description = "Full http:// or https:// URL")
                        )
                    ),
                    FunctionDeclaration(
                        name = "share_text",
                        description = "Open the Android share sheet to share text with another app.",
                        parameters = mapOf(
                            "text" to Schema.string(description = "Text body to share"),
                            "subject" to Schema.string(description = "Optional subject line", nullable = true)
                        ),
                        optionalParameters = listOf("subject")
                    ),
                    FunctionDeclaration(
                        name = "fetch_url",
                        description = "Perform a lightweight HTTP GET lookup to read plain text from a public web page or JSON endpoint.",
                        parameters = mapOf(
                            "url" to Schema.string(description = "Public http:// or https:// URL to fetch")
                        )
                    )
                )
            )
        )
    }

    private fun buildModel(
        option: GeminiModelOption,
        systemInstruction: String,
        thinkingBudget: ThinkingBudgetOption,
        mode: AppMode,
        tools: List<Tool>? = null
    ): GenerativeModel {
        val level = when {
            option == GeminiModelOption.CARBON -> ThinkingLevel.HIGH
            mode == AppMode.THINK && thinkingBudget == ThinkingBudgetOption.HIGH -> ThinkingLevel.HIGH
            mode == AppMode.THINK && thinkingBudget == ThinkingBudgetOption.MEDIUM -> ThinkingLevel.MEDIUM
            option == GeminiModelOption.FLASH_LITE -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
        // For gemini-4-carbon with ThinkingLevel.HIGH, never set maxOutputTokens.
        val config = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return Firebase.ai.generativeModel(
            modelName = option.id,
            generationConfig = config,
            systemInstruction = content { text(systemInstruction) },
            tools = tools
        )
    }

    suspend fun generateOrEditImage(
        prompt: String,
        inputBitmaps: List<Bitmap>,
        onStatus: (String) -> Unit
    ): GenerationOutcome {
        onStatus(if (inputBitmaps.isEmpty()) "Synthesizing image…" else "Editing image…")
        val contentPayload = content("user") {
            inputBitmaps.forEach { image(it) }
            text(prompt.ifBlank { "Enhance and refine this image." })
        }
        val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            imageGenModel.generateContent(contentPayload)
        }
        val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
        val imagePart = parts.filterIsInstance<ImagePart>().firstOrNull()
        val bitmap = imagePart?.image ?: error("No image was returned by the model. Try a different prompt.")
        val caption = parts.filterIsInstance<TextPart>().joinToString(" ") { it.text }.trim()
        val savedPath = ImageCompressor.saveGeneratedImage(context, bitmap).getOrThrow()

        return GenerationOutcome(
            text = caption.ifBlank { "Here is your generated image." },
            modelUsed = GeminiModelOption.IMAGE_NANO,
            badge = "Nano Banana 2.1 • Image",
            generatedImagePath = savedPath
        )
    }

    suspend fun sendConversationMessage(
        mode: AppMode,
        history: List<ChatMessageUi>,
        userText: String,
        attachments: List<PendingAttachment>,
        loadedBitmaps: List<Bitmap>,
        selectedModel: GeminiModelOption,
        thinkingBudget: ThinkingBudgetOption,
        searchGroundingEnabled: Boolean,
        streamingEnabled: Boolean,
        systemInstruction: String,
        onPartialUpdate: (text: String, thought: String?) -> Unit
    ): GenerationOutcome {
        val hasImages = loadedBitmaps.isNotEmpty()
        val effectiveModel = when {
            mode == AppMode.SEARCH -> GeminiModelOption.HELIUM
            mode == AppMode.THINK && thinkingBudget == ThinkingBudgetOption.HIGH -> GeminiModelOption.CARBON
            selectedModel == GeminiModelOption.IMAGE_NANO -> if (hasImages) GeminiModelOption.NEON else GeminiModelOption.HELIUM
            hasImages -> GeminiModelOption.NEON
            else -> selectedModel
        }

        val useSearchGrounding = (mode == AppMode.SEARCH || searchGroundingEnabled) &&
            effectiveModel == GeminiModelOption.HELIUM &&
            !hasImages &&
            mode != AppMode.CANVAS

        val tools = if (useSearchGrounding) listOf(Tool.googleSearch()) else null
        val badge = buildBadge(effectiveModel, mode, thinkingBudget, useSearchGrounding, hasImages)

        val primary = buildModel(effectiveModel, systemInstruction, thinkingBudget, mode, tools)
        val fallback = if (effectiveModel == GeminiModelOption.FLASH_LITE) {
            null
        } else {
            buildModel(GeminiModelOption.FLASH_LITE, systemInstruction, ThinkingBudgetOption.LOW, mode, tools = null)
        }

        val chatHistory = history.toFirebaseHistory()
        val promptContent = buildMultiFileUserContent(userText, attachments, loadedBitmaps)
        val primaryTimeout = if (effectiveModel == GeminiModelOption.CARBON) CARBON_PRIMARY_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        val fallbackTimeout = if (effectiveModel == GeminiModelOption.CARBON) CARBON_FALLBACK_TIMEOUT_MS else FALLBACK_TIMEOUT_MS

        var usedModel = effectiveModel
        var usedBadge = badge
        val sources = linkedMapOf<String, GroundingSource>()
        val thoughtBuffer = StringBuilder()

        val fullText = runWithFallback(
            primary = primary,
            fallback = fallback,
            primaryTimeoutMs = primaryTimeout,
            fallbackTimeoutMs = fallbackTimeout,
            onFallback = {
                usedModel = GeminiModelOption.FLASH_LITE
                usedBadge = "Flash Lite • Fallback"
            }
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            if (streamingEnabled) {
                val acc = StringBuilder()
                chat.sendMessageStream(promptContent).collect { chunk ->
                    chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                        val web = gChunk.web
                        val uri = web?.uri
                        if (!uri.isNullOrBlank()) {
                            sources.putIfAbsent(
                                uri,
                                GroundingSource(
                                    title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                                    url = uri
                                )
                            )
                        }
                    }
                    // Capture thought/reasoning parts separately for collapsible Think UI
                    chunk.candidates.firstOrNull()?.content?.parts?.forEach { part ->
                        if (part is TextPart && part.isThought) {
                            thoughtBuffer.append(part.text)
                        }
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                    }
                    if (!delta.isNullOrEmpty() || thoughtBuffer.isNotEmpty()) {
                        onPartialUpdate(acc.toString(), thoughtBuffer.toString().takeIf { it.isNotBlank() })
                    }
                }
                acc.toString()
            } else {
                val response = chat.sendMessage(promptContent)
                response.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri
                    if (!uri.isNullOrBlank()) {
                        sources.putIfAbsent(
                            uri,
                            GroundingSource(
                                title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                                url = uri
                            )
                        )
                    }
                }
                response.candidates.firstOrNull()?.content?.parts?.forEach { part ->
                    if (part is TextPart && part.isThought) {
                        thoughtBuffer.append(part.text)
                    }
                }
                val text = response.text.orEmpty()
                if (text.isNotBlank() || thoughtBuffer.isNotEmpty()) {
                    onPartialUpdate(text, thoughtBuffer.toString().takeIf { it.isNotBlank() })
                }
                text
            }
        }

        if (fullText.isBlank()) {
            error("The model returned an empty response. Please try again.")
        }

        val canvasTitle = if (mode == AppMode.CANVAS) extractCanvasTitle(fullText, userText) else null
        return GenerationOutcome(
            text = fullText.trim(),
            thoughtText = thoughtBuffer.toString().trim().takeIf { it.isNotBlank() },
            modelUsed = usedModel,
            badge = usedBadge,
            sources = sources.values.take(6),
            canvasTitle = canvasTitle
        )
    }

    suspend fun runTaskAgent(
        history: List<ChatMessageUi>,
        userText: String,
        attachments: List<PendingAttachment>,
        loadedBitmaps: List<Bitmap>,
        selectedModel: GeminiModelOption,
        systemInstruction: String,
        onToolEvent: (ToolExecutionLog) -> Unit,
        onPartialText: (String) -> Unit
    ): GenerationOutcome {
        val effectiveModel = when {
            loadedBitmaps.isNotEmpty() -> GeminiModelOption.NEON
            selectedModel == GeminiModelOption.IMAGE_NANO -> GeminiModelOption.HELIUM
            else -> selectedModel
        }

        val primary = buildModel(effectiveModel, systemInstruction, ThinkingBudgetOption.LOW, AppMode.TASK, taskTools)
        val fallback = if (effectiveModel == GeminiModelOption.FLASH_LITE) {
            null
        } else {
            buildModel(GeminiModelOption.FLASH_LITE, systemInstruction, ThinkingBudgetOption.LOW, AppMode.TASK, taskTools)
        }

        val toolLogs = mutableListOf<ToolExecutionLog>()
        var usedModel = effectiveModel
        var usedBadge = buildBadge(effectiveModel, AppMode.TASK, ThinkingBudgetOption.LOW, useSearch = false, hasImages = loadedBitmaps.isNotEmpty())

        val chatHistory = history.toFirebaseHistory()
        val initialPrompt = buildMultiFileUserContent(userText, attachments, loadedBitmaps)
        val primaryTimeout = if (effectiveModel == GeminiModelOption.CARBON) CARBON_PRIMARY_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        val fallbackTimeout = if (effectiveModel == GeminiModelOption.CARBON) CARBON_FALLBACK_TIMEOUT_MS else FALLBACK_TIMEOUT_MS

        val replyText = runWithFallback(
            primary = primary,
            fallback = fallback,
            primaryTimeoutMs = primaryTimeout,
            fallbackTimeoutMs = fallbackTimeout,
            onFallback = {
                usedModel = GeminiModelOption.FLASH_LITE
                usedBadge = "Task • Flash Lite"
            }
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            var response = chat.sendMessage(initialPrompt)
            var steps = 0

            while (steps < MAX_AGENT_STEPS) {
                val calls = response.functionCalls
                if (calls.isEmpty()) break
                steps++

                val responseParts = calls.map { call ->
                    val (resultJson, log) = executeToolCall(call)
                    toolLogs.add(log)
                    onToolEvent(log)
                    FunctionResponsePart(call.name, resultJson)
                }
                val responseContent = content("function") {
                    responseParts.forEach { part(it) }
                }
                response = chat.sendMessage(responseContent)
            }

            val finalText = response.text.orEmpty()
            if (finalText.isNotBlank()) onPartialText(finalText)
            finalText
        }

        val resolvedText = if (replyText.isNotBlank()) {
            replyText.trim()
        } else if (toolLogs.isNotEmpty()) {
            "Completed ${toolLogs.size} action${if (toolLogs.size == 1) "" else "s"}."
        } else {
            error("The agent returned an empty response.")
        }

        return GenerationOutcome(
            text = resolvedText,
            modelUsed = usedModel,
            badge = usedBadge,
            toolLogs = toolLogs
        )
    }

    suspend fun generateFollowUps(userPrompt: String, assistantReply: String): List<String> {
        return try {
            withTimeout(12_000L) {
                val prompt = buildString {
                    appendLine("Suggest 3 concise, useful follow-up questions the user might ask next (each under 7 words).")
                    appendLine("User asked: ${userPrompt.take(300)}")
                    appendLine("Assistant replied: ${assistantReply.take(500)}")
                }
                val buffer = StringBuilder()
                followUpModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                val json = JSONObject(buffer.toString())
                val arr = json.optJSONArray("suggestions") ?: return@withTimeout emptyList()
                (0 until arr.length())
                    .map { arr.optString(it).trim() }
                    .filter { it.isNotBlank() }
                    .take(3)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Skipping follow-up generation: ${e.message}")
            emptyList()
        }
    }

    private suspend fun executeToolCall(call: FunctionCallPart): Pair<JsonObject, ToolExecutionLog> {
        val args = call.args
        return try {
            when (call.name) {
                "create_note" -> {
                    val title = args["title"]?.jsonPrimitive?.content.orEmpty()
                    val content = args["content"]?.jsonPrimitive?.content.orEmpty()
                    val saved = chatRepository.createNote(title, content)
                    buildJsonObject {
                        put("status", "ok")
                        put("id", saved.id)
                        put("title", saved.title)
                        put("message", "Note saved locally.")
                    } to ToolExecutionLog("create_note", "Saved note \"${saved.title}\"", true, saved.content.take(80))
                }

                "read_notes" -> {
                    val query = args["query"]?.jsonPrimitive?.content
                    val notes = chatRepository.searchOrListNotes(query)
                    val notesJson: JsonArray = buildJsonArray {
                        notes.take(20).forEach { note ->
                            add(
                                buildJsonObject {
                                    put("id", note.id)
                                    put("title", note.title)
                                    put("content", note.content)
                                }
                            )
                        }
                    }
                    buildJsonObject {
                        put("status", "ok")
                        put("count", notes.size)
                        put("notes", notesJson)
                    } to ToolExecutionLog(
                        "read_notes",
                        if (notes.isEmpty()) "No matching local notes" else "Read ${notes.size} local note${if (notes.size == 1) "" else "s"}",
                        true
                    )
                }

                "delete_note" -> {
                    val target = args["title_or_id"]?.jsonPrimitive?.content.orEmpty()
                    val deleted = chatRepository.deleteNoteByTitleOrId(target)
                    buildJsonObject {
                        put("status", if (deleted) "ok" else "not_found")
                        put("deleted", deleted)
                    } to ToolExecutionLog("delete_note", if (deleted) "Deleted note \"$target\"" else "Note \"$target\" not found", deleted)
                }

                "set_alarm" -> {
                    val hour = args["hour"]?.jsonPrimitive?.intOrNull ?: 7
                    val minute = args["minute"]?.jsonPrimitive?.intOrNull ?: 0
                    val label = args["label"]?.jsonPrimitive?.content.orEmpty()
                    val result = IntentActions.setAlarm(context, hour, minute, label)
                    val message = result.getOrElse { it.message ?: "Failed to open clock." }
                    buildJsonObject {
                        put("status", if (result.isSuccess) "ok" else "error")
                        put("message", message)
                    } to ToolExecutionLog("set_alarm", message, result.isSuccess)
                }

                "open_dialer" -> {
                    val phone = args["phone_number"]?.jsonPrimitive?.content.orEmpty()
                    val result = IntentActions.openDialer(context, phone)
                    val message = result.getOrElse { it.message ?: "Failed to open dialer." }
                    buildJsonObject {
                        put("status", if (result.isSuccess) "ok" else "error")
                        put("message", message)
                    } to ToolExecutionLog("open_dialer", message, result.isSuccess)
                }

                "open_url" -> {
                    val url = args["url"]?.jsonPrimitive?.content.orEmpty()
                    val result = IntentActions.openUrl(context, url)
                    val message = result.getOrElse { it.message ?: "Failed to open URL." }
                    buildJsonObject {
                        put("status", if (result.isSuccess) "ok" else "error")
                        put("message", message)
                    } to ToolExecutionLog("open_url", message, result.isSuccess)
                }

                "share_text" -> {
                    val text = args["text"]?.jsonPrimitive?.content.orEmpty()
                    val subject = args["subject"]?.jsonPrimitive?.content
                    val result = IntentActions.shareText(context, text, subject)
                    val message = result.getOrElse { it.message ?: "Failed to share text." }
                    buildJsonObject {
                        put("status", if (result.isSuccess) "ok" else "error")
                        put("message", message)
                    } to ToolExecutionLog("share_text", message, result.isSuccess)
                }

                "fetch_url" -> {
                    val url = args["url"]?.jsonPrimitive?.content.orEmpty()
                    val result = IntentActions.fetchUrlText(url)
                    if (result.isSuccess) {
                        val content = result.getOrDefault("")
                        buildJsonObject {
                            put("status", "ok")
                            put("url", url)
                            put("content", content)
                        } to ToolExecutionLog("fetch_url", "Fetched ${url.take(40)}", true, "${content.length} chars")
                    } else {
                        val msg = result.exceptionOrNull()?.message ?: "HTTP fetch failed."
                        buildJsonObject {
                            put("status", "error")
                            put("error", msg)
                        } to ToolExecutionLog("fetch_url", "Lookup failed: $msg", false)
                    }
                }

                else -> buildJsonObject {
                    put("status", "error")
                    put("error", "Unknown tool: ${call.name}")
                } to ToolExecutionLog(call.name, "Unknown tool requested", false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Tool execution error"
            Log.e(TAG, "Tool ${call.name} failed", e)
            buildJsonObject {
                put("status", "error")
                put("error", JsonPrimitive(msg))
            } to ToolExecutionLog(call.name, msg, false)
        }
    }

    private suspend fun buildMultiFileUserContent(
        userText: String,
        attachments: List<PendingAttachment>,
        loadedBitmaps: List<Bitmap>
    ): Content {
        // Read bounded binary/media parts outside the non-suspending content {} builder
        val mediaPayloads = mutableListOf<Pair<String, ByteArray>>()
        val rejectedNotes = mutableListOf<String>()
        for (att in attachments) {
            if (att.type == AttachmentType.MEDIA_FILE && !att.filePath.isNullOrBlank()) {
                val res = ImageCompressor.readBoundedMediaBytes(att.filePath)
                res.onSuccess { bytes ->
                    mediaPayloads.add(att.mimeType to bytes)
                }.onFailure { err ->
                    rejectedNotes.add(err.message ?: "${att.displayName} skipped")
                }
            }
        }
        return content("user") {
            loadedBitmaps.forEach { image(it) }
            mediaPayloads.forEach { (mime, bytes) -> inlineData(bytes, mime) }

            val textParts = buildString {
                attachments.filter { it.type == AttachmentType.TEXT_FILE && !it.textContent.isNullOrBlank() }
                    .forEach { file ->
                        appendLine("[Attached file: ${file.displayName} (${ImageCompressor.formatBytes(file.sizeBytes)})]")
                        appendLine("```")
                        appendLine(file.textContent)
                        appendLine("```")
                        appendLine()
                    }
                if (rejectedNotes.isNotEmpty()) {
                    appendLine("[Note: Some binary files exceeded inline limits: ${rejectedNotes.joinToString("; ")}]")
                    appendLine()
                }
                if (userText.isNotBlank()) {
                    append(userText)
                } else if (loadedBitmaps.isNotEmpty()) {
                    append("Describe and analyze the attached image(s).")
                } else if (mediaPayloads.isNotEmpty()) {
                    append("Analyze the attached media/document file(s).")
                } else {
                    append("Summarize the attached file(s).")
                }
            }
            text(textParts)
        }
    }

    private fun List<ChatMessageUi>.toFirebaseHistory(): List<Content> = mapNotNull { msg ->
        val role = if (msg.role == MessageRole.USER) "user" else "model"
        val body = buildString {
            if (msg.attachments.isNotEmpty()) {
                val names = msg.attachments.joinToString(", ") { it.displayName }
                appendLine("[Attachments: $names]")
            } else if (!msg.attachmentName.isNullOrBlank()) {
                appendLine("[Attached file: ${msg.attachmentName}]")
            }
            if (!msg.attachmentText.isNullOrBlank()) {
                appendLine(msg.attachmentText.take(2_000))
                appendLine()
            }
            append(msg.text)
        }.trim()
        if (body.isBlank()) null else content(role) { text(body) }
    }

    private fun extractCanvasTitle(markdown: String, fallbackPrompt: String): String {
        val h1 = markdown.lines().firstOrNull { it.trim().startsWith("# ") }
            ?.trim()?.removePrefix("# ")?.trim()
        if (!h1.isNullOrBlank()) return h1.take(48)
        return fallbackPrompt.trim().take(40).ifBlank { "Canvas Draft" }
    }

    private fun buildBadge(
        model: GeminiModelOption,
        mode: AppMode,
        budget: ThinkingBudgetOption,
        useSearch: Boolean,
        hasImages: Boolean
    ): String {
        val parts = mutableListOf(model.shortName)
        when (mode) {
            AppMode.TASK -> parts.add("Task")
            AppMode.THINK -> parts.add("Think • ${budget.label}")
            AppMode.SEARCH -> parts.add("Search")
            AppMode.CANVAS -> parts.add("Canvas")
            AppMode.VOICE -> parts.add("Voice")
            AppMode.IMAGE -> parts.add("Image")
            AppMode.CHAT -> {
                if (hasImages) parts.add("Vision")
                else if (model == GeminiModelOption.CARBON) parts.add("High Thinking")
                else if (useSearch) parts.add("Web")
            }
        }
        return parts.distinct().joinToString(" • ")
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel?,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        onFallback: () -> Unit,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (fallback == null) throw e
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (fallback == null || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        onFallback()
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }
}
