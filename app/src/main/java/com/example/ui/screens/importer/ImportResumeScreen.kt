package com.example.ui.screens.importer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportResumeScreen(
    viewModel: ImportResumeViewModel,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handleUploadedUri(context, uri)
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdfToUri(context, uri)
        }
    }

    BackHandler {
        if (state.step == ImportStep.UPLOAD) onBack() else viewModel.previousStep()
    }

    LaunchedEffect(state.infoMessage) {
        val msg = state.infoMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Import Existing Resume",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Step ${state.step.index + 1} of 6 • ${state.step.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (state.step == ImportStep.UPLOAD) onBack() else viewModel.previousStep() },
                        modifier = Modifier.testTag("import_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.step != ImportStep.UPLOAD) {
                        OutlinedButton(
                            onClick = { viewModel.previousStep() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Previous", maxLines = 1)
                        }
                    }
                    when (state.step) {
                        ImportStep.UPLOAD -> {
                            Button(
                                onClick = {
                                    filePickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                        )
                                    )
                                },
                                enabled = !state.isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Choose PDF / DOCX", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        ImportStep.EXTRACT -> {
                            Button(
                                onClick = { viewModel.organiseExtractedResume() },
                                enabled = !state.isBusy && state.rawTextEdited.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Extract & Review", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        ImportStep.REVIEW, ImportStep.TAILOR, ImportStep.TEMPLATE -> {
                            val next = ImportStep.entries[state.step.index + 1]
                            Button(
                                onClick = { viewModel.nextStep() },
                                enabled = state.workingResume != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Next: ${next.shortLabel}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                        ImportStep.EXPORT -> {
                            Button(
                                onClick = {
                                    viewModel.saveAsNewVersion(
                                        versionLabel = if (state.sourceMasterResume != null) "Tailored" else "Imported Copy",
                                        onSaved = onOpenEditor
                                    )
                                },
                                enabled = state.workingResume != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save & Edit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 6-Step Chip Navigation Strip
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ImportStep.entries) { step ->
                    val reachable = when (step) {
                        ImportStep.UPLOAD -> true
                        ImportStep.EXTRACT -> state.uploadedData != null || state.rawTextEdited.isNotBlank()
                        else -> state.workingResume != null
                    }
                    FilterChip(
                        selected = state.step == step,
                        enabled = reachable,
                        onClick = { viewModel.goToStep(step) },
                        label = { Text("${step.index + 1}. ${step.shortLabel}") }
                    )
                }
            }
            HorizontalDivider()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                err,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed
                            )
                        }
                    }
                }

                when (state.step) {
                    ImportStep.UPLOAD -> ImportStepUpload(
                        state = state,
                        onBrowseFiles = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onDroppedUri = { uri -> viewModel.handleUploadedUri(context, uri) },
                        onSelectExistingMaster = { viewModel.selectExistingMasterResume(it) }
                    )
                    ImportStep.EXTRACT -> ImportStepExtract(
                        state = state,
                        onRawTextChange = viewModel::updateRawText,
                        onRunOcr = viewModel::runOcrForScannedPdf,
                        onOrganiseWithAi = viewModel::organiseExtractedResume
                    )
                    ImportStep.REVIEW -> ImportStepReview(
                        state = state,
                        onTitleChange = viewModel::updateTitle,
                        onPersonalChange = viewModel::updatePersonalInfo,
                        onSummaryChange = viewModel::updateSummary,
                        onDeleteExperience = viewModel::deleteExperience,
                        onImproveSection = viewModel::improveSectionWithAi,
                        onProceedToTailor = { viewModel.goToStep(ImportStep.TAILOR) }
                    )
                    ImportStep.TAILOR -> ImportStepTailor(
                        state = state,
                        onTargetJobTitleChange = viewModel::updateTargetJobTitle,
                        onJobDescriptionChange = viewModel::updateJobDescription,
                        onAnalyseJob = viewModel::analyseAgainstJobDescription,
                        onImproveSection = viewModel::improveSectionWithAi,
                        onAcceptItem = viewModel::acceptSuggestionItem,
                        onRejectItem = viewModel::rejectSuggestionItem,
                        onEditItem = viewModel::editSuggestionItem
                    )
                    ImportStep.TEMPLATE -> ImportStepTemplate(
                        state = state,
                        onSelectTemplate = viewModel::updateTemplate
                    )
                    ImportStep.EXPORT -> ImportStepExport(
                        state = state,
                        onToggleComparison = viewModel::toggleComparison,
                        onSaveEditableCopy = {
                            viewModel.saveAsNewVersion(
                                versionLabel = if (state.sourceMasterResume != null) "Tailored" else "Imported Copy"
                            )
                        },
                        onSaveTailoredVersion = {
                            viewModel.saveAsNewVersion(
                                versionLabel = state.targetJobTitle.ifBlank { "Tailored Version" }
                            )
                        },
                        onOpenFullEditor = onOpenEditor,
                        onExportPdf = {
                            val currentDoc = state.workingResume
                            val safe = (currentDoc?.personalInfo?.fullName?.ifBlank { currentDoc.title } ?: "Resume")
                                .replace(Regex("[^A-Za-z0-9]+"), "_")
                                .trim('_')
                                .ifBlank { "Resume" }
                            savePdfLauncher.launch("${safe}_ResumeCraftSG.pdf")
                        },
                        onSharePdf = { viewModel.sharePdf(context) }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
