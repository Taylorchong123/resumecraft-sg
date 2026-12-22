package com.example.data.local

import com.example.data.model.BackupPayload
import com.example.data.model.ResumeDocument
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class ResumeJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val resumeAdapter = moshi.adapter(ResumeDocument::class.java)
    private val backupAdapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    fun encodeResume(resume: ResumeDocument): String = resumeAdapter.toJson(resume)

    fun decodeResume(json: String): ResumeDocument? = runCatching {
        resumeAdapter.fromJson(json)
    }.getOrNull()

    fun encodeBackup(payload: BackupPayload): String = backupAdapter.toJson(payload)

    fun decodeBackup(json: String): BackupPayload? = runCatching {
        backupAdapter.fromJson(json)
    }.getOrNull()
}
