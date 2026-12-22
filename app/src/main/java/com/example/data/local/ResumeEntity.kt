package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "resumes")
data class ResumeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val templateId: String,
    val isDemo: Boolean,
    val payloadJson: String,
    val createdAt: Long,
    val updatedAt: Long
)
