package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AppDatabase
import com.example.data.LocalChatRepository
import com.example.data.VeoPreferences
import com.example.ui.components.AppCheckSetupDialog
import com.example.ui.components.BotMessageBubble
import com.example.ui.components.CrossedPencilScrewdriverIcon
import com.example.ui.components.CustomWordsSheet
import com.example.ui.components.EstickLogoBadge
import com.example.ui.components.MediaLoadingBubble
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.components.UserMessageBubble
import com.example.ui.components.VeoKeyDialog
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Rose400
import com.example.ui.theme.Sky400
import com.example.ui.theme.Sky500
import com.example.ui.theme.Sky500Border
import com.example.ui.theme.Sky500Tint
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900Glass
import com.example.ui.theme.Slate950

@Composable
fun ChatScreen() {
    val viewModel: ChatViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = AppDatabase.getInstance(app)
                val veoPrefs = VeoPreferences(app)
                val strings = ChatUiStrings(
                    welcomeMessage = app.getString(R.string.welcome_message),
                    wordSaved = app.getString(R.string.toast_word_saved),
                    wordDeleted = app.getString(R.string.toast_word_deleted),
                    chatCleared = app.getString(R.string.toast_chat_cleared),
                    fillBothFields = app.getString(R.string.toast_fill_both_fields),
                    keywordTooLong = app.getString(R.string.toast_keyword_too_long),
                    replyTooLong = app.getString(R.string.toast_reply_too_long),
                    syncError = app.getString(R.string.toast_sync_error),
                    emptyError = app.getString(R.string.toast_empty_error),
                    timeoutError = app.getString(R.string.toast_timeout_error),
                    connectionError = app.getString(R.string.toast_connection_error),
                    imageGenerating = app.getString(R.string.image_generating_status),
                    imageSuccess = app.getString(R.string.image_success_caption),
                    imageEmptyError = app.getString(R.string.image_empty_error),
                    imageTimeoutError = app.getString(R.string.image_timeout_error),
                    videoMissingKey = app.getString(R.string.video_missing_key),
                    videoSuccess = app.getString(R.string.video_success_caption),
                    veoKeySaved = app.getString(R.string.toast_veo_key_saved),
                    veoKeyDeleted = app.getString(R.string.toast_veo_key_deleted),
                    mediaSavedGallery = app.getString(R.string.toast_media_saved),
                    mediaSaveError = app.getString(R.string.toast_media_save_error),
                    appCheckTokenCopied = app.getString(R.string.toast_appcheck_copied),
                    appCheckTokenActivated = app.getString(R.string.toast_appcheck_activated)
                )
                ChatViewModel(
                    appContext = app.applicationContext,
                    repository = LocalChatRepository(db),
                    veoPrefs = veoPrefs,
                    strings = strings
                )
            }
        }
    )

    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val customWordsState by viewModel.customWordsState.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val streamingMessage by viewModel.streamingMessage.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val isTypingVisible by viewModel.isTypingIndicatorVisible.collectAsStateWithLifecycle()
    val mediaLoadingStatus by viewModel.mediaLoadingStatus.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val isCustomSheetOpen by viewModel.isCustomSheetOpen.collectAsStateWithLifecycle()
    val isVeoKeyDialogOpen by viewModel.isVeoKeyDialogOpen.collectAsStateWithLifecycle()
    val hasVeoKey by viewModel.hasVeoKey.collectAsStateWithLifecycle()
    val maskedVeoKey by viewModel.maskedVeoKey.collectAsStateWithLifecycle()
    val veoAspectRatio by viewModel.veoAspectRatio.collectAsStateWithLifecycle()
    val veoUseFastModel by viewModel.veoUseFastModel.collectAsStateWithLifecycle()
    val isAppCheckDialogOpen by viewModel.isAppCheckDialogOpen.collectAsStateWithLifecycle()
    val localDebugToken by viewModel.localDebugToken.collectAsStateWithLifecycle()
    val isLocalDebugTokenActive by viewModel.isLocalDebugTokenActive.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val customWords = (customWordsState as? UiState.Success)?.data.orEmpty()
    val persistedMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val displayMessages = if (streamingMessage != null) {
        persistedMessages + streamingMessage!!
    } else {
        persistedMessages
    }

    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickSuggestions = listOf(
        stringResource(R.string.quick_who_created),
        stringResource(R.string.quick_black_hole),
        stringResource(R.string.quick_game_idea),
        stringResource(R.string.quick_joke)
    )

    val lastTextLength = displayMessages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(displayMessages.size, lastTextLength, isTypingVisible, mediaLoadingStatus) {
        val extra = if (isTypingVisible || mediaLoadingStatus != null) 1 else 0
        val totalItems = displayMessages.size + extra
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val placeholderText = when (selectedMode) {
        ChatMode.CHAT -> stringResource(R.string.input_placeholder)
        ChatMode.IMAGE -> stringResource(R.string.input_placeholder_image)
        ChatMode.VIDEO -> stringResource(R.string.input_placeholder_video)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Glass Header
            Surface(
                color = Slate900Glass,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            EstickLogoBadge()
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Emerald400)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.subtitle_creator),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Sky500Tint)
                                    .border(1.dp, Sky500Border, RoundedCornerShape(12.dp))
                                    .clickable(onClick = viewModel::openCustomSheet)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("custom_words_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CrossedPencilScrewdriverIcon(tint = Sky400, size = 19.dp)
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Sky500)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = customWords.size.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Slate950
                                            ),
                                            modifier = Modifier.testTag("custom_words_badge")
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = viewModel::clearChat,
                                modifier = Modifier.testTag("clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_clear_chat),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = Slate800.copy(alpha = 0.85f))
                }
            }

            // Messages Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                when (val state = messagesState) {
                    is UiState.Loading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Sky400,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = stringResource(R.string.cloud_loading_messages),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UiState.Error -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = Rose400,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_messages_list"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = displayMessages,
                                key = { it.id.ifBlank { "${it.timestamp}_${it.hashCode()}" } }
                            ) { msg ->
                                if (msg.sender == MessageSender.USER) {
                                    UserMessageBubble(
                                        message = msg,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        )
                                    )
                                } else {
                                    BotMessageBubble(
                                        message = msg,
                                        onSaveMedia = viewModel::saveMediaToGallery,
                                        onConfigureAppCheck = viewModel::openAppCheckDialog,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        )
                                    )
                                }
                            }

                            if (isTypingVisible) {
                                item(key = "typing_indicator") {
                                    TypingIndicatorBubble()
                                }
                            }

                            val loadingStatus = mediaLoadingStatus
                            if (loadingStatus != null) {
                                item(key = "media_loading_indicator") {
                                    MediaLoadingBubble(statusText = loadingStatus)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Mode Chips + Composer
            Surface(
                color = Slate900Glass,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = Slate800.copy(alpha = 0.85f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .align(Alignment.CenterHorizontally)
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "mode_chat") {
                                ModeChip(
                                    label = stringResource(R.string.mode_chat),
                                    icon = Icons.Rounded.AutoAwesome,
                                    selected = selectedMode == ChatMode.CHAT,
                                    onClick = { viewModel.selectMode(ChatMode.CHAT) },
                                    testTag = "mode_chat_chip"
                                )
                            }
                            item(key = "mode_image") {
                                ModeChip(
                                    label = stringResource(R.string.mode_image),
                                    icon = Icons.Rounded.Image,
                                    selected = selectedMode == ChatMode.IMAGE,
                                    onClick = { viewModel.selectMode(ChatMode.IMAGE) },
                                    testTag = "mode_image_chip"
                                )
                            }
                            item(key = "mode_video") {
                                ModeChip(
                                    label = stringResource(R.string.mode_video),
                                    icon = Icons.Rounded.Videocam,
                                    selected = selectedMode == ChatMode.VIDEO,
                                    onClick = { viewModel.selectMode(ChatMode.VIDEO) },
                                    testTag = "mode_video_chip"
                                )
                            }

                            if (selectedMode == ChatMode.VIDEO) {
                                item(key = "veo_key_chip") {
                                    Surface(
                                        onClick = viewModel::openVeoKeyDialog,
                                        shape = CircleShape,
                                        color = if (hasVeoKey) Emerald400.copy(alpha = 0.14f) else Sky500Tint,
                                        border = BorderStroke(
                                            1.dp,
                                            if (hasVeoKey) Emerald400.copy(alpha = 0.45f) else Sky500Border
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("veo_key_settings_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Key,
                                                contentDescription = null,
                                                tint = if (hasVeoKey) Emerald400 else Sky400,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (hasVeoKey) {
                                                    stringResource(R.string.veo_key_active_button)
                                                } else {
                                                    stringResource(R.string.veo_key_button)
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (hasVeoKey) Emerald400 else Sky400,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            } else if (selectedMode == ChatMode.CHAT) {
                                items(quickSuggestions) { suggestion ->
                                    Surface(
                                        onClick = {
                                            if (!isGenerating) {
                                                viewModel.sendMessage(suggestion)
                                            }
                                        },
                                        enabled = !isGenerating,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                                        border = BorderStroke(1.dp, Slate700.copy(alpha = 0.8f)),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        text = placeholderText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (!isGenerating && inputText.isNotBlank()) {
                                            val toSend = inputText
                                            inputText = ""
                                            viewModel.submitInput(toSend)
                                        }
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Sky500,
                                    unfocusedBorderColor = Slate700,
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    cursorColor = Sky400
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input")
                            )

                            val sendEnabled = !isGenerating && inputText.isNotBlank()
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .shadow(
                                        elevation = if (sendEnabled) 8.dp else 0.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        ambientColor = Sky500,
                                        spotColor = Sky500
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Sky500)
                                    .alpha(if (sendEnabled) 1f else 0.5f)
                                    .clickable(enabled = sendEnabled) {
                                        val toSend = inputText
                                        inputText = ""
                                        viewModel.submitInput(toSend)
                                    }
                                    .testTag("send_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.action_send),
                                    tint = Slate950,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Floating Toast Pill
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        ) {
            toast?.let { currentToast ->
                val (icon, iconTint) = when (currentToast.type) {
                    ToastType.SUCCESS -> Icons.Rounded.CheckCircle to Emerald400
                    ToastType.WARNING -> Icons.Rounded.WarningAmber to Sky400
                    ToastType.DELETE -> Icons.Rounded.Delete to Rose400
                    ToastType.REFRESH -> Icons.Rounded.Refresh to Sky400
                    ToastType.ERROR -> Icons.Rounded.ErrorOutline to Rose400
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, Slate700),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = currentToast.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (isCustomSheetOpen) {
            CustomWordsSheet(
                customWords = customWords,
                onDismiss = viewModel::closeCustomSheet,
                onSaveWord = viewModel::saveCustomWord,
                onDeleteWord = viewModel::deleteCustomWord
            )
        }

        if (isVeoKeyDialogOpen) {
            VeoKeyDialog(
                hasSavedKey = hasVeoKey,
                maskedKey = maskedVeoKey,
                aspectRatio = veoAspectRatio,
                useFastModel = veoUseFastModel,
                onSelectAspectRatio = viewModel::selectVeoAspectRatio,
                onSelectFastModel = viewModel::selectVeoFastModel,
                onSaveKey = viewModel::saveVeoApiKey,
                onClearKey = viewModel::clearVeoApiKey,
                onDismiss = viewModel::closeVeoKeyDialog
            )
        }

        if (isAppCheckDialogOpen) {
            AppCheckSetupDialog(
                debugToken = localDebugToken,
                isEnabled = isLocalDebugTokenActive,
                onCopyToken = { token ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", token))
                    viewModel.notifyTokenCopied()
                },
                onEnableToken = viewModel::activateLocalDebugToken,
                onDisableToken = viewModel::deactivateLocalDebugToken,
                onDismiss = viewModel::closeAppCheckDialog
            )
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) Sky500 else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) Sky500 else Slate700.copy(alpha = 0.8f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Slate950 else Sky400,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) Slate950 else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
