package com.example.ui.screens.editor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiResumeService
import com.example.ai.AiSuggestionResult
import com.example.ai.AiWritingTask
import com.example.data.model.AdditionalInfoItem
import com.example.data.model.Certification
import com.example.data.model.Education
import com.example.data.model.LanguageEntry
import com.example.data.model.PersonalInfo
import com.example.data.model.ProjectItem
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.model.WorkExperience
import com.example.data.repository.ResumeRepository
import com.example.domain.CompletionCalculator
import com.example.domain.ResumeCompletion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface InlineAiState {
    data object Idle : InlineAiState
    data object Loading : InlineAiState
    data class Ready(
        val task: AiWritingTask,
        val originalText: String,
        val result: AiSuggestionResult,
        val targetExperienceId: String? = null
    ) : InlineAiState
    data class Error(val message: String) : InlineAiState
}

data class ResumeEditorUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val resume: ResumeDocument? = null,
    val currentStep: Int = 0,
    val saveStatus: String = "Saved",
    val completion: ResumeCompletion? = null,
    val aiState: InlineAiState = InlineAiState.Idle
)

class ResumeEditorViewModel(
    private val resumeId: String,
    private val repository: ResumeRepository,
    private val aiService: AiResumeService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResumeEditorUiState())
    val uiState: StateFlow<ResumeEditorUiState> = _uiState.asStateFlow()

    private var saveJob: Job? = null
    private var hasPendingSave: Boolean = false
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        viewModelScope.launch {
            val loaded = repository.getResume(resumeId)
            if (loaded == null) {
                _uiState.value = ResumeEditorUiState(isLoading = false, notFound = true)
            } else {
                _uiState.value = ResumeEditorUiState(
                    isLoading = false,
                    resume = loaded,
                    completion = CompletionCalculator.calculate(loaded)
                )
            }
        }
    }

    fun goToStep(step: Int) {
        _uiState.update { it.copy(currentStep = step.coerceIn(0, 8), aiState = InlineAiState.Idle) }
    }

    fun nextStep() = goToStep(_uiState.value.currentStep + 1)
    fun previousStep() = goToStep(_uiState.value.currentStep - 1)

    private fun mutate(transform: (ResumeDocument) -> ResumeDocument) {
        val current = _uiState.value.resume ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _uiState.update {
            it.copy(
                resume = updated,
                completion = CompletionCalculator.calculate(updated),
                saveStatus = "Saving…"
            )
        }
        hasPendingSave = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(300L)
            repository.saveResume(updated)
            hasPendingSave = false
            _uiState.update { it.copy(saveStatus = "Saved") }
        }
    }

    fun flushSave(onSaved: () -> Unit = {}) {
        val current = _uiState.value.resume ?: run { onSaved(); return }
        saveJob?.cancel()
        hasPendingSave = false
        viewModelScope.launch {
            repository.saveResume(current)
            _uiState.update { it.copy(saveStatus = "Saved") }
            onSaved()
        }
    }

    override fun onCleared() {
        val snapshot = _uiState.value.resume
        if (hasPendingSave && snapshot != null) {
            saveJob?.cancel()
            hasPendingSave = false
            persistScope.launch {
                repository.saveResume(snapshot)
            }
        }
        super.onCleared()
    }

    fun updateTitle(title: String) = mutate { it.copy(title = title) }
    fun updateTemplate(templateId: ResumeTemplateId) = mutate { it.copy(templateId = templateId) }

    fun moveSection(sectionKeyName: String, delta: Int, defaultOrder: List<String>) = mutate { doc ->
        val currentOrder = if (doc.sectionOrder.isEmpty()) defaultOrder else {
            (doc.sectionOrder + defaultOrder.filterNot { it in doc.sectionOrder }).distinct()
        }
        val idx = currentOrder.indexOf(sectionKeyName)
        if (idx < 0) doc else doc.copy(sectionOrder = currentOrder.swapped(idx, idx + delta))
    }

    fun toggleSectionHidden(sectionKeyName: String) = mutate { doc ->
        val hidden = doc.hiddenSections.toMutableList()
        if (hidden.contains(sectionKeyName)) hidden.remove(sectionKeyName) else hidden.add(sectionKeyName)
        doc.copy(hiddenSections = hidden)
    }

    fun resetSectionLayout() = mutate { doc ->
        doc.copy(sectionOrder = emptyList(), hiddenSections = emptyList())
    }

    fun updatePersonalInfo(transform: (PersonalInfo) -> PersonalInfo) = mutate {
        it.copy(personalInfo = transform(it.personalInfo))
    }

    fun savePickedPhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "photos").apply { mkdirs() }
                    val out = File(dir, "resume_photo_${resumeId}.jpg")
                    val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
                    input.use { stream ->
                        FileOutputStream(out).use { output -> stream.copyTo(output) }
                    }
                    if (out.length() > 0L) Uri.fromFile(out).toString() else {
                        out.delete()
                        null
                    }
                }.getOrNull()
            }
            if (!savedPath.isNullOrBlank()) {
                updatePersonalInfo { it.copy(photoUri = savedPath, includePhoto = true) }
            }
        }
    }

    fun updateSummary(summary: String) = mutate { it.copy(summary = summary) }

    // Experience CRUD + Reorder
    fun addExperience(item: WorkExperience) = mutate {
        val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
        it.copy(experiences = it.experiences + withId)
    }

    fun updateExperience(item: WorkExperience) = mutate {
        it.copy(experiences = it.experiences.map { e -> if (e.id == item.id) item else e })
    }

    fun deleteExperience(id: String) = mutate {
        it.copy(experiences = it.experiences.filterNot { e -> e.id == id })
    }

    fun moveExperience(index: Int, delta: Int) = mutate { doc ->
        doc.copy(experiences = doc.experiences.swapped(index, index + delta))
    }

    // Education CRUD + Reorder
    fun addEducation(item: Education) = mutate {
        val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
        it.copy(educations = it.educations + withId)
    }

    fun updateEducation(item: Education) = mutate {
        it.copy(educations = it.educations.map { e -> if (e.id == item.id) item else e })
    }

    fun deleteEducation(id: String) = mutate {
        it.copy(educations = it.educations.filterNot { e -> e.id == id })
    }

    fun moveEducation(index: Int, delta: Int) = mutate { doc ->
        doc.copy(educations = doc.educations.swapped(index, index + delta))
    }

    // Skills
    fun addSkill(category: String, skill: String) {
        val clean = skill.trim()
        if (clean.isEmpty()) return
        mutate { doc ->
            val s = doc.skills
            val updated = when (category) {
                "technical" -> s.copy(technicalSkills = (s.technicalSkills + clean).distinctBy { it.lowercase() })
                "soft" -> s.copy(softSkills = (s.softSkills + clean).distinctBy { it.lowercase() })
                else -> s.copy(industrySkills = (s.industrySkills + clean).distinctBy { it.lowercase() })
            }
            doc.copy(skills = updated)
        }
    }

    fun removeSkill(category: String, skill: String) = mutate { doc ->
        val s = doc.skills
        val updated = when (category) {
            "technical" -> s.copy(technicalSkills = s.technicalSkills.filterNot { it == skill })
            "soft" -> s.copy(softSkills = s.softSkills.filterNot { it == skill })
            else -> s.copy(industrySkills = s.industrySkills.filterNot { it == skill })
        }
        doc.copy(skills = updated)
    }

    // Certifications
    fun addCertification(item: Certification) = mutate {
        val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
        it.copy(certifications = it.certifications + withId)
    }

    fun updateCertification(item: Certification) = mutate {
        it.copy(certifications = it.certifications.map { c -> if (c.id == item.id) item else c })
    }

    fun deleteCertification(id: String) = mutate {
        it.copy(certifications = it.certifications.filterNot { c -> c.id == id })
    }

    fun moveCertification(index: Int, delta: Int) = mutate { doc ->
        doc.copy(certifications = doc.certifications.swapped(index, index + delta))
    }

    // Projects
    fun addProject(item: ProjectItem) = mutate {
        val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
        it.copy(projects = it.projects + withId)
    }

    fun updateProject(item: ProjectItem) = mutate {
        it.copy(projects = it.projects.map { p -> if (p.id == item.id) item else p })
    }

    fun deleteProject(id: String) = mutate {
        it.copy(projects = it.projects.filterNot { p -> p.id == id })
    }

    fun moveProject(index: Int, delta: Int) = mutate { doc ->
        doc.copy(projects = doc.projects.swapped(index, index + delta))
    }

    // Languages
    fun addLanguage(item: LanguageEntry) = mutate {
        val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
        it.copy(languages = it.languages + withId)
    }

    fun deleteLanguage(id: String) = mutate {
        it.copy(languages = it.languages.filterNot { l -> l.id == id })
    }

    fun moveLanguage(index: Int, delta: Int) = mutate { doc ->
        doc.copy(languages = doc.languages.swapped(index, index + delta))
    }

    // Additional Info
    fun addAdditionalInfo(item: AdditionalInfoItem) = mutate {
        val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
        it.copy(additionalInfo = it.additionalInfo + withId)
    }

    fun updateAdditionalInfo(item: AdditionalInfoItem) = mutate {
        it.copy(additionalInfo = it.additionalInfo.map { a -> if (a.id == item.id) item else a })
    }

    fun deleteAdditionalInfo(id: String) = mutate {
        it.copy(additionalInfo = it.additionalInfo.filterNot { a -> a.id == id })
    }

    fun moveAdditionalInfo(index: Int, delta: Int) = mutate { doc ->
        doc.copy(additionalInfo = doc.additionalInfo.swapped(index, index + delta))
    }

    // Inline AI Assistance (preserves original input, user explicitly accepts/rejects)
    fun requestAiHelp(task: AiWritingTask, sourceText: String, targetExperienceId: String? = null) {
        val doc = _uiState.value.resume ?: return
        _uiState.update { it.copy(aiState = InlineAiState.Loading) }
        viewModelScope.launch {
            val result = aiService.generateSuggestion(task, doc, sourceText, "")
            result.fold(
                onSuccess = { suggestion ->
                    _uiState.update {
                        it.copy(
                            aiState = InlineAiState.Ready(
                                task = task,
                                originalText = sourceText,
                                result = suggestion,
                                targetExperienceId = targetExperienceId
                            )
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(aiState = InlineAiState.Error(error.message ?: "Unable to generate AI suggestion."))
                    }
                }
            )
        }
    }

    fun acceptAiItem(itemId: String) {
        _uiState.update { state ->
            val ready = state.aiState as? InlineAiState.Ready ?: return@update state
            val updatedItems = ready.result.items.map {
                if (it.id == itemId) it.copy(decision = com.example.ai.SuggestionDecision.ACCEPTED) else it
            }
            state.copy(aiState = ready.copy(result = ready.result.copy(items = updatedItems)))
        }
    }

    fun rejectAiItem(itemId: String) {
        _uiState.update { state ->
            val ready = state.aiState as? InlineAiState.Ready ?: return@update state
            val updatedItems = ready.result.items.map {
                if (it.id == itemId) it.copy(decision = com.example.ai.SuggestionDecision.REJECTED) else it
            }
            state.copy(aiState = ready.copy(result = ready.result.copy(items = updatedItems)))
        }
    }

    fun editAiItem(itemId: String, newText: String) {
        _uiState.update { state ->
            val ready = state.aiState as? InlineAiState.Ready ?: return@update state
            val updatedItems = ready.result.items.map {
                if (it.id == itemId) it.copy(suggestedText = newText) else it
            }
            state.copy(aiState = ready.copy(result = ready.result.copy(items = updatedItems)))
        }
    }

    fun acceptAiSuggestion() {
        val ready = _uiState.value.aiState as? InlineAiState.Ready ?: return
        val accepted = ready.result.items.filter { it.decision == com.example.ai.SuggestionDecision.ACCEPTED }
            .ifEmpty { ready.result.items.filter { it.decision == com.example.ai.SuggestionDecision.PENDING } }
        if (accepted.isEmpty()) {
            dismissAi()
            return
        }
        when {
            ready.task == AiWritingTask.PROFESSIONAL_SUMMARY || ready.task == AiWritingTask.GRAMMAR_POLISH -> {
                updateSummary(accepted.first().suggestedText)
            }
            ready.targetExperienceId != null -> {
                val cleanedAccepted = accepted
                    .map { item ->
                        item.originalText.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() to
                            item.suggestedText.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim()
                    }
                    .filter { (_, suggested) -> suggested.isNotBlank() }
                if (cleanedAccepted.isNotEmpty()) {
                    mutate { doc ->
                        doc.copy(
                            experiences = doc.experiences.map { exp ->
                                if (exp.id != ready.targetExperienceId) {
                                    exp
                                } else {
                                    val allPendingOrAcceptedCount = ready.result.items.count { it.category == "bullet" }
                                    val merged = if (cleanedAccepted.size >= allPendingOrAcceptedCount && cleanedAccepted.size >= exp.bullets.size) {
                                        cleanedAccepted.map { it.second }
                                    } else {
                                        val mutable = exp.bullets.toMutableList()
                                        cleanedAccepted.forEach { (orig, suggested) ->
                                            val matchIdx = if (orig.isNotBlank()) {
                                                mutable.indexOfFirst { it.trim().equals(orig, ignoreCase = true) }
                                            } else -1
                                            if (matchIdx >= 0) {
                                                mutable[matchIdx] = suggested
                                            } else {
                                                mutable.add(suggested)
                                            }
                                        }
                                        mutable
                                    }
                                    exp.copy(bullets = merged)
                                }
                            }
                        )
                    }
                }
            }
            ready.task == AiWritingTask.SUGGEST_SKILLS -> {
                accepted.forEach { item ->
                    val group = if (item.category == "soft_skill") "soft" else "technical"
                    addSkill(group, item.suggestedText)
                }
            }
        }
        dismissAi()
    }

    fun dismissAi() {
        _uiState.update { it.copy(aiState = InlineAiState.Idle) }
    }

    private fun <T> List<T>.swapped(from: Int, to: Int): List<T> {
        if (from !in indices || to !in indices || from == to) return this
        val copy = toMutableList()
        val temp = copy[from]
        copy[from] = copy[to]
        copy[to] = temp
        return copy
    }
}
