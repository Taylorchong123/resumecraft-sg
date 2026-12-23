package com.example.ui.screens.coverletter

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiCoverLetterHelper
import com.example.ai.AiResumeService
import com.example.data.model.CoverLetterAction
import com.example.data.model.CoverLetterDocument
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.repository.CoverLetterRepository
import com.example.data.repository.ResumeRepository
import com.example.pdf.CoverLetterPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.util.UUID

enum class CoverLetterMode {
    LIST,
    EDITOR
}

data class CoverLetterUiState(
    val isLoading: Boolean = true,
    val mode: CoverLetterMode = CoverLetterMode.LIST,
    val savedCoverLetters: List<CoverLetterDocument> = emptyList(),
    val savedResumes: List<ResumeDocument> = emptyList(),
    val draft: CoverLetterDocument = CoverLetterDocument(),
    val selectedTemplateId: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS,
    val isNewDraft: Boolean = true,
    val hasUnsavedChanges: Boolean = false,
    val showOptionalFields: Boolean = false,
    val showPreview: Boolean = false,
    val jobTitleError: String? = null,
    val companyNameError: String? = null,
    val jobDescriptionError: String? = null,
    val isGenerating: Boolean = false,
    val activeAction: CoverLetterAction? = null,
    val isExporting: Boolean = false,
    val aiNotes: List<String> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val selectedResume: ResumeDocument?
        get() = draft.resumeId?.let { id -> savedResumes.firstOrNull { it.id == id } }

    val wordCount: Int
        get() = AiCoverLetterHelper.countWords(draft.content)

    val effectiveTemplateId: ResumeTemplateId
        get() = selectedResume?.templateId ?: selectedTemplateId
}

class CoverLetterViewModel(
    private val coverLetterRepository: CoverLetterRepository,
    private val resumeRepository: ResumeRepository,
    private val aiService: AiResumeService,
    private val initialResumeId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CoverLetterUiState(
            mode = if (!initialResumeId.isNullOrBlank()) CoverLetterMode.EDITOR else CoverLetterMode.LIST,
            draft = CoverLetterDocument(resumeId = initialResumeId?.takeIf { it.isNotBlank() }),
            isNewDraft = true
        )
    )
    val uiState: StateFlow<CoverLetterUiState> = _uiState.asStateFlow()

    private var appliedInitialResumeTemplate = false

    init {
        viewModelScope.launch {
            combine(
                coverLetterRepository.observeAll(),
                resumeRepository.observeResumes()
            ) { letters, resumes -> letters to resumes }.collect { (letters, resumes) ->
                _uiState.update { current ->
                    val linkedTemplate = if (!appliedInitialResumeTemplate && !initialResumeId.isNullOrBlank()) {
                        resumes.firstOrNull { it.id == initialResumeId }?.templateId
                    } else null
                    if (linkedTemplate != null) {
                        appliedInitialResumeTemplate = true
                    }
                    current.copy(
                        isLoading = false,
                        savedCoverLetters = letters,
                        savedResumes = resumes,
                        selectedTemplateId = linkedTemplate ?: current.selectedTemplateId
                    )
                }
            }
        }
    }

    fun startNew(resumeId: String? = null) {
        val cleanResumeId = resumeId?.takeIf { it.isNotBlank() }
        val linkedTemplate = cleanResumeId?.let { id ->
            _uiState.value.savedResumes.firstOrNull { it.id == id }?.templateId
        } ?: ResumeTemplateId.MINIMALIST_ATS
        _uiState.update {
            it.copy(
                mode = CoverLetterMode.EDITOR,
                draft = CoverLetterDocument(
                    id = UUID.randomUUID().toString(),
                    resumeId = cleanResumeId
                ),
                selectedTemplateId = linkedTemplate,
                isNewDraft = true,
                hasUnsavedChanges = false,
                showOptionalFields = false,
                showPreview = false,
                jobTitleError = null,
                companyNameError = null,
                jobDescriptionError = null,
                aiNotes = emptyList(),
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun openSaved(doc: CoverLetterDocument) {
        val linkedTemplate = doc.resumeId?.let { id ->
            _uiState.value.savedResumes.firstOrNull { it.id == id }?.templateId
        } ?: _uiState.value.selectedTemplateId
        val hasOptional = doc.companyInfo.isNotBlank() ||
            doc.hiringManagerName.isNotBlank() ||
            doc.additionalHighlights.isNotBlank()
        _uiState.update {
            it.copy(
                mode = CoverLetterMode.EDITOR,
                draft = doc,
                selectedTemplateId = linkedTemplate,
                isNewDraft = false,
                hasUnsavedChanges = false,
                showOptionalFields = hasOptional,
                showPreview = false,
                jobTitleError = null,
                companyNameError = null,
                jobDescriptionError = null,
                aiNotes = emptyList(),
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun backToList() {
        _uiState.update {
            it.copy(
                mode = CoverLetterMode.LIST,
                showPreview = false,
                jobTitleError = null,
                companyNameError = null,
                jobDescriptionError = null,
                errorMessage = null
            )
        }
    }

    fun selectResume(resumeId: String?) {
        val linkedTemplate = resumeId?.let { id ->
            _uiState.value.savedResumes.firstOrNull { it.id == id }?.templateId
        }
        _uiState.update { current ->
            current.copy(
                draft = current.draft.copy(resumeId = resumeId),
                selectedTemplateId = linkedTemplate ?: current.selectedTemplateId,
                hasUnsavedChanges = true
            )
        }
    }

    fun selectTemplate(templateId: ResumeTemplateId) {
        _uiState.update { it.copy(selectedTemplateId = templateId) }
    }

    fun updateJobTitle(value: String) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(jobTitle = value),
                jobTitleError = null,
                hasUnsavedChanges = true
            )
        }
    }

    fun updateCompanyName(value: String) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(companyName = value),
                companyNameError = null,
                hasUnsavedChanges = true
            )
        }
    }

    fun updateJobDescription(value: String) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(jobDescription = value),
                jobDescriptionError = null,
                hasUnsavedChanges = true
            )
        }
    }

    fun updateCompanyInfo(value: String) {
        _uiState.update {
            it.copy(draft = it.draft.copy(companyInfo = value), hasUnsavedChanges = true)
        }
    }

    fun updateHiringManager(value: String) {
        _uiState.update {
            it.copy(draft = it.draft.copy(hiringManagerName = value), hasUnsavedChanges = true)
        }
    }

    fun updateAdditionalHighlights(value: String) {
        _uiState.update {
            it.copy(draft = it.draft.copy(additionalHighlights = value), hasUnsavedChanges = true)
        }
    }

    fun updateContent(value: String) {
        _uiState.update {
            it.copy(draft = it.draft.copy(content = value), hasUnsavedChanges = true)
        }
    }

    fun toggleOptionalFields() {
        _uiState.update { it.copy(showOptionalFields = !it.showOptionalFields) }
    }

    fun togglePreview() {
        _uiState.update { it.copy(showPreview = !it.showPreview) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun validateRequiredFields(): Boolean {
        val draft = _uiState.value.draft
        val titleErr = if (draft.jobTitle.isBlank()) "Enter the target job title." else null
        val companyErr = if (draft.companyName.isBlank()) "Enter the company name." else null
        val jdErr = if (draft.jobDescription.isBlank()) "Paste the job description or key responsibilities." else null
        _uiState.update {
            it.copy(
                jobTitleError = titleErr,
                companyNameError = companyErr,
                jobDescriptionError = jdErr
            )
        }
        return titleErr == null && companyErr == null && jdErr == null
    }

    fun runAiAction(action: CoverLetterAction) {
        if (!validateRequiredFields()) {
            _uiState.update { it.copy(errorMessage = "Please complete the required job details first.") }
            return
        }
        val state = _uiState.value
        val requiresExistingDraft = action == CoverLetterAction.IMPROVE_TONE ||
            action == CoverLetterAction.MAKE_CONCISE ||
            action == CoverLetterAction.IMPROVE_PERSONALISATION
        if (requiresExistingDraft && state.draft.content.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Generate or write a cover letter draft first.") }
            return
        }

        _uiState.update {
            it.copy(
                isGenerating = true,
                activeAction = action,
                errorMessage = null,
                statusMessage = null
            )
        }
        viewModelScope.launch {
            val result = aiService.generateCoverLetter(
                action = action,
                draft = state.draft,
                resume = state.selectedResume
            )
            result.fold(
                onSuccess = { generated ->
                    val updatedDraft = _uiState.value.draft.copy(
                        content = generated.coverLetterText,
                        updatedAt = System.currentTimeMillis()
                    )
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            activeAction = null,
                            draft = updatedDraft,
                            hasUnsavedChanges = true,
                            aiNotes = generated.notes,
                            statusMessage = "${action.label} complete (${generated.wordCount} words). Review and edit as needed."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            activeAction = null,
                            errorMessage = err.message ?: "Unable to connect to AI right now. You can still write, save, and export manually."
                        )
                    }
                }
            )
        }
    }

    fun saveCoverLetter() {
        val current = _uiState.value
        if (current.draft.jobTitle.isBlank() && current.draft.companyName.isBlank() && current.draft.content.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Add a job title, company name, or cover letter text before saving.") }
            return
        }
        viewModelScope.launch {
            runCatching {
                coverLetterRepository.saveCoverLetter(current.draft)
            }.fold(
                onSuccess = { saved ->
                    _uiState.update {
                        it.copy(
                            draft = saved,
                            isNewDraft = false,
                            hasUnsavedChanges = false,
                            statusMessage = "Cover letter saved separately from your resume."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.message ?: "Failed to save cover letter.")
                    }
                }
            )
        }
    }

    fun deleteSaved(id: String) {
        viewModelScope.launch {
            runCatching { coverLetterRepository.deleteCoverLetter(id) }
                .fold(
                    onSuccess = {
                        _uiState.update { current ->
                            val resettingEditor = current.draft.id == id && current.mode == CoverLetterMode.EDITOR
                            current.copy(
                                mode = if (resettingEditor) CoverLetterMode.LIST else current.mode,
                                statusMessage = "Cover letter deleted. Your resumes remain untouched."
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(errorMessage = err.message ?: "Failed to delete cover letter.") }
                    }
                )
        }
    }

    fun exportPdfToUri(context: Context, destinationUri: Uri) {
        val state = _uiState.value
        if (state.draft.content.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Write or generate your cover letter before exporting.") }
            return
        }
        _uiState.update { it.copy(isExporting = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val tempFile = CoverLetterPdfGenerator.generateToCacheFile(
                        context = context,
                        coverLetter = state.draft,
                        resume = state.selectedResume,
                        templateId = state.effectiveTemplateId
                    )
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        FileInputStream(tempFile).use { input -> input.copyTo(out) }
                    } ?: error("Unable to write PDF to the selected location.")
                }
            }
            _uiState.update { it.copy(isExporting = false) }
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "A4 cover letter PDF saved with selectable text.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to export PDF.") }
                }
            )
        }
    }

    fun sharePdf(context: Context) {
        val state = _uiState.value
        if (state.draft.content.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Write or generate your cover letter before sharing.") }
            return
        }
        _uiState.update { it.copy(isExporting = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val file = CoverLetterPdfGenerator.generateToCacheFile(
                        context = context,
                        coverLetter = state.draft,
                        resume = state.selectedResume,
                        templateId = state.effectiveTemplateId
                    )
                    check(file.exists() && file.length() > 0L) { "Generated PDF file is empty." }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            _uiState.update { it.copy(isExporting = false) }
            result.fold(
                onSuccess = { uri ->
                    val subject = listOfNotNull(
                        state.draft.jobTitle.takeIf { it.isNotBlank() },
                        state.draft.companyName.takeIf { it.isNotBlank() }
                    ).joinToString(" - ").ifBlank { "Cover Letter" }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Cover Letter: $subject")
                        clipData = ClipData.newRawUri("Cover Letter PDF", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Share Cover Letter PDF").apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(chooser) }
                        .onFailure {
                            _uiState.update { it.copy(errorMessage = "No app available to share PDF.") }
                        }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to generate PDF.") }
                }
            )
        }
    }

    fun suggestedFileName(): String {
        val company = _uiState.value.draft.companyName
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "CoverLetter" }
            .take(36)
        return "${company}_CoverLetter_ResumeCraftSG.pdf"
    }
}
