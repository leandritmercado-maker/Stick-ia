package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_words")
data class CustomWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val keyword: String,
    val reply: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sender: String,
    val text: String,
    val customReply: Boolean = false,
    val errorState: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val mediaType: String? = null,
    val mediaPath: String? = null
)

data class CustomWord(
    val id: String = "",
    val keyword: String = "",
    val reply: String = ""
)
