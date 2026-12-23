package com.example.data.model

import com.example.data.local.CoverLetterEntity
import java.util.UUID

data class CoverLetterDocument(
    val id: String = UUID.randomUUID().toString(),
    val resumeId: String? = null,
    val jobTitle: String = "",
    val companyName: String = "",
    val jobDescription: String = "",
    val companyInfo: String = "",
    val hiringManagerName: String = "",
    val additionalHighlights: String = "",
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class CoverLetterAction(val label: String) {
    GENERATE("Generate Cover Letter"),
    REGENERATE("Regenerate"),
    IMPROVE_TONE("Improve Tone"),
    MAKE_CONCISE("Make Concise"),
    IMPROVE_PERSONALISATION("Personalise")
}

fun CoverLetterEntity.toDocument(): CoverLetterDocument = CoverLetterDocument(
    id = id,
    resumeId = resumeId,
    jobTitle = jobTitle,
    companyName = companyName,
    jobDescription = jobDescription,
    companyInfo = companyInfo,
    hiringManagerName = hiringManagerName,
    additionalHighlights = additionalHighlights,
    content = content,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CoverLetterDocument.toEntity(): CoverLetterEntity = CoverLetterEntity(
    id = id,
    resumeId = resumeId,
    jobTitle = jobTitle.trim(),
    companyName = companyName.trim(),
    jobDescription = jobDescription.trim(),
    companyInfo = companyInfo.trim(),
    hiringManagerName = hiringManagerName.trim(),
    additionalHighlights = additionalHighlights.trim(),
    content = content.trim(),
    createdAt = createdAt,
    updatedAt = updatedAt
)
