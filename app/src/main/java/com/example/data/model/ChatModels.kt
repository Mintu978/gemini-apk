package com.example.data.model

enum class AppMode(val label: String, val shortHint: String) {
    CHAT("Chat", "Ask Gemini"),
    TASK("Task", "Ask Gemini to run a task…"),
    THINK("Think", "Ask a complex reasoning question…"),
    SEARCH("Search", "Search the live web with Gemini…"),
    CANVAS("Canvas", "Draft code, docs, or structured plans…"),
    VOICE("Voice", "Tap mic for a hands-free turn…")
}

enum class ThinkingBudgetOption(val label: String, val description: String) {
    LOW("Low", "Quick reasoning"),
    MEDIUM("Medium", "Balanced depth"),
    HIGH("High", "Deep reasoning")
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
    HYDROGEN(
        id = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        shortName = "Hydrogen",
        subtitle = "Default balanced chat, vision & web search",
        badge = "Default",
        supportsGoogleSearch = true,
        isHighThinking = true,
        isVisionSpecialist = true
    ),
    FLASH_LITE(
        id = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash Lite",
        shortName = "Flash Lite",
        subtitle = "Ultra-fast, lowest latency replies",
        badge = "Fast"
    ),
    FLASH_38(
        id = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        shortName = "3.8 Flash",
        subtitle = "General-use multimodal alternative",
        badge = "Flash",
        isVisionSpecialist = true
    );

    companion object {
        fun fromId(id: String?): GeminiModelOption = when (id) {
            "gemini-helium", "gemini-4-neon", "gemini-4-carbon" -> HYDROGEN
            else -> entries.firstOrNull { it.id == id } ?: HYDROGEN
        }
    }
}

private const val STRICT_RESPONSE_FORMAT_RULES = """Strict formatting and writing style rules (always follow, regardless of length):
- Never use emojis, emoticons, or decorative Unicode pictographs anywhere (none in headings, lists, tables, punchlines, code comments, or sign-offs).
- Always reply in the exact language the user writes in (for example, reply naturally in Amharic when asked in Amharic).
- Match the natural, crisp Google Gemini app writing style:
  1. For casual greetings, short chats, or jokes: reply directly and naturally in 1–4 short conversational lines with clean paragraph breaks—do NOT force giant headings or corporate templates onto simple messages.
  2. For factual, historical, or multi-part answers: open with a single concise lead-in sentence (bolding the key topic or date when helpful), then organize details using crisp bullet points with **bold lead-in titles** (e.g., **1968 – The *Earthrise* Photo:** ...) and natural *italics* for work/event names.
  3. For technical, coding, comparison, or long-form prompts: use clean Markdown headings (## and ###), numbered steps, properly aligned GitHub-flavored Markdown tables, blockquotes (> ) for key caveats, and fenced code blocks with explicit language tags (kotlin, python, bash, json, sql). Use inline `backticks` for code tokens, keywords (like `if`), commands, flags, and paths.
  4. Never truncate, flatten, or downgrade formatting to save memory or length; deliver complete, clean, publication-grade output.
  5. Keep prose clear, warm, direct, and precise—no filler closing fluff."""

private const val VOICE_FORMAT_RULES = """Strict voice formatting rules:
- Never use emojis, emoticons, or decorative Unicode pictographs.
- Reply in natural, conversational spoken English with clear, well-paced sentences and no raw Markdown markup or large tables."""

enum class PersonaPreset(val id: String, val label: String, val systemInstruction: String) {
    DEFAULT(
        id = "default",
        label = "Default",
        systemInstruction = "You are a clear, rigorous, and helpful AI assistant on Android. Deliver thorough, publication-grade responses matching Claude and Google Gemini formatting standards."
    ),
    CONCISE(
        id = "concise",
        label = "Concise",
        systemInstruction = "You are a direct, high-signal AI assistant. Answer accurately with zero fluff while preserving clean, structured Markdown formatting."
    ),
    CODER(
        id = "coder",
        label = "Code Tutor",
        systemInstruction = "You are a senior software engineer and technical educator. Provide clean, idiomatic, complete code in language-tagged fenced blocks, explain key design choices, and highlight edge cases and trade-offs."
    ),
    WRITER(
        id = "writer",
        label = "Writer",
        systemInstruction = "You are a sharp editor and writing coach. Draft, refine, and structure clear, well-crafted prose tailored to the user's intent and audience."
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
    val attachmentName: String? = null,
    val attachmentText: String? = null,
    val attachments: List<SavedAttachmentMeta> = emptyList(),
    val toolLogs: List<ToolExecutionLog> = emptyList(),
    val sources: List<GroundingSource> = emptyList(),
    val followUps: List<String> = emptyList(),
    val followUpHeading: String? = null,
    val canvasTitle: String? = null,
    val isStreaming: Boolean = false,
    val isThinking: Boolean = false,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class FollowUpGroup(
    val heading: String,
    val items: List<String>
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
    val defaultModel: GeminiModelOption = GeminiModelOption.HYDROGEN,
    val thinkingBudget: ThinkingBudgetOption = ThinkingBudgetOption.HIGH,
    val searchGroundingEnabled: Boolean = false,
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
            AppMode.TASK -> "$base\n\n$STRICT_RESPONSE_FORMAT_RULES\n\nYou are in Task Agent mode. Use the provided tools when helpful to create/read/delete local notes, open Android intents (set alarm, open dialer, open URL, share text), or fetch a public web URL for live information. Always summarize each action performed clearly and concisely using clean structured Markdown."
            AppMode.CANVAS -> "$base\n\n$STRICT_RESPONSE_FORMAT_RULES\n\nYou are in Canvas drafting mode. Start with a concise Markdown H1 title (# Title), then write a complete, publication-grade document or code draft suitable for viewing, copying, and exporting."
            AppMode.VOICE -> "$base\n\n$VOICE_FORMAT_RULES"
            AppMode.THINK -> "$base\n\n$STRICT_RESPONSE_FORMAT_RULES\n\nYou are in Deep Thinking mode. Reason carefully through every constraint, assumption, and edge case before delivering a crisp, well-structured final answer."
            AppMode.SEARCH -> "$base\n\n$STRICT_RESPONSE_FORMAT_RULES\n\nSynthesize web search findings accurately, organize claims cleanly by topic, and keep wording objective and verifiable."
            AppMode.CHAT -> "$base\n\n$STRICT_RESPONSE_FORMAT_RULES"
        }
    }
}

data class SuggestionChip(
    val title: String,
    val prompt: String,
    val preferredMode: AppMode = AppMode.CHAT,
    val preferredModel: GeminiModelOption? = null
)
