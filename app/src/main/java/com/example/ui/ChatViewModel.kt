package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessageEntity
import com.example.data.CustomWord
import com.example.data.GeminiChatRepository
import com.example.data.ImageGenRepository
import com.example.data.LocalChatRepository
import com.example.data.MediaStorageHelper
import com.example.data.VeoPreferences
import com.example.data.VeoVideoRepository
import com.example.disableLocalDebugToken
import com.example.getAppCheckDiagnosticReason
import com.example.getOrCreateLocalDebugToken
import com.example.isLocalDebugTokenEnabled
import com.example.saveAndEnableLocalDebugToken
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "ChatViewModel"
private const val STOP_TIMEOUT_MILLIS = 5_000L

class ChatViewModel(
    private val appContext: Context,
    private val repository: LocalChatRepository,
    private val veoPrefs: VeoPreferences,
    private val strings: ChatUiStrings
) : ViewModel() {

    private val geminiChatRepository = GeminiChatRepository()
    private val imageGenRepository = ImageGenRepository()
    private val veoVideoRepository = VeoVideoRepository()
    private val toastIdGen = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm", Locale.forLanguageTag("es-ES"))

    private var generationJob: Job? = null
    private var toastDismissJob: Job? = null
    private var hasSeededWelcome = false

    val customWordsState: StateFlow<UiState<List<CustomWord>>> =
        repository.observeCustomWords()
            .map<List<CustomWord>, UiState<List<CustomWord>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local custom words", error)
                emit(UiState.Error(error.message ?: strings.syncError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages()
            .onEach { records ->
                if (records.isEmpty() && !hasSeededWelcome) {
                    hasSeededWelcome = true
                    viewModelScope.launch {
                        repository.addMessage(
                            sender = MessageSender.BOT.name,
                            text = strings.welcomeMessage,
                            customReply = false,
                            errorState = false
                        )
                    }
                } else if (records.isNotEmpty()) {
                    hasSeededWelcome = true
                }
            }
            .map<List<ChatMessageEntity>, UiState<List<ChatMessage>>> { records ->
                UiState.Success(
                    records.map { record ->
                        val senderEnum = MessageSender.entries.firstOrNull {
                            it.name == record.sender
                        } ?: MessageSender.BOT
                        val isAppCheckErr = record.errorState &&
                            record.text.contains("app check", ignoreCase = true)
                        ChatMessage(
                            id = record.id.toString(),
                            sender = senderEnum,
                            text = record.text,
                            timestamp = timeFormatter.format(Date(record.createdAtMillis)),
                            customReply = record.customReply,
                            errorState = record.errorState,
                            appCheckError = isAppCheckErr,
                            mediaType = record.mediaType,
                            mediaPath = record.mediaPath
                        )
                    }
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local messages", error)
                emit(UiState.Error(error.message ?: strings.syncError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _selectedMode = MutableStateFlow(ChatMode.CHAT)
    val selectedMode: StateFlow<ChatMode> = _selectedMode.asStateFlow()

    private val _streamingMessage = MutableStateFlow<ChatMessage?>(null)
    val streamingMessage: StateFlow<ChatMessage?> = _streamingMessage.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isTypingIndicatorVisible = MutableStateFlow(false)
    val isTypingIndicatorVisible: StateFlow<Boolean> = _isTypingIndicatorVisible.asStateFlow()

    private val _mediaLoadingStatus = MutableStateFlow<String?>(null)
    val mediaLoadingStatus: StateFlow<String?> = _mediaLoadingStatus.asStateFlow()

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()

    private val _isCustomSheetOpen = MutableStateFlow(false)
    val isCustomSheetOpen: StateFlow<Boolean> = _isCustomSheetOpen.asStateFlow()

    private val _isVeoKeyDialogOpen = MutableStateFlow(false)
    val isVeoKeyDialogOpen: StateFlow<Boolean> = _isVeoKeyDialogOpen.asStateFlow()

    private val _hasVeoKey = MutableStateFlow(veoPrefs.getApiKey().isNotEmpty())
    val hasVeoKey: StateFlow<Boolean> = _hasVeoKey.asStateFlow()

    private val _maskedVeoKey = MutableStateFlow(maskApiKey(veoPrefs.getApiKey()))
    val maskedVeoKey: StateFlow<String> = _maskedVeoKey.asStateFlow()

    private val _veoAspectRatio = MutableStateFlow(veoPrefs.getAspectRatio())
    val veoAspectRatio: StateFlow<String> = _veoAspectRatio.asStateFlow()

    private val _veoUseFastModel = MutableStateFlow(veoPrefs.useFastModel())
    val veoUseFastModel: StateFlow<Boolean> = _veoUseFastModel.asStateFlow()

    private val _isAppCheckDialogOpen = MutableStateFlow(false)
    val isAppCheckDialogOpen: StateFlow<Boolean> = _isAppCheckDialogOpen.asStateFlow()

    private val _localDebugToken = MutableStateFlow(getOrCreateLocalDebugToken(appContext))
    val localDebugToken: StateFlow<String> = _localDebugToken.asStateFlow()

    private val _isLocalDebugTokenActive = MutableStateFlow(isLocalDebugTokenEnabled(appContext))
    val isLocalDebugTokenActive: StateFlow<Boolean> = _isLocalDebugTokenActive.asStateFlow()

    private fun currentTime(): String = timeFormatter.format(Date())

    private fun maskApiKey(key: String): String {
        if (key.length <= 8) return "••••••••"
        return "${key.take(4)}••••••••${key.takeLast(4)}"
    }

    fun selectMode(mode: ChatMode) {
        _selectedMode.value = mode
    }

    fun openCustomSheet() {
        _isCustomSheetOpen.value = true
    }

    fun closeCustomSheet() {
        _isCustomSheetOpen.value = false
    }

    fun openVeoKeyDialog() {
        _isVeoKeyDialogOpen.value = true
    }

    fun closeVeoKeyDialog() {
        _isVeoKeyDialogOpen.value = false
    }

    fun openAppCheckDialog() {
        _localDebugToken.value = getOrCreateLocalDebugToken(appContext)
        _isLocalDebugTokenActive.value = isLocalDebugTokenEnabled(appContext)
        _isAppCheckDialogOpen.value = true
    }

    fun closeAppCheckDialog() {
        _isAppCheckDialogOpen.value = false
    }

    fun activateLocalDebugToken(token: String) {
        saveAndEnableLocalDebugToken(appContext, token)
        _isLocalDebugTokenActive.value = true
        showToast(strings.appCheckTokenActivated, ToastType.SUCCESS)
    }

    fun deactivateLocalDebugToken() {
        disableLocalDebugToken(appContext)
        _isLocalDebugTokenActive.value = false
    }

    fun notifyTokenCopied() {
        showToast(strings.appCheckTokenCopied, ToastType.SUCCESS)
    }

    fun saveVeoApiKey(key: String) {
        veoPrefs.setApiKey(key)
        val stored = veoPrefs.getApiKey()
        _hasVeoKey.value = stored.isNotEmpty()
        _maskedVeoKey.value = maskApiKey(stored)
        showToast(strings.veoKeySaved, ToastType.SUCCESS)
    }

    fun clearVeoApiKey() {
        veoPrefs.clearApiKey()
        _hasVeoKey.value = false
        _maskedVeoKey.value = ""
        showToast(strings.veoKeyDeleted, ToastType.DELETE)
    }

    fun selectVeoAspectRatio(ratio: String) {
        veoPrefs.setAspectRatio(ratio)
        _veoAspectRatio.value = ratio
    }

    fun selectVeoFastModel(fast: Boolean) {
        veoPrefs.setUseFastModel(fast)
        _veoUseFastModel.value = fast
    }

    fun saveCustomWord(keyword: String, reply: String): Boolean {
        val cleanKeyword = keyword.trim()
        val cleanReply = reply.trim()
        if (cleanKeyword.isEmpty() || cleanReply.isEmpty()) {
            showToast(strings.fillBothFields, ToastType.WARNING)
            return false
        }
        if (cleanKeyword.length > LocalChatRepository.MAX_KEYWORD_LEN) {
            showToast(strings.keywordTooLong, ToastType.WARNING)
            return false
        }
        if (cleanReply.length > LocalChatRepository.MAX_REPLY_LEN) {
            showToast(strings.replyTooLong, ToastType.WARNING)
            return false
        }
        viewModelScope.launch {
            val result = repository.addCustomWord(cleanKeyword, cleanReply)
            result.fold(
                onSuccess = { showToast(strings.wordSaved, ToastType.SUCCESS) },
                onFailure = { showToast(strings.syncError, ToastType.ERROR) }
            )
        }
        return true
    }

    fun deleteCustomWord(wordId: String) {
        viewModelScope.launch {
            val result = repository.deleteCustomWord(wordId)
            result.fold(
                onSuccess = { showToast(strings.wordDeleted, ToastType.DELETE) },
                onFailure = { showToast(strings.syncError, ToastType.ERROR) }
            )
        }
    }

    fun saveMediaToGallery(message: ChatMessage) {
        val path = message.mediaPath ?: return
        val isVideo = message.mediaType == MEDIA_TYPE_VIDEO
        viewModelScope.launch {
            val result = MediaStorageHelper.saveMediaToGallery(appContext, path, isVideo)
            result.fold(
                onSuccess = { showToast(strings.mediaSavedGallery, ToastType.SUCCESS) },
                onFailure = { e ->
                    Log.e(TAG, "Failed to save media to gallery", e)
                    showToast(strings.mediaSaveError, ToastType.ERROR)
                }
            )
        }
    }

    fun clearChat() {
        generationJob?.cancel()
        generationJob = null
        _isGenerating.value = false
        _isTypingIndicatorVisible.value = false
        _mediaLoadingStatus.value = null
        _streamingMessage.value = null
        viewModelScope.launch {
            val result = repository.clearMessagesAndSeedWelcome(strings.welcomeMessage)
            result.fold(
                onSuccess = { showToast(strings.chatCleared, ToastType.REFRESH) },
                onFailure = { showToast(strings.syncError, ToastType.ERROR) }
            )
        }
    }

    fun submitInput(rawText: String) {
        when (_selectedMode.value) {
            ChatMode.CHAT -> sendMessage(rawText)
            ChatMode.IMAGE -> generateImage(rawText)
            ChatMode.VIDEO -> generateVideo(rawText)
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGenerating.value) return

        val existingMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val historySnapshot: List<Content> = existingMessages
            .filterNot { it.errorState || it.mediaPath != null }
            .takeLast(24)
            .map { msg ->
                val role = if (msg.sender == MessageSender.USER) "user" else "model"
                content(role) { text(msg.text) }
            }

        val wordsSnapshot = (customWordsState.value as? UiState.Success)?.data.orEmpty()
        val customMatch = repository.findCustomMatch(text, wordsSnapshot)

        _isGenerating.value = true
        _isTypingIndicatorVisible.value = true

        generationJob = viewModelScope.launch {
            repository.addMessage(
                sender = MessageSender.USER.name,
                text = text,
                customReply = false,
                errorState = false
            )

            // Priority 1: Custom word reply
            if (customMatch != null) {
                delay(180)
                _isTypingIndicatorVisible.value = false
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = customMatch.reply,
                    customReply = true,
                    errorState = false
                )
                _isGenerating.value = false
                return@launch
            }

            // Priority 2: Gemini AI via Firebase AI Logic
            try {
                val finalReply = geminiChatRepository.streamReply(
                    history = historySnapshot,
                    userMessage = text,
                    onChunk = { accumulated ->
                        if (accumulated.isNotEmpty()) {
                            _isTypingIndicatorVisible.value = false
                            _streamingMessage.value = ChatMessage(
                                id = "streaming_temp",
                                sender = MessageSender.BOT,
                                text = accumulated,
                                timestamp = currentTime()
                            )
                        }
                    }
                )

                _isTypingIndicatorVisible.value = false
                _streamingMessage.value = null

                if (finalReply.isNotBlank()) {
                    repository.addMessage(
                        sender = MessageSender.BOT.name,
                        text = finalReply,
                        customReply = false,
                        errorState = false
                    )
                } else {
                    repository.addMessage(
                        sender = MessageSender.BOT.name,
                        text = strings.emptyError,
                        customReply = false,
                        errorState = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini streaming timed out", e)
                _isTypingIndicatorVisible.value = false
                _streamingMessage.value = null
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = strings.timeoutError,
                    customReply = false,
                    errorState = true
                )
            } catch (e: CancellationException) {
                _streamingMessage.value = null
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini streaming failed", e)
                _isTypingIndicatorVisible.value = false
                _streamingMessage.value = null
                val base = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: strings.connectionError
                val detail = if (base.contains("app check", ignoreCase = true)) {
                    val diag = getAppCheckDiagnosticReason()
                    if (!diag.isNullOrBlank()) "$base\n($diag)" else base
                } else {
                    base
                }
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = detail,
                    customReply = false,
                    errorState = true
                )
            } finally {
                _isGenerating.value = false
                _isTypingIndicatorVisible.value = false
            }
        }
    }

    fun generateImage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isGenerating.value) return

        _isGenerating.value = true
        _mediaLoadingStatus.value = strings.imageGenerating

        generationJob = viewModelScope.launch {
            repository.addMessage(
                sender = MessageSender.USER.name,
                text = "🎨 $prompt",
                customReply = false,
                errorState = false
            )
            try {
                val bitmap = imageGenRepository.generateImage(prompt)
                if (bitmap != null) {
                    val file = MediaStorageHelper.saveBitmapToAppStorage(appContext, bitmap)
                    repository.addMessage(
                        sender = MessageSender.BOT.name,
                        text = strings.imageSuccess,
                        customReply = false,
                        errorState = false,
                        mediaType = MEDIA_TYPE_IMAGE,
                        mediaPath = file.absolutePath
                    )
                } else {
                    repository.addMessage(
                        sender = MessageSender.BOT.name,
                        text = strings.imageEmptyError,
                        customReply = false,
                        errorState = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = strings.imageTimeoutError,
                    customReply = false,
                    errorState = true
                )
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "Image generation quota exceeded", e)
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = e.localizedMessage ?: "Límite de cuota excedido (verifica tu plan Blaze en Firebase).",
                    customReply = false,
                    errorState = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                val base = e.localizedMessage?.takeIf { it.isNotBlank() } ?: strings.connectionError
                val detail = if (base.contains("app check", ignoreCase = true)) {
                    val diag = getAppCheckDiagnosticReason()
                    if (!diag.isNullOrBlank()) "$base\n($diag)" else base
                } else {
                    base
                }
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = detail,
                    customReply = false,
                    errorState = true
                )
            } finally {
                _mediaLoadingStatus.value = null
                _isGenerating.value = false
            }
        }
    }

    fun generateVideo(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isGenerating.value) return

        val apiKey = veoPrefs.getApiKey()
        if (apiKey.isBlank()) {
            showToast(strings.videoMissingKey, ToastType.WARNING)
            _isVeoKeyDialogOpen.value = true
            return
        }

        _isGenerating.value = true
        _mediaLoadingStatus.value = "Enviando solicitud a Veo 3.1…"

        generationJob = viewModelScope.launch {
            repository.addMessage(
                sender = MessageSender.USER.name,
                text = "🎬 $prompt",
                customReply = false,
                errorState = false
            )
            val outputFile = MediaStorageHelper.createVideoOutputFile(appContext)
            try {
                veoVideoRepository.generateVideoToFile(
                    apiKey = apiKey,
                    prompt = prompt,
                    aspectRatio = _veoAspectRatio.value,
                    useFastModel = _veoUseFastModel.value,
                    outputFile = outputFile,
                    onStatus = { status -> _mediaLoadingStatus.value = status }
                )
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = strings.videoSuccess,
                    customReply = false,
                    errorState = false,
                    mediaType = MEDIA_TYPE_VIDEO,
                    mediaPath = outputFile.absolutePath
                )
            } catch (e: CancellationException) {
                outputFile.delete()
                throw e
            } catch (e: Exception) {
                outputFile.delete()
                Log.e(TAG, "Veo video generation failed", e)
                repository.addMessage(
                    sender = MessageSender.BOT.name,
                    text = e.localizedMessage?.takeIf { it.isNotBlank() } ?: strings.connectionError,
                    customReply = false,
                    errorState = true
                )
            } finally {
                _mediaLoadingStatus.value = null
                _isGenerating.value = false
            }
        }
    }

    private fun showToast(message: String, type: ToastType) {
        toastDismissJob?.cancel()
        val id = toastIdGen.getAndIncrement()
        _toast.value = ToastMessage(id = id, message = message, type = type)
        toastDismissJob = viewModelScope.launch {
            delay(2_200L)
            if (_toast.value?.id == id) {
                _toast.value = null
            }
        }
    }
}
