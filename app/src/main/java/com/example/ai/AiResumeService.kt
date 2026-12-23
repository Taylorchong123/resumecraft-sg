package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CoverLetterAction
import com.example.data.model.CoverLetterDocument
import com.example.data.model.ResumeDocument
import com.example.domain.ParsedResumeResult
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiResumeService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiWritingTask(val label: String, val helperText: String) {
    PROFESSIONAL_SUMMARY(
        label = "Summary",
        helperText = "Generates a professional summary grounded strictly in your work experience and skills."
    ),
    STAR_METHOD(
        label = "STAR Rewrite",
        helperText = "Rewrites work experience using Situation, Task, Action, and Result without fabricating facts."
    ),
    MEASURABLE_ACHIEVEMENT(
        label = "Achievement Bullets",
        helperText = "Converts basic responsibilities into achievement-focused bullet points while flagging missing metrics."
    ),
    SUGGEST_SKILLS(
        label = "Suggest Skills",
        helperText = "Suggests relevant technical and soft skills tailored to your experience and target role."
    ),
    GRAMMAR_POLISH(
        label = "SG English Grammar",
        helperText = "Corrects grammar and phrasing using professional Singapore English spelling (e.g. organised, analysed)."
    ),
    TAILOR_TO_JOB(
        label = "Adapt to Job",
        helperText = "Adapts resume wording truthfully to align with a pasted job description."
    )
}

enum class SuggestionDecision {
    PENDING,
    ACCEPTED,
    REJECTED
}

/**
 * An individual, independently actionable AI suggestion so users can view
 * Original vs AI-Improved side by side and Accept, Reject, or Edit each one.
 */
data class AiSuggestionItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val originalText: String,
    val suggestedText: String,
    val rationale: String = "",
    val category: String = "text", // "summary" | "bullet" | "technical_skill" | "soft_skill" | "text"
    val decision: SuggestionDecision = SuggestionDecision.PENDING
)

data class AiSuggestionResult(
    val items: List<AiSuggestionItem>,
    val overviewNote: String,
    val followUpQuestions: List<String> = emptyList()
)

data class AiAtsRecommendation(
    val section: String,
    val recommendation: String,
    val jdRelation: String
)

data class AiAtsDeepReview(
    val summary: String,
    val strengths: List<String>,
    val gaps: List<String>,
    val sectionsNeedingAttention: List<String> = emptyList(),
    val actionableEdits: List<String> = emptyList(),
    val recommendations: List<AiAtsRecommendation> = emptyList()
)

interface AiResumeService {
    val isFirebaseConfigured: Boolean

    suspend fun generateSuggestion(
        task: AiWritingTask,
        resume: ResumeDocument,
        sourceText: String,
        jobDescription: String
    ): Result<AiSuggestionResult>

    suspend fun reviewAtsWithAi(
        resume: ResumeDocument,
        jobDescription: String
    ): Result<AiAtsDeepReview>

    suspend fun reviewAtsTextWithAi(
        sourceLabel: String,
        resumeText: String,
        jobDescription: String
    ): Result<AiAtsDeepReview>

    suspend fun extractTextFromScannedPdfPages(
        pages: List<Bitmap>
    ): Result<String> = Result.failure(UnsupportedOperationException("OCR not configured."))

    suspend fun parseResumeStructure(
        rawText: String,
        sourceFileName: String,
        savedOriginalPath: String
    ): Result<ParsedResumeResult> = Result.failure(UnsupportedOperationException("Structured AI parsing not configured."))

    suspend fun analyseAndTailorToJob(
        resume: ResumeDocument,
        jobDescription: String
    ): Result<AiJobTailorAnalysis> = Result.failure(UnsupportedOperationException("Job tailoring not configured."))

    suspend fun generateCoverLetter(
        action: CoverLetterAction,
        draft: CoverLetterDocument,
        resume: ResumeDocument?
    ): Result<CoverLetterGenerationResult> = Result.failure(UnsupportedOperationException("Cover letter AI not configured."))
}

class FirebaseAiResumeService(private val context: Context) : AiResumeService {

    override val isFirebaseConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    private val systemPrompt = content {
        text(
            """
            You are ResumeCraft SG's career writing assistant for job seekers in Singapore.
            Strict rules:
            1. Write in clear, concise, professional Singapore English (British/SG spelling: organised, analysed, optimised, programme, standardise, collaborate, colour, centre).
            2. ONLY use factual information supplied by the user. NEVER invent, fabricate, or assume employment history, job titles, employers, dates, qualifications, certifications, metrics, percentages, dollar figures, or team sizes.
            3. If STAR components (Situation, Task, Action, Result) or measurable outcomes are missing, do NOT make them up—keep the wording truthful and add targeted questions in followUpQuestions asking the user for those verified details.
            4. Never suggest adding NRIC/FIN, date of birth, marital status, or religion.
            5. Return independent, bite-sized items in suggestions[] so the user can accept, reject, or edit each suggestion separately.
            6. Never claim that any wording guarantees hiring success or passing an employer's ATS.
            """.trimIndent()
        )
    }

    private val suggestionItemSchema = Schema.obj(
        properties = mapOf(
            "label" to Schema.string(description = "Short label, e.g. 'Professional Summary', 'Bullet 1', 'STAR Rewrite 1', 'Technical Skill', 'Soft Skill'"),
            "originalText" to Schema.string(description = "Exact original user snippet this item improves (empty string if proposing a new summary or skill)"),
            "suggestedText" to Schema.string(description = "Improved truthful suggestion in Singapore English"),
            "rationale" to Schema.string(description = "Brief note explaining why this change helps"),
            "category" to Schema.enumeration(
                values = listOf("summary", "bullet", "technical_skill", "soft_skill", "text"),
                description = "Type of suggestion so the app can apply it accurately"
            )
        )
    )

    private val suggestionSchema = Schema.obj(
        properties = mapOf(
            "overviewNote" to Schema.string(description = "Concise overall summary of the suggested improvements"),
            "suggestions" to Schema.array(
                items = suggestionItemSchema,
                description = "List of individual suggestions users can accept, reject, or edit separately"
            ),
            "followUpQuestions" to Schema.array(
                items = Schema.string(),
                description = "Specific questions asking the user for missing verified facts, STAR outcomes, or metrics"
            )
        ),
        optionalProperties = listOf("followUpQuestions")
    )

    private val atsRecommendationSchema = Schema.obj(
        properties = mapOf(
            "section" to Schema.string(description = "Resume section affected, e.g. 'Work Experience', 'Skills', 'Summary', 'Education'"),
            "recommendation" to Schema.string(description = "Truthful, practical improvement without encouraging keyword stuffing"),
            "jdRelation" to Schema.string(description = "Explicit explanation of how this recommendation relates to the supplied job description")
        )
    )

    private val atsReviewSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Balanced, honest assessment of resume alignment with the job description across keywords, skills, title, qualifications, experience, structure, and parsing"),
            "strengths" to Schema.array(items = Schema.string(), description = "Concrete strengths grounded in the resume"),
            "gaps" to Schema.array(items = Schema.string(), description = "Missing qualifications, skills, title mismatch, or clarity gaps vs the job description"),
            "sectionsNeedingAttention" to Schema.array(items = Schema.string(), description = "Sections that need refinement with a brief reason"),
            "recommendations" to Schema.array(items = atsRecommendationSchema, description = "Targeted improvements linked explicitly to the job description")
        )
    )

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemPrompt,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primarySuggestionModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, suggestionSchema)
    }
    private val fallbackSuggestionModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, suggestionSchema)
    }
    private val primaryAtsModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, atsReviewSchema)
    }
    private val fallbackAtsModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, atsReviewSchema)
    }
    private val primaryParseModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, AiImportHelper.structuredResumeSchema)
    }
    private val fallbackParseModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, AiImportHelper.structuredResumeSchema)
    }
    private val primaryTailorModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, AiImportHelper.jobTailorSchema)
    }
    private val fallbackTailorModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, AiImportHelper.jobTailorSchema)
    }
    private val ocrModel by lazy {
        AiImportHelper.buildOcrModel()
    }
    private val primaryCoverLetterModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, AiCoverLetterHelper.coverLetterSchema)
    }
    private val fallbackCoverLetterModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, AiCoverLetterHelper.coverLetterSchema)
    }

    private fun ensureConfigured(): IllegalStateException? {
        if (isFirebaseConfigured) return null
        return IllegalStateException(
            "Firebase AI Logic is not yet connected to this build. Your resumes, local ATS checker, templates, and A4 PDF export work fully offline."
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun generateSuggestion(
        task: AiWritingTask,
        resume: ResumeDocument,
        sourceText: String,
        jobDescription: String
    ): Result<AiSuggestionResult> {
        ensureConfigured()?.let { return Result.failure(it) }

        val taskDirective = when (task) {
            AiWritingTask.PROFESSIONAL_SUMMARY ->
                "Generate 2 distinct, concise professional summary options (category='summary', 2-4 sentences each) based strictly on the user's supplied work experience and skills. Do not invent years of experience or qualifications."
            AiWritingTask.STAR_METHOD ->
                "Rewrite each provided work experience item/bullet using the STAR method (Situation, Task, Action, Result) as clear, resume-ready phrasing (category='bullet'). Use ONLY facts provided by the user. If Situation or Result is missing, keep wording factual and add followUpQuestions asking for those missing details."
            AiWritingTask.MEASURABLE_ACHIEVEMENT ->
                "Convert each basic job responsibility into a crisp, achievement-focused bullet point opening with a strong action verb (category='bullet'). NEVER invent numbers, percentages, or dollar figures; add followUpQuestions asking the user for verified outcomes/scope where helpful."
            AiWritingTask.SUGGEST_SKILLS ->
                "Suggest 4-6 relevant technical skills (category='technical_skill', suggestedText=just the concise skill name) and 4-5 relevant soft skills (category='soft_skill', suggestedText=just the concise skill name) based strictly on the user's work experience, projects, and optional target job description. Explain in rationale why each fits."
            AiWritingTask.GRAMMAR_POLISH ->
                "Correct grammar, punctuation, clarity, and Singapore English spelling in the user's text. Return one suggestion item per paragraph or bullet (preserving exact originalText for side-by-side comparison)."
            AiWritingTask.TAILOR_TO_JOB ->
                "Adapt the user's wording to align truthfully with key terminology and priorities from the pasted job description. Return separate suggestion items for each revised statement (preserving originalText) and list genuine gaps in followUpQuestions."
        }

        val prompt = buildString {
            appendLine("Task: ${task.label}")
            appendLine("Instructions: $taskDirective")
            appendLine()
            appendLine("USER RESUME CONTEXT (factual source):")
            appendLine(buildResumeContext(resume))
            if (sourceText.isNotBlank()) {
                appendLine()
                appendLine("USER ORIGINAL TEXT TO IMPROVE:")
                appendLine(sourceText)
            }
            if (jobDescription.isNotBlank()) {
                appendLine()
                appendLine("TARGET JOB DESCRIPTION:")
                appendLine(jobDescription.take(4500))
            }
        }

        return try {
            val rawJson = runWithFallback(primarySuggestionModel, fallbackSuggestionModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }
            val parsed = parseSuggestionJson(rawJson)
            if (parsed.items.isEmpty()) {
                return Result.failure(IllegalStateException("Gemini did not return any actionable suggestions. Try adding more detail to your input."))
            }
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI suggestion timed out", e)
            Result.failure(Exception("AI request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI suggestion failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to reach Gemini via Firebase AI Logic."))
        }
    }

    override suspend fun reviewAtsWithAi(
        resume: ResumeDocument,
        jobDescription: String
    ): Result<AiAtsDeepReview> = reviewAtsTextWithAi(
        sourceLabel = resume.title,
        resumeText = buildResumeContext(resume),
        jobDescription = jobDescription
    )

    override suspend fun reviewAtsTextWithAi(
        sourceLabel: String,
        resumeText: String,
        jobDescription: String
    ): Result<AiAtsDeepReview> {
        ensureConfigured()?.let { return Result.failure(it) }

        val prompt = buildString {
            appendLine("Provide an honest, comprehensive ATS compatibility review for a Singapore job application.")
            appendLine("Evaluate keyword relevance, skills matching, job title relevance, qualifications matching, experience relevance, resume structure, and ATS parsing clarity.")
            appendLine("Strict rules:")
            appendLine("- Never invent experience or encourage keyword stuffing.")
            appendLine("- Never guarantee ATS acceptance, shortlisting, or interviews.")
            appendLine("- For every recommendation, clearly explain in jdRelation how it connects to the supplied job description.")
            appendLine()
            appendLine("RESUME ($sourceLabel):")
            appendLine(resumeText.take(8000))
            appendLine()
            appendLine("JOB DESCRIPTION:")
            appendLine(jobDescription.take(5500))
        }

        return try {
            val rawJson = runWithFallback(primaryAtsModel, fallbackAtsModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty ATS review."))
            }
            Result.success(parseAtsReviewJson(rawJson))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI ATS review timed out", e)
            Result.failure(Exception("AI ATS review timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI ATS review failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to run Gemini ATS review."))
        }
    }

    override suspend fun extractTextFromScannedPdfPages(pages: List<Bitmap>): Result<String> {
        ensureConfigured()?.let { return Result.failure(it) }
        if (pages.isEmpty()) return Result.failure(IllegalArgumentException("No scanned pages were provided for OCR."))
        return try {
            val contentPayload = AiImportHelper.buildOcrContent(pages)
            val buffer = StringBuilder()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                ocrModel.generateContentStream(contentPayload).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
            }
            val text = buffer.toString().trim()
            if (text.isBlank()) Result.failure(IllegalStateException("OCR could not read text from the scanned PDF pages."))
            else Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scanned PDF OCR failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to run OCR on scanned PDF."))
        }
    }

    override suspend fun parseResumeStructure(
        rawText: String,
        sourceFileName: String,
        savedOriginalPath: String
    ): Result<ParsedResumeResult> {
        ensureConfigured()?.let { return Result.failure(it) }
        if (rawText.isBlank()) return Result.failure(IllegalArgumentException("No extracted text available to organise."))
        val prompt = AiImportHelper.buildStructuredParsePrompt(rawText, sourceFileName)
        return try {
            val rawJson = runWithFallback(primaryParseModel, fallbackParseModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty resume structure."))
            }
            Result.success(
                AiImportHelper.parseStructuredResumeJson(
                    rawJson = rawJson,
                    sourceFileName = sourceFileName,
                    savedOriginalPath = savedOriginalPath,
                    originalExtractedText = rawText
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured resume parse failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to organise resume sections with Gemini AI."))
        }
    }

    override suspend fun analyseAndTailorToJob(
        resume: ResumeDocument,
        jobDescription: String
    ): Result<AiJobTailorAnalysis> {
        ensureConfigured()?.let { return Result.failure(it) }
        val prompt = AiImportHelper.buildJobTailorPrompt(buildResumeContext(resume), jobDescription)
        return try {
            val rawJson = runWithFallback(primaryTailorModel, fallbackTailorModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty job alignment analysis."))
            }
            Result.success(AiImportHelper.parseJobTailorJson(rawJson))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Job tailoring analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to analyse resume against this job description."))
        }
    }

    override suspend fun generateCoverLetter(
        action: CoverLetterAction,
        draft: CoverLetterDocument,
        resume: ResumeDocument?
    ): Result<CoverLetterGenerationResult> {
        ensureConfigured()?.let { return Result.failure(it) }
        val contextText = resume?.let { buildResumeContext(it) }.orEmpty()
        val prompt = AiCoverLetterHelper.buildPrompt(action, draft, resume, contextText)
        return try {
            val rawJson = runWithFallback(primaryCoverLetterModel, fallbackCoverLetterModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty cover letter."))
            }
            val parsed = AiCoverLetterHelper.parseCoverLetterJson(rawJson)
            if (parsed.coverLetterText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini did not produce cover letter text. Please add more detail and try again."))
            }
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cover letter generation timed out", e)
            Result.failure(Exception("Cover letter request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cover letter generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to generate cover letter with Gemini AI."))
        }
    }

    internal fun parseAtsReviewJson(rawJson: String): AiAtsDeepReview {
        val json = JSONObject(rawJson)
        val recArray = json.optJSONArray("recommendations") ?: JSONArray()
        val recommendations = (0 until recArray.length()).mapNotNull { i ->
            val obj = recArray.optJSONObject(i) ?: return@mapNotNull null
            val rec = obj.optString("recommendation").trim()
            if (rec.isBlank()) return@mapNotNull null
            AiAtsRecommendation(
                section = obj.optString("section").ifBlank { "General" },
                recommendation = rec,
                jdRelation = obj.optString("jdRelation").trim()
            )
        }
        return AiAtsDeepReview(
            summary = json.optString("summary").trim(),
            strengths = json.optJSONArray("strengths").toStringList(),
            gaps = json.optJSONArray("gaps").toStringList(),
            sectionsNeedingAttention = json.optJSONArray("sectionsNeedingAttention").toStringList(),
            actionableEdits = recommendations.map { it.recommendation },
            recommendations = recommendations
        )
    }

    internal fun parseSuggestionJson(rawJson: String): AiSuggestionResult {
        val json = JSONObject(rawJson)
        val arr = json.optJSONArray("suggestions") ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val suggested = obj.optString("suggestedText").trim()
            if (suggested.isBlank()) return@mapNotNull null
            AiSuggestionItem(
                id = UUID.randomUUID().toString(),
                label = obj.optString("label").ifBlank { "Suggestion ${idx + 1}" },
                originalText = obj.optString("originalText").trim(),
                suggestedText = suggested,
                rationale = obj.optString("rationale").trim(),
                category = obj.optString("category").ifBlank { "text" }
            )
        }
        return AiSuggestionResult(
            items = items,
            overviewNote = json.optString("overviewNote").trim(),
            followUpQuestions = json.optJSONArray("followUpQuestions").toStringList()
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }
    }

    private fun buildResumeContext(resume: ResumeDocument): String = buildString {
        appendLine("Target Role: ${resume.personalInfo.targetRole}")
        appendLine("Summary: ${resume.summary}")
        if (resume.experiences.isNotEmpty()) {
            appendLine("Work Experience:")
            resume.experiences.forEach { exp ->
                appendLine("- ${exp.jobTitle} at ${exp.company} (${exp.startDate} to ${if (exp.isCurrent) "Present" else exp.endDate})")
                exp.bullets.forEach { appendLine("  * $it") }
            }
        }
        if (resume.educations.isNotEmpty()) {
            appendLine("Education:")
            resume.educations.forEach { edu ->
                appendLine("- ${edu.qualification} in ${edu.fieldOfStudy}, ${edu.institution} (${edu.graduationDate}) ${edu.results}")
            }
        }
        val tech = resume.skills.technicalSkills
        val industry = resume.skills.industrySkills
        val soft = resume.skills.softSkills
        if (tech.isNotEmpty()) appendLine("Technical Skills: ${tech.joinToString(", ")}")
        if (industry.isNotEmpty()) appendLine("Domain Skills: ${industry.joinToString(", ")}")
        if (soft.isNotEmpty()) appendLine("Soft Skills: ${soft.joinToString(", ")}")
        if (resume.certifications.isNotEmpty()) {
            appendLine("Certifications: ${resume.certifications.joinToString("; ") { "${it.name} (${it.issuingOrganisation})" }}")
        }
        if (resume.projects.isNotEmpty()) {
            appendLine("Projects:")
            resume.projects.forEach { p ->
                appendLine("- ${p.title}: ${p.description} | Tech: ${p.technologies.joinToString(", ")} | Outcome: ${p.outcomes}")
            }
        }
    }
}
