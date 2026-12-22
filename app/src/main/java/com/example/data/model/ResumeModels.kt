package com.example.data.model

import com.squareup.moshi.JsonClass

enum class ResumeTemplateId(
    val displayName: String,
    val industryTag: String,
    val tagline: String,
    val description: String,
    val isAtsStrictSingleColumn: Boolean,
    val recommendedFor: String,
    val sectionOrderNote: String,
) {
    MODERN_PROFESSIONAL(
        displayName = "IT & Technology",
        industryTag = "Tech • Product • Data",
        tagline = "Skills & impact upfront",
        description = "Clean navy header with subtle teal accent rule. Single-column A4 hierarchy foregrounding technical stack, delivery impact, and engineering projects.",
        isAtsStrictSingleColumn = true,
        recommendedFor = "Software engineers, analysts, DevOps, cloud & product roles",
        sectionOrderNote = "Summary -> Skills -> Experience -> Projects -> Education"
    ),
    CORPORATE_CLASSIC(
        displayName = "Finance & Banking",
        industryTag = "Banking • Audit • Risk",
        tagline = "Timeless & institutional",
        description = "Refined serif headings with centered executive header and classic rules suited for Singapore banks, asset management, Big 4, and corporate finance.",
        isAtsStrictSingleColumn = true,
        recommendedFor = "Banking, accounting, compliance, advisory & GLC roles",
        sectionOrderNote = "Summary -> Experience -> Education -> Licences -> Skills"
    ),
    MINIMALIST_ATS(
        displayName = "Admin & Operations",
        industryTag = "Ops • HR • Public Sector",
        tagline = "Pure ATS-strict clarity",
        description = "Zero-graphic single-column layout in standard black-on-white typography with plain headings for maximum parsing reliability across Workday, Taleo & MyCareersFuture.",
        isAtsStrictSingleColumn = true,
        recommendedFor = "Administration, HR, logistics, procurement & civil service",
        sectionOrderNote = "Summary -> Experience -> Skills -> Education -> Certifications"
    ),
    EXPERIENCED_PROFESSIONAL(
        displayName = "Engineering & Technical",
        industryTag = "PE • Built Env • Mfg",
        tagline = "Licences & specs first",
        description = "Structured steel-navy technical layout highlighting safety/professional licences, standards, technical tools, and project execution across one or more A4 pages.",
        isAtsStrictSingleColumn = true,
        recommendedFor = "Civil, mechanical, electrical, QA/QC & industrial engineers",
        sectionOrderNote = "Summary -> Licences -> Skills -> Experience -> Projects -> Education"
    ),
    FRESH_GRADUATE(
        displayName = "Fresh Graduate",
        industryTag = "Uni • Poly • Interns",
        tagline = "Education & projects first",
        description = "Structured single-column layout placing degrees, honours, capstone projects, and internships at the top for NUS, NTU, SMU, SUTD, SIT, SUSS & polytechnic graduates.",
        isAtsStrictSingleColumn = true,
        recommendedFor = "Recent graduates, management associates & internship applicants",
        sectionOrderNote = "Summary -> Education -> Projects -> Experience -> Skills -> CCAs"
    )
}

enum class DateFormatPreference(val label: String, val example: String) {
    MMM_YYYY("MMM YYYY", "Jan 2024"),
    MM_YYYY("MM/YYYY", "01/2024"),
    YYYY("YYYY", "2024")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@JsonClass(generateAdapter = true)
data class PersonalInfo(
    val fullName: String = "",
    val targetRole: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "",
    val linkedInUrl: String = "",
    val portfolioUrl: String = "",
    val includePhoto: Boolean = false,
    val photoUri: String = ""
)

@JsonClass(generateAdapter = true)
data class WorkExperience(
    val id: String = "",
    val jobTitle: String = "",
    val company: String = "",
    val location: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val isCurrent: Boolean = false,
    val bullets: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class Education(
    val id: String = "",
    val institution: String = "",
    val qualification: String = "",
    val fieldOfStudy: String = "",
    val graduationDate: String = "",
    val results: String = "",
    val highlights: String = ""
)

@JsonClass(generateAdapter = true)
data class SkillGroups(
    val technicalSkills: List<String> = emptyList(),
    val softSkills: List<String> = emptyList(),
    val industrySkills: List<String> = emptyList()
) {
    fun allSkills(): List<String> = (technicalSkills + softSkills + industrySkills)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
}

@JsonClass(generateAdapter = true)
data class Certification(
    val id: String = "",
    val name: String = "",
    val issuingOrganisation: String = "",
    val dateObtained: String = "",
    val credentialId: String = ""
)

@JsonClass(generateAdapter = true)
data class ProjectItem(
    val id: String = "",
    val title: String = "",
    val roleOrContext: String = "",
    val description: String = "",
    val technologies: List<String> = emptyList(),
    val outcomes: String = ""
)

@JsonClass(generateAdapter = true)
data class LanguageEntry(
    val id: String = "",
    val language: String = "",
    val proficiency: String = "Professional Working"
)

@JsonClass(generateAdapter = true)
data class AdditionalInfoItem(
    val id: String = "",
    val category: String = "Volunteer Work",
    val title: String = "",
    val organisation: String = "",
    val date: String = "",
    val details: String = ""
)

@JsonClass(generateAdapter = true)
data class ResumeDocument(
    val id: String,
    val title: String,
    val templateId: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS,
    val isDemo: Boolean = false,
    val personalInfo: PersonalInfo = PersonalInfo(),
    val summary: String = "",
    val experiences: List<WorkExperience> = emptyList(),
    val educations: List<Education> = emptyList(),
    val skills: SkillGroups = SkillGroups(),
    val certifications: List<Certification> = emptyList(),
    val projects: List<ProjectItem> = emptyList(),
    val languages: List<LanguageEntry> = emptyList(),
    val additionalInfo: List<AdditionalInfoItem> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    // Original import protection & multi-version lineage (all optional for full backward compatibility)
    val parentResumeId: String? = null,
    val versionLabel: String = "",
    val sourceFileName: String = "",
    val sourceFilePath: String = "",
    val originalExtractedText: String = "",
    // Custom section arrangement & visibility (empty = template defaults)
    val sectionOrder: List<String> = emptyList(),
    val hiddenSections: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val appName: String = "ResumeCraft SG",
    val resumes: List<ResumeDocument> = emptyList()
)
