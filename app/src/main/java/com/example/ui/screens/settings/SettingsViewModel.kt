package com.example.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiResumeService
import com.example.data.local.AppPreferences
import com.example.data.local.SettingsDataStore
import com.example.data.model.DateFormatPreference
import com.example.data.model.ResumeTemplateId
import com.example.data.model.ThemeMode
import com.example.data.repository.ResumeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val resumeCount: Int = 0,
    val isFirebaseConnected: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val repository: ResumeRepository,
    private val settingsDataStore: SettingsDataStore,
    private val aiService: AiResumeService
) : ViewModel() {

    private val status = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsDataStore.preferencesFlow,
        repository.observeResumes(),
        status,
        error
    ) { prefs, resumes, msg, err ->
        SettingsUiState(
            preferences = prefs,
            resumeCount = resumes.size,
            isFirebaseConnected = aiService.isFirebaseConfigured,
            statusMessage = msg,
            errorMessage = err
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(isFirebaseConnected = aiService.isFirebaseConfigured)
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setDefaultTemplate(templateId: ResumeTemplateId) {
        viewModelScope.launch { settingsDataStore.setDefaultTemplate(templateId) }
    }

    fun setDateFormat(format: DateFormatPreference) {
        viewModelScope.launch { settingsDataStore.setDateFormat(format) }
    }

    fun clearFeedback() {
        status.value = null
        error.value = null
    }

    fun exportBackup(context: Context, destinationUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = repository.exportBackupJson()
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open destination file.")
                }
            }
            res.fold(
                onSuccess = { status.value = "Backup saved successfully." },
                onFailure = { error.value = it.message ?: "Backup failed." }
            )
        }
    }

    fun importBackup(context: Context, sourceUri: Uri, replaceExisting: Boolean) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Cannot read selected backup file.")
                    repository.importBackupJson(raw, replaceExisting).getOrThrow()
                }
            }
            res.fold(
                onSuccess = { count -> status.value = "Restored $count resume(s) from backup." },
                onFailure = { error.value = it.message ?: "Restore failed." }
            )
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            repository.deleteAllResumes()
            status.value = "All local resumes deleted."
        }
    }
}
