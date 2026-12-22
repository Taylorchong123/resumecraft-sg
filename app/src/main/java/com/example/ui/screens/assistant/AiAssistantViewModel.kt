package com.example.ui.screens.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiResumeService
import com.example.ai.AiSuggestionResult
import com.example.ai.AiWritingTask
import com.example.ai.SuggestionDecision
import com.example.data.model.ResumeDocument
import com.example.data.repository.ResumeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiAssistantUiState(
    val resumes: List<ResumeDocument> = emptyList(),
    val selectedResumeId: String? = null,
    val selectedExperienceId: String? = null,
    val selectedTask: AiWritingTask = AiWritingTask.PROFESSIONAL_SUMMARY,
    val sourceText: String = "",
    val jobDescription: String = "",
    val isGenerating: Boolean = false,
    val suggestionResult: AiSuggestionResult? = null,
    val errorMessage: String? = null,
    val appliedBanner: String? = null,
    val isFirebaseConnected: Boolean = false
) {
    val acceptedCount: Int
        get() = suggestionResult?.items?.count { it.decision == SuggestionDecision.ACCEPTED } ?: 0
}

class AiAssistantViewModel(
    private val repository: ResumeRepository,
    private val aiService: AiResumeService
) : ViewModel() {

    private val selectedId = MutableStateFlow<String?>(null)
    private val selectedExpId = MutableStateFlow<String?>(null)
    private val selectedTask = MutableStateFlow(AiWritingTask.PROFESSIONAL_SUMMARY)
    private val sourceText = MutableStateFlow("")
    private val jobDesc = MutableStateFlow("")
    private val isGenerating = MutableStateFlow(false)
    private val suggestionResult = MutableStateFlow<AiSuggestionResult?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val appliedBanner = MutableStateFlow<String?>(null)

    private val selectionFlow = combine(
        selectedId, selectedExpId, selectedTask, sourceText, jobDesc
    ) { id, expId, task, src, jd -> SelectionTuple(id, expId, task, src, jd) }

    private val statusFlow = combine(
        isGenerating, suggestionResult, errorMessage, appliedBanner
    ) { gen, res, err, app -> StatusTuple(gen, res, err, app) }

    val uiState: StateFlow<AiAssistantUiState> = combine(
        repository.observeResumes(),
        selectionFlow,
        statusFlow
    ) { resumes, sel, st ->
        val effectiveId = sel.id?.takeIf { id -> resumes.any { it.id == id } } ?: resumes.firstOrNull()?.id
        val activeResume = resumes.firstOrNull { it.id == effectiveId }
        val effectiveExpId = sel.expId?.takeIf { eid -> activeResume?.experiences?.any { it.id == eid } == true }
            ?: activeResume?.experiences?.firstOrNull()?.id
        AiAssistantUiState(
            resumes = resumes,
            selectedResumeId = effectiveId,
            selectedExperienceId = effectiveExpId,
            selectedTask = sel.task,
            sourceText = sel.src,
            jobDescription = sel.jd,
            isGenerating = st.gen,
            suggestionResult = st.res,
            errorMessage = st.err,
            appliedBanner = st.app,
            isFirebaseConnected = aiService.isFirebaseConfigured
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AiAssistantUiState(isFirebaseConnected = aiService.isFirebaseConfigured)
    )

    fun selectResume(id: String) {
        selectedId.value = id
        selectedExpId.value = null
        suggestionResult.value = null
        errorMessage.value = null
        appliedBanner.value = null
    }

    fun selectExperience(id: String) {
        selectedExpId.value = id
        val doc = uiState.value.resumes.firstOrNull { it.id == uiState.value.selectedResumeId } ?: return
        val exp = doc.experiences.firstOrNull { it.id == id } ?: return
        sourceText.value = exp.bullets.joinToString("\n") { "- $it" }
    }

    fun selectTask(task: AiWritingTask) {
        selectedTask.value = task
        suggestionResult.value = null
        errorMessage.value = null
        appliedBanner.value = null
        prefillFromSelectedResume(onlyIfBlank = true)
    }

    fun prefillFromSelectedResume(onlyIfBlank: Boolean = false) {
        if (onlyIfBlank && sourceText.value.isNotBlank()) return
        val state = uiState.value
        val doc = state.resumes.firstOrNull { it.id == state.selectedResumeId } ?: return
        val exp = doc.experiences.firstOrNull { it.id == state.selectedExperienceId } ?: doc.experiences.firstOrNull()
        sourceText.value = when (state.selectedTask) {
            AiWritingTask.PROFESSIONAL_SUMMARY -> doc.summary
            AiWritingTask.STAR_METHOD, AiWritingTask.MEASURABLE_ACHIEVEMENT ->
                exp?.bullets?.joinToString("\n") { "- $it" }.orEmpty()
            AiWritingTask.SUGGEST_SKILLS -> doc.skills.allSkills().joinToString(", ")
            AiWritingTask.GRAMMAR_POLISH, AiWritingTask.TAILOR_TO_JOB ->
                doc.summary.ifBlank { exp?.bullets?.joinToString("\n") { "- $it" }.orEmpty() }
        }
    }

    fun updateSourceText(text: String) {
        sourceText.value = text
        appliedBanner.value = null
    }

    fun updateJobDescription(text: String) {
        jobDesc.value = text
    }

    fun generate() {
        val state = uiState.value
        val doc = state.resumes.firstOrNull { it.id == state.selectedResumeId }
            ?: ResumeDocument(id = "temp", title = "Draft")
        isGenerating.value = true
        suggestionResult.value = null
        errorMessage.value = null
        appliedBanner.value = null

        viewModelScope.launch {
            val result = aiService.generateSuggestion(
                task = state.selectedTask,
                resume = doc,
                sourceText = state.sourceText,
                jobDescription = state.jobDescription
            )
            isGenerating.value = false
            result.fold(
                onSuccess = { suggestionResult.value = it },
                onFailure = { errorMessage.value = it.message ?: "Unable to generate AI suggestions." }
            )
        }
    }

    fun acceptItem(itemId: String) {
        suggestionResult.update { current ->
            current?.copy(
                items = current.items.map {
                    if (it.id == itemId) it.copy(decision = SuggestionDecision.ACCEPTED) else it
                }
            )
        }
    }

    fun rejectItem(itemId: String) {
        suggestionResult.update { current ->
            current?.copy(
                items = current.items.map {
                    if (it.id == itemId) it.copy(decision = SuggestionDecision.REJECTED) else it
                }
            )
        }
    }

    fun editItem(itemId: String, updatedText: String) {
        suggestionResult.update { current ->
            current?.copy(
                items = current.items.map {
                    if (it.id == itemId) it.copy(suggestedText = updatedText) else it
                }
            )
        }
    }

    fun acceptAllPending() {
        suggestionResult.update { current ->
            current?.copy(
                items = current.items.map {
                    if (it.decision == SuggestionDecision.PENDING) it.copy(decision = SuggestionDecision.ACCEPTED) else it
                }
            )
        }
    }

    fun applyAcceptedToResume() {
        val state = uiState.value
        val accepted = state.suggestionResult?.items?.filter { it.decision == SuggestionDecision.ACCEPTED }.orEmpty()
        if (accepted.isEmpty()) return
        val doc = state.resumes.firstOrNull { it.id == state.selectedResumeId } ?: return

        viewModelScope.launch {
            var updated = doc
            val summaryPick = accepted.lastOrNull { it.category == "summary" }
            if (summaryPick != null) {
                updated = updated.copy(summary = summaryPick.suggestedText)
            }

            val bulletPicks = accepted.filter { it.category == "bullet" }
            if (bulletPicks.isNotEmpty() && state.selectedExperienceId != null) {
                val targetId = state.selectedExperienceId
                val allBulletCount = state.suggestionResult?.items?.count { it.category == "bullet" } ?: 0
                updated = updated.copy(
                    experiences = updated.experiences.map { exp ->
                        if (exp.id != targetId) {
                            exp
                        } else {
                            val pairs = bulletPicks.map {
                                it.originalText.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() to
                                    it.suggestedText.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim()
                            }.filter { (_, s) -> s.isNotBlank() }
                            val merged = if (pairs.size >= allBulletCount && pairs.size >= exp.bullets.size) {
                                pairs.map { it.second }
                            } else {
                                val mutable = exp.bullets.toMutableList()
                                pairs.forEach { (orig, suggested) ->
                                    val idx = if (orig.isNotBlank()) {
                                        mutable.indexOfFirst { it.trim().equals(orig, ignoreCase = true) }
                                    } else -1
                                    if (idx >= 0) mutable[idx] = suggested else mutable.add(suggested)
                                }
                                mutable
                            }
                            exp.copy(bullets = merged)
                        }
                    }
                )
            }

            val techSkills = accepted.filter { it.category == "technical_skill" }.map { it.suggestedText.trim() }.filter { it.isNotBlank() }
            if (techSkills.isNotEmpty()) {
                updated = updated.copy(
                    skills = updated.skills.copy(technicalSkills = (updated.skills.technicalSkills + techSkills).distinctBy { it.lowercase() })
                )
            }

            val softSkills = accepted.filter { it.category == "soft_skill" }.map { it.suggestedText.trim() }.filter { it.isNotBlank() }
            if (softSkills.isNotEmpty()) {
                updated = updated.copy(
                    skills = updated.skills.copy(softSkills = (updated.skills.softSkills + softSkills).distinctBy { it.lowercase() })
                )
            }

            val genericTexts = accepted.filter { it.category == "text" }
            if (genericTexts.isNotEmpty() && summaryPick == null && bulletPicks.isEmpty()) {
                updated = updated.copy(summary = genericTexts.joinToString("\n") { it.suggestedText })
            }

            repository.saveResume(updated)
            appliedBanner.value = "Applied ${accepted.size} accepted suggestion(s) to \"${doc.title}\"."
            suggestionResult.value = null
        }
    }

    fun clearSuggestions() {
        suggestionResult.value = null
        errorMessage.value = null
    }

    private data class SelectionTuple(
        val id: String?,
        val expId: String?,
        val task: AiWritingTask,
        val src: String,
        val jd: String
    )

    private data class StatusTuple(
        val gen: Boolean,
        val res: AiSuggestionResult?,
        val err: String?,
        val app: String?
    )
}
