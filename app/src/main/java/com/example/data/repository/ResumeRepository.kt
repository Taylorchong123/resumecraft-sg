package com.example.data.repository

import com.example.data.local.ResumeDao
import com.example.data.local.ResumeEntity
import com.example.data.local.ResumeJsonCodec
import com.example.data.model.BackupPayload
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ResumeRepository(
    private val dao: ResumeDao,
    private val codec: ResumeJsonCodec
) {
    fun observeResumes(): Flow<List<ResumeDocument>> = dao.observeAll().map { entities ->
        entities.mapNotNull { entity -> codec.decodeResume(entity.payloadJson) }
    }

    fun observeResume(id: String): Flow<ResumeDocument?> = dao.observeById(id).map { entity ->
        entity?.let { codec.decodeResume(it.payloadJson) }
    }

    suspend fun getResume(id: String): ResumeDocument? =
        dao.getById(id)?.let { codec.decodeResume(it.payloadJson) }

    suspend fun createBlankResume(
        title: String,
        templateId: ResumeTemplateId
    ): ResumeDocument {
        val now = System.currentTimeMillis()
        val doc = ResumeDocument(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Untitled Resume" },
            templateId = templateId,
            createdAt = now,
            updatedAt = now
        )
        saveResume(doc)
        return doc
    }

    suspend fun createDemoResume(templateId: ResumeTemplateId): ResumeDocument {
        val demo = DemoResumeFactory.createSingaporeDemoResume(templateId)
        saveResume(demo)
        return demo
    }

    suspend fun saveResume(resume: ResumeDocument) {
        val updated = resume.copy(
            title = resume.title.trim().ifEmpty { "Untitled Resume" },
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(
            ResumeEntity(
                id = updated.id,
                title = updated.title,
                templateId = updated.templateId.name,
                isDemo = updated.isDemo,
                payloadJson = codec.encodeResume(updated),
                createdAt = updated.createdAt,
                updatedAt = updated.updatedAt
            )
        )
    }

    suspend fun duplicateResume(id: String): ResumeDocument? {
        val original = getResume(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            title = "${original.title} (Copy)",
            isDemo = original.isDemo,
            createdAt = now,
            updatedAt = now
        )
        saveResume(copy)
        return copy
    }

    suspend fun updateTemplate(id: String, templateId: ResumeTemplateId) {
        val existing = getResume(id) ?: return
        saveResume(existing.copy(templateId = templateId))
    }

    suspend fun deleteResume(id: String) {
        dao.deleteById(id)
    }

    suspend fun deleteAllResumes() {
        dao.deleteAll()
    }

    suspend fun exportBackupJson(): String {
        val all = dao.getAllOnce().mapNotNull { codec.decodeResume(it.payloadJson) }
        return codec.encodeBackup(
            BackupPayload(
                schemaVersion = 1,
                exportedAt = System.currentTimeMillis(),
                resumes = all
            )
        )
    }

    suspend fun importBackupJson(rawJson: String, replaceExisting: Boolean): Result<Int> {
        return runCatching {
            val payload = codec.decodeBackup(rawJson)
                ?: throw IllegalArgumentException("The selected file is not a valid ResumeCraft SG backup.")
            if (replaceExisting) {
                dao.deleteAll()
            }
            val now = System.currentTimeMillis()
            val entities = payload.resumes.mapIndexed { idx, resume ->
                val safeId = if (resume.id.isBlank()) UUID.randomUUID().toString() else resume.id
                val clean = resume.copy(
                    id = safeId,
                    updatedAt = if (resume.updatedAt > 0) resume.updatedAt else now - idx
                )
                ResumeEntity(
                    id = clean.id,
                    title = clean.title.ifBlank { "Imported Resume" },
                    templateId = clean.templateId.name,
                    isDemo = clean.isDemo,
                    payloadJson = codec.encodeResume(clean),
                    createdAt = if (clean.createdAt > 0) clean.createdAt else now,
                    updatedAt = clean.updatedAt
                )
            }
            dao.upsertAll(entities)
            entities.size
        }
    }
}
