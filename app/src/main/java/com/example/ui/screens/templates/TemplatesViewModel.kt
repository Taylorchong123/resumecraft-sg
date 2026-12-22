package com.example.ui.screens.templates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsDataStore
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.repository.ResumeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TemplatesUiState(
    val defaultTemplate: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS,
    val resumes: List<ResumeDocument> = emptyList()
)

class TemplatesViewModel(
    private val repository: ResumeRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    val uiState: StateFlow<TemplatesUiState> = combine(
        settingsDataStore.preferencesFlow,
        repository.observeResumes()
    ) { prefs, resumes ->
        TemplatesUiState(
            defaultTemplate = prefs.defaultTemplateId,
            resumes = resumes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TemplatesUiState()
    )

    fun setDefaultTemplate(templateId: ResumeTemplateId) {
        viewModelScope.launch { settingsDataStore.setDefaultTemplate(templateId) }
    }

    fun startNewWithTemplate(templateId: ResumeTemplateId, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val doc = repository.createBlankResume("${templateId.displayName} Resume", templateId)
            onCreated(doc.id)
        }
    }

    fun applyTemplateToResume(resumeId: String, templateId: ResumeTemplateId, onApplied: () -> Unit) {
        viewModelScope.launch {
            repository.updateTemplate(resumeId, templateId)
            onApplied()
        }
    }
}
