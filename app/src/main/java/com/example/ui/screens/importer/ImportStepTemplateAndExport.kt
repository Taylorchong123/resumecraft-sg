package com.example.ui.screens.importer

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ResumeTemplateId
import com.example.ui.components.EditorialCard
import com.example.ui.components.ResumeA4Sheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportStepTemplate(
    state: ImportResumeUiState,
    onSelectTemplate: (ResumeTemplateId) -> Unit
) {
    val doc = state.workingResume ?: return

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            "Choose a Singapore-friendly A4 template. All extracted details remain preserved when switching.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ResumeTemplateId.entries) { template ->
                FilterChip(
                    selected = doc.templateId == template,
                    onClick = { onSelectTemplate(template) },
                    label = { Text(template.displayName) },
                    modifier = Modifier.testTag("import_template_${template.name.lowercase()}")
                )
            }
        }

        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(doc.templateId.displayName, style = MaterialTheme.typography.titleSmall)
                    StatusPill(text = "A4 • ATS Single-Column")
                }
                Text(
                    doc.templateId.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Recommended for: ${doc.templateId.recommendedFor}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text("Live Template Preview", style = MaterialTheme.typography.titleSmall)
        ResumeA4Sheet(
            resume = doc,
            dateFormat = state.dateFormat,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportStepExport(
    state: ImportResumeUiState,
    onToggleComparison: (Boolean) -> Unit,
    onSaveEditableCopy: () -> Unit,
    onSaveTailoredVersion: () -> Unit,
    onOpenFullEditor: (String) -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val doc = state.workingResume ?: return

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Original Protection Confirmation Banner
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = SuccessContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Original Resume Protected", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                    Text(
                        text = if (state.sourceMasterResume != null) {
                            "Master resume \"${state.sourceMasterResume.title}\" stays untouched. Save this tailored copy as a new version."
                        } else {
                            "Your original file (${doc.sourceFileName.ifBlank { "imported resume" }}) is stored safely as a reference copy. Saving creates a separate editable resume."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SuccessGreen
                    )
                }
            }
        }

        // Save Version / Export Actions
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Save & Export", style = MaterialTheme.typography.titleMedium)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSaveEditableCopy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_save_copy_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Copy", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onSaveTailoredVersion,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_save_version_button")
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Version", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportPdf,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_export_pdf_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onSharePdf,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_share_pdf_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                state.savedEditableResumeId?.let { savedId ->
                    OutlinedButton(
                        onClick = { onOpenFullEditor(savedId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_open_editor_button")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Saved Copy in Full Resume Editor")
                    }
                }
            }
        }

        // Compare Improved vs Original Imported Reference
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = !state.showOriginalComparison,
                onClick = { onToggleComparison(false) },
                leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Improved Resume") }
            )
            FilterChip(
                selected = state.showOriginalComparison,
                onClick = { onToggleComparison(true) },
                leadingIcon = { Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Original Reference") }
            )
        }

        if (state.showOriginalComparison) {
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Original Extracted Content (Read-Only Reference)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = doc.originalExtractedText.ifBlank { state.rawTextEdited.ifBlank { "No original reference text recorded." } },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            ResumeA4Sheet(
                resume = doc,
                dateFormat = state.dateFormat,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
