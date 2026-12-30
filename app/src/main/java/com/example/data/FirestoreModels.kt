package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CustomWord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val keyword: String = "",
    val reply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "BOT",
    val text: String = "",
    val customReply: Boolean = false,
    val errorState: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)
