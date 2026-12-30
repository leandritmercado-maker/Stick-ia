package com.example.ui

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MessageSender {
    USER,
    BOT
}

data class ChatMessage(
    val id: String,
    val sender: MessageSender,
    val text: String,
    val timestamp: String,
    val customReply: Boolean = false,
    val errorState: Boolean = false,
    val retryPrompt: String? = null
)

enum class ToastType {
    SUCCESS,
    WARNING,
    DELETE,
    REFRESH,
    ERROR
}

data class ToastMessage(
    val id: Long,
    val message: String,
    val type: ToastType
)

data class ChatUiStrings(
    val welcomeMessage: String,
    val wordSaved: String,
    val wordDeleted: String,
    val chatCleared: String,
    val fillBothFields: String,
    val keywordTooLong: String,
    val replyTooLong: String,
    val syncError: String,
    val emptyError: String,
    val timeoutError: String,
    val connectionError: String
)
