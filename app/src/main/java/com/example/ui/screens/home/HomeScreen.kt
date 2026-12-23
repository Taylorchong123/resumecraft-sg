package com.example.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ResumeDocument
import com.example.domain.CompletionCalculator
import com.example.domain.DateFormatter
import com.example.domain.ValidationUtils
import com.example.ui.components.CompletionRing
import com.example.ui.components.EditorialCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldTertiaryContainer
import com.example.ui.theme.GoldOnTertiaryContainer
import com.example.ui.theme.NavyPrimary

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenEditor: (String) -> Unit,
    onOpenPreview: (String) -> Unit,
    onOpenAtsChecker: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenImportResume: () -> Unit,
    onOpenCoverLetter: () -> Unit,
    onOpenMyResumes: () -> Unit,
    onOpenTemplates: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateResumeDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { title ->
                showCreateDialog = false
                viewModel.createNewResume(title, onOpenEditor)
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Welcome Hero Header with Singapore Skyline Banner
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = NavyPrimary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 198.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.img_welcome_banner_1797925708863),
                                contentDescription = "Singapore architectural skyline motif",
                                contentScale = ContentScale.Crop,
                                alpha = 0.9f,
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xF50F2942),
                                                Color(0xCC0F2942),
                                                Color(0x440F2942)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Column {
                                    StatusPill(
                                        text = "SINGAPORE EDITION  •  A4 & ATS",
                                        containerColor = Color.White.copy(alpha = 0.16f),
                                        contentColor = Color.White
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "ResumeCraft SG",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Craft clear, ATS-friendly A4 resumes tailored for Singapore employers.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = NavyPrimary
                                        ),
                                        modifier = Modifier.testTag("home_create_resume_button")
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Create")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenImportResume,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = Color.White
                                        ),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                        modifier = Modifier.testTag("home_import_resume_hero_button")
                                    ) {
                                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import")
                                    }
                                }
                            }
                        }
                    }
                }

                // Resume Completion Progress Card
                item {
                    val featured = state.featuredResume
                    val completion = state.featuredCompletion
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        if (featured != null && completion != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenEditor(featured.id) }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompletionRing(percent = completion.percent, size = 66.dp)
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Resume Completion",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = featured.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    val nextTip = completion.sections.firstOrNull { !it.isComplete }
                                    Text(
                                        text = if (nextTip != null) "Next: ${nextTip.label} — ${nextTip.hint}"
                                        else "All 9 sections complete. Ready to preview & export PDF.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Continue editing",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompletionRing(percent = 0, size = 62.dp)
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Start your first resume",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "All data stays privately on your device. No account required.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Shortcuts: ATS Checker & AI Resume Assistant
                item {
                    SectionHeaderRow(
                        title = "Career Tools",
                        subtitle = "Optimise wording and verify Singapore ATS readiness"
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ToolShortcutCard(
                            title = "ATS Checker",
                            description = "Match JD keywords & format rules",
                            icon = Icons.Outlined.FactCheck,
                            badge = "Instant",
                            onClick = onOpenAtsChecker,
                            modifier = Modifier.weight(1f).testTag("home_ats_shortcut")
                        )
                        ToolShortcutCard(
                            title = "AI Assistant",
                            description = "Polish bullets & SG English",
                            icon = Icons.Outlined.AutoAwesome,
                            badge = "Gemini",
                            onClick = onOpenAiAssistant,
                            modifier = Modifier.weight(1f).testTag("home_ai_shortcut")
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ToolShortcutCard(
                        title = "Import Existing Resume & Tailor with AI",
                        description = "Upload PDF/DOCX, keep original untouched, match any JobStreet/LinkedIn/MyCareersFuture JD",
                        icon = Icons.Outlined.UploadFile,
                        badge = "PDF • DOCX",
                        onClick = onOpenImportResume,
                        modifier = Modifier.fillMaxWidth().testTag("home_import_shortcut")
                    )
                    Spacer(Modifier.height(12.dp))
                    ToolShortcutCard(
                        title = "Cover Letter Generator",
                        description = "Generate personalised, factual Singapore cover letters & export A4 PDF",
                        icon = Icons.Outlined.MailOutline,
                        badge = "Optional",
                        onClick = onOpenCoverLetter,
                        modifier = Modifier.fillMaxWidth().testTag("home_cover_letter_shortcut")
                    )
                }

                // Recent Resumes
                item {
                    SectionHeaderRow(
                        title = "My Recent Resumes",
                        trailing = if (state.resumes.isNotEmpty()) {
                            {
                                TextButton(onClick = onOpenMyResumes) {
                                    Text("View all")
                                }
                            }
                        } else null
                    )
                }

                if (state.resumes.isEmpty()) {
                    item {
                        EditorialCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_empty_resumes_1797925708737),
                                    contentDescription = "No resumes created yet",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(130.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "No resumes saved yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Build a tailored resume from scratch, browse Singapore-ready templates, or explore our labelled Demo Resume.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onOpenTemplates) {
                                        Text("Templates")
                                    }
                                    Button(onClick = { viewModel.loadDemoResume(onOpenEditor) }) {
                                        Text("Load Demo")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(state.resumes.take(4), key = { it.id }) { resume ->
                        RecentResumeCard(
                            resume = resume,
                            onEdit = { onOpenEditor(resume.id) },
                            onPreview = { onOpenPreview(resume.id) }
                        )
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun ToolShortcutCard(
    title: String,
    description: String,
    icon: ImageVector,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    EditorialCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                StatusPill(
                    text = badge,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun RecentResumeCard(
    resume: ResumeDocument,
    onEdit: () -> Unit,
    onPreview: () -> Unit
) {
    val completion = remember(resume) { CompletionCalculator.calculate(resume) }
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = resume.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (resume.isDemo) {
                        Spacer(Modifier.width(6.dp))
                        StatusPill(
                            text = "Demo",
                            containerColor = GoldTertiaryContainer,
                            contentColor = GoldOnTertiaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${resume.templateId.displayName} • ${completion.percent}% • ${DateFormatter.formatRelativeTimestamp(resume.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onPreview, modifier = Modifier.testTag("preview_recent_${resume.id}")) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("PDF")
            }
        }
    }
}

@Composable
fun CreateResumeDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Resume") },
        text = {
            Column {
                Text(
                    text = "Give this resume a name for the role or application (e.g. Software Engineer — GovTech).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text("Resume Title") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("new_resume_title_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validation = ValidationUtils.validateResumeTitle(title)
                    if (validation != null) {
                        error = validation
                    } else {
                        onConfirm(title.trim())
                    }
                },
                modifier = Modifier.testTag("confirm_create_resume_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
