package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessageRecord
import com.example.data.CustomWord
import com.example.data.FirestoreRepository
import com.example.data.GeminiChatRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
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
    private val repository: FirestoreRepository,
    private val currentUserId: String,
    private val strings: ChatUiStrings
) : ViewModel() {

    private val geminiChatRepository = GeminiChatRepository()
    private val toastIdGen = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm", Locale.forLanguageTag("es-ES"))

    private var generationJob: Job? = null
    private var toastDismissJob: Job? = null
    private var hasSeededWelcome = false

    val customWordsState: StateFlow<UiState<List<CustomWord>>> =
        repository.observeCustomWords(currentUserId)
            .map<List<CustomWord>, UiState<List<CustomWord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing custom words", rootError)
                emit(UiState.Error(rootError.message ?: strings.syncError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(currentUserId)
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
            .map<List<ChatMessageRecord>, UiState<List<ChatMessage>>> { records ->
                UiState.Success(
                    records.map { record ->
                        val senderEnum = MessageSender.entries.firstOrNull {
                            it.name == record.sender
                        } ?: MessageSender.BOT
                        val date = record.createdAt?.toDate() ?: Date()
                        ChatMessage(
                            id = record.id,
                            sender = senderEnum,
                            text = record.text,
                            timestamp = timeFormatter.format(date),
                            customReply = record.customReply,
                            errorState = record.errorState
                        )
                    }
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing messages", rootError)
                emit(UiState.Error(rootError.message ?: strings.syncError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _streamingMessage = MutableStateFlow<ChatMessage?>(null)
    val streamingMessage: StateFlow<ChatMessage?> = _streamingMessage.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isTypingIndicatorVisible = MutableStateFlow(false)
    val isTypingIndicatorVisible: StateFlow<Boolean> = _isTypingIndicatorVisible.asStateFlow()

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()

    private val _isCustomSheetOpen = MutableStateFlow(false)
    val isCustomSheetOpen: StateFlow<Boolean> = _isCustomSheetOpen.asStateFlow()

    private fun currentTime(): String = timeFormatter.format(Date())

    fun openCustomSheet() {
        _isCustomSheetOpen.value = true
    }

    fun closeCustomSheet() {
        _isCustomSheetOpen.value = false
    }

    fun saveCustomWord(keyword: String, reply: String): Boolean {
        val cleanKeyword = keyword.trim()
        val cleanReply = reply.trim()
        if (cleanKeyword.isEmpty() || cleanReply.isEmpty()) {
            showToast(strings.fillBothFields, ToastType.WARNING)
            return false
        }
        if (cleanKeyword.length > FirestoreRepository.MAX_KEYWORD_LEN) {
            showToast(strings.keywordTooLong, ToastType.WARNING)
            return false
        }
        if (cleanReply.length > FirestoreRepository.MAX_REPLY_LEN) {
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

    fun clearChat() {
        generationJob?.cancel()
        generationJob = null
        _isGenerating.value = false
        _isTypingIndicatorVisible.value = false
        _streamingMessage.value = null
        viewModelScope.launch {
            val result = repository.clearMessagesAndSeedWelcome(strings.welcomeMessage)
            result.fold(
                onSuccess = { showToast(strings.chatCleared, ToastType.REFRESH) },
                onFailure = { showToast(strings.syncError, ToastType.ERROR) }
            )
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGenerating.value) return

        val existingMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val historySnapshot: List<Content> = existingMessages
            .filterNot { it.errorState }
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
            // Persist user message to Firestore first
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

            // Priority 2: Gemini AI via Firebase AI Logic (stream locally, persist final message once)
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
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: strings.connectionError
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
