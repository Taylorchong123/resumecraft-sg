package com.example.ui.screens.importer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiJobTailorAnalysis
import com.example.ai.AiResumeService
import com.example.ai.AiWritingTask
import com.example.ai.SuggestionDecision
import com.example.data.local.SettingsDataStore
import com.example.data.model.DateFormatPreference
import com.example.data.model.PersonalInfo
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.model.WorkExperience
import com.example.data.repository.ResumeRepository
import com.example.domain.LocalAtsAnalyser
import com.example.domain.ResumeFileExtractor
import com.example.domain.ResumeSectionParser
import com.example.domain.UploadedResumeData
import com.example.pdf.ResumePdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.util.UUID

enum class ImportStep(val index: Int, val shortLabel: String, val title: String) {
    UPLOAD(0, "Upload", "Upload Existing Resume"),
    EXTRACT(1, "Extract", "Extract & Analyse Resume"),
    REVIEW(2, "Review", "Review Extracted Info"),
    TAILOR(3, "AI Tailor", "Tailor & Improve with AI"),
    TEMPLATE(4, "Template", "Choose Resume Template"),
    EXPORT(5, "Export", "Preview, Compare & Export")
}

data class ImportResumeUiState(
    val step: ImportStep = ImportStep.UPLOAD,
    val isBusy: Boolean = false,
    val progressLabel: String = "",
    val progressFraction: Float = 0f,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val uploadedData: UploadedResumeData? = null,
    val savedResumes: List<ResumeDocument> = emptyList(),
    val workingResume: ResumeDocument? = null,
    val sourceMasterResume: ResumeDocument? = null,
    val savedEditableResumeId: String? = null,
    val unconfirmedItems: List<String> = emptyList(),
    val unmappedNotes: List<String> = emptyList(),
    val parsedByAi: Boolean = false,
    val rawTextEdited: String = "",
    val jobDescription: String = "",
    val targetJobTitle: String = "",
    val tailorAnalysis: AiJobTailorAnalysis? = null,
    val isAnalysingJob: Boolean = false,
    val jobAnalysisError: String? = null,
    val dateFormat: DateFormatPreference = DateFormatPreference.MMM_YYYY,
    val showOriginalComparison: Boolean = false
)

class ImportResumeViewModel(
    private val repository: ResumeRepository,
    private val settingsDataStore: SettingsDataStore,
    private val aiService: AiResumeService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportResumeUiState())
    val uiState: StateFlow<ImportResumeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeResumes().collect { list ->
                _uiState.update { it.copy(savedResumes = list) }
            }
        }
        viewModelScope.launch {
            val prefs = settingsDataStore.preferencesFlow.first()
            _uiState.update { it.copy(dateFormat = prefs.dateFormatPreference) }
        }
    }

    fun goToStep(step: ImportStep) {
        _uiState.update { it.copy(step = step, errorMessage = null) }
    }

    fun previousStep() {
        val prev = ImportStep.entries.getOrNull(_uiState.value.step.index - 1) ?: return
        goToStep(prev)
    }

    fun nextStep() {
        val next = ImportStep.entries.getOrNull(_uiState.value.step.index + 1) ?: return
        goToStep(next)
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun updateRawText(text: String) {
        _uiState.update { it.copy(rawTextEdited = text) }
    }

    fun updateJobDescription(text: String) {
        _uiState.update { it.copy(jobDescription = text, jobAnalysisError = null) }
    }

    fun updateTargetJobTitle(text: String) {
        _uiState.update { it.copy(targetJobTitle = text) }
    }

    fun toggleComparison(showOriginal: Boolean) {
        _uiState.update { it.copy(showOriginalComparison = showOriginal) }
    }

    /**
     * Step 1 -> Step 2: Validates PDF/DOCX, saves an immutable reference copy to filesDir/imports,
     * extracts selectable text, and keeps extraction separate from AI structuring.
     */
    fun handleUploadedUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progressLabel = "Validating file & preserving original copy…",
                    progressFraction = 0.25f,
                    errorMessage = null,
                    infoMessage = null,
                    tailorAnalysis = null
                )
            }
            val result = ResumeFileExtractor.importResumeForEditing(context, uri, preserveOriginalCopy = true)
            result.fold(
                onSuccess = { data ->
                    _uiState.update {
                        it.copy(
                            uploadedData = data,
                            rawTextEdited = data.extractedText,
                            sourceMasterResume = null,
                            savedEditableResumeId = null,
                            step = ImportStep.EXTRACT,
                            progressLabel = if (data.isScannedOrImagePdf) {
                                "Scanned PDF detected — ready for OCR or manual review."
                            } else {
                                "Text extracted (${data.wordCount} words). Ready to organise sections."
                            },
                            progressFraction = 0.6f,
                            isBusy = false
                        )
                    }
                    if (!data.isScannedOrImagePdf && data.extractedText.isNotBlank()) {
                        organiseExtractedResume()
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            progressFraction = 0f,
                            progressLabel = "",
                            errorMessage = error.message ?: "Could not read the selected file."
                        )
                    }
                }
            )
        }
    }

    /**
     * Lets users pick an existing saved master resume to create a job-tailored version
     * without overwriting the original master resume.
     */
    fun selectExistingMasterResume(resume: ResumeDocument) {
        val originalText = resume.originalExtractedText.ifBlank { LocalAtsAnalyser.buildResumePlainText(resume) }
        val cloned = resume.copy(
            id = UUID.randomUUID().toString(),
            parentResumeId = resume.id,
            versionLabel = "Tailored Version",
            originalExtractedText = originalText,
            updatedAt = System.currentTimeMillis()
        )
        _uiState.update {
            it.copy(
                sourceMasterResume = resume,
                workingResume = cloned,
                uploadedData = null,
                rawTextEdited = originalText,
                unconfirmedItems = emptyList(),
                unmappedNotes = emptyList(),
                parsedByAi = false,
                savedEditableResumeId = null,
                tailorAnalysis = null,
                infoMessage = "Loaded a separate editable copy of \"${resume.title}\". Your master resume will never be overwritten.",
                step = ImportStep.TAILOR
            )
        }
    }

    /**
     * OCR path for scanned/image-only PDFs using built-in Android PdfRenderer + Gemini AI Vision.
     * Kept cleanly separate from structured resume parsing.
     */
    fun runOcrForScannedPdf() {
        val uploaded = _uiState.value.uploadedData ?: return
        if (uploaded.savedOriginalPath.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Original PDF file reference is unavailable for OCR.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progressLabel = "Rendering scanned PDF pages for OCR…",
                    progressFraction = 0.35f,
                    errorMessage = null
                )
            }
            val pagesResult = ResumeFileExtractor.renderPdfPagesForOcr(uploaded.savedOriginalPath, maxPages = 3)
            val bitmaps = pagesResult.getOrElse { err ->
                _uiState.update {
                    it.copy(isBusy = false, errorMessage = err.message ?: "Failed to render scanned PDF pages.")
                }
                return@launch
            }
            try {
                _uiState.update {
                    it.copy(progressLabel = "Reading scanned text with Gemini AI OCR…", progressFraction = 0.65f)
                }
                val ocrResult = aiService.extractTextFromScannedPdfPages(bitmaps)
                ocrResult.fold(
                    onSuccess = { text ->
                        val updated = uploaded.copy(
                            extractedText = text,
                            wordCount = ResumeFileExtractor.countWords(text),
                            isScannedOrImagePdf = false,
                            extractionWarning = null
                        )
                        _uiState.update {
                            it.copy(
                                uploadedData = updated,
                                rawTextEdited = text,
                                infoMessage = "OCR extracted ${updated.wordCount} words. Now organising sections…",
                                isBusy = false
                            )
                        }
                        organiseExtractedResume()
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = err.message ?: "OCR failed. You can still type or paste text below and continue."
                            )
                        }
                    }
                )
            } finally {
                bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            }
        }
    }

    /**
     * Step 2 -> Step 3: Uses Gemini AI to organise extracted text into ResumeCraft SG's 10 sections.
     * Automatically falls back to deterministic ResumeSectionParser when AI is offline/unavailable.
     */
    fun organiseExtractedResume() {
        val raw = _uiState.value.rawTextEdited.trim()
        val uploaded = _uiState.value.uploadedData
        if (raw.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please extract text from your resume or paste it first.") }
            return
        }
        val fileName = uploaded?.fileName ?: "imported_resume"
        val savedPath = uploaded?.savedOriginalPath.orEmpty()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progressLabel = "Organising sections with Gemini AI…",
                    progressFraction = 0.8f,
                    errorMessage = null
                )
            }
            val aiResult = if (aiService.isFirebaseConfigured) {
                aiService.parseResumeStructure(raw, fileName, savedPath)
            } else {
                Result.failure(IllegalStateException("Offline parser used."))
            }

            val parsed = aiResult.getOrElse {
                ResumeSectionParser.parseToResume(raw, fileName, savedPath)
            }
            val note = if (parsed.parsedByAi) {
                "Organised with Gemini AI into ResumeCraft SG sections. Please review and confirm any flagged items."
            } else {
                "Organised locally using ResumeCraft SG's offline parser. Review and fine-tune any section before tailoring."
            }

            _uiState.update {
                it.copy(
                    workingResume = parsed.document,
                    unconfirmedItems = parsed.unconfirmedItems,
                    unmappedNotes = parsed.unmappedNotes,
                    parsedByAi = parsed.parsedByAi,
                    isBusy = false,
                    progressFraction = 1f,
                    progressLabel = "Extraction complete",
                    infoMessage = note,
                    step = ImportStep.REVIEW
                )
            }
        }
    }

    // Manual inline edits during Step 3 (Review)
    fun updatePersonalInfo(transform: (PersonalInfo) -> PersonalInfo) {
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            state.copy(workingResume = current.copy(personalInfo = transform(current.personalInfo)))
        }
    }

    fun updateSummary(summary: String) {
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            state.copy(workingResume = current.copy(summary = summary))
        }
    }

    fun updateTitle(title: String) {
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            state.copy(workingResume = current.copy(title = title))
        }
    }

    fun addOrUpdateExperience(exp: WorkExperience) {
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            val withId = if (exp.id.isBlank()) exp.copy(id = UUID.randomUUID().toString()) else exp
            val exists = current.experiences.any { it.id == withId.id }
            val updatedList = if (exists) {
                current.experiences.map { if (it.id == withId.id) withId else it }
            } else {
                current.experiences + withId
            }
            state.copy(workingResume = current.copy(experiences = updatedList))
        }
    }

    fun deleteExperience(expId: String) {
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            state.copy(workingResume = current.copy(experiences = current.experiences.filterNot { it.id == expId }))
        }
    }

    fun updateTemplate(templateId: ResumeTemplateId) {
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            state.copy(workingResume = current.copy(templateId = templateId))
        }
    }

    /**
     * Step 4: Analyse resume against pasted JobStreet / LinkedIn / MyCareersFuture JD.
     * Falls back to LocalAtsAnalyser metrics if Gemini AI is unavailable.
     */
    fun analyseAgainstJobDescription() {
        val resume = _uiState.value.workingResume ?: return
        val jd = _uiState.value.jobDescription.trim()
        if (jd.length < 30) {
            _uiState.update { it.copy(jobAnalysisError = "Please paste a job description (at least a few sentences).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalysingJob = true, jobAnalysisError = null) }
            val aiResult = if (aiService.isFirebaseConfigured) {
                aiService.analyseAndTailorToJob(resume, jd)
            } else {
                Result.failure(IllegalStateException("Gemini AI is offline."))
            }
            aiResult.fold(
                onSuccess = { analysis ->
                    _uiState.update {
                        it.copy(
                            isAnalysingJob = false,
                            tailorAnalysis = analysis,
                            infoMessage = "Analysis ready. Review each side-by-side suggestion below — nothing is applied until you accept it."
                        )
                    }
                },
                onFailure = { err ->
                    // Offline local fallback so users still get a rich match breakdown
                    val local = LocalAtsAnalyser.analyse(resume, jd)
                    val fallbackAnalysis = AiJobTailorAnalysis(
                        matchScore = local.overallScore,
                        scoreLabel = when {
                            local.overallScore >= 80 -> "Strong Match"
                            local.overallScore >= 65 -> "Good Match"
                            local.overallScore >= 45 -> "Moderate Match"
                            else -> "Needs Alignment"
                        },
                        summary = "Local ATS analysis completed (Gemini AI unavailable: ${err.message ?: "offline"}). Review matched and missing keywords below.",
                        keywords = local.matchedKeywords.take(8).map { com.example.ai.JobKeywordMatch(it, true) } +
                            local.missingKeywords.take(6).map { com.example.ai.JobKeywordMatch(it, false) },
                        requirements = local.sectionsNeedingAttention.take(4).map {
                            com.example.ai.JobHighlightItem("${it.sectionName}: ${it.detail}", matched = false)
                        },
                        responsibilities = local.improvements.take(4).map {
                            com.example.ai.JobHighlightItem("${it.title}: ${it.detail}", matched = false)
                        },
                        emphasisNotes = local.improvements.map { it.jobDescriptionLink }.filter { it.isNotBlank() }.take(4),
                        suggestions = emptyList()
                    )
                    _uiState.update {
                        it.copy(isAnalysingJob = false, tailorAnalysis = fallbackAnalysis)
                    }
                }
            )
        }
    }

    /** Section-level quick AI rewrite right from the Review/Tailor step. */
    fun improveSectionWithAi(task: AiWritingTask, sourceText: String, targetLabel: String) {
        val resume = _uiState.value.workingResume ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalysingJob = true, jobAnalysisError = null) }
            val result = aiService.generateSuggestion(task, resume, sourceText, _uiState.value.jobDescription)
            _uiState.update { state ->
                result.fold(
                    onSuccess = { res ->
                        val existing = state.tailorAnalysis
                        val merged = if (existing != null) {
                            existing.copy(suggestions = res.items + existing.suggestions)
                        } else {
                            AiJobTailorAnalysis(
                                matchScore = LocalAtsAnalyser.analyse(resume, state.jobDescription).overallScore,
                                scoreLabel = "Section Review",
                                summary = res.overviewNote,
                                keywords = emptyList(),
                                requirements = emptyList(),
                                responsibilities = emptyList(),
                                emphasisNotes = emptyList(),
                                suggestions = res.items,
                                followUpQuestions = res.followUpQuestions
                            )
                        }
                        state.copy(
                            isAnalysingJob = false,
                            tailorAnalysis = merged,
                            infoMessage = "Generated ${res.items.size} suggestions for $targetLabel."
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            isAnalysingJob = false,
                            jobAnalysisError = err.message ?: "Unable to generate suggestions for $targetLabel."
                        )
                    }
                )
            }
        }
    }

    fun acceptSuggestionItem(itemId: String) {
        val analysis = _uiState.value.tailorAnalysis ?: return
        val item = analysis.suggestions.firstOrNull { it.id == itemId } ?: return
        val updatedItems = analysis.suggestions.map {
            if (it.id == itemId) it.copy(decision = SuggestionDecision.ACCEPTED) else it
        }
        _uiState.update { state ->
            val current = state.workingResume ?: return@update state
            val updatedResume = applySingleSuggestion(current, item.category, item.originalText, item.suggestedText)
            state.copy(
                workingResume = updatedResume,
                tailorAnalysis = analysis.copy(suggestions = updatedItems)
            )
        }
    }

    fun rejectSuggestionItem(itemId: String) {
        _uiState.update { state ->
            val analysis = state.tailorAnalysis ?: return@update state
            val updated = analysis.suggestions.map {
                if (it.id == itemId) it.copy(decision = SuggestionDecision.REJECTED) else it
            }
            state.copy(tailorAnalysis = analysis.copy(suggestions = updated))
        }
    }

    fun editSuggestionItem(itemId: String, newText: String) {
        _uiState.update { state ->
            val analysis = state.tailorAnalysis ?: return@update state
            val updated = analysis.suggestions.map {
                if (it.id == itemId) it.copy(suggestedText = newText) else it
            }
            state.copy(tailorAnalysis = analysis.copy(suggestions = updated))
        }
    }

    private fun applySingleSuggestion(
        doc: ResumeDocument,
        category: String,
        original: String,
        suggested: String
    ): ResumeDocument {
        val cleanSuggested = suggested.trim()
        val cleanOrig = original.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim()
        return when (category) {
            "summary" -> doc.copy(summary = cleanSuggested)
            "technical_skill" -> doc.copy(
                skills = doc.skills.copy(
                    technicalSkills = (doc.skills.technicalSkills + cleanSuggested).distinctBy { it.lowercase() }
                )
            )
            "soft_skill" -> doc.copy(
                skills = doc.skills.copy(
                    softSkills = (doc.skills.softSkills + cleanSuggested).distinctBy { it.lowercase() }
                )
            )
            "bullet" -> {
                var replaced = false
                val updatedExps = doc.experiences.map { exp ->
                    val newBullets = exp.bullets.map { b ->
                        if (!replaced && cleanOrig.isNotBlank() && b.trim().equals(cleanOrig, ignoreCase = true)) {
                            replaced = true
                            cleanSuggested
                        } else b
                    }
                    exp.copy(bullets = newBullets)
                }
                if (replaced || doc.experiences.isEmpty()) doc.copy(experiences = updatedExps)
                else {
                    val first = doc.experiences.first()
                    doc.copy(
                        experiences = listOf(first.copy(bullets = first.bullets + cleanSuggested)) +
                            doc.experiences.drop(1)
                    )
                }
            }
            else -> doc.copy(
                summary = if (doc.summary.isNotBlank() && cleanOrig.isNotBlank() && doc.summary.contains(cleanOrig)) {
                    doc.summary.replace(cleanOrig, cleanSuggested)
                } else doc.summary
            )
        }
    }

    /**
     * Step 6: Save as a brand-new editable copy (or tailored child version).
     * NEVER overwrites the original imported file or master resume.
     */
    fun saveAsNewVersion(
        versionLabel: String,
        onSaved: (String) -> Unit = {}
    ) {
        val current = _uiState.value.workingResume ?: return
        val parent = _uiState.value.sourceMasterResume
        val jobTitle = _uiState.value.targetJobTitle.trim()
        viewModelScope.launch {
            val baseName = parent?.title
                ?: current.sourceFileName.substringBeforeLast('.').replace('_', ' ').trim()
                    .ifBlank { current.title.ifBlank { "Imported Resume" } }
            val newTitle = when {
                jobTitle.isNotBlank() -> "$baseName — $jobTitle"
                versionLabel.isNotBlank() -> "$baseName ($versionLabel)"
                else -> "$baseName (Editable Copy)"
            }
            val safeCopy = current.copy(
                id = UUID.randomUUID().toString(),
                title = newTitle,
                parentResumeId = parent?.id ?: current.parentResumeId,
                versionLabel = versionLabel.ifBlank { if (parent != null) "Tailored" else "Imported Copy" },
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            repository.saveResume(safeCopy)
            _uiState.update {
                it.copy(
                    workingResume = safeCopy,
                    savedEditableResumeId = safeCopy.id,
                    infoMessage = "Saved \"$newTitle\" as a separate copy. Your original resume remains untouched."
                )
            }
            onSaved(safeCopy.id)
        }
    }

    fun exportPdfToUri(context: Context, destinationUri: Uri) {
        val doc = _uiState.value.workingResume ?: return
        val format = _uiState.value.dateFormat
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val temp = ResumePdfGenerator.generateToCacheFile(context, doc, format)
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        FileInputStream(temp).use { input -> input.copyTo(out) }
                    } ?: error("Unable to write PDF to the selected location.")
                }
            }
            _uiState.update { state ->
                res.fold(
                    onSuccess = { state.copy(isBusy = false, infoMessage = "Exported new A4 PDF with selectable text.") },
                    onFailure = { state.copy(isBusy = false, errorMessage = it.message ?: "Failed to export PDF.") }
                )
            }
        }
    }

    fun sharePdf(context: Context) {
        val doc = _uiState.value.workingResume ?: return
        val format = _uiState.value.dateFormat
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val file = ResumePdfGenerator.generateToCacheFile(context, doc, format)
                    check(file.exists() && file.length() > 0L) { "Generated PDF is empty." }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            res.fold(
                onSuccess = { uri ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "${doc.personalInfo.fullName.ifBlank { doc.title }} - Resume")
                        clipData = ClipData.newRawUri("Resume PDF", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(intent, "Share Exported Resume PDF").apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(chooser)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Unable to share PDF.") }
                }
            )
        }
    }
}
