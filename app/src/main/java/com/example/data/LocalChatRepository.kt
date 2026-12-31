package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.Normalizer

class LocalChatRepository(private val database: AppDatabase) {

    private val customWordDao = database.customWordDao()
    private val chatMessageDao = database.chatMessageDao()

    fun observeCustomWords(): Flow<List<CustomWord>> =
        customWordDao.observeAll().map { entities ->
            entities.map { entity ->
                CustomWord(
                    id = entity.id.toString(),
                    keyword = entity.keyword,
                    reply = entity.reply
                )
            }
        }

    fun observeMessages(): Flow<List<ChatMessageEntity>> =
        chatMessageDao.observeAll()

    suspend fun addCustomWord(keyword: String, reply: String): Result<Unit> = runCatching {
        val cleanKeyword = keyword.trim()
        val cleanReply = reply.trim()
        require(cleanKeyword.isNotEmpty() && cleanKeyword.length <= MAX_KEYWORD_LEN)
        require(cleanReply.isNotEmpty() && cleanReply.length <= MAX_REPLY_LEN)
        customWordDao.insert(
            CustomWordEntity(
                keyword = cleanKeyword,
                reply = cleanReply
            )
        )
    }

    suspend fun deleteCustomWord(wordId: String): Result<Unit> = runCatching {
        val id = wordId.toLongOrNull() ?: return@runCatching
        customWordDao.deleteById(id)
    }

    suspend fun addMessage(
        sender: String,
        text: String,
        customReply: Boolean,
        errorState: Boolean,
        mediaType: String? = null,
        mediaPath: String? = null
    ): Result<Unit> = runCatching {
        chatMessageDao.insert(
            ChatMessageEntity(
                sender = sender,
                text = text,
                customReply = customReply,
                errorState = errorState,
                mediaType = mediaType,
                mediaPath = mediaPath
            )
        )
    }

    suspend fun clearMessagesAndSeedWelcome(welcomeText: String): Result<Unit> = runCatching {
        database.withTransaction {
            chatMessageDao.clearAll()
            chatMessageDao.insert(
                ChatMessageEntity(
                    sender = "BOT",
                    text = welcomeText,
                    customReply = false,
                    errorState = false
                )
            )
        }
    }

    /** Accent-insensitive exact-then-partial match against saved custom words. */
    fun findCustomMatch(userText: String, words: List<CustomWord>): CustomWord? {
        val normalizedInput = normalize(userText)
        if (normalizedInput.isEmpty() || words.isEmpty()) return null

        val exactMatch = words.firstOrNull { normalize(it.keyword) == normalizedInput }
        if (exactMatch != null) return exactMatch

        return words.firstOrNull { word ->
            val key = normalize(word.keyword)
            key.isNotEmpty() && normalizedInput.contains(key)
        }
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
    }

    companion object {
        const val MAX_KEYWORD_LEN = 160
        const val MAX_REPLY_LEN = 2000
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    }
}
