package com.example.ui.screens.ats

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EditorialCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtsCheckerScreen(
    viewModel: AtsCheckerViewModel,
    onBack: () -> Unit,
    onOpenResumes: () -> Unit,
    onEditResume: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Zero-permission Storage Access Framework document picker (Google Play compliant).
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importResumeFile(context, uri)
        }
    }

    val supportedMimeTypes = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "text/plain",
        "text/markdown",
        "application/json"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ATS Resume Checker") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text("1. Choose Resume Source", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AtsResumeSourceMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.sourceMode == mode,
                                onClick = { viewModel.setSourceMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AtsResumeSourceMode.entries.size
                                ),
                                modifier = Modifier.testTag("ats_source_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }

                if (state.sourceMode == AtsResumeSourceMode.SAVED) {
                    item {
                        if (state.resumes.isEmpty()) {
                            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text("No saved resumes yet", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Create a resume inside ResumeCraft SG or switch to Upload File to check an existing PDF, DOCX, or TXT resume.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = onOpenResumes) { Text("My Resumes") }
                                        OutlinedButton(onClick = { viewModel.setSourceMode(AtsResumeSourceMode.UPLOADED) }) {
                                            Text("Upload File")
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.resumes, key = { it.id }) { resume ->
                                    FilterChip(
                                        selected = resume.id == state.selectedResumeId,
                                        onClick = { viewModel.selectResume(resume.id) },
                                        label = { Text(resume.title) },
                                        modifier = Modifier.testTag("ats_saved_resume_${resume.id}")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        EditorialCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val uploaded = state.uploadedResume
                                if (uploaded == null && !state.uploadLoading) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.UploadFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Upload an existing resume", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Supports PDF (selectable text), DOCX, TXT/MD, or ResumeCraft SG JSON backup.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { filePickerLauncher.launch(supportedMimeTypes) },
                                        modifier = Modifier.fillMaxWidth().testTag("ats_upload_file_button")
                                    ) {
                                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Select Resume File")
                                    }
                                } else if (state.uploadLoading) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text("Extracting readable text locally…", style = MaterialTheme.typography.bodyMedium)
                                    }
                                } else if (uploaded != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = uploaded.fileType.badge,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(uploaded.fileName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${uploaded.wordCount} words extracted",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = viewModel::clearUploadedResume) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove uploaded file")
                                        }
                                    }

                                    uploaded.extractionWarning?.let { warning ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = WarningContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(warning, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        TextButton(onClick = viewModel::toggleExtractedPreview) {
                                            Text(if (state.showExtractedPreview) "Hide Parsed Text" else "Preview Parsed Text")
                                        }
                                        TextButton(onClick = { filePickerLauncher.launch(supportedMimeTypes) }) {
                                            Text("Replace File")
                                        }
                                    }

                                    AnimatedVisibility(visible = state.showExtractedPreview) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = uploaded.extractedText.take(1500),
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }

                                state.uploadError?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("2. Target Job Description", style = MaterialTheme.typography.titleMedium)
                        if (state.jobDescription.isNotBlank()) {
                            TextButton(onClick = viewModel::clearJobDescription) { Text("Clear") }
                        }
                    }
                    OutlinedTextField(
                        value = state.jobDescription,
                        onValueChange = viewModel::updateJobDescription,
                        placeholder = {
                            Text("Paste the job title, responsibilities, required skills, and qualifications here…")
                        },
                        minLines = 5,
                        maxLines = 10,
                        supportingText = {
                            Text(
                                if (state.jobDescription.isBlank()) {
                                    "Optional for structure & parsing check; recommended for full 7-point alignment analysis."
                                } else {
                                    "${state.jobDescription.trim().split(Regex("\\s+")).count()} words pasted"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ats_jd_input")
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = viewModel::runLocalCheck,
                            enabled = state.hasActiveSource,
                            modifier = Modifier.weight(1f).testTag("ats_run_check_button")
                        ) {
                            Icon(Icons.Outlined.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyse Resume")
                        }
                        OutlinedButton(
                            onClick = viewModel::runAiDeepReview,
                            enabled = state.hasActiveSource && !state.aiLoading,
                            modifier = Modifier.weight(1f).testTag("ats_ai_review_button")
                        ) {
                            if (state.aiLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Gemini Review")
                        }
                    }
                }

                state.aiError?.let { err ->
                    item {
                        EditorialCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = ErrorContainer.copy(alpha = 0.65f),
                            borderColor = ErrorRed.copy(alpha = 0.4f)
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(err, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                state.aiReview?.let { review ->
                    item { AtsGeminiReviewCard(review) }
                }

                state.localReport?.let { report ->
                    item {
                        AtsOverallScoreCard(
                            report = report,
                            editableResumeId = state.editableSavedResumeId,
                            onEditResume = onEditResume
                        )
                    }
                    item { AtsCategoryBreakdownCard(report) }
                    if (report.matchedKeywords.isNotEmpty() || report.missingKeywords.isNotEmpty() || report.stuffedKeywords.isNotEmpty()) {
                        item { AtsKeywordsCard(report) }
                    }
                    item { AtsSectionsAttentionCard(report) }
                    if (report.improvements.isNotEmpty()) {
                        item { AtsImprovementsCard(report) }
                    }
                    item { AtsSingaporeChecksCard(report) }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
