package com.example.ui.screens.resumes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsDataStore
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.repository.ResumeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MyResumesUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val resumes: List<ResumeDocument> = emptyList(),
    val filteredResumes: List<ResumeDocument> = emptyList(),
    val defaultTemplate: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS
)

class MyResumesViewModel(
    private val repository: ResumeRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<MyResumesUiState> = combine(
        repository.observeResumes(),
        settingsDataStore.preferencesFlow,
        searchQuery
    ) { resumes, prefs, q ->
        val trimmed = q.trim().lowercase()
        val filtered = if (trimmed.isEmpty()) resumes else {
            resumes.filter {
                it.title.lowercase().contains(trimmed) ||
                    it.personalInfo.targetRole.lowercase().contains(trimmed) ||
                    it.templateId.displayName.lowercase().contains(trimmed)
            }
        }
        MyResumesUiState(
            isLoading = false,
            query = q,
            resumes = resumes,
            filteredResumes = filtered,
            defaultTemplate = prefs.defaultTemplateId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MyResumesUiState()
    )

    fun updateQuery(q: String) {
        searchQuery.value = q
    }

    fun createNewResume(title: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val doc = repository.createBlankResume(title, uiState.value.defaultTemplate)
            onCreated(doc.id)
        }
    }

    fun createDemoResume(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val doc = repository.createDemoResume(ResumeTemplateId.MODERN_PROFESSIONAL)
            onCreated(doc.id)
        }
    }

    fun duplicateResume(id: String) {
        viewModelScope.launch { repository.duplicateResume(id) }
    }

    fun deleteResume(id: String) {
        viewModelScope.launch { repository.deleteResume(id) }
    }
}
