package com.example.ui.screens.assistant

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiWritingTask
import com.example.ui.components.EditorialCard
import com.example.ui.components.SideBySideSuggestionItemCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeResume = state.resumes.firstOrNull { it.id == state.selectedResumeId }
    val showRolePicker = (state.selectedTask == AiWritingTask.STAR_METHOD ||
        state.selectedTask == AiWritingTask.MEASURABLE_ACHIEVEMENT) &&
        activeResume != null && activeResume.experiences.isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Resume Assistant") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            if (state.acceptedCount > 0 && activeResume != null) {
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
                            Text(
                                text = "${state.acceptedCount} accepted",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = viewModel::applyAcceptedToResume,
                                modifier = Modifier.testTag("ai_apply_accepted_button")
                            ) {
                                Text("Apply to Resume")
                            }
                        }
                    }
                }
            }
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
                    EditorialCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (state.isFirebaseConnected) SuccessContainer.copy(alpha = 0.4f) else WarningContainer.copy(alpha = 0.55f)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.isFirebaseConnected) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (state.isFirebaseConnected) SuccessGreen else WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isFirebaseConnected) {
                                    "Powered by Gemini via Firebase AI Logic. Strictly factual — never invents achievements, qualifications, or experience."
                                } else {
                                    "Firebase AI Logic is not connected in this build. Your original text is always preserved."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                if (state.resumes.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("1. Select Resume", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { viewModel.prefillFromSelectedResume(onlyIfBlank = false) }) {
                                Text("Load text")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.resumes, key = { it.id }) { resume ->
                                FilterChip(
                                    selected = resume.id == state.selectedResumeId,
                                    onClick = { viewModel.selectResume(resume.id) },
                                    label = { Text(resume.title) }
                                )
                            }
                        }
                    }
                }

                item {
                    Text("2. Choose AI Capability", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiWritingTask.entries.forEach { task ->
                            FilterChip(
                                selected = state.selectedTask == task,
                                onClick = { viewModel.selectTask(task) },
                                label = { Text(task.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.selectedTask.helperText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (showRolePicker) {
                    item {
                        Text("Target Work Experience", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activeResume!!.experiences, key = { it.id }) { exp ->
                                FilterChip(
                                    selected = exp.id == state.selectedExperienceId,
                                    onClick = { viewModel.selectExperience(exp.id) },
                                    label = { Text("${exp.jobTitle} — ${exp.company}") }
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = state.sourceText,
                        onValueChange = viewModel::updateSourceText,
                        label = { Text("Your Factual Input (preserved)") },
                        placeholder = { Text("Paste responsibilities, bullets, or summary text — or leave blank to pull from your selected resume…") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("ai_source_input")
                    )
                }

                if (state.selectedTask == AiWritingTask.TAILOR_TO_JOB || state.selectedTask == AiWritingTask.SUGGEST_SKILLS) {
                    item {
                        OutlinedTextField(
                            value = state.jobDescription,
                            onValueChange = viewModel::updateJobDescription,
                            label = {
                                Text(
                                    if (state.selectedTask == AiWritingTask.TAILOR_TO_JOB) "Paste Job Description"
                                    else "Target Job Description (optional)"
                                )
                            },
                            minLines = 3,
                            maxLines = 7,
                            modifier = Modifier.fillMaxWidth().testTag("ai_jd_input")
                        )
                    }
                }

                item {
                    Button(
                        onClick = viewModel::generate,
                        enabled = !state.isGenerating,
                        modifier = Modifier.fillMaxWidth().testTag("ai_generate_button")
                    ) {
                        if (state.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isGenerating) "Generating with Gemini…" else "Generate Suggestions")
                    }
                }

                state.appliedBanner?.let { banner ->
                    item {
                        StatusPill(banner, SuccessContainer, SuccessGreen, Icons.Outlined.CheckCircle)
                    }
                }

                state.errorMessage?.let { err ->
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

                state.suggestionResult?.let { result ->
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Review Side by Side", style = MaterialTheme.typography.titleLarge)
                                if (result.overviewNote.isNotBlank()) {
                                    Text(
                                        result.overviewNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(onClick = viewModel::acceptAllPending) {
                                Text("Accept all")
                            }
                        }
                    }

                    items(result.items, key = { it.id }) { item ->
                        SideBySideSuggestionItemCard(
                            item = item,
                            onAccept = viewModel::acceptItem,
                            onReject = viewModel::rejectItem,
                            onEdit = viewModel::editItem
                        )
                    }

                    if (result.followUpQuestions.isNotEmpty()) {
                        item {
                            EditorialCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = WarningContainer.copy(alpha = 0.45f)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Details needed for stronger, factual phrasing:",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WarningAmber
                                    )
                                    result.followUpQuestions.forEach { q ->
                                        Text("• $q", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
