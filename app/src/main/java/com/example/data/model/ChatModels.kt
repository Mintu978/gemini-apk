package com.example.data.model

enum class AppMode(val label: String, val shortHint: String) {
    CHAT("Chat", "Ask Gemini"),
    TASK("Task", "Ask Gemini to run a task…"),
    THINK("Think", "Ask a complex reasoning question…"),
    SEARCH("Search", "Search the live web with Gemini…"),
    IMAGE("Image", "Describe an image to create or edit…"),
    CANVAS("Canvas", "Draft code, docs, or structured plans…"),
    VOICE("Voice", "Tap mic for a hands-free turn…")
}

enum class ThinkingBudgetOption(val label: String, val description: String) {
    LOW("Low", "Quick reasoning"),
    MEDIUM("Medium", "Balanced depth"),
    HIGH("High", "Deep Carbon thinking")
}

enum class GeminiModelOption(
    val id: String,
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val badge: String,
    val supportsGoogleSearch: Boolean = false,
    val isHighThinking: Boolean = false,
    val isVisionSpecialist: Boolean = false,
    val isImageGenerator: Boolean = false
) {
    HELIUM(
        id = "gemini-helium",
        displayName = "Gemini Helium",
        shortName = "Helium",
        subtitle = "Balanced chat & live web search",
        badge = "Web",
        supportsGoogleSearch = true
    ),
    FLASH_LITE(
        id = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash Lite",
        shortName = "Flash Lite",
        subtitle = "Ultra-fast, lowest latency replies",
        badge = "Fast"
    ),
    NEON(
        id = "gemini-4-neon",
        displayName = "Gemini 4 Neon",
        shortName = "Neon",
        subtitle = "Complex interactive & image vision",
        badge = "Vision",
        isVisionSpecialist = true
    ),
    CARBON(
        id = "gemini-4-carbon",
        displayName = "Gemini 4 Carbon",
        shortName = "Carbon",
        subtitle = "Deep reasoning with high thinking",
        badge = "Think",
        isHighThinking = true
    ),
    IMAGE_NANO(
        id = "gemini-nano-banana-2.1",
        displayName = "Nano Banana 2.1",
        shortName = "Image",
        subtitle = "Fast image generation & editing",
        badge = "Media",
        isImageGenerator = true
    );

    companion object {
        fun fromId(id: String?): GeminiModelOption =
            entries.firstOrNull { it.id == id } ?: HELIUM
    }
}

enum class PersonaPreset(val id: String, val label: String, val systemInstruction: String) {
    DEFAULT(
        id = "default",
        label = "Default",
        systemInstruction = "You are Gemini, a helpful, concise, and clear AI assistant on Android. Format responses cleanly with Markdown when useful (bold key terms, bullet lists, tables, and fenced code blocks with language labels)."
    ),
    CONCISE(
        id = "concise",
        label = "Concise",
        systemInstruction = "You are Gemini, a concise mobile assistant. Give direct, accurate answers with minimal fluff and crisp bullet points."
    ),
    CODER(
        id = "coder",
        label = "Code Tutor",
        systemInstruction = "You are Gemini, a senior software engineer and tutor. Write clean, idiomatic code in fenced code blocks with language tags, briefly explain key decisions, and highlight edge cases."
    ),
    WRITER(
        id = "writer",
        label = "Writer",
        systemInstruction = "You are Gemini, a sharp editor and writing coach. Help draft, refine, and structure clear, engaging prose tailored to the user's tone."
    ),
    CUSTOM(
        id = "custom",
        label = "Custom",
        systemInstruction = ""
    );

    companion object {
        fun fromId(id: String?): PersonaPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class AttachmentType {
    IMAGE,
    TEXT_FILE,
    MEDIA_FILE
}

data class PendingAttachment(
    val id: String,
    val type: AttachmentType,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val filePath: String? = null,
    val textContent: String? = null,
    val isPreparing: Boolean = false,
    val uploadProgress: Float? = null,
    val warning: String? = null
)

data class SavedAttachmentMeta(
    val displayName: String,
    val type: AttachmentType,
    val mimeType: String,
    val sizeBytes: Long,
    val filePath: String? = null,
    val textSnippet: String? = null
)

data class ToolExecutionLog(
    val toolName: String,
    val summary: String,
    val success: Boolean = true,
    val detail: String = ""
)

data class GroundingSource(
    val title: String,
    val url: String
)

data class CanvasDocument(
    val title: String,
    val content: String,
    val languageHint: String = "markdown"
)

data class ChatMessageUi(
    val id: Long,
    val threadId: Long,
    val role: MessageRole,
    val text: String,
    val thoughtText: String? = null,
    val modelId: String? = null,
    val modelBadge: String? = null,
    val mode: AppMode = AppMode.CHAT,
    val imagePath: String? = null,
    val generatedImagePath: String? = null,
    val attachmentName: String? = null,
    val attachmentText: String? = null,
    val attachments: List<SavedAttachmentMeta> = emptyList(),
    val toolLogs: List<ToolExecutionLog> = emptyList(),
    val sources: List<GroundingSource> = emptyList(),
    val followUps: List<String> = emptyList(),
    val canvasTitle: String? = null,
    val isStreaming: Boolean = false,
    val isThinking: Boolean = false,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class MessageRole {
    USER,
    MODEL
}

data class ChatThreadSummary(
    val id: Long,
    val title: String,
    val lastMode: AppMode,
    val modelId: String,
    val updatedAt: Long,
    val messageCount: Int
)

data class LocalNoteUi(
    val id: Long,
    val title: String,
    val content: String,
    val updatedAt: Long
)

data class AppUpdateInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val commitSha: String? = null,
    val apkName: String,
    val apkSizeBytes: Long,
    val downloadUrl: String,
    val htmlUrl: String
)

data class AppSettings(
    val defaultModel: GeminiModelOption = GeminiModelOption.HELIUM,
    val thinkingBudget: ThinkingBudgetOption = ThinkingBudgetOption.HIGH,
    val searchGroundingEnabled: Boolean = true,
    val streamingEnabled: Boolean = true,
    val followUpsEnabled: Boolean = true,
    val autoSpeakVoiceMode: Boolean = true,
    val personaPreset: PersonaPreset = PersonaPreset.DEFAULT,
    val customSystemInstruction: String = "",
    val githubRepo: String = "",
    val autoCheckUpdates: Boolean = true
) {
    fun effectiveSystemInstruction(mode: AppMode): String {
        val base = when (personaPreset) {
            PersonaPreset.CUSTOM -> customSystemInstruction.ifBlank { PersonaPreset.DEFAULT.systemInstruction }
            else -> personaPreset.systemInstruction
        }
        return when (mode) {
            AppMode.TASK -> "$base\n\nYou are in Task Agent mode. Use the provided tools when helpful to create/read/delete local notes, open Android intents (set alarm, open dialer, open URL, share text), or fetch a public web URL for live information. Always report what action was performed clearly and concisely."
            AppMode.CANVAS -> "$base\n\nYou are in Canvas drafting mode. Start with a concise Markdown H1 title (# Title), then write a clean, well-structured, complete document or code draft suitable for viewing, copying, and exporting in a side sheet."
            AppMode.VOICE -> "$base\n\nYou are in Voice Turn mode. Reply in natural, conversational spoken English—short, crisp sentences without raw Markdown clutter or huge tables."
            AppMode.THINK -> "$base\n\nYou are in Deep Thinking mode. Reason carefully through every constraint and edge case before delivering a clear, structured final answer."
            else -> base
        }
    }
}

data class SuggestionChip(
    val title: String,
    val prompt: String,
    val preferredMode: AppMode = AppMode.CHAT,
    val preferredModel: GeminiModelOption? = null
)
