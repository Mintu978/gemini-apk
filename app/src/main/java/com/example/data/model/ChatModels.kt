package com.example.data.model

enum class AppMode(val label: String) {
    CHAT("Chat"),
    TASK("Task")
}

enum class GeminiModelOption(
    val id: String,
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val badge: String,
    val supportsGoogleSearch: Boolean = false,
    val isHighThinking: Boolean = false,
    val isVisionSpecialist: Boolean = false
) {
    HELIUM(
        id = "gemini-helium",
        displayName = "Gemini Helium",
        shortName = "Helium",
        subtitle = "Fast, balanced & live web search",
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
        subtitle = "Complex tasks & image analysis",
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

data class PendingAttachment(
    val id: String,
    val type: AttachmentType,
    val displayName: String,
    val sizeBytes: Long,
    val filePath: String? = null,
    val textContent: String? = null
)

enum class AttachmentType {
    IMAGE,
    TEXT_FILE
}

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

data class ChatMessageUi(
    val id: Long,
    val threadId: Long,
    val role: MessageRole,
    val text: String,
    val modelId: String? = null,
    val modelBadge: String? = null,
    val mode: AppMode = AppMode.CHAT,
    val imagePath: String? = null,
    val attachmentName: String? = null,
    val attachmentText: String? = null,
    val toolLogs: List<ToolExecutionLog> = emptyList(),
    val sources: List<GroundingSource> = emptyList(),
    val followUps: List<String> = emptyList(),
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

data class AppSettings(
    val defaultModel: GeminiModelOption = GeminiModelOption.HELIUM,
    val searchGroundingEnabled: Boolean = true,
    val streamingEnabled: Boolean = true,
    val followUpsEnabled: Boolean = true,
    val personaPreset: PersonaPreset = PersonaPreset.DEFAULT,
    val customSystemInstruction: String = ""
) {
    fun effectiveSystemInstruction(mode: AppMode): String {
        val base = when (personaPreset) {
            PersonaPreset.CUSTOM -> customSystemInstruction.ifBlank { PersonaPreset.DEFAULT.systemInstruction }
            else -> personaPreset.systemInstruction
        }
        return if (mode == AppMode.TASK) {
            "$base\n\nYou are in Task Agent mode. Use the provided tools when helpful to create/read/delete local notes, open Android intents (set alarm, open dialer, open URL, share text), or fetch a public web URL for live information. Always report what action was performed clearly and concisely."
        } else {
            base
        }
    }
}

data class SuggestionChip(
    val title: String,
    val prompt: String,
    val preferredMode: AppMode = AppMode.CHAT,
    val preferredModel: GeminiModelOption? = null
)
