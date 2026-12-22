package com.example.ui.screens.ats

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAtsDeepReview
import com.example.ai.AiResumeService
import com.example.data.model.ResumeDocument
import com.example.data.repository.ResumeRepository
import com.example.domain.AtsAnalysisReport
import com.example.domain.LocalAtsAnalyser
import com.example.domain.ResumeFileExtractor
import com.example.domain.UploadedResumeData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AtsResumeSourceMode(val label: String) {
    SAVED("Saved Resume"),
    UPLOADED("Upload File")
}

data class AtsCheckerUiState(
    val sourceMode: AtsResumeSourceMode = AtsResumeSourceMode.SAVED,
    val resumes: List<ResumeDocument> = emptyList(),
    val selectedResumeId: String? = null,
    val uploadedResume: UploadedResumeData? = null,
    val uploadLoading: Boolean = false,
    val uploadError: String? = null,
    val showExtractedPreview: Boolean = false,
    val jobDescription: String = "",
    val localReport: AtsAnalysisReport? = null,
    val aiLoading: Boolean = false,
    val aiReview: AiAtsDeepReview? = null,
    val aiError: String? = null
) {
    val hasActiveSource: Boolean
        get() = when (sourceMode) {
            AtsResumeSourceMode.SAVED -> selectedResumeId != null && resumes.any { it.id == selectedResumeId }
            AtsResumeSourceMode.UPLOADED -> uploadedResume != null
        }

    val activeSourceLabel: String?
        get() = when (sourceMode) {
            AtsResumeSourceMode.SAVED -> resumes.firstOrNull { it.id == selectedResumeId }?.title
            AtsResumeSourceMode.UPLOADED -> uploadedResume?.fileName
        }

    val editableSavedResumeId: String?
        get() = if (sourceMode == AtsResumeSourceMode.SAVED) {
            selectedResumeId?.takeIf { id -> resumes.any { it.id == id } }
        } else {
            null
        }
}

private data class UploadSlice(
    val mode: AtsResumeSourceMode,
    val uploaded: UploadedResumeData?,
    val loading: Boolean,
    val error: String?,
    val showPreview: Boolean
)

private data class AnalysisSlice(
    val localReport: AtsAnalysisReport?,
    val aiLoading: Boolean,
    val aiReview: AiAtsDeepReview?,
    val aiError: String?
)

class AtsCheckerViewModel(
    repository: ResumeRepository,
    private val aiService: AiResumeService
) : ViewModel() {

    private val sourceMode = MutableStateFlow(AtsResumeSourceMode.SAVED)
    private val selectedId = MutableStateFlow<String?>(null)
    private val uploadedResume = MutableStateFlow<UploadedResumeData?>(null)
    private val uploadLoading = MutableStateFlow(false)
    private val uploadError = MutableStateFlow<String?>(null)
    private val showExtractedPreview = MutableStateFlow(false)
    private val jobDesc = MutableStateFlow("")
    private val localReport = MutableStateFlow<AtsAnalysisReport?>(null)
    private val aiLoading = MutableStateFlow(false)
    private val aiReview = MutableStateFlow<AiAtsDeepReview?>(null)
    private val aiError = MutableStateFlow<String?>(null)

    private val uploadSlice = combine(
        sourceMode,
        uploadedResume,
        uploadLoading,
        uploadError,
        showExtractedPreview
    ) { mode, uploaded, loading, error, preview ->
        UploadSlice(mode, uploaded, loading, error, preview)
    }

    private val analysisSlice = combine(
        localReport,
        aiLoading,
        aiReview,
        aiError
    ) { report, loading, review, error ->
        AnalysisSlice(report, loading, review, error)
    }

    val uiState: StateFlow<AtsCheckerUiState> = combine(
        repository.observeResumes(),
        selectedId,
        jobDesc,
        uploadSlice,
        analysisSlice
    ) { resumes, selId, jd, upload, analysis ->
        val effectiveId = selId?.takeIf { id -> resumes.any { it.id == id } } ?: resumes.firstOrNull()?.id
        AtsCheckerUiState(
            sourceMode = upload.mode,
            resumes = resumes,
            selectedResumeId = effectiveId,
            uploadedResume = upload.uploaded,
            uploadLoading = upload.loading,
            uploadError = upload.error,
            showExtractedPreview = upload.showPreview,
            jobDescription = jd,
            localReport = analysis.localReport,
            aiLoading = analysis.aiLoading,
            aiReview = analysis.aiReview,
            aiError = analysis.aiError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AtsCheckerUiState()
    )

    fun setSourceMode(mode: AtsResumeSourceMode) {
        if (sourceMode.value != mode) {
            sourceMode.value = mode
            clearResults()
        }
    }

    fun selectResume(id: String) {
        selectedId.value = id
        clearResults()
    }

    fun importResumeFile(context: Context, uri: Uri) {
        sourceMode.value = AtsResumeSourceMode.UPLOADED
        uploadLoading.value = true
        uploadError.value = null
        clearResults()
        viewModelScope.launch {
            val result = ResumeFileExtractor.extractFromUri(context.applicationContext, uri)
            uploadLoading.value = false
            result.fold(
                onSuccess = { data ->
                    uploadedResume.value = data
                    showExtractedPreview.value = false
                },
                onFailure = { err ->
                    uploadedResume.value = null
                    uploadError.value = err.message ?: "Unable to read the selected resume file."
                }
            )
        }
    }

    fun clearUploadedResume() {
        uploadedResume.value = null
        uploadError.value = null
        showExtractedPreview.value = false
        clearResults()
    }

    fun toggleExtractedPreview() {
        showExtractedPreview.value = !showExtractedPreview.value
    }

    fun updateJobDescription(text: String) {
        jobDesc.value = text
    }

    fun clearJobDescription() {
        jobDesc.value = ""
    }

    fun runLocalCheck() {
        val state = uiState.value
        val report = when (state.sourceMode) {
            AtsResumeSourceMode.SAVED -> {
                val doc = state.resumes.firstOrNull { it.id == state.selectedResumeId } ?: return
                LocalAtsAnalyser.analyse(doc, state.jobDescription)
            }
            AtsResumeSourceMode.UPLOADED -> {
                val uploaded = state.uploadedResume ?: return
                val parsed = uploaded.parsedDocument
                if (parsed != null) {
                    LocalAtsAnalyser.analyse(parsed.copy(title = uploaded.fileName), state.jobDescription)
                } else {
                    LocalAtsAnalyser.analyseText(
                        sourceLabel = uploaded.fileName,
                        resumeText = uploaded.extractedText,
                        jobDescription = state.jobDescription,
                        extractionWarning = uploaded.extractionWarning
                    )
                }
            }
        }
        localReport.value = report
    }

    fun runAiDeepReview() {
        val state = uiState.value
        if (!state.hasActiveSource) {
            aiError.value = "Select a saved resume or upload a resume file first."
            return
        }
        if (state.jobDescription.isBlank()) {
            aiError.value = "Paste a target job description first so Gemini can compare requirements."
            return
        }
        aiLoading.value = true
        aiError.value = null
        aiReview.value = null
        viewModelScope.launch {
            val result = when (state.sourceMode) {
                AtsResumeSourceMode.SAVED -> {
                    val doc = state.resumes.firstOrNull { it.id == state.selectedResumeId }
                    if (doc == null) {
                        Result.failure(IllegalStateException("No resume selected."))
                    } else {
                        aiService.reviewAtsWithAi(doc, state.jobDescription)
                    }
                }
                AtsResumeSourceMode.UPLOADED -> {
                    val uploaded = state.uploadedResume
                    if (uploaded == null) {
                        Result.failure(IllegalStateException("No uploaded resume found."))
                    } else if (uploaded.parsedDocument != null) {
                        aiService.reviewAtsWithAi(uploaded.parsedDocument, state.jobDescription)
                    } else {
                        aiService.reviewAtsTextWithAi(
                            sourceLabel = uploaded.fileName,
                            resumeText = uploaded.extractedText,
                            jobDescription = state.jobDescription
                        )
                    }
                }
            }
            aiLoading.value = false
            result.fold(
                onSuccess = { aiReview.value = it },
                onFailure = { aiError.value = it.message ?: "Unable to run Gemini ATS review." }
            )
        }
    }

    private fun clearResults() {
        localReport.value = null
        aiReview.value = null
        aiError.value = null
    }
}
