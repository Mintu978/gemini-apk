package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppMode
import com.example.data.model.CanvasDocument
import com.example.data.model.GeminiModelOption
import com.example.data.model.MessageRole
import com.example.data.model.SuggestionChip
import com.example.ui.components.AppSettingsSheet
import com.example.ui.components.AppUpdateAvailableDialog
import com.example.ui.components.AssistantMessageItem
import com.example.ui.components.AttachmentPickerSheet
import com.example.ui.components.CanvasDraftSheet
import com.example.ui.components.ChatHistoryDrawerSheet
import com.example.ui.components.ComposeNewChatIcon
import com.example.ui.components.ConfirmClearHistoryDialog
import com.example.ui.components.GeminiAtmosphereBox
import com.example.ui.components.GeminiBottomDock
import com.example.ui.components.GeminiSparkIcon
import com.example.ui.components.LocalNotesSheet
import com.example.ui.components.TwoLineMenuIcon
import com.example.ui.components.UserMessageBubble
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiErrorContainer
import com.example.ui.theme.GeminiErrorRed
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSurface
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.UpdateUiState
import com.example.util.IntentActions
import com.example.util.TextSanitizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
fun GeminiChatScreen(
    viewModel: ChatViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val threads by viewModel.filteredThreads.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val cameraDeniedMessage = stringResource(R.string.error_camera_denied)
    val voiceUnavailableMessage = stringResource(R.string.error_voice_unavailable)

    var showModelMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingExportDoc by remember { mutableStateOf<CanvasDocument?>(null) }

    val listState = rememberLazyListState()
    val showScrollToBottom by remember {
        derivedStateOf {
            listState.canScrollForward
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // Unlimited multi-select Photo Picker (zero broad storage permissions)
    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.attachMultipleUris(uris)
    }

    // Camera capture preview (compressed to <=1024px)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) viewModel.attachCameraBitmap(bitmap)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            Toast.makeText(context, cameraDeniedMessage, Toast.LENGTH_SHORT).show()
        }
    }

    // Unlimited multi-file document / code / audio / video / binary picker
    val multiFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.attachMultipleUris(uris)
    }

    // Canvas export via Storage Access Framework
    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val doc = pendingExportDoc
        pendingExportDoc = null
        if (uri != null && doc != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(doc.content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Exported ${doc.title}", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Lightweight native Android speech-to-text (auto-sends in Voice Turn mode)
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.appendVoiceText(spoken, autoSendIfVoiceMode = true)
            }
        }
    }

    // Use short non-blocking Toast for transient status confirmations (no persistent banners!)
    LaunchedEffect(uiState.statusNotice) {
        val notice = uiState.statusNotice
        if (!notice.isNullOrBlank()) {
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            delay(300)
            viewModel.clearStatusNotice()
        }
    }

    val totalItemCount = messages.size + (if (uiState.streamingMessage != null) 1 else 0)
    LaunchedEffect(totalItemCount, uiState.streamingMessage?.text?.length) {
        if (totalItemCount > 0) {
            listState.scrollToItem(totalItemCount - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ChatHistoryDrawerSheet(
                threads = threads,
                activeThreadId = uiState.activeThreadId,
                searchQuery = uiState.drawerSearchQuery,
                notesCount = notes.size,
                onSearchChange = viewModel::updateDrawerSearch,
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onOpenThread = { summary ->
                    viewModel.openThread(summary)
                    scope.launch { drawerState.close() }
                },
                onDeleteThread = viewModel::deleteThread,
                onOpenNotes = {
                    scope.launch { drawerState.close() }
                    showNotesSheet = true
                }
            )
        }
    ) {
        GeminiAtmosphereBox {
            Column(modifier = Modifier.fillMaxSize()) {
                GeminiTopBar(
                    selectedModel = uiState.selectedModel,
                    currentMode = uiState.mode,
                    showModelMenu = showModelMenu,
                    showOverflowMenu = showOverflowMenu,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onToggleModelMenu = { showModelMenu = !showModelMenu },
                    onDismissModelMenu = { showModelMenu = false },
                    onSelectModel = { model ->
                        viewModel.selectModel(model)
                        showModelMenu = false
                    },
                    onNewChatClick = viewModel::startNewChat,
                    onToggleOverflowMenu = { showOverflowMenu = !showOverflowMenu },
                    onDismissOverflowMenu = { showOverflowMenu = false },
                    onSelectMode = { mode ->
                        viewModel.setMode(mode)
                        showOverflowMenu = false
                    },
                    onOpenNotes = {
                        showOverflowMenu = false
                        showNotesSheet = true
                    },
                    onSettingsClick = {
                        showOverflowMenu = false
                        showSettingsSheet = true
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val isHomeEmpty = messages.isEmpty() && uiState.streamingMessage == null
                    if (isHomeEmpty) {
                        val singleSuggestion = remember(uiState.mode) {
                            viewModel.singleSuggestionForMode(uiState.mode)
                        }
                        HomeEmptyState(
                            suggestion = singleSuggestion,
                            onSuggestionClick = viewModel::sendSuggestion,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                                .align(Alignment.TopCenter),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            itemsIndexed(
                                items = messages,
                                key = { _, msg -> msg.id }
                            ) { index, msg ->
                                if (msg.role == MessageRole.USER) {
                                    UserMessageBubble(
                                        message = msg,
                                        isEditing = uiState.editingMessageId == msg.id,
                                        onStartEdit = { viewModel.startEditingMessage(msg.id) },
                                        onCancelEdit = viewModel::cancelEditingMessage,
                                        onSubmitEdit = { updated -> viewModel.submitEditedPrompt(msg.id, updated) }
                                    )
                                } else {
                                    AssistantMessageItem(
                                        message = msg,
                                        isLatest = index == messages.lastIndex && uiState.streamingMessage == null,
                                        isSpeaking = uiState.speakingMessageId == msg.id,
                                        feedbackState = uiState.feedbackByMessageId[msg.id] ?: 0,
                                        onThumbsUp = { viewModel.toggleMessageFeedback(msg.id, 1) },
                                        onThumbsDown = { viewModel.toggleMessageFeedback(msg.id, -1) },
                                        onCopy = { copyToClipboard(context, TextSanitizer.stripEmojis(msg.text)) },
                                        onShare = { IntentActions.shareText(context, TextSanitizer.stripEmojis(msg.text)) },
                                        onSpeakToggle = { viewModel.toggleSpeakMessage(msg) },
                                        onRegenerate = viewModel::regenerateLastResponse,
                                        onFollowUpClick = viewModel::sendFollowUp,
                                        onOpenCanvas = { viewModel.openCanvas(msg) }
                                    )
                                }
                            }

                            uiState.streamingMessage?.let { streaming ->
                                item(key = "streaming_active") {
                                    AssistantMessageItem(
                                        message = streaming,
                                        isLatest = false,
                                        isSpeaking = false,
                                        feedbackState = 0,
                                        onThumbsUp = {},
                                        onThumbsDown = {},
                                        onCopy = {},
                                        onShare = {},
                                        onSpeakToggle = {},
                                        onRegenerate = {},
                                        onFollowUpClick = {},
                                        onOpenCanvas = {}
                                    )
                                }
                            }
                        }

                        // Floating scroll-to-bottom circular button (matches reference screenshots 4 & 5)
                        if (showScrollToBottom && totalItemCount > 0) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        listState.animateScrollToItem(totalItemCount - 1)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .testTag("scroll_to_bottom_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(GeminiInputBg)
                                        .border(1.dp, GeminiChipBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Scroll to bottom",
                                        tint = GeminiTextPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.inlineError?.let { errorText ->
                    InlineErrorBanner(
                        message = errorText,
                        canRetry = uiState.lastFailedPrompt != null,
                        onRetry = viewModel::retryLastMessage,
                        onDismiss = viewModel::clearInlineError,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                GeminiBottomDock(
                    mode = uiState.mode,
                    thinkingBudget = settings.thinkingBudget,
                    composerText = uiState.composerText,
                    attachments = uiState.attachments,
                    isGenerating = uiState.isGenerating,
                    onModeChange = viewModel::setMode,
                    onThinkingBudgetChange = viewModel::setThinkingBudget,
                    onTextChange = viewModel::updateComposerText,
                    onAttachClick = { showAttachmentSheet = true },
                    onRemoveAttachment = viewModel::removeAttachment,
                    onVoiceClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(
                                RecognizerIntent.EXTRA_PROMPT,
                                if (uiState.mode == AppMode.VOICE) "Speak — sends automatically" else "Speak to Gemini"
                            )
                        }
                        try {
                            speechLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                voiceUnavailableMessage,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onSendClick = { viewModel.sendMessage() },
                    onStopClick = viewModel::stopGeneration,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }
    }

    if (showAttachmentSheet) {
        AttachmentPickerSheet(
            currentMode = uiState.mode,
            onSelectMode = viewModel::setMode,
            onDismiss = { showAttachmentSheet = false },
            onPickImage = {
                multiPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onOpenCamera = {
                val hasPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    cameraLauncher.launch(null)
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onPickTextFile = {
                multiFilePickerLauncher.launch(arrayOf("*/*"))
            }
        )
    }

    if (showSettingsSheet) {
        AppSettingsSheet(
            settings = settings,
            updateState = updateState,
            notesCount = notes.size,
            onDismiss = { showSettingsSheet = false },
            onSelectDefaultModel = viewModel::selectModel,
            onSelectThinkingBudget = viewModel::setThinkingBudget,
            onToggleSearchGrounding = viewModel::setSearchGrounding,
            onToggleStreaming = viewModel::setStreaming,
            onToggleFollowUps = viewModel::setFollowUps,
            onToggleAutoSpeakVoice = viewModel::setAutoSpeakVoice,
            onSelectPersona = viewModel::setPersonaPreset,
            onSaveCustomPrompt = viewModel::setCustomPrompt,
            onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
            onSaveGithubRepo = viewModel::setGithubRepo,
            onCheckUpdates = { repo -> viewModel.checkForAppUpdates(manual = true, repoOverride = repo) },
            onDownloadUpdate = viewModel::downloadUpdate,
            onInstallUpdate = viewModel::installDownloadedUpdate,
            onOpenNotes = { showNotesSheet = true },
            onClearHistoryClick = { showClearDialog = true }
        )
    }

    if (!showSettingsSheet && (
            updateState is UpdateUiState.UpdateAvailable ||
                updateState is UpdateUiState.Downloading ||
                updateState is UpdateUiState.ReadyToInstall
            )
    ) {
        AppUpdateAvailableDialog(
            updateState = updateState,
            onDismiss = viewModel::dismissUpdatePrompt,
            onDownload = viewModel::downloadUpdate,
            onInstall = viewModel::installDownloadedUpdate
        )
    }

    uiState.activeCanvas?.let { canvasDoc ->
        CanvasDraftSheet(
            document = canvasDoc,
            onDismiss = viewModel::closeCanvas,
            onCopy = { copyToClipboard(context, it) },
            onShare = { title, content -> IntentActions.shareText(context, content, title) },
            onExport = { doc ->
                pendingExportDoc = doc
                val safeName = doc.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "gemini_draft" }
                exportDocLauncher.launch("$safeName.md")
            }
        )
    }

    if (showNotesSheet) {
        LocalNotesSheet(
            notes = notes,
            onDismiss = { showNotesSheet = false },
            onAddNote = viewModel::addNote,
            onDeleteNote = viewModel::deleteNote
        )
    }

    if (showClearDialog) {
        ConfirmClearHistoryDialog(
            onDismiss = { showClearDialog = false },
            onConfirm = {
                showClearDialog = false
                viewModel.clearAllHistory()
            }
        )
    }
}

@Composable
private fun GeminiTopBar(
    selectedModel: GeminiModelOption,
    currentMode: AppMode,
    showModelMenu: Boolean,
    showOverflowMenu: Boolean,
    onMenuClick: () -> Unit,
    onToggleModelMenu: () -> Unit,
    onDismissModelMenu: () -> Unit,
    onSelectModel: (GeminiModelOption) -> Unit,
    onNewChatClick: () -> Unit,
    onToggleOverflowMenu: () -> Unit,
    onDismissOverflowMenu: () -> Unit,
    onSelectMode: (AppMode) -> Unit,
    onOpenNotes: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.testTag("top_menu_button")
        ) {
            TwoLineMenuIcon(tint = GeminiTextPrimary)
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Exact reference header: white "Gemini" + muted inline model name + chevron (no pill border)
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleModelMenu)
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .testTag("model_selector_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 20.sp
                    ),
                    color = GeminiTextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = selectedModel.shortName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 19.sp
                    ),
                    color = GeminiTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_select_model),
                    tint = GeminiTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            DropdownMenu(
                expanded = showModelMenu,
                onDismissRequest = onDismissModelMenu,
                containerColor = GeminiSurface
            ) {
                GeminiModelOption.entries.forEach { option ->
                    val isSelected = option == selectedModel
                    DropdownMenuItem(
                        text = {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = option.displayName,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = GeminiTextPrimary
                                    )
                                    Text(
                                        text = option.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GeminiSoftBlue
                                    )
                                }
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GeminiTextSecondary
                                )
                            }
                        },
                        trailingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = GeminiPrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = { onSelectModel(option) },
                        modifier = Modifier.testTag("model_option_${option.name.lowercase()}")
                    )
                }
            }
        }

        val newChatCd = stringResource(R.string.cd_new_chat)
        IconButton(
            onClick = onNewChatClick,
            modifier = Modifier
                .semantics { contentDescription = newChatCd }
                .testTag("top_new_chat_button")
        ) {
            ComposeNewChatIcon(tint = GeminiTextPrimary)
        }

        Box {
            IconButton(
                onClick = onToggleOverflowMenu,
                modifier = Modifier.testTag("top_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_profile_avatar),
                    tint = GeminiTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = onDismissOverflowMenu,
                containerColor = GeminiSurface
            ) {
                DropdownMenuItem(
                    text = { Text("Settings", color = GeminiTextPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = GeminiTextSecondary
                        )
                    },
                    onClick = onSettingsClick
                )
                DropdownMenuItem(
                    text = { Text("Local notes", color = GeminiTextPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.StickyNote2,
                            contentDescription = null,
                            tint = GeminiTextSecondary
                        )
                    },
                    onClick = onOpenNotes
                )
                AppMode.entries.forEach { modeOption ->
                    val active = modeOption == currentMode
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${modeOption.label} mode",
                                color = if (active) GeminiSoftBlue else GeminiTextPrimary
                            )
                        },
                        trailingIcon = {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = GeminiPrimaryBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = { onSelectMode(modeOption) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    suggestion: SuggestionChip,
    onSuggestionClick: (SuggestionChip) -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember { timeBasedGreeting() }
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GeminiSparkIcon(size = 34.dp)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = greeting,
            style = MaterialTheme.typography.displaySmall,
            color = GeminiTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "What can I help with?",
            style = MaterialTheme.typography.titleLarge,
            color = GeminiTextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(26.dp))

        // Faithful Gemini empty state: single rounded suggestion pill
        Surface(
            onClick = { onSuggestionClick(suggestion) },
            color = GeminiChipBg.copy(alpha = 0.88f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, GeminiChipBorder),
            modifier = Modifier.testTag("home_suggestion_0")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val icon = when (suggestion.preferredMode) {
                    AppMode.TASK -> Icons.Rounded.Bolt
                    AppMode.THINK -> Icons.Outlined.Psychology
                    AppMode.SEARCH -> Icons.Outlined.Public
                    AppMode.CANVAS -> Icons.Outlined.Description
                    AppMode.VOICE -> Icons.Outlined.GraphicEq
                    AppMode.CHAT -> Icons.Outlined.AutoAwesome
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = GeminiSoftBlue,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = suggestion.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = GeminiTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InlineErrorBanner(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 700.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GeminiErrorContainer)
            .border(1.dp, GeminiErrorRed.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = GeminiErrorRed,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = GeminiTextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (canRetry) {
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.action_retry), color = GeminiSoftBlue)
            }
        }
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Dismiss error",
                tint = GeminiTextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

private fun timeBasedGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        in 18..22 -> "Good evening"
        else -> "Hello"
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clean = TextSanitizer.stripEmojis(text)
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Gemini response", clean))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}
