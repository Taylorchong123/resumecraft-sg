package com.example.ui.screens.importer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiJobTailorAnalysis
import com.example.ai.AiWritingTask
import com.example.ai.JobHighlightItem
import com.example.ai.JobKeywordMatch
import com.example.data.model.PersonalInfo
import com.example.ui.components.EditorialCard
import com.example.ui.components.SideBySideSuggestionItemCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportStepReview(
    state: ImportResumeUiState,
    onTitleChange: (String) -> Unit,
    onPersonalChange: ((PersonalInfo) -> PersonalInfo) -> Unit,
    onSummaryChange: (String) -> Unit,
    onDeleteExperience: (String) -> Unit,
    onImproveSection: (AiWritingTask, String, String) -> Unit,
    onProceedToTailor: () -> Unit
) {
    val doc = state.workingResume ?: return

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Source badge
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                text = if (state.parsedByAi) "Organised by Gemini AI" else "Organised Offline",
                containerColor = if (state.parsedByAi) SuccessContainer else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (state.parsedByAi) SuccessGreen else MaterialTheme.colorScheme.onSecondaryContainer
            )
            StatusPill(text = "10 Sections Checked")
        }

        // Unconfirmed items alert — never fabricate missing details
        if (state.unconfirmedItems.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = WarningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.HelpOutline, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Please Confirm Missing or Uncertain Details", style = MaterialTheme.typography.titleSmall, color = WarningAmber)
                    }
                    state.unconfirmedItems.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                    }
                }
            }
        }

        // Editable title & Personal Information
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Personal Information", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = doc.title,
                    onValueChange = onTitleChange,
                    label = { Text("Saved Resume Copy Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = doc.personalInfo.fullName,
                    onValueChange = { v -> onPersonalChange { it.copy(fullName = v) } },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = doc.personalInfo.targetRole,
                    onValueChange = { v -> onPersonalChange { it.copy(targetRole = v) } },
                    label = { Text("Headline / Target Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = doc.personalInfo.email,
                        onValueChange = { v -> onPersonalChange { it.copy(email = v) } },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = doc.personalInfo.phone,
                        onValueChange = { v -> onPersonalChange { it.copy(phone = v) } },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = doc.personalInfo.location,
                    onValueChange = { v -> onPersonalChange { it.copy(location = v) } },
                    label = { Text("Location (e.g. Singapore)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Professional Summary
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2. Professional Summary", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = {
                            onImproveSection(AiWritingTask.PROFESSIONAL_SUMMARY, doc.summary, "Summary")
                            onProceedToTailor()
                        }
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Polish")
                    }
                }
                OutlinedTextField(
                    value = doc.summary,
                    onValueChange = onSummaryChange,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("No summary detected — write one or polish with AI on the next step.") }
                )
            }
        }

        // Work Experience summary
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("3. Work Experience (${doc.experiences.size})", style = MaterialTheme.typography.titleSmall)
                if (doc.experiences.isEmpty()) {
                    Text(
                        "No roles detected yet. You can add them manually in the full Resume Editor after saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    doc.experiences.forEachIndexed { idx, exp ->
                        if (idx > 0) HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.jobTitle.ifBlank { "Role" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    listOf(exp.company, "${exp.startDate} – ${if (exp.isCurrent) "Present" else exp.endDate}")
                                        .filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                exp.bullets.take(3).forEach { b ->
                                    Text("• $b", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { onDeleteExperience(exp.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove experience", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Compact overview of remaining 7 sections so all 10 are verified
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("4–10. Remaining Recognised Sections", style = MaterialTheme.typography.titleSmall)
                SectionCountRow("Education", doc.educations.size, doc.educations.joinToString { it.institution.ifBlank { it.qualification } })
                SectionCountRow("Technical Skills", doc.skills.technicalSkills.size, doc.skills.technicalSkills.take(8).joinToString(", "))
                SectionCountRow("Soft Skills", doc.skills.softSkills.size, doc.skills.softSkills.take(6).joinToString(", "))
                SectionCountRow("Certifications", doc.certifications.size, doc.certifications.joinToString { it.name })
                SectionCountRow("Projects", doc.projects.size, doc.projects.joinToString { it.title })
                SectionCountRow("Languages", doc.languages.size, doc.languages.joinToString { "${it.language} (${it.proficiency})" })
                SectionCountRow("Additional Info", doc.additionalInfo.size, doc.additionalInfo.joinToString { it.title })
                Text(
                    "Full add, edit, delete, and section reordering is available anytime inside the Resume Editor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SectionCountRow(label: String, count: Int, preview: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (count > 0) Icons.Outlined.CheckCircle else Icons.Outlined.Edit,
            contentDescription = null,
            tint = if (count > 0) SuccessGreen else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("$label ($count)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (preview.isNotBlank()) {
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportStepTailor(
    state: ImportResumeUiState,
    onTargetJobTitleChange: (String) -> Unit,
    onJobDescriptionChange: (String) -> Unit,
    onAnalyseJob: () -> Unit,
    onImproveSection: (AiWritingTask, String, String) -> Unit,
    onAcceptItem: (String) -> Unit,
    onRejectItem: (String) -> Unit,
    onEditItem: (String, String) -> Unit
) {
    val doc = state.workingResume ?: return

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Job Description Input Card (inspired by attached reference screenshot)
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Target Job Description", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Paste a job listing from JobStreet, LinkedIn or MyCareersFuture to compare requirements and tailor your existing resume truthfully.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = state.targetJobTitle,
                    onValueChange = onTargetJobTitleChange,
                    label = { Text("Version Label / Role (e.g. Grab Senior Engineer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.jobDescription,
                    onValueChange = onJobDescriptionChange,
                    label = { Text("Paste Job Description Here") },
                    placeholder = { Text("Paste responsibilities, requirements, and preferred skills…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .testTag("import_jd_input")
                )
                if (!state.jobAnalysisError.isNullOrBlank()) {
                    Surface(color = ErrorContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            state.jobAnalysisError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Button(
                    onClick = onAnalyseJob,
                    enabled = !state.isAnalysingJob,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_analyse_with_ai_button")
                ) {
                    if (state.isAnalysingJob) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Analysing with AI…")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Analyse with AI")
                    }
                }

                // Quick section-level AI improvement shortcuts
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        enabled = !state.isAnalysingJob,
                        onClick = { onImproveSection(AiWritingTask.PROFESSIONAL_SUMMARY, doc.summary, "Summary") }
                    ) { Text("Improve Summary") }
                    OutlinedButton(
                        enabled = !state.isAnalysingJob && doc.experiences.isNotEmpty(),
                        onClick = {
                            val bullets = doc.experiences.flatMap { it.bullets }.joinToString("\n")
                            onImproveSection(AiWritingTask.MEASURABLE_ACHIEVEMENT, bullets, "Work Experience")
                        }
                    ) { Text("Rewrite Bullets") }
                    OutlinedButton(
                        enabled = !state.isAnalysingJob,
                        onClick = {
                            val text = doc.summary + "\n" + doc.experiences.flatMap { it.bullets }.joinToString("\n")
                            onImproveSection(AiWritingTask.GRAMMAR_POLISH, text, "SG English Grammar")
                        }
                    ) { Text("Fix Grammar") }
                }
            }
        }

        // Visual Analysis Dashboard (inspired by the attached OwlApply screenshot!)
        state.tailorAnalysis?.let { analysis ->
            JobTailorResultsDashboard(
                analysis = analysis,
                onAcceptItem = onAcceptItem,
                onRejectItem = onRejectItem,
                onEditItem = onEditItem
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobTailorResultsDashboard(
    analysis: AiJobTailorAnalysis,
    onAcceptItem: (String) -> Unit,
    onRejectItem: (String) -> Unit,
    onEditItem: (String, String) -> Unit
) {
    val ringColor = when {
        analysis.matchScore >= 75 -> Color(0xFF0E7490)
        analysis.matchScore >= 50 -> WarningAmber
        else -> ErrorRed
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Circular Match Score Gauge Card
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Analysis Results", style = MaterialTheme.typography.titleMedium)
                }

                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(128.dp)) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.size(120.dp)) {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = (analysis.matchScore / 100f) * 360f,
                            useCenter = false,
                            style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${analysis.matchScore}%",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = ringColor
                        )
                        Text(
                            text = "Match",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(analysis.scoreLabel, style = MaterialTheme.typography.titleSmall, color = ringColor)
                if (analysis.summary.isNotBlank()) {
                    Text(
                        analysis.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // KEYWORDS & SKILLS Chips (matching screenshot style)
        if (analysis.keywords.isNotEmpty()) {
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "KEYWORDS & SKILLS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        analysis.keywords.forEach { kw ->
                            KeywordMatchChip(kw)
                        }
                    }
                }
            }
        }

        // REQUIREMENTS (soft green cards with #)
        if (analysis.requirements.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "REQUIREMENTS",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                analysis.requirements.forEach { req ->
                    HighlightNoteCard(
                        item = req,
                        backgroundColor = SuccessContainer,
                        accentColor = SuccessGreen
                    )
                }
            }
        }

        // RESPONSIBILITIES (soft amber cards with #)
        if (analysis.responsibilities.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "RESPONSIBILITIES",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                analysis.responsibilities.forEach { resp ->
                    HighlightNoteCard(
                        item = resp,
                        backgroundColor = WarningContainer,
                        accentColor = WarningAmber
                    )
                }
            }
        }

        // Emphasis recommendations (existing facts to spotlight)
        if (analysis.emphasisNotes.isNotEmpty()) {
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("What to Emphasise from Your Experience", style = MaterialTheme.typography.titleSmall)
                    }
                    analysis.emphasisNotes.forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Side-by-side AI Suggestions (Accept / Reject / Edit per item)
        if (analysis.suggestions.isNotEmpty()) {
            Text(
                "Side-by-Side AI Improvements (${analysis.suggestions.size})",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Review each change carefully. Accept only accurate suggestions — you can also edit any wording manually.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            analysis.suggestions.forEach { item ->
                SideBySideSuggestionItemCard(
                    item = item,
                    onAccept = onAcceptItem,
                    onReject = onRejectItem,
                    onEdit = onEditItem
                )
            }
        }
    }
}

@Composable
private fun KeywordMatchChip(kw: JobKeywordMatch) {
    val bg = if (kw.matched) Color(0xFFD9F2F2) else MaterialTheme.colorScheme.surfaceVariant
    val border = if (kw.matched) Color(0xFF0E7490) else MaterialTheme.colorScheme.outline
    val fg = if (kw.matched) Color(0xFF0A4D5E) else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = Modifier.border(1.dp, border, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (kw.matched) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = "Matched in resume",
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = kw.keyword,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = if (kw.matched) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun HighlightNoteCard(
    item: JobHighlightItem,
    backgroundColor: Color,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "#",
                style = MaterialTheme.typography.titleSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
