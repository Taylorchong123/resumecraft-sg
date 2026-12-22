package com.example.ai

import android.graphics.Bitmap
import com.example.data.model.AdditionalInfoItem
import com.example.data.model.Certification
import com.example.data.model.Education
import com.example.data.model.LanguageEntry
import com.example.data.model.PersonalInfo
import com.example.data.model.ProjectItem
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.model.SkillGroups
import com.example.data.model.WorkExperience
import com.example.domain.ParsedResumeResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class JobKeywordMatch(
    val keyword: String,
    val matched: Boolean
)

data class JobHighlightItem(
    val text: String,
    val matched: Boolean = false
)

data class AiJobTailorAnalysis(
    val matchScore: Int,
    val scoreLabel: String,
    val summary: String,
    val keywords: List<JobKeywordMatch>,
    val requirements: List<JobHighlightItem>,
    val responsibilities: List<JobHighlightItem>,
    val emphasisNotes: List<String>,
    val suggestions: List<AiSuggestionItem>,
    val followUpQuestions: List<String> = emptyList()
)

object AiImportHelper {

    // Singapore NRIC/FIN redaction regex to minimise sensitive PII transmitted to cloud AI.
    private val sgNricRegex = Regex("""\b[STFGM]\d{7}[A-Z]\b""", RegexOption.IGNORE_CASE)

    fun redactSensitiveIdentifiers(text: String): String =
        sgNricRegex.replace(text, "[REDACTED-ID]")

    val structuredResumeSchema: Schema = Schema.obj(
        properties = mapOf(
            "personalInfo" to Schema.obj(
                properties = mapOf(
                    "fullName" to Schema.string(),
                    "targetRole" to Schema.string(),
                    "email" to Schema.string(),
                    "phone" to Schema.string(),
                    "location" to Schema.string(),
                    "linkedInUrl" to Schema.string(),
                    "portfolioUrl" to Schema.string()
                )
            ),
            "summary" to Schema.string(),
            "experiences" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "jobTitle" to Schema.string(),
                        "company" to Schema.string(),
                        "location" to Schema.string(),
                        "startDate" to Schema.string(),
                        "endDate" to Schema.string(),
                        "isCurrent" to Schema.boolean(),
                        "bullets" to Schema.array(items = Schema.string())
                    )
                )
            ),
            "educations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "institution" to Schema.string(),
                        "qualification" to Schema.string(),
                        "fieldOfStudy" to Schema.string(),
                        "graduationDate" to Schema.string(),
                        "results" to Schema.string(),
                        "highlights" to Schema.string()
                    )
                )
            ),
            "technicalSkills" to Schema.array(items = Schema.string()),
            "softSkills" to Schema.array(items = Schema.string()),
            "industrySkills" to Schema.array(items = Schema.string()),
            "certifications" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "issuingOrganisation" to Schema.string(),
                        "dateObtained" to Schema.string(),
                        "credentialId" to Schema.string()
                    )
                )
            ),
            "projects" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "roleOrContext" to Schema.string(),
                        "description" to Schema.string(),
                        "technologies" to Schema.array(items = Schema.string()),
                        "outcomes" to Schema.string()
                    )
                )
            ),
            "languages" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "language" to Schema.string(),
                        "proficiency" to Schema.string()
                    )
                )
            ),
            "additionalInfo" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.string(),
                        "title" to Schema.string(),
                        "organisation" to Schema.string(),
                        "date" to Schema.string(),
                        "details" to Schema.string()
                    )
                )
            ),
            "unconfirmedItems" to Schema.array(
                items = Schema.string(),
                description = "Questions or flags asking the user to confirm ambiguous, unreadable, or missing details instead of inventing them"
            ),
            "unmappedNotes" to Schema.array(
                items = Schema.string(),
                description = "Original resume details that did not cleanly fit the standard fields above so nothing important is lost"
            )
        )
    )

    val jobTailorSchema: Schema = Schema.obj(
        properties = mapOf(
            "matchScore" to Schema.integer(description = "Realistic alignment score 0 to 100 based strictly on factual resume vs job description"),
            "scoreLabel" to Schema.string(description = "Short label: 'Strong Match', 'Good Match', 'Moderate Match', or 'Needs Alignment'"),
            "summary" to Schema.string(description = "Concise, honest 2-3 sentence alignment overview in Singapore English"),
            "keywords" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "keyword" to Schema.string(),
                        "matched" to Schema.boolean()
                    )
                ),
                description = "Key skills and domain keywords from the job description and whether they appear in the resume"
            ),
            "requirements" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(),
                        "matched" to Schema.boolean()
                    )
                ),
                description = "Core job requirements extracted from the pasted job description"
            ),
            "responsibilities" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(),
                        "matched" to Schema.boolean()
                    )
                ),
                description = "Key responsibilities extracted from the pasted job description"
            ),
            "emphasisNotes" to Schema.array(
                items = Schema.string(),
                description = "Specific advice on which EXISTING experience and skills in the resume to emphasise"
            ),
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(),
                        "originalText" to Schema.string(),
                        "suggestedText" to Schema.string(),
                        "rationale" to Schema.string(),
                        "category" to Schema.enumeration(
                            values = listOf("summary", "bullet", "technical_skill", "soft_skill", "text")
                        )
                    )
                ),
                description = "Side-by-side truthful improvements tailored to the job description without inventing facts"
            ),
            "followUpQuestions" to Schema.array(
                items = Schema.string(),
                description = "Questions asking the user for missing verified facts or metrics"
            )
        )
    )

    fun buildOcrModel(): GenerativeModel = Firebase.ai.generativeModel(
        modelName = "gemini-4-hydrogen",
        generationConfig = generationConfig {
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
        }
    )

    fun buildStructuredParsePrompt(rawText: String, fileName: String): String = buildString {
        appendLine("You are organising an existing uploaded resume ($fileName) into structured ResumeCraft SG JSON.")
        appendLine("CRITICAL INTEGRITY RULES:")
        appendLine("1. Preserve EVERY piece of original factual resume content accurately.")
        appendLine("2. NEVER invent, guess, or fabricate names, dates, employers, grades, achievements, or metrics.")
        appendLine("3. Omit NRIC/FIN, date of birth, marital status, or religion if present.")
        appendLine("4. Use empty strings \"\" or empty arrays [] whenever information is absent.")
        appendLine("5. List any ambiguous, incomplete, or unreadable items in unconfirmedItems[] so the user can verify them.")
        appendLine("6. Place any genuine resume detail that doesn't cleanly fit a structured field in unmappedNotes[].")
        appendLine("7. Normalise dates cleanly as YYYY-MM when month & year are present, or YYYY when only year is given.")
        appendLine()
        appendLine("RAW EXTRACTED RESUME TEXT:")
        appendLine(redactSensitiveIdentifiers(rawText).take(14_000))
    }

    fun buildJobTailorPrompt(resumeContext: String, jobDescription: String): String = buildString {
        appendLine("Analyse this candidate's factual resume against the pasted Singapore job description (from JobStreet, LinkedIn, or MyCareersFuture).")
        appendLine("STRICT RULES:")
        appendLine("1. Never invent experience, employers, certifications, numbers, or achievements.")
        appendLine("2. Never encourage keyword stuffing or guarantee hiring/ATS success.")
        appendLine("3. Recommend which EXISTING experiences and skills to emphasise in emphasisNotes[].")
        appendLine("4. In suggestions[], keep originalText exact from the resume so the user can review side by side and accept, reject, or edit each item.")
        appendLine("5. Use professional Singapore English spelling (organised, analysed, optimised, programme).")
        appendLine("6. Extract up to 12 concise keywords/skills, up to 5 requirements, and up to 5 responsibilities directly from the job description.")
        appendLine()
        appendLine("CANDIDATE RESUME (factual source):")
        appendLine(redactSensitiveIdentifiers(resumeContext).take(9_000))
        appendLine()
        appendLine("PASTED JOB DESCRIPTION:")
        appendLine(redactSensitiveIdentifiers(jobDescription).take(6_500))
    }

    fun buildOcrContent(bitmaps: List<Bitmap>) = content {
        bitmaps.forEach { image(it) }
        text(
            """
            Transcribe ALL readable text from these scanned resume page images verbatim, preserving line breaks, headings, bullet points, job titles, dates, education, and skills.
            Do NOT summarise, rewrite, correct, or invent any text. Omit NRIC/FIN numbers if visible.
            """.trimIndent()
        )
    }

    internal fun parseStructuredResumeJson(
        rawJson: String,
        sourceFileName: String,
        savedOriginalPath: String,
        originalExtractedText: String,
        templateId: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS
    ): ParsedResumeResult {
        val json = JSONObject(rawJson)
        val p = json.optJSONObject("personalInfo")
        val personal = PersonalInfo(
            fullName = p?.optString("fullName").orEmpty().trim(),
            targetRole = p?.optString("targetRole").orEmpty().trim(),
            email = p?.optString("email").orEmpty().trim(),
            phone = p?.optString("phone").orEmpty().trim(),
            location = p?.optString("location").orEmpty().trim(),
            linkedInUrl = p?.optString("linkedInUrl").orEmpty().trim(),
            portfolioUrl = p?.optString("portfolioUrl").orEmpty().trim(),
            includePhoto = false
        )

        val experiences = json.optJSONArray("experiences").toObjects { obj ->
            val jobTitle = obj.optString("jobTitle").trim()
            val company = obj.optString("company").trim()
            val bullets = obj.optJSONArray("bullets").toStringList()
            if (jobTitle.isBlank() && company.isBlank() && bullets.isEmpty()) null
            else WorkExperience(
                id = UUID.randomUUID().toString(),
                jobTitle = jobTitle,
                company = company,
                location = obj.optString("location").trim(),
                startDate = obj.optString("startDate").trim(),
                endDate = obj.optString("endDate").trim(),
                isCurrent = obj.optBoolean("isCurrent", false),
                bullets = bullets
            )
        }

        val educations = json.optJSONArray("educations").toObjects { obj ->
            val inst = obj.optString("institution").trim()
            val qual = obj.optString("qualification").trim()
            if (inst.isBlank() && qual.isBlank()) null
            else Education(
                id = UUID.randomUUID().toString(),
                institution = inst,
                qualification = qual,
                fieldOfStudy = obj.optString("fieldOfStudy").trim(),
                graduationDate = obj.optString("graduationDate").trim(),
                results = obj.optString("results").trim(),
                highlights = obj.optString("highlights").trim()
            )
        }

        val certifications = json.optJSONArray("certifications").toObjects { obj ->
            val name = obj.optString("name").trim()
            if (name.isBlank()) null
            else Certification(
                id = UUID.randomUUID().toString(),
                name = name,
                issuingOrganisation = obj.optString("issuingOrganisation").trim(),
                dateObtained = obj.optString("dateObtained").trim(),
                credentialId = obj.optString("credentialId").trim()
            )
        }

        val projects = json.optJSONArray("projects").toObjects { obj ->
            val title = obj.optString("title").trim()
            val desc = obj.optString("description").trim()
            if (title.isBlank() && desc.isBlank()) null
            else ProjectItem(
                id = UUID.randomUUID().toString(),
                title = title,
                roleOrContext = obj.optString("roleOrContext").trim(),
                description = desc,
                technologies = obj.optJSONArray("technologies").toStringList(),
                outcomes = obj.optString("outcomes").trim()
            )
        }

        val languages = json.optJSONArray("languages").toObjects { obj ->
            val lang = obj.optString("language").trim()
            if (lang.isBlank()) null
            else LanguageEntry(
                id = UUID.randomUUID().toString(),
                language = lang,
                proficiency = obj.optString("proficiency").trim().ifBlank { "Professional Working" }
            )
        }

        val additionalInfo = json.optJSONArray("additionalInfo").toObjects { obj ->
            val title = obj.optString("title").trim()
            val details = obj.optString("details").trim()
            if (title.isBlank() && details.isBlank()) null
            else AdditionalInfoItem(
                id = UUID.randomUUID().toString(),
                category = obj.optString("category").trim().ifBlank { "Additional" },
                title = title.ifBlank { details.take(48) },
                organisation = obj.optString("organisation").trim(),
                date = obj.optString("date").trim(),
                details = details
            )
        }

        val unmapped = json.optJSONArray("unmappedNotes").toStringList()
        val finalAdditional = if (unmapped.isNotEmpty()) {
            additionalInfo + AdditionalInfoItem(
                id = UUID.randomUUID().toString(),
                category = "Preserved Import Notes",
                title = "Additional details from original file",
                details = unmapped.joinToString("\n• ", prefix = "• ")
            )
        } else {
            additionalInfo
        }

        val baseTitle = sourceFileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Imported Resume" }

        val document = ResumeDocument(
            id = UUID.randomUUID().toString(),
            title = "$baseTitle (Editable Copy)",
            templateId = templateId,
            personalInfo = personal,
            summary = json.optString("summary").trim(),
            experiences = experiences,
            educations = educations,
            skills = SkillGroups(
                technicalSkills = json.optJSONArray("technicalSkills").toStringList().distinctBy { it.lowercase() },
                softSkills = json.optJSONArray("softSkills").toStringList().distinctBy { it.lowercase() },
                industrySkills = json.optJSONArray("industrySkills").toStringList().distinctBy { it.lowercase() }
            ),
            certifications = certifications,
            projects = projects,
            languages = languages,
            additionalInfo = finalAdditional,
            versionLabel = "Imported Copy",
            sourceFileName = sourceFileName,
            sourceFilePath = savedOriginalPath,
            originalExtractedText = originalExtractedText
        )

        return ParsedResumeResult(
            document = document,
            unconfirmedItems = json.optJSONArray("unconfirmedItems").toStringList(),
            unmappedNotes = unmapped,
            parsedByAi = true
        )
    }

    internal fun parseJobTailorJson(rawJson: String): AiJobTailorAnalysis {
        val json = JSONObject(rawJson)
        val rawScore = json.optInt("matchScore", 0).coerceIn(0, 100)
        val label = json.optString("scoreLabel").trim().ifBlank {
            when {
                rawScore >= 85 -> "Strong Match"
                rawScore >= 70 -> "Good Match"
                rawScore >= 50 -> "Moderate Match"
                else -> "Needs Alignment"
            }
        }
        val keywords = json.optJSONArray("keywords").toObjects { obj ->
            val kw = obj.optString("keyword").trim()
            if (kw.isBlank()) null else JobKeywordMatch(kw, obj.optBoolean("matched", false))
        }
        val requirements = json.optJSONArray("requirements").toObjects { obj ->
            val t = obj.optString("text").trim()
            if (t.isBlank()) null else JobHighlightItem(t, obj.optBoolean("matched", false))
        }
        val responsibilities = json.optJSONArray("responsibilities").toObjects { obj ->
            val t = obj.optString("text").trim()
            if (t.isBlank()) null else JobHighlightItem(t, obj.optBoolean("matched", false))
        }
        val suggestions = json.optJSONArray("suggestions").toObjects { obj ->
            val suggested = obj.optString("suggestedText").trim()
            if (suggested.isBlank()) null else AiSuggestionItem(
                id = UUID.randomUUID().toString(),
                label = obj.optString("label").ifBlank { "Tailored Edit" },
                originalText = obj.optString("originalText").trim(),
                suggestedText = suggested,
                rationale = obj.optString("rationale").trim(),
                category = obj.optString("category").ifBlank { "text" }
            )
        }
        return AiJobTailorAnalysis(
            matchScore = rawScore,
            scoreLabel = label,
            summary = json.optString("summary").trim(),
            keywords = keywords,
            requirements = requirements,
            responsibilities = responsibilities,
            emphasisNotes = json.optJSONArray("emphasisNotes").toStringList(),
            suggestions = suggestions,
            followUpQuestions = json.optJSONArray("followUpQuestions").toStringList()
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).trim().takeIf(String::isNotBlank) }
    }

    private inline fun <T> JSONArray?.toObjects(transform: (JSONObject) -> T?): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optJSONObject(idx)?.let(transform)
        }
    }
}
