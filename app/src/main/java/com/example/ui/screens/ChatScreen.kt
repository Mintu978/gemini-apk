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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppMode
import com.example.data.model.GeminiModelOption
import com.example.data.model.MessageRole
import com.example.data.model.SuggestionChip
import com.example.ui.components.AppSettingsSheet
import com.example.ui.components.AttachmentPickerSheet
import com.example.ui.components.AssistantMessageItem
import com.example.ui.components.ChatHistoryDrawerSheet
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
import com.example.ui.theme.GeminiGlowBlue
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSurface
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary
import com.example.ui.viewmodel.ChatViewModel
import com.example.util.IntentActions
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

    var showModelMenu by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Close drawer with back button
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // Photo Picker (zero broad storage permissions)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.attachImageUri(uri)
    }

    // Camera capture preview (low-RAM bitmap compressed to <=1024px)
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
            Toast.makeText(context, context.getString(R.string.error_camera_denied), Toast.LENGTH_SHORT).show()
        }
    }

    // Text file picker
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.attachTextFileUri(uri)
    }

    // Native Android speech-to-text (zero local LLM voice model)
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.appendVoiceText(spoken)
            }
        }
    }

    // Auto-dismiss transient status notices
    LaunchedEffect(uiState.statusNotice) {
        if (!uiState.statusNotice.isNullOrBlank()) {
            delay(2800)
            viewModel.clearStatusNotice()
        }
    }

    // Keep scrolled near latest message while streaming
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
                // Sleek top bar matching the requested dark-mode Gemini layout
                GeminiTopBar(
                    selectedModel = uiState.selectedModel,
                    showModelMenu = showModelMenu,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onToggleModelMenu = { showModelMenu = !showModelMenu },
                    onDismissModelMenu = { showModelMenu = false },
                    onSelectModel = { model ->
                        viewModel.selectModel(model)
                        showModelMenu = false
                    },
                    onNewChatClick = viewModel::startNewChat,
                    onSettingsClick = { showSettingsSheet = true }
                )

                // Optional subtle status pill notice (e.g., "Image compressed • Using Neon Vision")
                uiState.statusNotice?.let { notice ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = GeminiGlowBlue.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, GeminiPrimaryBlue.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.labelSmall,
                                color = GeminiSoftBlue,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Main content area: Empty home greeting OR scrollable chat thread
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val isHomeEmpty = messages.isEmpty() && uiState.streamingMessage == null
                    if (isHomeEmpty) {
                        HomeEmptyState(
                            suggestions = viewModel.homeSuggestions,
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
                            contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            itemsIndexed(
                                items = messages,
                                key = { _, msg -> msg.id }
                            ) { index, msg ->
                                if (msg.role == MessageRole.USER) {
                                    UserMessageBubble(message = msg)
                                } else {
                                    AssistantMessageItem(
                                        message = msg,
                                        isLatest = index == messages.lastIndex && uiState.streamingMessage == null,
                                        isSpeaking = uiState.speakingMessageId == msg.id,
                                        onCopy = { copyToClipboard(context, msg.text) },
                                        onShare = { IntentActions.shareText(context, msg.text) },
                                        onSpeakToggle = { viewModel.toggleSpeakMessage(msg) },
                                        onRegenerate = viewModel::regenerateLastResponse,
                                        onFollowUpClick = viewModel::sendFollowUp
                                    )
                                }
                            }

                            uiState.streamingMessage?.let { streaming ->
                                item(key = "streaming_active") {
                                    AssistantMessageItem(
                                        message = streaming,
                                        isLatest = false,
                                        isSpeaking = false,
                                        onCopy = {},
                                        onShare = {},
                                        onSpeakToggle = {},
                                        onRegenerate = {},
                                        onFollowUpClick = {}
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline error banner with Retry action
                uiState.inlineError?.let { errorText ->
                    InlineErrorBanner(
                        message = errorText,
                        canRetry = uiState.lastFailedPrompt != null,
                        onRetry = viewModel::retryLastMessage,
                        onDismiss = viewModel::clearInlineError,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                // Bottom dock: Chat/Task pill toggle + Ask Gemini pill input bar
                GeminiBottomDock(
                    mode = uiState.mode,
                    composerText = uiState.composerText,
                    attachments = uiState.attachments,
                    isGenerating = uiState.isGenerating,
                    onModeChange = viewModel::setMode,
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
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Gemini")
                        }
                        try {
                            speechLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.error_voice_unavailable),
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
            onDismiss = { showAttachmentSheet = false },
            onPickImage = {
                photoPickerLauncher.launch(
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
                filePickerLauncher.launch(arrayOf("text/*", "application/json", "application/xml"))
            }
        )
    }

    if (showSettingsSheet) {
        AppSettingsSheet(
            settings = settings,
            notesCount = notes.size,
            onDismiss = { showSettingsSheet = false },
            onSelectDefaultModel = viewModel::selectModel,
            onToggleSearchGrounding = viewModel::setSearchGrounding,
            onToggleStreaming = viewModel::setStreaming,
            onToggleFollowUps = viewModel::setFollowUps,
            onSelectPersona = viewModel::setPersonaPreset,
            onSaveCustomPrompt = viewModel::setCustomPrompt,
            onOpenNotes = { showNotesSheet = true },
            onClearHistoryClick = { showClearDialog = true }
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
    showModelMenu: Boolean,
    onMenuClick: () -> Unit,
    onToggleModelMenu: () -> Unit,
    onDismissModelMenu: () -> Unit,
    onSelectModel: (GeminiModelOption) -> Unit,
    onNewChatClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val previewAvatar = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_profile_avatar_1798102167233)
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Minimalist two-line hamburger menu (=)
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.testTag("top_menu_button")
        ) {
            TwoLineMenuIcon(tint = GeminiTextPrimary)
        }

        Spacer(modifier = Modifier.width(4.dp))

        // Center-Left: Gemini title + model selector dropdown right beside it
        Row(
            modifier = Modifier
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.brand_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                color = GeminiTextPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box {
                Surface(
                    onClick = onToggleModelMenu,
                    color = GeminiChipBg.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GeminiChipBorder),
                    modifier = Modifier.testTag("model_selector_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = selectedModel.shortName,
                            style = MaterialTheme.typography.labelMedium,
                            color = GeminiSoftBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_select_model),
                            tint = GeminiTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
        }

        // Right: New Chat / Edit icon + circular profile avatar for App Settings
        IconButton(
            onClick = onNewChatClick,
            modifier = Modifier.testTag("top_new_chat_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = stringResource(R.string.cd_new_chat),
                tint = GeminiTextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.testTag("top_settings_button")
        ) {
            AsyncImage(
                model = R.drawable.img_profile_avatar_1798102167233,
                placeholder = previewAvatar,
                error = previewAvatar,
                contentDescription = stringResource(R.string.cd_profile_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(31.dp)
                    .clip(CircleShape)
                    .border(1.dp, GeminiChipBorder, CircleShape)
            )
        }
    }
}

@Composable
private fun HomeEmptyState(
    suggestions: List<SuggestionChip>,
    onSuggestionClick: (SuggestionChip) -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember { timeBasedGreeting() }
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp),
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
        Spacer(modifier = Modifier.height(28.dp))

        // Subtle dark rounded pill quick-action suggestion chips
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            suggestions.take(3).forEachIndexed { idx, chip ->
                Surface(
                    onClick = { onSuggestionClick(chip) },
                    color = GeminiChipBg.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GeminiChipBorder),
                    modifier = Modifier.testTag("home_suggestion_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (chip.preferredMode == AppMode.TASK) Icons.Rounded.Bolt else Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = chip.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = GeminiTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Gemini response", text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}
