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
import com.example.data.model.CanvasDocument
import com.example.data.model.ChatMessageUi
import com.example.data.model.ChatThreadSummary
import com.example.data.model.GeminiModelOption
import com.example.data.model.LocalNoteUi
import com.example.data.model.MessageRole
import com.example.data.model.PendingAttachment
import com.example.data.model.PersonaPreset
import com.example.data.model.SavedAttachmentMeta
import com.example.data.model.SuggestionChip
import com.example.data.model.ThinkingBudgetOption
import com.example.data.model.AppUpdateInfo
import com.example.data.model.ToolExecutionLog
import com.example.data.repository.ChatRepository
import com.example.util.AppUpdater
import com.example.util.ImageCompressor
import com.example.util.InstallLaunchResult
import com.example.util.UpdateCheckResult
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
    val statusNotice: String? = null,
    val activeCanvas: CanvasDocument? = null
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateUiState
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateUiState
    data class Downloading(val info: AppUpdateInfo, val progress: Float) : UpdateUiState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkPath: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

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
        combine(chatRepository.threadSummaries, _uiState) { threads, state ->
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

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private var generationJob: Job? = null
    private var updateJob: Job? = null
    private var didAutoCheckUpdates = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { loaded ->
                if (_uiState.value.activeThreadId == null && !_uiState.value.isGenerating) {
                    _uiState.value = _uiState.value.copy(selectedModel = loaded.defaultModel)
                }
                if (!didAutoCheckUpdates) {
                    didAutoCheckUpdates = true
                    if (loaded.autoCheckUpdates && loaded.githubRepo.isNotBlank() && ImageCompressor.isOnline(appContext)) {
                        checkForAppUpdates(manual = false, repoOverride = loaded.githubRepo)
                    }
                }
            }
        }
    }

    fun singleSuggestionForMode(mode: AppMode): SuggestionChip = when (mode) {
        AppMode.CHAT -> SuggestionChip(
            title = "Summarize today's top tech news",
            prompt = "Summarize the biggest tech and AI news happening right now.",
            preferredMode = AppMode.SEARCH,
            preferredModel = GeminiModelOption.HELIUM
        )
        AppMode.TASK -> SuggestionChip(
            title = "Set a 7:00 AM alarm",
            prompt = "Set an alarm for 7:00 AM labeled Morning routine.",
            preferredMode = AppMode.TASK
        )
        AppMode.THINK -> SuggestionChip(
            title = "Solve a logic puzzle step by step",
            prompt = "Three boxes are labeled Apples, Oranges, and Mixed, but every label is wrong. You may pick only one fruit from one box. How do you relabel all three?",
            preferredMode = AppMode.THINK,
            preferredModel = GeminiModelOption.CARBON
        )
        AppMode.SEARCH -> SuggestionChip(
            title = "Check latest Android releases",
            prompt = "What are the latest Android OS updates and highlights right now?",
            preferredMode = AppMode.SEARCH,
            preferredModel = GeminiModelOption.HELIUM
        )
        AppMode.IMAGE -> SuggestionChip(
            title = "Create a minimalist blue nebula wallpaper",
            prompt = "A sleek minimalist deep-black and glowing sapphire blue nebula silk wave wallpaper, ultra crisp, dark-mode aesthetic",
            preferredMode = AppMode.IMAGE,
            preferredModel = GeminiModelOption.IMAGE_NANO
        )
        AppMode.CANVAS -> SuggestionChip(
            title = "Draft a Kotlin Coroutines cheat sheet",
            prompt = "Draft a concise, practical Kotlin Coroutines & Flow reference sheet with clean examples.",
            preferredMode = AppMode.CANVAS
        )
        AppMode.VOICE -> SuggestionChip(
            title = "Give me a 2-sentence morning briefing",
            prompt = "Give me a quick, friendly two-sentence idea for starting a productive day.",
            preferredMode = AppMode.VOICE
        )
    }

    fun updateComposerText(value: String) {
        _uiState.value = _uiState.value.copy(composerText = value)
    }

    fun editUserPrompt(text: String) {
        _uiState.value = _uiState.value.copy(composerText = text)
    }

    fun appendVoiceText(spoken: String, autoSendIfVoiceMode: Boolean = false) {
        val clean = spoken.trim()
        if (clean.isBlank()) return
        val current = _uiState.value.composerText
        val merged = if (current.isBlank()) clean else "$current $clean"
        _uiState.value = _uiState.value.copy(composerText = merged)
        if (autoSendIfVoiceMode && _uiState.value.mode == AppMode.VOICE) {
            sendMessage()
        }
    }

    fun setMode(mode: AppMode) {
        val suggestedModel = when (mode) {
            AppMode.IMAGE -> GeminiModelOption.IMAGE_NANO
            AppMode.THINK -> GeminiModelOption.CARBON
            AppMode.SEARCH -> GeminiModelOption.HELIUM
            else -> if (_uiState.value.selectedModel == GeminiModelOption.IMAGE_NANO) {
                settings.value.defaultModel.takeUnless { it == GeminiModelOption.IMAGE_NANO } ?: GeminiModelOption.HELIUM
            } else {
                _uiState.value.selectedModel
            }
        }
        _uiState.value = _uiState.value.copy(
            mode = mode,
            selectedModel = suggestedModel,
            inlineError = null
        )
    }

    fun selectModel(model: GeminiModelOption) {
        val adjustedMode = if (model == GeminiModelOption.IMAGE_NANO) {
            AppMode.IMAGE
        } else if (_uiState.value.mode == AppMode.IMAGE) {
            AppMode.CHAT
        } else {
            _uiState.value.mode
        }
        _uiState.value = _uiState.value.copy(selectedModel = model, mode = adjustedMode)
        viewModelScope.launch {
            if (model != GeminiModelOption.IMAGE_NANO) {
                settingsStore.updateDefaultModel(model)
            }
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

    fun openCanvas(message: ChatMessageUi) {
        val title = message.canvasTitle ?: message.text.lines()
            .firstOrNull { it.trim().startsWith("# ") }
            ?.trim()?.removePrefix("# ")?.trim()
            ?: "Canvas Draft"
        val lang = if (message.text.contains("```kotlin")) "kotlin"
        else if (message.text.contains("```python")) "python"
        else "markdown"
        _uiState.value = _uiState.value.copy(
            activeCanvas = CanvasDocument(title = title, content = message.text, languageHint = lang)
        )
    }

    fun closeCanvas() {
        _uiState.value = _uiState.value.copy(activeCanvas = null)
    }

    fun startNewChat() {
        stopGeneration()
        stopSpeaking()
        clearPendingAttachmentFiles()
        _uiState.value = ChatUiState(
            activeThreadId = null,
            mode = _uiState.value.mode,
            selectedModel = if (_uiState.value.mode == AppMode.IMAGE) GeminiModelOption.IMAGE_NANO else settings.value.defaultModel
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
            if (_uiState.value.activeThreadId == threadId) startNewChat()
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

    // Unlimited multi-file attachment support — zero artificial count cap.
    fun attachMultipleUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uris.forEach { uri ->
            val tempId = UUID.randomUUID().toString()
            val placeholder = PendingAttachment(
                id = tempId,
                type = AttachmentType.MEDIA_FILE,
                displayName = "Preparing file…",
                mimeType = "application/octet-stream",
                sizeBytes = 0L,
                isPreparing = true,
                uploadProgress = 0.05f
            )
            _uiState.value = _uiState.value.copy(attachments = _uiState.value.attachments + placeholder)

            viewModelScope.launch {
                val res = ImageCompressor.prepareAnyUri(appContext, uri) { progress ->
                    updateAttachment(tempId) { it.copy(uploadProgress = progress) }
                }
                res.onSuccess { prepared ->
                    updateAttachment(tempId) {
                        it.copy(
                            type = prepared.type,
                            displayName = prepared.displayName,
                            mimeType = prepared.mimeType,
                            sizeBytes = prepared.sizeBytes,
                            filePath = prepared.filePath,
                            textContent = prepared.textContent,
                            isPreparing = false,
                            uploadProgress = null,
                            warning = prepared.warning
                        )
                    }
                    if (prepared.type == AttachmentType.IMAGE && _uiState.value.mode == AppMode.CHAT) {
                        _uiState.value = _uiState.value.copy(selectedModel = GeminiModelOption.NEON)
                    }
                }.onFailure { err ->
                    Log.e(TAG, "Failed to prepare attachment", err)
                    removeAttachment(tempId)
                    _uiState.value = _uiState.value.copy(
                        inlineError = err.localizedMessage ?: "Couldn't attach file."
                    )
                }
            }
        }
    }

    fun attachCameraBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val result = ImageCompressor.saveCameraBitmapToCache(appContext, bitmap)
            result.onSuccess { prepared ->
                val attachment = PendingAttachment(
                    id = UUID.randomUUID().toString(),
                    type = AttachmentType.IMAGE,
                    displayName = prepared.displayName,
                    mimeType = prepared.mimeType,
                    sizeBytes = prepared.sizeBytes,
                    filePath = prepared.filePath
                )
                val targetModel = if (_uiState.value.mode == AppMode.IMAGE) GeminiModelOption.IMAGE_NANO else GeminiModelOption.NEON
                _uiState.value = _uiState.value.copy(
                    attachments = _uiState.value.attachments + attachment,
                    selectedModel = targetModel
                )
            }.onFailure { err ->
                Log.e(TAG, "Camera capture save failed", err)
                _uiState.value = _uiState.value.copy(
                    inlineError = err.localizedMessage ?: "Couldn't process photo."
                )
            }
        }
    }

    fun removeAttachment(id: String) {
        val target = _uiState.value.attachments.firstOrNull { it.id == id }
        if (target?.type != AttachmentType.TEXT_FILE) {
            ImageCompressor.deleteAttachmentFile(target?.filePath)
        }
        _uiState.value = _uiState.value.copy(
            attachments = _uiState.value.attachments.filterNot { it.id == id }
        )
    }

    fun saveGeneratedImageToGallery(filePath: String) {
        viewModelScope.launch {
            val res = ImageCompressor.saveImageToGallery(appContext, filePath)
            res.onSuccess { msg -> showStatusNotice(msg) }
                .onFailure { err -> _uiState.value = _uiState.value.copy(inlineError = err.localizedMessage ?: "Couldn't save image.") }
        }
    }

    fun shareGeneratedImage(filePath: String) {
        val res = ImageCompressor.shareImageFile(appContext, filePath)
        res.onFailure { err -> _uiState.value = _uiState.value.copy(inlineError = err.localizedMessage ?: "Couldn't share image.") }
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
        if (_uiState.value.attachments.any { it.isPreparing }) {
            showStatusNotice("Wait for files to finish preparing…")
            return
        }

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
        val imageAttachments = pending.filter { it.type == AttachmentType.IMAGE }
        val requestedModel = when {
            currentMode == AppMode.IMAGE -> GeminiModelOption.IMAGE_NANO
            currentMode == AppMode.SEARCH -> GeminiModelOption.HELIUM
            currentMode == AppMode.THINK && currentSettings.thinkingBudget == ThinkingBudgetOption.HIGH -> GeminiModelOption.CARBON
            imageAttachments.isNotEmpty() -> GeminiModelOption.NEON
            else -> _uiState.value.selectedModel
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
            val loadedBitmaps = mutableListOf<Bitmap>()
            try {
                for (att in imageAttachments) {
                    att.filePath?.let { path ->
                        ImageCompressor.loadBitmapForAi(path)?.let { loadedBitmaps.add(it) }
                    }
                }

                if (threadId == null) {
                    val titleSeed = prompt.ifBlank { pending.firstOrNull()?.displayName ?: "New chat" }
                    threadId = chatRepository.createThread(titleSeed, currentMode, requestedModel.id)
                    _uiState.value = _uiState.value.copy(activeThreadId = threadId)
                }

                val historyWindow = chatRepository.getRecentContextMessages(
                    threadId = threadId,
                    limit = ChatRepository.MAX_CONTEXT_MESSAGES
                )

                if (saveUserCopy) {
                    val metaList = pending.map { att ->
                        SavedAttachmentMeta(
                            displayName = att.displayName,
                            type = att.type,
                            mimeType = att.mimeType,
                            sizeBytes = att.sizeBytes,
                            filePath = att.filePath,
                            textSnippet = att.textContent?.take(2000)
                        )
                    }
                    chatRepository.saveUserMessage(
                        threadId = threadId,
                        text = prompt.ifBlank {
                            if (imageAttachments.isNotEmpty()) "Analyze attached image(s)."
                            else "Analyze ${pending.size} attached file(s)."
                        },
                        mode = currentMode,
                        modelId = requestedModel.id,
                        attachments = metaList
                    )
                }

                val liveTools = mutableListOf<ToolExecutionLog>()
                val placeholderBadge = when (currentMode) {
                    AppMode.IMAGE -> "Nano Banana 2.1 • Image"
                    AppMode.TASK -> "${requestedModel.shortName} • Task"
                    AppMode.THINK -> "${requestedModel.shortName} • Think"
                    AppMode.SEARCH -> "Helium • Search"
                    AppMode.CANVAS -> "${requestedModel.shortName} • Canvas"
                    AppMode.VOICE -> "${requestedModel.shortName} • Voice"
                    AppMode.CHAT -> if (imageAttachments.isNotEmpty()) "Neon • Vision" else requestedModel.shortName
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

                val outcome = when (currentMode) {
                    AppMode.IMAGE -> geminiRepository.generateOrEditImage(
                        prompt = prompt,
                        inputBitmaps = loadedBitmaps,
                        onStatus = { status ->
                            _uiState.value = _uiState.value.copy(
                                streamingMessage = _uiState.value.streamingMessage?.copy(
                                    text = status,
                                    isThinking = true
                                )
                            )
                        }
                    )

                    AppMode.TASK -> geminiRepository.runTaskAgent(
                        history = historyWindow,
                        userText = prompt,
                        attachments = pending,
                        loadedBitmaps = loadedBitmaps,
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

                    else -> geminiRepository.sendConversationMessage(
                        mode = currentMode,
                        history = historyWindow,
                        userText = prompt,
                        attachments = pending,
                        loadedBitmaps = loadedBitmaps,
                        selectedModel = requestedModel,
                        thinkingBudget = currentSettings.thinkingBudget,
                        searchGroundingEnabled = currentSettings.searchGroundingEnabled,
                        streamingEnabled = currentSettings.streamingEnabled,
                        systemInstruction = sysInstruction,
                        onPartialUpdate = { partial, thought ->
                            _uiState.value = _uiState.value.copy(
                                streamingMessage = _uiState.value.streamingMessage?.copy(
                                    text = partial,
                                    thoughtText = thought,
                                    isThinking = partial.isBlank()
                                )
                            )
                        }
                    )
                }

                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null
                )

                val savedFollowUps = if (
                    currentSettings.followUpsEnabled &&
                    currentMode in setOf(AppMode.CHAT, AppMode.SEARCH, AppMode.THINK)
                ) {
                    geminiRepository.generateFollowUps(prompt, outcome.text)
                } else {
                    emptyList()
                }

                val savedId = chatRepository.saveModelMessage(
                    threadId = threadId,
                    text = outcome.text,
                    thoughtText = outcome.thoughtText,
                    mode = currentMode,
                    modelId = outcome.modelUsed.id,
                    modelBadge = outcome.badge,
                    generatedImagePath = outcome.generatedImagePath,
                    toolLogs = outcome.toolLogs,
                    sources = outcome.sources,
                    followUps = savedFollowUps,
                    canvasTitle = outcome.canvasTitle,
                    isError = false
                )

                // Auto-read aloud in lightweight Voice Turn mode
                if (currentMode == AppMode.VOICE && currentSettings.autoSpeakVoiceMode) {
                    speakText(savedId, outcome.text)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Request timed out", e)
                val msg = if (currentMode == AppMode.IMAGE) {
                    "Image generation timed out after 60 seconds. Please try again."
                } else {
                    "Request timed out. Please try again or switch to Flash Lite."
                }
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null,
                    inlineError = msg,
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
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    streamingMessage = null,
                    inlineError = formatFriendlyError(e),
                    lastFailedPrompt = prompt
                )
            } finally {
                loadedBitmaps.forEach { it.recycle() }
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _uiState.value = _uiState.value.copy(isGenerating = false, streamingMessage = null)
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
        viewModelScope.launch { chatRepository.deleteNoteById(id) }
    }

    // Settings updates
    fun setThinkingBudget(budget: ThinkingBudgetOption) {
        viewModelScope.launch { settingsStore.setThinkingBudget(budget) }
    }

    fun setSearchGrounding(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSearchGrounding(enabled) }
    }

    fun setStreaming(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setStreaming(enabled) }
    }

    fun setFollowUps(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setFollowUps(enabled) }
    }

    fun setAutoSpeakVoice(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoSpeakVoice(enabled) }
    }

    fun setPersonaPreset(preset: PersonaPreset) {
        viewModelScope.launch { settingsStore.setPersonaPreset(preset) }
    }

    fun setCustomPrompt(prompt: String) {
        viewModelScope.launch { settingsStore.setCustomPrompt(prompt) }
    }

    fun setGithubRepo(repo: String) {
        val normalized = AppUpdater.normalizeRepoSlug(repo)
        viewModelScope.launch {
            settingsStore.setGithubRepo(normalized)
            if (normalized.isNotBlank()) {
                showStatusNotice("Saved update repo: $normalized")
            }
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoCheckUpdates(enabled) }
    }

    fun checkForAppUpdates(manual: Boolean = true, repoOverride: String? = null) {
        val repo = AppUpdater.normalizeRepoSlug(repoOverride ?: settings.value.githubRepo)
        if (repo.isBlank()) {
            if (manual) {
                _updateState.value = UpdateUiState.Error("Enter your GitHub repository (owner/repo) first.")
            }
            return
        }
        if (!ImageCompressor.isOnline(appContext)) {
            if (manual) {
                _updateState.value = UpdateUiState.Error("No internet connection.")
            }
            return
        }
        if (_updateState.value is UpdateUiState.Downloading) return

        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            if (manual) {
                _updateState.value = UpdateUiState.Checking
            }
            when (val result = AppUpdater.checkForUpdates(repo)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.value = UpdateUiState.UpdateAvailable(result.info)
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateState.value = if (manual) {
                        UpdateUiState.UpToDate(result.currentVersion, result.latestTag)
                    } else {
                        UpdateUiState.Idle
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateState.value = if (manual) {
                        UpdateUiState.Error(result.message)
                    } else {
                        UpdateUiState.Idle
                    }
                }
            }
        }
    }

    fun downloadUpdate(info: AppUpdateInfo) {
        if (!ImageCompressor.isOnline(appContext)) {
            _updateState.value = UpdateUiState.Error("No internet connection.")
            return
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading(info, 0f)
            val result = AppUpdater.downloadApk(appContext, info) { progress ->
                _updateState.value = UpdateUiState.Downloading(info, progress)
            }
            result.onSuccess { file ->
                _updateState.value = UpdateUiState.ReadyToInstall(info, file.absolutePath)
                installDownloadedUpdate(file.absolutePath)
            }.onFailure { err ->
                _updateState.value = UpdateUiState.Error(err.localizedMessage ?: "Update download failed.")
            }
        }
    }

    fun installDownloadedUpdate(apkPath: String) {
        when (val result = AppUpdater.launchApkInstaller(appContext, apkPath)) {
            InstallLaunchResult.Launched -> Unit
            InstallLaunchResult.NeedsInstallPermission -> {
                showStatusNotice("Allow installs from this source, then tap Install again.")
                AppUpdater.openInstallPermissionSettings(appContext)
            }
            is InstallLaunchResult.Error -> {
                _updateState.value = UpdateUiState.Error(result.message)
            }
        }
    }

    fun dismissUpdatePrompt() {
        if (_updateState.value !is UpdateUiState.Downloading) {
            _updateState.value = UpdateUiState.Idle
        }
    }

    // Native lightweight Text-To-Speech
    fun toggleSpeakMessage(message: ChatMessageUi) {
        if (_uiState.value.speakingMessageId == message.id) {
            stopSpeaking()
        } else {
            speakText(message.id, message.text)
        }
    }

    private fun speakText(messageId: Long, rawText: String) {
        if (tts == null) {
            tts = TextToSpeech(appContext, this)
        }
        val cleanText = stripMarkdownForSpeech(rawText)
        _uiState.value = _uiState.value.copy(speakingMessageId = messageId)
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
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "msg_$messageId")
        } else {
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

    private fun updateAttachment(id: String, transform: (PendingAttachment) -> PendingAttachment) {
        _uiState.value = _uiState.value.copy(
            attachments = _uiState.value.attachments.map { if (it.id == id) transform(it) else it }
        )
    }

    private fun clearPendingAttachmentFiles() {
        _uiState.value.attachments
            .filter { it.type != AttachmentType.TEXT_FILE }
            .forEach { ImageCompressor.deleteAttachmentFile(it.filePath) }
    }

    private fun formatFriendlyError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "429" in lower || "quota" in lower || "rate limit" in lower ->
                "Rate limit or quota reached. Wait a moment, switch to Flash Lite, or check plan limits for image generation."
            "app check" in lower || "403" in lower ->
                "App Check attestation error (403). Please reopen the app or check Firebase AI Logic setup."
            "unknownhost" in lower || "unable to resolve host" in lower || "network" in lower ->
                "Unable to reach Gemini. Check your internet connection."
            "not supported" in lower || "unsupported" in lower || "400" in lower ->
                "This model/mode or file format isn't supported together. Try switching model or removing the file. ($raw)"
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
