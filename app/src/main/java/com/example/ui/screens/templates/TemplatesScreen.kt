package com.example.ui.screens.templates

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ResumeTemplateId
import com.example.ui.components.EditorialCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TemplateThumbnail
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplatesScreen(
    viewModel: TemplatesViewModel,
    onOpenEditor: (String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var applyTarget by remember { mutableStateOf<ResumeTemplateId?>(null) }

    applyTarget?.let { template ->
        AlertDialog(
            onDismissRequest = { applyTarget = null },
            title = { Text("Apply ${template.displayName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Choose an existing resume to switch to this template:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.resumes.forEach { resume ->
                        EditorialCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        applyTarget = null
                                        viewModel.applyTemplateToResume(resume.id, template) {
                                            onOpenPreview(resume.id)
                                        }
                                    }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(resume.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("Apply", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { applyTarget = null }) { Text("Close") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Singapore Industry Templates", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tailored for Singapore hiring across IT, Finance, Admin & Ops, Engineering, and Fresh Graduates. Every template uses A4 dimensions, single-column ATS-safe structure, standard headings, and selectable PDF text. Switching templates never loses your saved resume data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(ResumeTemplateId.entries) { template ->
                val isDefault = state.defaultTemplate == template
                EditorialCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            TemplateThumbnail(
                                templateId = template,
                                modifier = Modifier.width(94.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = template.displayName,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = template.industryTag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    StatusPill(
                                        text = "A4 • ATS Single-Col",
                                        containerColor = SuccessContainer,
                                        contentColor = SuccessGreen,
                                        icon = Icons.Outlined.Verified
                                    )
                                    if (isDefault) {
                                        StatusPill(
                                            text = "Default",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            icon = Icons.Outlined.CheckCircle
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = template.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Best for: ${template.recommendedFor}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Order: ${template.sectionOrderNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.startNewWithTemplate(template, onOpenEditor) },
                                modifier = Modifier.weight(1f).testTag("use_template_${template.name}")
                            ) {
                                Text("Use Template")
                            }
                            if (state.resumes.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { applyTarget = template },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Apply Existing")
                                }
                            } else if (!isDefault) {
                                OutlinedButton(
                                    onClick = { viewModel.setDefaultTemplate(template) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Set Default")
                                }
                            }
                        }
                        if (state.resumes.isNotEmpty() && !isDefault) {
                            TextButton(
                                onClick = { viewModel.setDefaultTemplate(template) },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Set as default template")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
