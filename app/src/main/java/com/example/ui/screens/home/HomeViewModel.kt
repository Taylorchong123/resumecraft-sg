package com.example.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsDataStore
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.repository.ResumeRepository
import com.example.domain.CompletionCalculator
import com.example.domain.ResumeCompletion
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val resumes: List<ResumeDocument> = emptyList(),
    val featuredResume: ResumeDocument? = null,
    val featuredCompletion: ResumeCompletion? = null,
    val defaultTemplate: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS
)

class HomeViewModel(
    private val repository: ResumeRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeResumes(),
        settingsDataStore.preferencesFlow
    ) { resumes, prefs ->
        val featured = resumes.firstOrNull()
        HomeUiState(
            isLoading = false,
            resumes = resumes,
            featuredResume = featured,
            featuredCompletion = featured?.let { CompletionCalculator.calculate(it) },
            defaultTemplate = prefs.defaultTemplateId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun createNewResume(title: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val doc = repository.createBlankResume(title, uiState.value.defaultTemplate)
            onCreated(doc.id)
        }
    }

    fun loadDemoResume(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val doc = repository.createDemoResume(ResumeTemplateId.MODERN_PROFESSIONAL)
            onCreated(doc.id)
        }
    }
}
