package com.example.app

import android.content.Context
import com.example.ai.AiResumeService
import com.example.ai.FirebaseAiResumeService
import com.example.data.local.AppDatabase
import com.example.data.local.ResumeJsonCodec
import com.example.data.local.SettingsDataStore
import com.example.data.repository.CoverLetterRepository
import com.example.data.repository.ResumeRepository

class ResumeAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val jsonCodec: ResumeJsonCodec = ResumeJsonCodec()
    val resumeRepository: ResumeRepository = ResumeRepository(database.resumeDao(), jsonCodec)
    val coverLetterRepository: CoverLetterRepository = CoverLetterRepository(database.coverLetterDao())
    val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext)
    val aiResumeService: AiResumeService = FirebaseAiResumeService(appContext)
}
