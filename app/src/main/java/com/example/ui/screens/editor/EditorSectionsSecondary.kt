package com.example.ui.screens.editor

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.ai.AiWritingTask
import com.example.data.model.AdditionalInfoItem
import com.example.data.model.Certification
import com.example.data.model.LanguageEntry
import com.example.data.model.ProjectItem
import com.example.data.model.ResumeDocument
import com.example.ui.components.EditorialCard
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillsStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            "Group skills clearly so recruiters and ATS parsers can scan them quickly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SkillGroupEditor(
            title = "Technical Skills",
            placeholder = "e.g. SQL, Kotlin, Power BI, Excel",
            skills = resume.skills.technicalSkills,
            onAdd = { viewModel.addSkill("technical", it) },
            onRemove = { viewModel.removeSkill("technical", it) }
        )
        SkillGroupEditor(
            title = "Industry-Specific Skills",
            placeholder = "e.g. PDPA Compliance, PayNow, Agile Delivery",
            skills = resume.skills.industrySkills,
            onAdd = { viewModel.addSkill("industry", it) },
            onRemove = { viewModel.removeSkill("industry", it) }
        )
        SkillGroupEditor(
            title = "Soft Skills",
            placeholder = "e.g. Stakeholder Management, Communication",
            skills = resume.skills.softSkills,
            onAdd = { viewModel.addSkill("soft", it) },
            onRemove = { viewModel.removeSkill("soft", it) }
        )
        OutlinedButton(
            onClick = {
                viewModel.requestAiHelp(
                    task = AiWritingTask.SUGGEST_SKILLS,
                    sourceText = resume.skills.allSkills().joinToString(", ")
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("editor_ai_suggest_skills")
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Suggest Relevant Skills with AI")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillGroupEditor(
    title: String,
    placeholder: String,
    skills: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    EditorialCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        draft.split(",").forEach { onAdd(it) }
                        draft = ""
                    },
                    enabled = draft.isNotBlank()
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add skill")
                }
            }
            if (skills.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    skills.forEach { skill ->
                        InputChip(
                            selected = false,
                            onClick = { onRemove(skill) },
                            label = { Text(skill) },
                            trailingIcon = {
                                Icon(Icons.Outlined.Close, contentDescription = "Remove $skill", modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CertificationsStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    var editing by remember { mutableStateOf<Certification?>(null) }
    var isNew by remember { mutableStateOf(false) }

    editing?.let { item ->
        var name by remember { mutableStateOf(item.name) }
        var org by remember { mutableStateOf(item.issuingOrganisation) }
        var date by remember { mutableStateOf(item.dateObtained) }
        var credId by remember { mutableStateOf(item.credentialId) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "Add Certification" else "Edit Certification") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text("Certification Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text("Issuing Organisation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it; err = null }, label = { Text("Date (YYYY-MM)") }, placeholder = { Text("2024-06") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = credId, onValueChange = { credId = it }, label = { Text("Credential ID (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) {
                        err = "Please enter a certification name."
                        return@Button
                    }
                    val saved = item.copy(name = name.trim(), issuingOrganisation = org.trim(), dateObtained = date.trim(), credentialId = credId.trim())
                    if (isNew) viewModel.addCertification(saved) else viewModel.updateCertification(saved)
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = { isNew = true; editing = Certification(id = UUID.randomUUID().toString()) },
            modifier = Modifier.fillMaxWidth().testTag("add_certification_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Certification")
        }
        resume.certifications.forEachIndexed { index, cert ->
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(cert.name.ifBlank { "Certification" }, style = MaterialTheme.typography.titleMedium)
                    val meta = listOf(cert.issuingOrganisation, cert.dateObtained).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ReorderAndActionIcons(
                            canMoveUp = index > 0,
                            canMoveDown = index < resume.certifications.lastIndex,
                            onMoveUp = { viewModel.moveCertification(index, -1) },
                            onMoveDown = { viewModel.moveCertification(index, 1) },
                            onEdit = { isNew = false; editing = cert },
                            onDelete = { viewModel.deleteCertification(cert.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectsStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    var editing by remember { mutableStateOf<ProjectItem?>(null) }
    var isNew by remember { mutableStateOf(false) }

    editing?.let { item ->
        var title by remember { mutableStateOf(item.title) }
        var role by remember { mutableStateOf(item.roleOrContext) }
        var desc by remember { mutableStateOf(item.description) }
        var tech by remember { mutableStateOf(item.technologies.joinToString(", ")) }
        var outcomes by remember { mutableStateOf(item.outcomes) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "Add Project" else "Edit Project") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it; err = null }, label = { Text("Project Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Role / Context (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tech, onValueChange = { tech = it }, label = { Text("Technologies (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = outcomes, onValueChange = { outcomes = it }, label = { Text("Verified Outcomes (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isBlank()) {
                        err = "Please enter a project title."
                        return@Button
                    }
                    val saved = item.copy(
                        title = title.trim(),
                        roleOrContext = role.trim(),
                        description = desc.trim(),
                        technologies = tech.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        outcomes = outcomes.trim()
                    )
                    if (isNew) viewModel.addProject(saved) else viewModel.updateProject(saved)
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = { isNew = true; editing = ProjectItem(id = UUID.randomUUID().toString()) },
            modifier = Modifier.fillMaxWidth().testTag("add_project_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Project")
        }
        resume.projects.forEachIndexed { index, proj ->
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(proj.title.ifBlank { "Project" }, style = MaterialTheme.typography.titleMedium)
                    if (proj.description.isNotBlank()) Text(proj.description, style = MaterialTheme.typography.bodySmall)
                    if (proj.technologies.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text("Tech: ${proj.technologies.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (proj.outcomes.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text("Outcome: ${proj.outcomes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ReorderAndActionIcons(
                            canMoveUp = index > 0,
                            canMoveDown = index < resume.projects.lastIndex,
                            onMoveUp = { viewModel.moveProject(index, -1) },
                            onMoveDown = { viewModel.moveProject(index, 1) },
                            onEdit = { isNew = false; editing = proj },
                            onDelete = { viewModel.deleteProject(proj.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguagesStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    var language by remember { mutableStateOf("") }
    val proficiencies = listOf("Native / Bilingual", "Full Professional", "Professional Working", "Conversational", "Basic")
    var selectedProf by remember { mutableStateOf(proficiencies[0]) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = language,
                    onValueChange = { language = it },
                    label = { Text("Language") },
                    placeholder = { Text("e.g. English, Mandarin, Malay, Tamil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Proficiency", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    proficiencies.forEach { level ->
                        FilterChip(
                            selected = selectedProf == level,
                            onClick = { selectedProf = level },
                            label = { Text(level) }
                        )
                    }
                }
                Button(
                    onClick = {
                        viewModel.addLanguage(LanguageEntry(UUID.randomUUID().toString(), language.trim(), selectedProf))
                        language = ""
                    },
                    enabled = language.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("add_language_button")
                ) {
                    Text("Add Language")
                }
            }
        }

        resume.languages.forEachIndexed { index, entry ->
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(entry.language, style = MaterialTheme.typography.titleMedium)
                    Text(entry.proficiency, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ReorderAndActionIcons(
                            canMoveUp = index > 0,
                            canMoveDown = index < resume.languages.lastIndex,
                            onMoveUp = { viewModel.moveLanguage(index, -1) },
                            onMoveDown = { viewModel.moveLanguage(index, 1) },
                            onDelete = { viewModel.deleteLanguage(entry.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdditionalInfoStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    var editing by remember { mutableStateOf<AdditionalInfoItem?>(null) }
    var isNew by remember { mutableStateOf(false) }

    editing?.let { item ->
        val categories = listOf("Volunteer Work", "Award", "CCA / Activity", "Publication", "Other")
        var category by remember { mutableStateOf(item.category) }
        var title by remember { mutableStateOf(item.title) }
        var org by remember { mutableStateOf(item.organisation) }
        var date by remember { mutableStateOf(item.date) }
        var details by remember { mutableStateOf(item.details) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "Add Additional Info" else "Edit Entry") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it; err = null }, label = { Text("Title / Role *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text("Organisation (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM, opt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isBlank()) {
                        err = "Please enter a title or role."
                        return@Button
                    }
                    val saved = item.copy(category = category, title = title.trim(), organisation = org.trim(), date = date.trim(), details = details.trim())
                    if (isNew) viewModel.addAdditionalInfo(saved) else viewModel.updateAdditionalInfo(saved)
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Highlight community volunteering, awards, scholarships, or co-curricular leadership.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = { isNew = true; editing = AdditionalInfoItem(id = UUID.randomUUID().toString()) },
            modifier = Modifier.fillMaxWidth().testTag("add_additional_info_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Entry")
        }
        resume.additionalInfo.forEachIndexed { index, item ->
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("${item.category}: ${item.title}", style = MaterialTheme.typography.titleMedium)
                    val meta = listOf(item.organisation, item.date).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.details.isNotBlank()) Text(item.details, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ReorderAndActionIcons(
                            canMoveUp = index > 0,
                            canMoveDown = index < resume.additionalInfo.lastIndex,
                            onMoveUp = { viewModel.moveAdditionalInfo(index, -1) },
                            onMoveDown = { viewModel.moveAdditionalInfo(index, 1) },
                            onEdit = { isNew = false; editing = item },
                            onDelete = { viewModel.deleteAdditionalInfo(item.id) }
                        )
                    }
                }
            }
        }
    }
}
