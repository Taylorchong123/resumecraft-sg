package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cover_letters")
data class CoverLetterEntity(
    @PrimaryKey val id: String,
    val resumeId: String?,
    val jobTitle: String,
    val companyName: String,
    val jobDescription: String,
    val companyInfo: String,
    val hiringManagerName: String,
    val additionalHighlights: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
)
