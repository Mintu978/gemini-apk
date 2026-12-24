package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.model.AppMode
import com.example.data.model.AppSettings
import com.example.data.model.AttachmentType
import com.example.data.model.ChatMessageUi
import com.example.data.model.ChatThreadSummary
import com.example.data.model.GeminiModelOption
import com.example.data.model.LocalNoteUi
import com.example.data.model.MessageRole
import com.example.data.model.PendingAttachment
import com.example.data.model.PersonaPreset
import com.example.data.model.SuggestionChip
import com.example.data.model.ToolExecutionLog
import com.example.data.repository.ChatRepository
import com.example.util.ImageCompressor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

private const val TAG = "ChatViewModel"

data class ChatUiState(
    val activeThreadId: Long? = null,
    val mode: AppMode = AppMode.CHAT,
    val selectedModel: GeminiModelOption = GeminiModelOption.HELIUM,
    val composerText: String = "",
    val attachments: List<PendingAttachment> = emptyList(),
    val isGenerating: Boolean = false,
    val streamingMessage: ChatMessageUi? = null,
    val inlineError: String? = null,
    val lastFailedPrompt: String? = null,
    val drawerSearchQuery: String = "",
    val speakingMessageId: Long? = null,
    val statusNotice: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {
    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val chatRepository = ChatRepository(database.chatDao(), database.noteDao())
    private val settingsStore = SettingsStore(appContext)
    private val geminiRepository = GeminiRepository(appContext, chatRepository)

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val notes: StateFlow<List<LocalNoteUi>> = chatRepository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredThreads: StateFlow<List<ChatThreadSummary>> =
        combine(
            chatRepository.threadSummaries,
            _uiState
        ) { threads, state ->
            val q = state.drawerSearchQuery.trim()
            if (q.isBlank()) threads else threads.filter { it.title.contains(q, ignoreCase = true) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessageUi>> = _uiState
        .flatMapLatest { state ->
            val tid = state.activeThreadId
            if (tid == null) flowOf(emptyList()) else chatRepository.observeMessages(tid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var generationJob: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    val homeSuggestions = listOf(
        SuggestionChip(
            title = "Search today's tech news",
            prompt = "Summarize the biggest tech and AI news happening right now.",
            preferredMode = AppMode.CHAT,
            preferredModel = GeminiModelOption.HELIUM
        ),
        SuggestionChip(
            title = "Think through a puzzle",
            prompt = "Solve step by step: Three boxes are labeled Apples, Oranges, and Mixed, but every label is wrong. You may pick only one fruit from one box. How do you relabel all three?",
            preferredMode = AppMode.CHAT,
            preferredModel = GeminiModelOption.CARBON
        ),
        SuggestionChip(
            title = "Save a quick note",
            prompt = "Save a local note titled Weekend Errands with: buy coffee beans, pick up groceries, and water the plants.",
            preferredMode = AppMode.TASK
        ),
        SuggestionChip(
            title = "Set a 7:00 AM alarm",
            prompt = "Set an alarm for 7:00 AM labeled Morning routine.",
            preferredMode = AppMode.TASK
        )
    )

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { loaded ->
                if (_uiState.value.activeThreadId == null && !_uiState.value.isGenerating) {
                    _uiState.value = _uiState.value.copy(selectedModel = loaded.defaultModel)
                }
            }
        }
    }

    fun updateComposerText(value: String) {
        _uiState.value = _uiState.value.copy(composerText = value)
    }

    fun appendVoiceText(spoken: String) {
        val clean = spoken.trim()
        if (clean.isBlank()) return
        val current = _uiState.value.composerText
        val merged = if (current.isBlank()) clean else "$current $clean"
        _uiState.value = _uiState.value.copy(composerText = merged)
    }

    fun setMode(mode: AppMode) {
        _uiState.value = _uiState.value.copy(mode = mode, inlineError = null)
    }

    fun selectModel(model: GeminiModelOption) {
        _uiState.value = _uiState.value.copy(selectedModel = model)
        viewModelScope.launch {
            settingsStore.updateDefaultModel(model)
        }
    }

    fun updateDrawerSearch(query: String) {
        _uiState.value = _uiState.value.copy(drawerSearchQuery = query)
    }

    fun clearInlineError() {
        _uiState.value = _uiState.value.copy(inlineError = null)
    }

    fun clearStatusNotice() {
        _uiState.value = _uiState.value.copy(statusNotice = null)
    }

    fun showStatusNotice(message: String) {
        _uiState.value = _uiState.value.copy(statusNotice = message)
    }

    fun startNewChat() {
        stopGeneration()
        stopSpeaking()
        clearPendingAttachmentFiles()
        _uiState.value = ChatUiState(
            activeThreadId = null,
            mode = _uiState.value.mode,
            selectedModel = settings.value.defaultModel
        )
    }

    fun openThread(summary: ChatThreadSummary) {
        stopGeneration()
        stopSpeaking()
        clearPendingAttachmentFiles()
        _uiState.value = ChatUiState(
            activeThreadId = summary.id,
            mode = summary.lastMode,
            selectedModel = GeminiModelOption.fromId(summary.modelId),
            drawerSearchQuery = _uiState.value.drawerSearchQuery
        )
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            if (_uiState.value.activeThreadId == threadId) {
                startNewChat()
            }
            chatRepository.deleteThread(threadId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            startNewChat()
            chatRepository.clearAllThreads()
            showStatusNotice("All local chats cleared.")
        }
    }

    fun attachImageUri(uri: Uri) {
        viewModelScope.launch {
            val result = ImageCompressor.compressUriToCache(appContext, uri)
            result.onSuccess { compressed ->
                val attachment = PendingAttachment(
                    id = UUID.randomUUID().toString(),
                    type = AttachmentType.IMAGE,
                    displayName = compressed.displayName,
                    sizeBytes = compressed.sizeBytes,
                    filePath = compressed.filePath
                )
                // Keep at most 1 image attached per turn to stay lightweight on low-RAM phones.
                val filtered = _uiState.value.attachments.filterNot { it.type == AttachmentType.IMAGE }
                _uiState.value.attachments
                    .filter { it.type == AttachmentType.IMAGE }
                    .forEach { ImageCompressor.deleteAttachmentFile(it.filePath) }
                _uiState.value = _uiState.value.copy(
                    attachments = filtered + attachment,
                    selectedModel = GeminiModelOption.NEON,
                    statusNotice = "Image compressed (${compressed.width}×${compressed.height}) • Using Neon Vision"
                )
            }.onFailure { err ->
                Log.e(TAG, "Image compression failed", err)
                _uiState.value = _uiState.value.copy(
                    inlineError = err.localizedMessage ?: "Couldn't attach image."
                )
            }
        }
    }

    fun attachCameraBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val result = ImageCompressor.saveBitmapToCache(appContext, bitmap)
            result.onSuccess { compressed ->
                val attachment = PendingAttachment(
                    id = UUID.randomUUID().toString(),
                    type = AttachmentType.IMAGE,
                    displayName = compressed.displayName,
                    sizeBytes = compressed.sizeBytes,
                    filePath = compressed.filePath
                )
                val filtered = _uiState.value.attachments.filterNot { it.type == AttachmentType.IMAGE }
                _uiState.value.attachments
                    .filter { it.type == AttachmentType.IMAGE }
                    .forEach { ImageCompressor.deleteAttachmentFile(it.filePath) }
                _uiState.value = _uiState.value.copy(
                    attachments = filtered + attachment,
                    selectedModel = GeminiModelOption.NEON,
                    statusNotice = "Photo ready (${compressed.width}×${compressed.height}) • Using Neon Vision"
                )
            }.onFailure { err ->
                Log.e(TAG, "Camera capture save failed", err)
                _uiState.value = _uiState.value.copy(
                    inlineError = err.localizedMessage ?: "Couldn't process photo."
                )
            }
        }
    }

    fun attachTextFileUri(uri: Uri) {
        viewModelScope.launch {
            val result = ImageCompressor.readTextFile(appContext, uri)
            result.onSuccess { fileRes ->
                val attachment = PendingAttachment(
                    id = UUID.randomUUID().toString(),
                    type = AttachmentType.TEXT_FILE,
                    displayName = fileRes.displayName,
                    sizeBytes = fileRes.sizeBytes,
                    textContent = fileRes.content
                )
                val filtered = _uiState.value.attachments.filterNot { it.type == AttachmentType.TEXT_FILE }
                _uiState.value = _uiState.value.copy(
                    attachments = filtered + attachment,
                    statusNotice = if (fileRes.truncated) {
                        "Attached ${fileRes.displayName} (first 64 KB)"
                    } else {
                        "Attached ${fileRes.displayName}"
                    }
                )
            }.onFailure { err ->
                Log.e(TAG, "Text file read failed", err)
                _uiState.value = _uiState.value.copy(
                    inlineError = err.localizedMessage ?: "Couldn't read text file."
                )
            }
        }
    }

    fun removeAttachment(id: String) {
        val target = _uiState.value.attachments.firstOrNull { it.id == id }
        if (target?.type == AttachmentType.IMAGE) {
            ImageCompressor.deleteAttachmentFile(target.filePath)
        }
        _uiState.value = _uiState.value.copy(
            attachments = _uiState.value.attachments.filterNot { it.id == id }
        )
    }

    fun sendSuggestion(chip: SuggestionChip) {
        chip.preferredModel?.let { model ->
            _uiState.value = _uiState.value.copy(selectedModel = model)
        }
        _uiState.value = _uiState.value.copy(mode = chip.preferredMode)
        sendMessage(overridePrompt = chip.prompt)
    }

    fun sendFollowUp(question: String) {
        sendMessage(overridePrompt = question)
    }

    fun retryLastMessage() {
        val failed = _uiState.value.lastFailedPrompt ?: return
        _uiState.value = _uiState.value.copy(inlineError = null)
        sendMessage(overridePrompt = failed, saveUserCopy = false)
    }

    fun regenerateLastResponse() {
        if (_uiState.value.isGenerating) return
        val currentList = messages.value
        val lastUser = currentList.lastOrNull { it.role == MessageRole.USER } ?: return
        val lastModel = currentList.lastOrNull()
        viewModelScope.launch {
            if (lastModel != null && lastModel.role == MessageRole.MODEL) {
                chatRepository.deleteMessage(lastModel.id)
            }
            sendMessage(overridePrompt = lastUser.text, saveUserCopy = false)
        }
    }

    fun sendMessage(overridePrompt: String? = null, saveUserCopy: Boolean = true) {
        if (_uiState.value.isGenerating) return

        val prompt = (overridePrompt ?: _uiState.value.composerText).trim()
        val pending = if (overridePrompt == null) _uiState.value.attachments else emptyList()
        if (prompt.isBlank() && pending.isEmpty()) return

        if (!ImageCompressor.isOnline(appContext)) {
            _uiState.value = _uiState.value.copy(
                inlineError = "No internet connection. Check your network and tap Retry.",
                lastFailedPrompt = prompt
            )
            return
        }

        val currentSettings = settings.value
        val currentMode = _uiState.value.mode
        val imageAttachment = pending.firstOrNull { it.type == AttachmentType.IMAGE }
        val fileAttachment = pending.firstOrNull { it.type == AttachmentType.TEXT_FILE }
        val requestedModel = if (imageAttachment != null) {
            GeminiModelOption.NEON
        } else {
            _uiState.value.selectedModel
        }

        if (overridePrompt == null) {
            _uiState.value = _uiState.value.copy(
                composerText = "",
                attachments = emptyList(),
                inlineError = null
            )
        } else {
            _uiState.value = _uiState.value.copy(inlineError = null)
        }

        generationJob = viewModelScope.launch {
            var threadId = _uiState.value.activeThreadId
            val bitmapForAi = imageAttachment?.filePath?.let { ImageCompressor.loadBitmapForAi(it) }
            try {
                if (threadId == null) {
                    val titleSeed = prompt.ifBlank { imageAttachment?.displayName ?: fileAttachment?.displayName ?: "New chat" }
                    threadId = chatRepository.createThread(titleSeed, currentMode, requestedModel.id)
                    _uiState.value = _uiState.value.copy(activeThreadId = threadId)
                }

                // Pull the bounded 12-message window BEFORE saving the new user turn.
                val historyWindow = chatRepository.getRecentContextMessages(
                    threadId = threadId,
                    limit = ChatRepository.MAX_CONTEXT_MESSAGES
                )

                if (saveUserCopy) {
                    chatRepository.saveUserMessage(
                        threadId = threadId,
                        text = prompt.ifBlank {
                            if (imageAttachment != null) "Analyze this image." else "Summarize ${fileAttachment?.displayName ?: "file"}."
                        },
                        mode = currentMode,
                        modelId = requestedModel.id,
                        imagePath = imageAttachment?.filePath,
                        attachmentName = fileAttachment?.displayName,
                        attachmentText = fileAttachment?.textContent
                    )
                }

                val liveTools = mutableListOf<ToolExecutionLog>()
                val placeholderBadge = when {
                    imageAttachment != null -> "Neon • Vision"
                    currentMode == AppMode.TASK -> "${requestedModel.shortName} • Task"
                    requestedModel == GeminiModelOption.CARBON -> "Carbon • High Thinking"
                    currentSettings.searchGroundingEnabled && requestedModel == GeminiModelOption.HELIUM -> "Helium • Web"
                    else -> requestedModel.shortName
                }

                _uiState.value = _uiState.value.copy(
                    isGenerating = true,
                    lastFailedPrompt = null,
                    streamingMessage = ChatMessageUi(
                        id = -1L,
                        threadId = threadId,
                        role = MessageRole.MODEL,
                        text = "",
                        modelId = requestedModel.id,
                        modelBadge = placeholderBadge,
                        mode = currentMode,
                        isStreaming = true,
                        isThinking = true
                    )
                )

                val sysInstruction = currentSettings.effectiveSystemInstruction(currentMode)

                val outcome = if (currentMode == AppMode.TASK) {
                    geminiRepository.runTaskAgent(
                        history = historyWindow,
                        userText = prompt,
                        attachedImage = bitmapForAi,
                        attachedFileName = fileAttachment?.displayName,
                        attachedFileText = fileAttachment?.textContent,
                        selectedModel = requestedModel,
                        systemInstruction = sysInstruction,
                        onToolEvent = { log ->
                            liveTools.add(log)
                            _uiState.value = _uiState.value.copy(
                                streamingMessage = _uiState.value.streamingMessage?.copy(
                                    toolLogs = liveTools.toList(),
                                    isThinking = true
                                )
                            )
                        },
                        onPartialText = { partial ->
                            _uiState.value = _uiState.value.copy(
                                streamingMessage = _uiState.value.streamingMessage?.copy(
                                    text = partial,
                                    isThinking = false,
                                    toolLogs = liveTools.toList()
                                )
                            )
                        }
                    )
                } else {
                    geminiRepository.sendChatMessage(
                        history = historyWindow,
                        userText = prompt,
                        attachedImage = bitmapForAi,
                        attachedFileName = fileAttachment?.displayName,
                        attachedFileText = fileAttachment?.textContent,
                        selectedModel = requestedModel,
                        searchGroundingEnabled = currentSettings.searchGroundingEnabled,
                        streamingEnabled = currentSettings.streamingEnabled,
                        systemInstruction = sysInstruction,
                        onPartialText = { partial ->
                            _uiState.value = _uiState.value.copy(
                                streamingMessage = _uiState.value.streamingMessage?.copy(
                                    text = partial,
                                    isThinking = false
                                )
                            )
                        }
                    )
                }

                // Clear streaming state first so the persisted Room message takes over seamlessly.
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null
                )

                val savedFollowUps = if (currentSettings.followUpsEnabled && currentMode == AppMode.CHAT) {
                    geminiRepository.generateFollowUps(prompt, outcome.text)
                } else {
                    emptyList()
                }

                chatRepository.saveModelMessage(
                    threadId = threadId,
                    text = outcome.text,
                    mode = currentMode,
                    modelId = outcome.modelUsed.id,
                    modelBadge = outcome.badge,
                    toolLogs = outcome.toolLogs,
                    sources = outcome.sources,
                    followUps = savedFollowUps,
                    isError = false
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Request timed out", e)
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null,
                    inlineError = "Request timed out. Please try again or switch to Flash Lite.",
                    lastFailedPrompt = prompt
                )
            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null
                )
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Generation failed", e)
                val friendly = formatFriendlyError(e)
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null,
                    inlineError = friendly,
                    lastFailedPrompt = prompt
                )
            } finally {
                bitmapForAi?.recycle()
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _uiState.value = _uiState.value.copy(
            isGenerating = false,
            streamingMessage = null
        )
    }

    // Notes management
    fun addNote(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        viewModelScope.launch {
            chatRepository.createNote(title, content)
            showStatusNotice("Saved note locally.")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            chatRepository.deleteNoteById(id)
        }
    }

    // Settings updates
    fun setSearchGrounding(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSearchGrounding(enabled) }
    }

    fun setStreaming(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setStreaming(enabled) }
    }

    fun setFollowUps(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setFollowUps(enabled) }
    }

    fun setPersonaPreset(preset: PersonaPreset) {
        viewModelScope.launch { settingsStore.setPersonaPreset(preset) }
    }

    fun setCustomPrompt(prompt: String) {
        viewModelScope.launch { settingsStore.setCustomPrompt(prompt) }
    }

    // Native lightweight Text-To-Speech
    fun toggleSpeakMessage(message: ChatMessageUi) {
        if (_uiState.value.speakingMessageId == message.id) {
            stopSpeaking()
            return
        }
        if (tts == null) {
            tts = TextToSpeech(appContext, this)
        }
        val cleanText = stripMarkdownForSpeech(message.text)
        _uiState.value = _uiState.value.copy(speakingMessageId = message.id)
        if (ttsReady) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    _uiState.value = _uiState.value.copy(speakingMessageId = null)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _uiState.value = _uiState.value.copy(speakingMessageId = null)
                }
            })
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "msg_${message.id}")
        } else {
            showStatusNotice("Initializing voice engine… tap again in a second.")
            _uiState.value = _uiState.value.copy(speakingMessageId = null)
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        _uiState.value = _uiState.value.copy(speakingMessageId = null)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.getDefault()
            ttsReady = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
        clearPendingAttachmentFiles()
    }

    private fun clearPendingAttachmentFiles() {
        _uiState.value.attachments
            .filter { it.type == AttachmentType.IMAGE }
            .forEach { ImageCompressor.deleteAttachmentFile(it.filePath) }
    }

    private fun formatFriendlyError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "429" in lower || "quota" in lower || "rate limit" in lower ->
                "Rate limit reached. Wait a moment or switch to Flash Lite."
            "app check" in lower || "403" in lower ->
                "App Check attestation error (403). Please reopen the app or check Firebase AI Logic setup."
            "unknownhost" in lower || "unable to resolve host" in lower || "network" in lower ->
                "Unable to reach Gemini. Check your internet connection."
            raw.isNotBlank() -> raw
            else -> "Something went wrong. Please try again."
        }
    }

    private fun stripMarkdownForSpeech(markdown: String): String =
        markdown
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[#*`_>~]+"), "")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .trim()
}
