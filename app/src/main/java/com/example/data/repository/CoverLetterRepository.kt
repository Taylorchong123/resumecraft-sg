package com.example.data.repository

import com.example.data.local.CoverLetterDao
import com.example.data.model.CoverLetterDocument
import com.example.data.model.toDocument
import com.example.data.model.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CoverLetterRepository(private val dao: CoverLetterDao) {

    fun observeAll(): Flow<List<CoverLetterDocument>> = dao.observeAll().map { list ->
        list.map { it.toDocument() }
    }

    fun observeByResumeId(resumeId: String): Flow<List<CoverLetterDocument>> =
        dao.observeByResumeId(resumeId).map { list -> list.map { it.toDocument() } }

    suspend fun getCoverLetter(id: String): CoverLetterDocument? = dao.getById(id)?.toDocument()

    suspend fun saveCoverLetter(doc: CoverLetterDocument): CoverLetterDocument {
        val now = System.currentTimeMillis()
        val updated = doc.copy(
            jobTitle = doc.jobTitle.trim().ifBlank { "Untitled Application" },
            companyName = doc.companyName.trim().ifBlank { "Company" },
            createdAt = if (doc.createdAt > 0L) doc.createdAt else now,
            updatedAt = now
        )
        dao.upsert(updated.toEntity())
        return updated
    }

    suspend fun deleteCoverLetter(id: String) {
        dao.deleteById(id)
    }
}
