package com.example.ui.screens.coverletter

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiCoverLetterHelper
import com.example.data.model.CoverLetterAction
import com.example.data.model.CoverLetterDocument
import com.example.data.model.ResumeTemplateId
import com.example.domain.DateFormatter
import com.example.ui.components.EditorialCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldOnTertiaryContainer
import com.example.ui.theme.GoldTertiaryContainer
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CoverLetterScreen(
    viewModel: CoverLetterViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var deleteTarget by remember { mutableStateOf<CoverLetterDocument?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportPdfToUri(context, uri)
    }

    BackHandler(enabled = state.mode == CoverLetterMode.EDITOR) {
        viewModel.backToList()
    }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val msg = state.statusMessage ?: state.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Cover Letter?") },
            text = {
                Text(
                    "\"${target.jobTitle.ifBlank { "Untitled" }} — ${target.companyName.ifBlank { "Company" }}\" will be removed. Your saved resumes remain untouched."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSaved(target.id)
                        deleteTarget = null
                    },
                    modifier = Modifier.testTag("cover_letter_confirm_delete")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (state.mode == CoverLetterMode.LIST) "Cover Letters" else "Cover Letter Editor",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.mode == CoverLetterMode.LIST) "Optional • Singapore English • A4 PDF"
                            else if (state.hasUnsavedChanges) "Unsaved changes" else "Saved separately from resumes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.mode == CoverLetterMode.EDITOR) viewModel.backToList() else onBack()
                        },
                        modifier = Modifier.testTag("cover_letter_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.mode == CoverLetterMode.EDITOR) {
                        IconButton(
                            onClick = { viewModel.togglePreview() },
                            modifier = Modifier.testTag("cover_letter_toggle_preview")
                        ) {
                            Icon(
                                imageVector = if (state.showPreview) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                                contentDescription = if (state.showPreview) "Back to editor" else "Preview A4 letter"
                            )
                        }
                        IconButton(
                            onClick = { viewModel.saveCoverLetter() },
                            modifier = Modifier.testTag("cover_letter_save_icon")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = "Save cover letter")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (state.mode == CoverLetterMode.LIST) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.startNew() },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text("New Cover Letter") },
                    modifier = Modifier.testTag("cover_letter_new_fab")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.mode == CoverLetterMode.LIST -> {
                    CoverLetterListView(
                        letters = state.savedCoverLetters,
                        resumesById = state.savedResumes.associate { it.id to it.title },
                        onNew = { viewModel.startNew() },
                        onOpen = { viewModel.openSaved(it) },
                        onDelete = { deleteTarget = it }
                    )
                }
                else -> {
                    CoverLetterEditorView(
                        state = state,
                        onSelectResume = viewModel::selectResume,
                        onSelectTemplate = viewModel::selectTemplate,
                        onJobTitleChange = viewModel::updateJobTitle,
                        onCompanyNameChange = viewModel::updateCompanyName,
                        onJobDescriptionChange = viewModel::updateJobDescription,
                        onCompanyInfoChange = viewModel::updateCompanyInfo,
                        onHiringManagerChange = viewModel::updateHiringManager,
                        onAdditionalHighlightsChange = viewModel::updateAdditionalHighlights,
                        onContentChange = viewModel::updateContent,
                        onToggleOptional = viewModel::toggleOptionalFields,
                        onRunAi = viewModel::runAiAction,
                        onCopyText = {
                            if (state.draft.content.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(state.draft.content))
                                scope.launch { snackbarHostState.showSnackbar("Cover letter copied to clipboard.") }
                            } else {
                                scope.launch { snackbarHostState.showSnackbar("Nothing to copy yet.") }
                            }
                        },
                        onSave = viewModel::saveCoverLetter,
                        onExportPdf = { savePdfLauncher.launch(viewModel.suggestedFileName()) },
                        onSharePdf = { viewModel.sharePdf(context) },
                        onTogglePreview = viewModel::togglePreview
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverLetterListView(
    letters: List<CoverLetterDocument>,
    resumesById: Map<String, String>,
    onNew: () -> Unit,
    onOpen: (CoverLetterDocument) -> Unit,
    onDelete: (CoverLetterDocument) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "AI Cover Letter Generator",
                subtitle = "Create personalised, factual Singapore cover letters linked to any resume — or completely standalone."
            )
        }

        if (letters.isEmpty()) {
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MailOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No cover letters saved yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tailor one A4 cover letter per role using your actual experience. Creating a cover letter is always optional and never modifies your resumes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onNew,
                            modifier = Modifier.testTag("cover_letter_empty_create_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create Cover Letter")
                        }
                    }
                }
            }
        } else {
            items(letters, key = { it.id }) { doc ->
                val linkedTitle = doc.resumeId?.let { resumesById[it] }
                val words = remember(doc.content) { AiCoverLetterHelper.countWords(doc.content) }
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(doc) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.jobTitle.ifBlank { "Untitled Application" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = doc.companyName.ifBlank { "Company" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = if (linkedTitle != null) "Resume: ${linkedTitle.take(18)}" else "Standalone",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "$words words • ${DateFormatter.formatRelativeTimestamp(doc.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDelete(doc) },
                            modifier = Modifier.testTag("cover_letter_delete_${doc.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete cover letter",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverLetterEditorView(
    state: CoverLetterUiState,
    onSelectResume: (String?) -> Unit,
    onSelectTemplate: (ResumeTemplateId) -> Unit,
    onJobTitleChange: (String) -> Unit,
    onCompanyNameChange: (String) -> Unit,
    onJobDescriptionChange: (String) -> Unit,
    onCompanyInfoChange: (String) -> Unit,
    onHiringManagerChange: (String) -> Unit,
    onAdditionalHighlightsChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onToggleOptional: () -> Unit,
    onRunAi: (CoverLetterAction) -> Unit,
    onCopyText: () -> Unit,
    onSave: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onTogglePreview: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (state.showPreview) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = "A4 Preview • ${state.effectiveTemplateId.displayName}",
                    containerColor = SuccessContainer,
                    contentColor = SuccessGreen
                )
                TextButton(onClick = onTogglePreview) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Text")
                }
            }
            Text(
                text = "PDF typography matches ${if (state.selectedResume != null) "your linked resume template." else "the selected style below."}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ResumeTemplateId.entries) { template ->
                    FilterChip(
                        selected = state.effectiveTemplateId == template,
                        onClick = { onSelectTemplate(template) },
                        enabled = state.selectedResume == null,
                        label = { Text(template.displayName) }
                    )
                }
            }
            CoverLetterPreviewCard(
                coverLetter = state.draft,
                resume = state.selectedResume,
                templateId = state.effectiveTemplateId
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSharePdf,
                    enabled = !state.isExporting,
                    modifier = Modifier.weight(1f).testTag("cover_letter_preview_share_pdf")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF")
                }
                Button(
                    onClick = onExportPdf,
                    enabled = !state.isExporting,
                    modifier = Modifier.weight(1f).testTag("cover_letter_preview_export_pdf")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
            }
            Spacer(Modifier.height(20.dp))
            return@Column
        }

        // 1. Optional Resume Selection
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Source Resume (Optional)", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Select a saved resume to ground the letter in your actual experience, or leave blank to draft independently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.draft.resumeId == null,
                            onClick = { onSelectResume(null) },
                            label = { Text("None (Standalone)") },
                            modifier = Modifier.testTag("cover_letter_resume_none")
                        )
                    }
                    items(state.savedResumes, key = { it.id }) { resume ->
                        FilterChip(
                            selected = state.draft.resumeId == resume.id,
                            onClick = { onSelectResume(resume.id) },
                            label = { Text(resume.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("cover_letter_resume_${resume.id}")
                        )
                    }
                }
            }
        }

        // 2. Job Application Details
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Target Role Details", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = state.draft.jobTitle,
                    onValueChange = onJobTitleChange,
                    label = { Text("Target Job Title *") },
                    placeholder = { Text("e.g. Senior Business Analyst") },
                    singleLine = true,
                    isError = state.jobTitleError != null,
                    supportingText = state.jobTitleError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("cover_letter_job_title_input")
                )
                OutlinedTextField(
                    value = state.draft.companyName,
                    onValueChange = onCompanyNameChange,
                    label = { Text("Company Name *") },
                    placeholder = { Text("e.g. DBS Bank / GovTech Singapore") },
                    singleLine = true,
                    isError = state.companyNameError != null,
                    supportingText = state.companyNameError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("cover_letter_company_input")
                )
                OutlinedTextField(
                    value = state.draft.jobDescription,
                    onValueChange = onJobDescriptionChange,
                    label = { Text("Job Description *") },
                    placeholder = { Text("Paste key responsibilities, requirements, and skills...") },
                    minLines = 4,
                    maxLines = 8,
                    isError = state.jobDescriptionError != null,
                    supportingText = state.jobDescriptionError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("cover_letter_jd_input")
                )

                TextButton(
                    onClick = onToggleOptional,
                    modifier = Modifier.testTag("cover_letter_optional_toggle")
                ) {
                    Icon(
                        imageVector = if (state.showOptionalFields) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.showOptionalFields) "Hide optional details" else "Add optional details (company info, hiring manager, highlights)")
                }

                AnimatedVisibility(visible = state.showOptionalFields) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = state.draft.hiringManagerName,
                            onValueChange = onHiringManagerChange,
                            label = { Text("Hiring Manager's Name (Optional)") },
                            placeholder = { Text("e.g. Ms Tan Mei Ling") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("cover_letter_manager_input")
                        )
                        OutlinedTextField(
                            value = state.draft.companyInfo,
                            onValueChange = onCompanyInfoChange,
                            label = { Text("Company Website or Information (Optional)") },
                            placeholder = { Text("Share verified facts about the company or team") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("cover_letter_company_info_input")
                        )
                        OutlinedTextField(
                            value = state.draft.additionalHighlights,
                            onValueChange = onAdditionalHighlightsChange,
                            label = { Text("Additional Highlights (Optional)") },
                            placeholder = { Text("Specific projects, availability, or motivation to emphasise") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("cover_letter_highlights_input")
                        )
                    }
                }

                Button(
                    onClick = { onRunAi(CoverLetterAction.GENERATE) },
                    enabled = !state.isGenerating,
                    modifier = Modifier.fillMaxWidth().testTag("cover_letter_generate_button")
                ) {
                    if (state.isGenerating && state.activeAction == CoverLetterAction.GENERATE) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generating...")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate Cover Letter with AI")
                    }
                }
                Text(
                    text = "Uses Singapore English (UK spelling) • Target 250–400 words • Never fabricates facts.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. AI Notes (factual confirmation reminders)
        if (state.aiNotes.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = GoldTertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "AI Notes — Please Review",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldOnTertiaryContainer
                    )
                    state.aiNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = GoldOnTertiaryContainer
                        )
                    }
                }
            }
        }

        // 4. Editable Cover Letter + 7 Action Controls
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cover Letter Draft", style = MaterialTheme.typography.titleSmall)
                    val inRange = state.wordCount in 250..400
                    StatusPill(
                        text = "${state.wordCount} words (250–400)",
                        containerColor = if (inRange) SuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (inRange) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = state.draft.content,
                    onValueChange = onContentChange,
                    placeholder = { Text("Generate with AI above or type your cover letter here. You can edit every word before saving or exporting.") },
                    minLines = 10,
                    maxLines = 22,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .testTag("cover_letter_content_input")
                )

                Text("AI Refinement Actions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AssistChip(
                        onClick = { onRunAi(CoverLetterAction.REGENERATE) },
                        enabled = !state.isGenerating,
                        leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Regenerate") },
                        modifier = Modifier.testTag("cover_letter_regenerate_chip")
                    )
                    AssistChip(
                        onClick = { onRunAi(CoverLetterAction.IMPROVE_TONE) },
                        enabled = !state.isGenerating && state.draft.content.isNotBlank(),
                        leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Improve Tone") },
                        modifier = Modifier.testTag("cover_letter_tone_chip")
                    )
                    AssistChip(
                        onClick = { onRunAi(CoverLetterAction.MAKE_CONCISE) },
                        enabled = !state.isGenerating && state.draft.content.isNotBlank(),
                        leadingIcon = { Icon(Icons.Outlined.Compress, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Make Concise") },
                        modifier = Modifier.testTag("cover_letter_concise_chip")
                    )
                    AssistChip(
                        onClick = { onRunAi(CoverLetterAction.IMPROVE_PERSONALISATION) },
                        enabled = !state.isGenerating && state.draft.content.isNotBlank(),
                        leadingIcon = { Icon(Icons.Outlined.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Personalise") },
                        modifier = Modifier.testTag("cover_letter_personalise_chip")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Copy / Save / Preview / Export / Share
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCopyText,
                        modifier = Modifier.testTag("cover_letter_copy_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Text")
                    }
                    OutlinedButton(
                        onClick = onTogglePreview,
                        modifier = Modifier.testTag("cover_letter_preview_button")
                    ) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview A4")
                    }
                    OutlinedButton(
                        onClick = onSave,
                        modifier = Modifier.testTag("cover_letter_save_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSharePdf,
                        enabled = !state.isExporting && state.draft.content.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("cover_letter_share_pdf_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                    Button(
                        onClick = onExportPdf,
                        enabled = !state.isExporting && state.draft.content.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("cover_letter_export_pdf_button")
                    ) {
                        if (state.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
