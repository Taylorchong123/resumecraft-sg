package com.example.ui.screens.preview

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsDataStore
import com.example.data.model.DateFormatPreference
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.repository.ResumeRepository
import com.example.pdf.ResumePdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream

data class PreviewUiState(
    val isLoading: Boolean = true,
    val resume: ResumeDocument? = null,
    val dateFormat: DateFormatPreference = DateFormatPreference.MMM_YYYY,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isExporting: Boolean = false
)

class ResumePreviewViewModel(
    private val resumeId: String,
    private val repository: ResumeRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val status = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)
    private val exporting = MutableStateFlow(false)

    val uiState: StateFlow<PreviewUiState> = combine(
        repository.observeResume(resumeId),
        settingsDataStore.preferencesFlow,
        status,
        error,
        exporting
    ) { resume, prefs, msg, err, exp ->
        PreviewUiState(
            isLoading = false,
            resume = resume,
            dateFormat = prefs.dateFormatPreference,
            statusMessage = msg,
            errorMessage = err,
            isExporting = exp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PreviewUiState()
    )

    fun switchTemplate(templateId: ResumeTemplateId) {
        viewModelScope.launch { repository.updateTemplate(resumeId, templateId) }
    }

    fun clearFeedback() {
        status.value = null
        error.value = null
    }

    fun savePdfToUri(context: Context, destinationUri: Uri) {
        val doc = uiState.value.resume ?: return
        val format = uiState.value.dateFormat
        exporting.value = true
        error.value = null
        status.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val tempFile = ResumePdfGenerator.generateToCacheFile(context, doc, format)
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        FileInputStream(tempFile).use { input -> input.copyTo(out) }
                    } ?: error("Unable to write to the selected location.")
                }
            }
            exporting.value = false
            result.fold(
                onSuccess = { status.value = "A4 PDF saved with selectable text." },
                onFailure = { error.value = it.message ?: "Failed to save PDF." }
            )
        }
    }

    fun sharePdf(context: Context) {
        val doc = uiState.value.resume ?: return
        val format = uiState.value.dateFormat
        exporting.value = true
        error.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val file = ResumePdfGenerator.generateToCacheFile(context, doc, format)
                    check(file.exists() && file.length() > 0L) { "Generated PDF file is empty." }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            exporting.value = false
            result.fold(
                onSuccess = { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "${doc.personalInfo.fullName.ifBlank { doc.title }} - Resume")
                        clipData = ClipData.newRawUri("Resume PDF", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Share Resume PDF").apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(chooser)
                    }.onFailure {
                        error.value = "No app available to share PDF."
                    }
                },
                onFailure = { error.value = it.message ?: "Failed to generate PDF." }
            )
        }
    }

    fun openPdfExternal(context: Context) {
        val doc = uiState.value.resume ?: return
        val format = uiState.value.dateFormat
        exporting.value = true
        error.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val file = ResumePdfGenerator.generateToCacheFile(context, doc, format)
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            exporting.value = false
            result.fold(
                onSuccess = { uri ->
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(viewIntent)
                    }.onFailure {
                        error.value = "No PDF viewer app found. Use Download or Share instead."
                    }
                },
                onFailure = { error.value = it.message ?: "Failed to open PDF." }
            )
        }
    }
}
