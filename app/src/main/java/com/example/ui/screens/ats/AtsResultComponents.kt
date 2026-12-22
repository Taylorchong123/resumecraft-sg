package com.example.ui.screens.ats

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiAtsDeepReview
import com.example.domain.AtsAnalysisReport
import com.example.domain.SectionAttentionStatus
import com.example.ui.components.CompletionRing
import com.example.ui.components.EditorialCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@Composable
fun AtsOverallScoreCard(
    report: AtsAnalysisReport,
    editableResumeId: String?,
    onEditResume: (String) -> Unit
) {
    val scoreColor = when {
        report.overallScore >= 75 -> SuccessGreen
        report.overallScore >= 50 -> WarningAmber
        else -> ErrorRed
    }
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CompletionRing(
                    percent = report.overallScore,
                    size = 82.dp,
                    strokeWidth = 8.dp,
                    progressColor = scoreColor
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Overall Compatibility Score",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = report.alignmentLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Source: ${report.sourceLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!report.detectedJobTitle.isNullOrBlank()) {
                        StatusPill(
                            text = "Target: ${report.detectedJobTitle}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp).padding(top = 1.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = report.disclaimer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (editableResumeId != null) {
                TextButton(
                    onClick = { onEditResume(editableResumeId) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit this resume")
                }
            }
        }
    }
}

@Composable
fun AtsCategoryBreakdownCard(report: AtsAnalysisReport) {
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("7-Point Compatibility Breakdown", style = MaterialTheme.typography.titleMedium)
            report.categories.forEach { cat ->
                val barColor = when {
                    cat.score >= 75 -> SuccessGreen
                    cat.score >= 50 -> WarningAmber
                    else -> ErrorRed
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cat.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${cat.score}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = barColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { cat.score / 100f },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        cat.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AtsKeywordsCard(report: AtsAnalysisReport) {
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Keywords & Skills Alignment", style = MaterialTheme.typography.titleMedium)

            if (report.matchedKeywords.isNotEmpty()) {
                Text(
                    "Matching keywords (${report.matchedKeywords.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = SuccessGreen
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    report.matchedKeywords.forEach { kw ->
                        StatusPill(kw, SuccessContainer, SuccessGreen)
                    }
                }
            }

            if (report.missingKeywords.isNotEmpty()) {
                Text(
                    "Missing relevant keywords (${report.missingKeywords.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = WarningAmber
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    report.missingKeywords.forEach { kw ->
                        StatusPill(kw, WarningContainer, WarningAmber)
                    }
                }
            }

            if (report.stuffedKeywords.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ErrorContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "High repetition detected: ${report.stuffedKeywords.joinToString(", ")}. Keep phrasing natural rather than repeating terms excessively.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                report.antiStuffingNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AtsSectionsAttentionCard(report: AtsAnalysisReport) {
    val needingAttention = report.sectionsNeedingAttention.count {
        it.status != SectionAttentionStatus.GOOD
    }
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sections Requiring Attention", style = MaterialTheme.typography.titleMedium)
                StatusPill(
                    text = if (needingAttention == 0) "All Clear" else "$needingAttention to review",
                    containerColor = if (needingAttention == 0) SuccessContainer else WarningContainer,
                    contentColor = if (needingAttention == 0) SuccessGreen else WarningAmber
                )
            }
            report.sectionsNeedingAttention.forEachIndexed { index, item ->
                val (bg, fg) = when (item.status) {
                    SectionAttentionStatus.NEEDS_ATTENTION -> ErrorContainer to ErrorRed
                    SectionAttentionStatus.PARTIAL -> WarningContainer to WarningAmber
                    SectionAttentionStatus.GOOD -> SuccessContainer to SuccessGreen
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.sectionName, style = MaterialTheme.typography.titleSmall)
                        StatusPill(text = item.status.label, containerColor = bg, contentColor = fg)
                    }
                    Text(
                        item.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (index < report.sectionsNeedingAttention.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
fun AtsImprovementsCard(report: AtsAnalysisReport) {
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Recommended Improvements", style = MaterialTheme.typography.titleMedium)
            report.improvements.forEachIndexed { index, imp ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            imp.title,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = imp.priority,
                            containerColor = when (imp.priority) {
                                "High" -> ErrorContainer
                                "Medium" -> WarningContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = when (imp.priority) {
                                "High" -> ErrorRed
                                "Medium" -> WarningAmber
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }
                    Text(
                        imp.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Outlined.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp).padding(top = 1.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Job description link: ${imp.jobDescriptionLink}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "Section: ${imp.section}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (index < report.improvements.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
fun AtsSingaporeChecksCard(report: AtsAnalysisReport) {
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Singapore Standards Check", style = MaterialTheme.typography.titleMedium)
            report.singaporeChecks.forEach { check ->
                val isWarn = check.startsWith("WARN")
                val isInfo = check.startsWith("INFO")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when {
                            isWarn -> Icons.Outlined.WarningAmber
                            isInfo -> Icons.Outlined.Info
                            else -> Icons.Outlined.CheckCircle
                        },
                        contentDescription = null,
                        tint = when {
                            isWarn -> WarningAmber
                            isInfo -> MaterialTheme.colorScheme.primary
                            else -> SuccessGreen
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(check.substringAfter(": "), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun AtsGeminiReviewCard(review: AiAtsDeepReview) {
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    "Gemini AI Compatibility Review",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (review.summary.isNotBlank()) {
                Text(review.summary, style = MaterialTheme.typography.bodyMedium)
            }
            if (review.strengths.isNotEmpty()) {
                Text("Strengths", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                review.strengths.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (review.gaps.isNotEmpty()) {
                Text("Gaps vs. Job Description", style = MaterialTheme.typography.titleSmall, color = WarningAmber)
                review.gaps.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (review.sectionsNeedingAttention.isNotEmpty()) {
                Text("Sections to Review", style = MaterialTheme.typography.titleSmall)
                review.sectionsNeedingAttention.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (review.recommendations.isNotEmpty()) {
                Text("Job-Linked AI Recommendations", style = MaterialTheme.typography.titleSmall)
                review.recommendations.forEach { rec ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatusPill(
                                text = rec.section,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(rec.recommendation, style = MaterialTheme.typography.bodySmall)
                            if (rec.jdRelation.isNotBlank()) {
                                Text(
                                    "Why it matters for this job: ${rec.jdRelation}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
