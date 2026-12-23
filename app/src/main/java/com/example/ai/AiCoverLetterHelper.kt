package com.example.ai

import com.example.data.model.CoverLetterAction
import com.example.data.model.CoverLetterDocument
import com.example.data.model.ResumeDocument
import com.google.firebase.ai.type.Schema
import org.json.JSONObject

data class CoverLetterGenerationResult(
    val coverLetterText: String,
    val wordCount: Int,
    val notes: List<String> = emptyList()
)

object AiCoverLetterHelper {

    val coverLetterSchema: Schema = Schema.obj(
        properties = mapOf(
            "coverLetterText" to Schema.string(
                description = "Complete, ready-to-send professional cover letter body (including salutation, paragraphs, sign-off, and applicant name if known). 250-400 words in professional Singapore English (UK spelling)."
            ),
            "notes" to Schema.array(
                items = Schema.string(),
                description = "Brief factual reminders asking the user to confirm any missing details instead of fabricating them"
            )
        )
    )

    fun buildPrompt(
        action: CoverLetterAction,
        draft: CoverLetterDocument,
        resume: ResumeDocument?,
        resumeContext: String
    ): String {
        val actionDirective = when (action) {
            CoverLetterAction.GENERATE ->
                "Write a tailored, original cover letter for the target job title and company using ONLY the factual information provided below."
            CoverLetterAction.REGENERATE ->
                "Write a fresh, distinct cover letter draft with varied phrasing and structure while remaining strictly grounded in the same factual details."
            CoverLetterAction.IMPROVE_TONE ->
                "Refine the EXISTING DRAFT below so its tone is polished, confident, warm, and natural for Singapore employers, without adding any unverified claims."
            CoverLetterAction.MAKE_CONCISE ->
                "Tighten the EXISTING DRAFT below to be crisp, punchy, and comfortably under 320 words on one A4 page, keeping all key factual evidence."
            CoverLetterAction.IMPROVE_PERSONALISATION ->
                "Deepen the personalisation of the EXISTING DRAFT below to connect the applicant's verified experience and skills even more specifically to the target job description and any supplied company details."
        }

        return buildString {
            appendLine("TASK: ${action.label}")
            appendLine("INSTRUCTIONS: $actionDirective")
            appendLine()
            appendLine("STRICT SINGAPORE COVER LETTER RULES:")
            appendLine("1. Use professional Singapore English with UK spelling (e.g. organised, analysed, optimised, programme, standardise, collaborate, colour, centre).")
            appendLine("2. Aim for 250 to 400 words so the letter fits comfortably on ONE A4 page.")
            appendLine("3. NEVER invent employment history, employers, dates, degrees, certifications, numerical achievements, or experience.")
            appendLine("4. NEVER fabricate company culture, awards, or recent news unless explicitly supplied under COMPANY INFORMATION below.")
            appendLine("5. Do NOT copy sentences verbatim from the job description and avoid keyword stuffing.")
            appendLine("6. Avoid generic clichés (e.g. 'I am a dynamic team player', 'hardworking individual', 'To Whom It May Concern'). Address the hiring manager by name if supplied, otherwise use 'Dear Hiring Manager,'.")
            appendLine("7. Omit NRIC/FIN, date of birth, marital status, or religion.")
            appendLine("8. If key facts are missing, write a reasonable, honest draft using what is available and note suggestions in notes[].")
            appendLine("9. Return clean plain text with blank lines between paragraphs. Do NOT include markdown bold/bullets or sender contact header lines (the PDF generator adds the header automatically).")
            appendLine()
            appendLine("TARGET POSITION: ${draft.jobTitle.trim()}")
            appendLine("TARGET COMPANY: ${draft.companyName.trim()}")
            if (draft.hiringManagerName.isNotBlank()) {
                appendLine("HIRING MANAGER: ${draft.hiringManagerName.trim()}")
            }
            if (draft.companyInfo.isNotBlank()) {
                appendLine("SUPPLIED COMPANY INFORMATION:")
                appendLine(AiImportHelper.redactSensitiveIdentifiers(draft.companyInfo).take(1500))
            }
            if (draft.additionalHighlights.isNotBlank()) {
                appendLine("APPLICANT POINTS TO HIGHLIGHT:")
                appendLine(AiImportHelper.redactSensitiveIdentifiers(draft.additionalHighlights).take(1500))
            }
            appendLine()
            appendLine("JOB DESCRIPTION:")
            appendLine(AiImportHelper.redactSensitiveIdentifiers(draft.jobDescription).take(5500))
            if (resume != null && resumeContext.isNotBlank()) {
                appendLine()
                appendLine("SELECTED RESUME (factual background):")
                if (resume.personalInfo.fullName.isNotBlank()) {
                    appendLine("Applicant Name: ${resume.personalInfo.fullName}")
                }
                appendLine(AiImportHelper.redactSensitiveIdentifiers(resumeContext).take(6000))
            }
            if (draft.content.isNotBlank() && action != CoverLetterAction.GENERATE) {
                appendLine()
                appendLine("EXISTING DRAFT TO ${action.label.uppercase()}:")
                appendLine(AiImportHelper.redactSensitiveIdentifiers(draft.content).take(5000))
            }
        }
    }

    internal fun parseCoverLetterJson(rawJson: String): CoverLetterGenerationResult {
        val json = JSONObject(rawJson)
        val text = json.optString("coverLetterText").trim()
        val notesArr = json.optJSONArray("notes")
        val notes = if (notesArr != null) {
            (0 until notesArr.length()).mapNotNull { notesArr.optString(it).trim().takeIf(String::isNotBlank) }
        } else emptyList()
        return CoverLetterGenerationResult(
            coverLetterText = text,
            wordCount = countWords(text),
            notes = notes
        )
    }

    fun countWords(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
}
