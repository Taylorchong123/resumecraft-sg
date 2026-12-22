package com.example.ui.screens.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.AiWritingTask
import com.example.data.model.Education
import com.example.data.model.ResumeDocument
import com.example.data.model.WorkExperience
import com.example.domain.ValidationUtils
import com.example.ui.components.EditorialCard
import java.util.UUID

@Composable
fun PersonalInfoStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    val context = LocalContext.current
    val info = resume.personalInfo
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.savePickedPhoto(context, uri)
        }
    }

    val emailError = !ValidationUtils.isValidEmail(info.email)
    val phoneError = !ValidationUtils.isValidPhone(info.phone)
    val linkedInError = !ValidationUtils.isValidUrl(info.linkedInUrl)
    val portfolioError = !ValidationUtils.isValidUrl(info.portfolioUrl)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val titleError = ValidationUtils.validateResumeTitle(resume.title)
        OutlinedTextField(
            value = resume.title,
            onValueChange = viewModel::updateTitle,
            label = { Text("Resume Identification Title *") },
            singleLine = true,
            isError = titleError != null,
            supportingText = titleError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth().testTag("editor_resume_title")
        )
        OutlinedTextField(
            value = info.fullName,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(fullName = v) } },
            label = { Text("Full Name") },
            placeholder = { Text("e.g. Wei Ming Tan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("editor_full_name")
        )
        OutlinedTextField(
            value = info.targetRole,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(targetRole = v) } },
            label = { Text("Target Role / Headline") },
            placeholder = { Text("e.g. Software Engineer — Backend") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = info.email,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(email = v) } },
            label = { Text("Professional Email") },
            placeholder = { Text("name@example.sg") },
            singleLine = true,
            isError = emailError,
            supportingText = if (emailError) { { Text("Enter a valid email address.") } } else null,
            modifier = Modifier.fillMaxWidth().testTag("editor_email")
        )
        OutlinedTextField(
            value = info.phone,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(phone = v) } },
            label = { Text("Phone Number") },
            placeholder = { Text("+65 9123 4567") },
            singleLine = true,
            isError = phoneError,
            supportingText = if (phoneError) { { Text("Enter a valid phone number.") } } else null,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = info.location,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(location = v) } },
            label = { Text("Location") },
            placeholder = { Text("Singapore") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = info.linkedInUrl,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(linkedInUrl = v) } },
            label = { Text("LinkedIn URL (optional)") },
            placeholder = { Text("linkedin.com/in/your-name") },
            singleLine = true,
            isError = linkedInError,
            supportingText = if (linkedInError) { { Text("Check URL format.") } } else null,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = info.portfolioUrl,
            onValueChange = { v -> viewModel.updatePersonalInfo { it.copy(portfolioUrl = v) } },
            label = { Text("Portfolio / GitHub URL (optional)") },
            placeholder = { Text("yourportfolio.sg") },
            singleLine = true,
            isError = portfolioError,
            supportingText = if (portfolioError) { { Text("Check URL format.") } } else null,
            modifier = Modifier.fillMaxWidth()
        )

        // Optional Photo (disabled by default)
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Include Profile Photo (Optional)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Disabled by default. Most Singapore employers do not require a photo, and ATS templates hide photos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = info.includePhoto,
                        onCheckedChange = { checked ->
                            viewModel.updatePersonalInfo { it.copy(includePhoto = checked) }
                        }
                    )
                }
                if (info.includePhoto) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (info.photoUri.isNotBlank()) {
                            AsyncImage(
                                model = info.photoUri,
                                contentDescription = "Selected profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (info.photoUri.isBlank()) "Choose Photo" else "Change Photo")
                        }
                    }
                }
            }
        }

        // Singapore Privacy Guideline Notice
        EditorialCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.PrivacyTip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Singapore Hiring Standard: We intentionally never ask for NRIC/FIN, date of birth, or marital status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
fun SummaryStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Write a focused 2–4 sentence introduction summarising your background, strengths, and target contribution.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = resume.summary,
            onValueChange = viewModel::updateSummary,
            label = { Text("Professional Summary") },
            placeholder = { Text("Concise overview of your relevant experience and key strengths…") },
            minLines = 5,
            maxLines = 10,
            supportingText = { Text("${resume.summary.length} characters • Ideal: 200–450 chars") },
            modifier = Modifier.fillMaxWidth().testTag("editor_summary_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    viewModel.requestAiHelp(AiWritingTask.PROFESSIONAL_SUMMARY, resume.summary)
                },
                modifier = Modifier.weight(1f).testTag("editor_ai_draft_summary")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI Draft")
            }
            OutlinedButton(
                onClick = {
                    viewModel.requestAiHelp(AiWritingTask.GRAMMAR_POLISH, resume.summary)
                },
                enabled = resume.summary.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Polish SG English")
            }
        }
    }
}

@Composable
fun WorkExperienceStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    var editingItem by remember { mutableStateOf<WorkExperience?>(null) }
    var isNew by remember { mutableStateOf(false) }

    editingItem?.let { item ->
        WorkExperienceDialog(
            initial = item,
            isNew = isNew,
            onDismiss = { editingItem = null },
            onSave = { saved ->
                if (isNew) viewModel.addExperience(saved) else viewModel.updateExperience(saved)
                editingItem = null
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Add internships, full-time roles, or relevant contract positions. Use action verbs and factual outcomes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = {
                isNew = true
                editingItem = WorkExperience(id = UUID.randomUUID().toString(), location = "Singapore")
            },
            modifier = Modifier.fillMaxWidth().testTag("add_experience_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Work Experience")
        }

        resume.experiences.forEachIndexed { index, exp ->
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(exp.jobTitle.ifBlank { "Untitled Role" }, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOf(exp.company, exp.location).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${exp.startDate.ifBlank { "Start" }} – ${if (exp.isCurrent) "Present" else exp.endDate.ifBlank { "End" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    exp.bullets.filter { it.isNotBlank() }.forEach { bullet ->
                        Spacer(Modifier.height(4.dp))
                        Text("• $bullet", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        ReorderAndActionIcons(
                            canMoveUp = index > 0,
                            canMoveDown = index < resume.experiences.lastIndex,
                            onMoveUp = { viewModel.moveExperience(index, -1) },
                            onMoveDown = { viewModel.moveExperience(index, 1) },
                            onEdit = { isNew = false; editingItem = exp },
                            onDelete = { viewModel.deleteExperience(exp.id) }
                        )
                    }
                    if (exp.bullets.any { it.isNotBlank() }) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = {
                                    viewModel.requestAiHelp(
                                        task = AiWritingTask.STAR_METHOD,
                                        sourceText = exp.bullets.joinToString("\n") { "- $it" },
                                        targetExperienceId = exp.id
                                    )
                                }
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("STAR Rewrite")
                            }
                            TextButton(
                                onClick = {
                                    viewModel.requestAiHelp(
                                        task = AiWritingTask.MEASURABLE_ACHIEVEMENT,
                                        sourceText = exp.bullets.joinToString("\n") { "- $it" },
                                        targetExperienceId = exp.id
                                    )
                                }
                            ) {
                                Text("Achievement Bullets")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkExperienceDialog(
    initial: WorkExperience,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (WorkExperience) -> Unit
) {
    var title by remember { mutableStateOf(initial.jobTitle) }
    var company by remember { mutableStateOf(initial.company) }
    var location by remember { mutableStateOf(initial.location) }
    var startDate by remember { mutableStateOf(initial.startDate) }
    var endDate by remember { mutableStateOf(initial.endDate) }
    var isCurrent by remember { mutableStateOf(initial.isCurrent) }
    var bulletsText by remember { mutableStateOf(initial.bullets.joinToString("\n")) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val startInvalid = !ValidationUtils.isValidResumeDate(startDate)
    val endInvalid = !isCurrent && !ValidationUtils.isValidResumeDate(endDate)
    val rangeInvalid = !ValidationUtils.isDateRangeValid(startDate, endDate, isCurrent)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Experience" else "Edit Experience") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Job Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = company,
                    onValueChange = { company = it; validationError = null },
                    label = { Text("Company") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it; validationError = null },
                    label = { Text("Start Date (YYYY-MM)") },
                    placeholder = { Text("2023-01") },
                    isError = startInvalid,
                    supportingText = if (startInvalid) { { Text("Use YYYY-MM or YYYY (e.g. 2023-01).") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = if (isCurrent) "" else endDate,
                    onValueChange = { endDate = it; validationError = null },
                    enabled = !isCurrent,
                    label = { Text("End Date (YYYY-MM)") },
                    placeholder = { Text("2025-06") },
                    isError = endInvalid || rangeInvalid,
                    supportingText = when {
                        endInvalid -> { { Text("Use YYYY-MM or YYYY (e.g. 2025-06).") } }
                        rangeInvalid -> { { Text("End date cannot be earlier than start date.") } }
                        else -> null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isCurrent, onCheckedChange = { isCurrent = it; validationError = null })
                    Text("Currently working here", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = bulletsText,
                    onValueChange = { bulletsText = it },
                    label = { Text("Responsibilities & Achievements (1 per line)") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() && company.isBlank()) {
                        validationError = "Please enter at least a job title or company."
                        return@Button
                    }
                    if (startInvalid || endInvalid || rangeInvalid) {
                        validationError = "Please check the date format and range."
                        return@Button
                    }
                    val bullets = bulletsText.split('\n')
                        .map { it.trim().removePrefix("-").removePrefix("•").trim() }
                        .filter { it.isNotBlank() }
                    onSave(
                        initial.copy(
                            jobTitle = title.trim(),
                            company = company.trim(),
                            location = location.trim(),
                            startDate = startDate.trim(),
                            endDate = if (isCurrent) "" else endDate.trim(),
                            isCurrent = isCurrent,
                            bullets = bullets
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EducationStep(
    resume: ResumeDocument,
    viewModel: ResumeEditorViewModel
) {
    var editing by remember { mutableStateOf<Education?>(null) }
    var isNew by remember { mutableStateOf(false) }

    editing?.let { item ->
        EducationDialog(
            initial = item,
            isNew = isNew,
            onDismiss = { editing = null },
            onSave = { saved ->
                if (isNew) viewModel.addEducation(saved) else viewModel.updateEducation(saved)
                editing = null
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Include degrees, diplomas, or relevant higher education. Results/honours are optional.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = {
                isNew = true
                editing = Education(id = UUID.randomUUID().toString())
            },
            modifier = Modifier.fillMaxWidth().testTag("add_education_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Education")
        }
        resume.educations.forEachIndexed { index, edu ->
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        listOf(edu.qualification, edu.fieldOfStudy).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Qualification" },
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (edu.institution.isNotBlank()) {
                        Text(edu.institution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val meta = listOf(edu.graduationDate, edu.results).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (edu.highlights.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(edu.highlights, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        ReorderAndActionIcons(
                            canMoveUp = index > 0,
                            canMoveDown = index < resume.educations.lastIndex,
                            onMoveUp = { viewModel.moveEducation(index, -1) },
                            onMoveDown = { viewModel.moveEducation(index, 1) },
                            onEdit = { isNew = false; editing = edu },
                            onDelete = { viewModel.deleteEducation(edu.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EducationDialog(
    initial: Education,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (Education) -> Unit
) {
    var institution by remember { mutableStateOf(initial.institution) }
    var qualification by remember { mutableStateOf(initial.qualification) }
    var field by remember { mutableStateOf(initial.fieldOfStudy) }
    var gradDate by remember { mutableStateOf(initial.graduationDate) }
    var results by remember { mutableStateOf(initial.results) }
    var highlights by remember { mutableStateOf(initial.highlights) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val gradInvalid = !ValidationUtils.isValidResumeDate(gradDate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Education" else "Edit Education") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = institution, onValueChange = { institution = it; validationError = null }, label = { Text("Institution *") }, placeholder = { Text("e.g. NUS / NTU / Singapore Poly") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = qualification, onValueChange = { qualification = it; validationError = null }, label = { Text("Qualification") }, placeholder = { Text("e.g. Bachelor of Engineering") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = field, onValueChange = { field = it }, label = { Text("Field of Study") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = gradDate,
                    onValueChange = { gradDate = it; validationError = null },
                    label = { Text("Graduation Date (YYYY-MM)") },
                    placeholder = { Text("2024-05") },
                    isError = gradInvalid,
                    supportingText = if (gradInvalid) { { Text("Use YYYY-MM or YYYY (e.g. 2024-05).") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = results, onValueChange = { results = it }, label = { Text("Results / Honours (optional)") }, placeholder = { Text("Honours / GPA") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = highlights, onValueChange = { highlights = it }, label = { Text("Relevant Coursework / Highlights") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                validationError?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (institution.isBlank() && qualification.isBlank()) {
                        validationError = "Please enter at least an institution or qualification."
                        return@Button
                    }
                    if (gradInvalid) {
                        validationError = "Please check the graduation date format."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            institution = institution.trim(),
                            qualification = qualification.trim(),
                            fieldOfStudy = field.trim(),
                            graduationDate = gradDate.trim(),
                            results = results.trim(),
                            highlights = highlights.trim()
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ReorderAndActionIcons(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit entry", modifier = Modifier.size(18.dp))
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
        }
    }
}
