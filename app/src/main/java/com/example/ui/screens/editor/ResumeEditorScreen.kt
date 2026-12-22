package com.example.ui.screens.editor

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Reorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ResumeTemplateId
import com.example.ui.components.EditorialCard
import com.example.ui.components.SideBySideSuggestionItemCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen

private val editorSteps = listOf(
    "Personal",
    "Summary",
    "Experience",
    "Education",
    "Skills",
    "Certifications",
    "Projects",
    "Languages",
    "Additional"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeEditorScreen(
    viewModel: ResumeEditorViewModel,
    onBack: () -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showTemplatePicker by remember { mutableStateOf(false) }
    var showSectionsManager by remember { mutableStateOf(false) }
    var showOriginalReference by remember { mutableStateOf(false) }

    BackHandler {
        viewModel.flushSave(onBack)
    }

    if (showTemplatePicker && state.resume != null) {
        val currentTemplate = state.resume!!.templateId
        AlertDialog(
            onDismissRequest = { showTemplatePicker = false },
            title = { Text("Switch Template") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "All your resume information stays intact when switching templates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ResumeTemplateId.entries.forEach { template ->
                        val selected = template == currentTemplate
                        FilterChip(
                            selected = selected,
                            onClick = {
                                viewModel.updateTemplate(template)
                                showTemplatePicker = false
                            },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(template.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(template.industryTag, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplatePicker = false }) { Text("Close") }
            }
        )
    }

    if (showSectionsManager && state.resume != null) {
        val doc = state.resume!!
        val spec = com.example.domain.TemplateSpec.forTemplate(doc.templateId)
        val ordered = if (doc.sectionOrder.isEmpty()) spec.sectionOrder else {
            val mapped = doc.sectionOrder.mapNotNull { n -> com.example.domain.ResumeSectionKey.entries.firstOrNull { it.name == n } }.distinct()
            mapped + spec.sectionOrder.filterNot { it in mapped }
        }
        val defaultNames = spec.sectionOrder.map { it.name }
        AlertDialog(
            onDismissRequest = { showSectionsManager = false },
            title = { Text("Reorder or Hide Sections") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Rearrange or hide sections for both Preview and A4 PDF export. Hidden data is never deleted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ordered.forEachIndexed { idx, key ->
                        val isHidden = doc.hiddenSections.contains(key.name)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = spec.headingFor(key),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isHidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = idx > 0,
                                onClick = { viewModel.moveSection(key.name, -1, defaultNames) }
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move section up", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                enabled = idx < ordered.lastIndex,
                                onClick = { viewModel.moveSection(key.name, 1, defaultNames) }
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move section down", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.toggleSectionHidden(key.name) }) {
                                Icon(
                                    if (isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (isHidden) "Show section" else "Hide section",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSectionsManager = false }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.resetSectionLayout() }) { Text("Reset Default") }
            }
        )
    }

    if (showOriginalReference && state.resume != null) {
        val doc = state.resume!!
        AlertDialog(
            onDismissRequest = { showOriginalReference = false },
            title = { Text("Original Imported Reference") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (doc.sourceFileName.isNotBlank()) {
                        Text(
                            "Source file: ${doc.sourceFileName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = doc.originalExtractedText.ifBlank { "No original reference text recorded." },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showOriginalReference = false }) { Text("Close") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.resume?.title ?: "Resume Editor",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.completion?.percent ?: 0}% complete • ${state.saveStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.flushSave(onBack) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    state.resume?.let { doc ->
                        if (doc.originalExtractedText.isNotBlank()) {
                            IconButton(
                                onClick = { showOriginalReference = true },
                                modifier = Modifier.testTag("editor_original_reference_button")
                            ) {
                                Icon(Icons.Outlined.CompareArrows, contentDescription = "View original imported resume")
                            }
                        }
                        IconButton(
                            onClick = { showSectionsManager = true },
                            modifier = Modifier.testTag("editor_manage_sections_button")
                        ) {
                            Icon(Icons.Outlined.Reorder, contentDescription = "Reorder or hide sections")
                        }
                        TextButton(
                            onClick = { viewModel.flushSave { onOpenPreview(doc.id) } },
                            modifier = Modifier.testTag("editor_preview_pdf_button")
                        ) {
                            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Preview")
                        }
                    }
                }
            )
        },
        bottomBar = {
            state.resume?.let { doc ->
                Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = viewModel::previousStep,
                                enabled = state.currentStep > 0,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Previous")
                            }
                            if (state.currentStep < editorSteps.lastIndex) {
                                Button(
                                    onClick = viewModel::nextStep,
                                    modifier = Modifier.weight(1f).testTag("editor_next_step_button")
                                ) {
                                    Text(
                                        text = "Next: ${editorSteps[state.currentStep + 1]}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.flushSave { onOpenPreview(doc.id) } },
                                    modifier = Modifier.weight(1f).testTag("editor_finish_preview_button")
                                ) {
                                    Text("Preview & Export")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.notFound || state.resume == null -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Resume not found", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onBack) { Text("Go back") }
                }
            }
            else -> {
                val resume = state.resume!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LinearProgressIndicator(
                        progress = { (state.completion?.percent ?: 0) / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(editorSteps) { index, label ->
                            val isDone = state.completion?.sections?.getOrNull(index)?.isComplete == true
                            FilterChip(
                                selected = state.currentStep == index,
                                onClick = { viewModel.goToStep(index) },
                                label = { Text("${index + 1}. $label") },
                                leadingIcon = if (isDone) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                } else null
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Template: ${resume.templateId.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = { showTemplatePicker = true },
                                modifier = Modifier.testTag("editor_switch_template_button")
                            ) {
                                Text("Switch template")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Step ${state.currentStep + 1} of ${editorSteps.size}: ${editorSteps[state.currentStep]}",
                                style = MaterialTheme.typography.titleLarge
                            )
                            if (state.currentStep > 0) {
                                StatusPill(text = "Optional")
                            }
                        }

                        // Inline AI Feedback Card (side-by-side comparison, Accept/Reject/Edit per item)
                        InlineAiCard(
                            aiState = state.aiState,
                            onAcceptItem = viewModel::acceptAiItem,
                            onRejectItem = viewModel::rejectAiItem,
                            onEditItem = viewModel::editAiItem,
                            onApply = viewModel::acceptAiSuggestion,
                            onDismiss = viewModel::dismissAi
                        )

                        when (state.currentStep) {
                            0 -> PersonalInfoStep(resume, viewModel)
                            1 -> SummaryStep(resume, viewModel)
                            2 -> WorkExperienceStep(resume, viewModel)
                            3 -> EducationStep(resume, viewModel)
                            4 -> SkillsStep(resume, viewModel)
                            5 -> CertificationsStep(resume, viewModel)
                            6 -> ProjectsStep(resume, viewModel)
                            7 -> LanguagesStep(resume, viewModel)
                            8 -> AdditionalInfoStep(resume, viewModel)
                        }

                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineAiCard(
    aiState: InlineAiState,
    onAcceptItem: (String) -> Unit,
    onRejectItem: (String) -> Unit,
    onEditItem: (String, String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    when (aiState) {
        InlineAiState.Idle -> Unit
        InlineAiState.Loading -> {
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Drafting with Gemini (grounded in your facts)…", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is InlineAiState.Error -> {
            EditorialCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = ErrorContainer.copy(alpha = 0.65f),
                borderColor = ErrorRed.copy(alpha = 0.4f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Assistant Unavailable", style = MaterialTheme.typography.titleSmall, color = ErrorRed)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                        Text("Dismiss")
                    }
                }
            }
        }
        is InlineAiState.Ready -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Review — ${aiState.task.label}", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                        if (aiState.result.overviewNote.isNotBlank()) {
                            Text(aiState.result.overviewNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close AI review", modifier = Modifier.size(18.dp))
                    }
                }

                aiState.result.items.forEach { item ->
                    SideBySideSuggestionItemCard(
                        item = item,
                        onAccept = onAcceptItem,
                        onReject = onRejectItem,
                        onEdit = onEditItem
                    )
                }

                if (aiState.result.followUpQuestions.isNotEmpty()) {
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Missing facts to verify:", style = MaterialTheme.typography.labelMedium)
                            aiState.result.followUpQuestions.forEach { q ->
                                Text("• $q", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Close")
                    }
                    Button(onClick = onApply, modifier = Modifier.weight(1f)) {
                        Text("Apply Accepted")
                    }
                }
            }
        }
    }
}
