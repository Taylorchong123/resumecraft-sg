package com.example.domain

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
import java.util.Locale
import java.util.UUID

data class ParsedResumeResult(
    val document: ResumeDocument,
    val unconfirmedItems: List<String> = emptyList(),
    val unmappedNotes: List<String> = emptyList(),
    val parsedByAi: Boolean = false
)

/**
 * Deterministic, offline-safe fallback parser that segments raw extracted resume text
 * into ResumeCraft SG's 10 sections without inventing or discarding user information.
 */
object ResumeSectionParser {

    private val emailRegex = Regex("""[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val phoneRegex = Regex("""(?:\+?\d[\d\s\-()]{6,18}\d)""")
    private val linkedInRegex = Regex("""(?:https?://)?(?:www\.)?linkedin\.com/in/[A-Za-z0-9\-_/%]+""", RegexOption.IGNORE_CASE)
    private val urlRegex = Regex("""(?:https?://)?(?:www\.)?[A-Za-z0-9\-]+\.[A-Za-z]{2,}(?:/[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]*)?""")
    private val dateRangeRegex = Regex(
        """((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+\d{4}|\d{4}[-/]\d{1,2}|\d{4})\s*(?:[-–—to]+)\s*(Present|Current|Now|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+\d{4}|\d{4}[-/]\d{1,2}|\d{4})""",
        RegexOption.IGNORE_CASE
    )
    private val bulletPrefixRegex = Regex("""^[\u2022\u2023\u25E6\u2043\u2219•●◦▪■\-*]\s*""")

    private enum class Section {
        HEADER,
        SUMMARY,
        EXPERIENCE,
        EDUCATION,
        TECHNICAL_SKILLS,
        SOFT_SKILLS,
        SKILLS,
        CERTIFICATIONS,
        PROJECTS,
        LANGUAGES,
        ADDITIONAL
    }

    private val softSkillKeywords = setOf(
        "communication", "leadership", "teamwork", "collaboration", "problem solving",
        "problem-solving", "time management", "stakeholder management", "adaptability",
        "critical thinking", "project management", "agile", "negotiation", "mentoring",
        "analytical", "presentation", "organisation", "organization", "customer service",
        "interpersonal", "detail-oriented", "decision making", "conflict resolution"
    )

    fun parseToResume(
        rawText: String,
        sourceFileName: String,
        savedOriginalPath: String = "",
        templateId: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS
    ): ParsedResumeResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val buckets = linkedMapOf<Section, MutableList<String>>()
        var current = Section.HEADER

        for (line in lines) {
            val detected = detectHeading(line)
            if (detected != null) {
                current = detected
            } else {
                buckets.getOrPut(current) { mutableListOf() }.add(line)
            }
        }

        val headerLines = buckets[Section.HEADER].orEmpty()
        val email = emailRegex.find(rawText)?.value.orEmpty()
        val phone = phoneRegex.find(rawText)?.value?.trim().orEmpty()
        val linkedIn = linkedInRegex.find(rawText)?.value.orEmpty()
        val portfolio = urlRegex.findAll(rawText)
            .map { it.value }
            .firstOrNull { url ->
                !url.contains("linkedin.com", ignoreCase = true) &&
                    !url.contains("@") &&
                    (url.startsWith("http", ignoreCase = true) ||
                        url.contains("github.com", ignoreCase = true) ||
                        url.contains(".sg", ignoreCase = true) ||
                        url.contains(".dev", ignoreCase = true) ||
                        url.contains(".io", ignoreCase = true))
            }.orEmpty()

        val nameCandidate = headerLines.firstOrNull { line ->
            val words = line.split(Regex("\\s+"))
            !line.contains("@") &&
                !line.any { it.isDigit() } &&
                line.length in 3..55 &&
                words.size in 2..4 &&
                words.all { w -> w.firstOrNull()?.isUpperCase() == true }
        }.orEmpty()

        val roleCandidate = headerLines.firstOrNull { line ->
            line != nameCandidate &&
                !line.contains("@") &&
                !line.contains("http", ignoreCase = true) &&
                !phoneRegex.containsMatchIn(line) &&
                line.length in 3..80
        }.orEmpty()

        val locationCandidate = headerLines.firstOrNull { line ->
            line.contains("Singapore", ignoreCase = true)
        }?.let { if (it.length <= 40) it else "Singapore" }.orEmpty()

        val summary = buckets[Section.SUMMARY].orEmpty().joinToString(" ").trim()
        val experiences = parseExperiences(buckets[Section.EXPERIENCE].orEmpty())
        val educations = parseEducations(buckets[Section.EDUCATION].orEmpty())

        val techRaw = splitSkillTokens(buckets[Section.TECHNICAL_SKILLS].orEmpty())
        val softRaw = splitSkillTokens(buckets[Section.SOFT_SKILLS].orEmpty())
        val mixedSkills = splitSkillTokens(buckets[Section.SKILLS].orEmpty())
        val technicalSkills = (techRaw + mixedSkills.filterNot { isSoftSkill(it) }).distinctBy { it.lowercase() }
        val softSkills = (softRaw + mixedSkills.filter { isSoftSkill(it) }).distinctBy { it.lowercase() }

        val certifications = buckets[Section.CERTIFICATIONS].orEmpty().map { line ->
            val clean = line.removePrefix("•").removePrefix("-").trim()
            val parts = clean.split(Regex("\\s*[|–—,]\\s*"), limit = 3)
            Certification(
                id = UUID.randomUUID().toString(),
                name = parts.getOrNull(0).orEmpty().trim(),
                issuingOrganisation = parts.getOrNull(1).orEmpty().trim(),
                dateObtained = parts.getOrNull(2).orEmpty().trim()
            )
        }.filter { it.name.isNotBlank() }

        val projects = parseProjects(buckets[Section.PROJECTS].orEmpty())

        val languages = buckets[Section.LANGUAGES].orEmpty().flatMap { line ->
            line.removePrefix("•").removePrefix("-")
                .split(Regex("[,;|]"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }.map { token ->
            val match = Regex("""^([A-Za-z\s]+?)\s*[\(\-:]\s*([^\)]+)\)?$""").matchEntire(token)
            if (match != null) {
                LanguageEntry(
                    id = UUID.randomUUID().toString(),
                    language = match.groupValues[1].trim(),
                    proficiency = match.groupValues[2].trim().ifBlank { "Professional Working" }
                )
            } else {
                LanguageEntry(
                    id = UUID.randomUUID().toString(),
                    language = token,
                    proficiency = "Professional Working"
                )
            }
        }

        val additionalInfo = buckets[Section.ADDITIONAL].orEmpty().map { line ->
            val clean = line.replace(bulletPrefixRegex, "").trim()
            AdditionalInfoItem(
                id = UUID.randomUUID().toString(),
                category = "Additional",
                title = clean.take(64),
                details = if (clean.length > 64) clean else ""
            )
        }.filter { it.title.isNotBlank() }

        val unconfirmed = buildList {
            if (nameCandidate.isBlank()) add("Full Name could not be confidently detected — please enter or confirm it.")
            if (email.isBlank()) add("Email address was not found in the uploaded file.")
            if (phone.isBlank()) add("Phone number was not found in the uploaded file.")
            if (experiences.isEmpty()) add("Work Experience section was not automatically separated — review the original text and add roles manually.")
            if (educations.isEmpty()) add("Education details were not automatically separated — confirm your qualification and institution.")
            if (summary.isBlank()) add("Professional Summary was not detected — you can write one or generate it with Gemini AI from your factual experience.")
        }

        val baseTitle = sourceFileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Imported Resume" }

        val doc = ResumeDocument(
            id = UUID.randomUUID().toString(),
            title = "$baseTitle (Editable Copy)",
            templateId = templateId,
            personalInfo = PersonalInfo(
                fullName = nameCandidate,
                targetRole = roleCandidate,
                email = email,
                phone = phone,
                location = locationCandidate,
                linkedInUrl = linkedIn,
                portfolioUrl = portfolio,
                includePhoto = false
            ),
            summary = summary,
            experiences = experiences,
            educations = educations,
            skills = SkillGroups(
                technicalSkills = technicalSkills,
                softSkills = softSkills
            ),
            certifications = certifications,
            projects = projects,
            languages = languages,
            additionalInfo = additionalInfo,
            versionLabel = "Imported Copy",
            sourceFileName = sourceFileName,
            sourceFilePath = savedOriginalPath,
            originalExtractedText = rawText
        )

        return ParsedResumeResult(
            document = doc,
            unconfirmedItems = unconfirmed,
            unmappedNotes = emptyList(),
            parsedByAi = false
        )
    }

    private fun detectHeading(line: String): Section? {
        val clean = line.trim().trimEnd(':', '-', '—').replace(Regex("\\s+"), " ")
        if (clean.length > 42 || clean.split(' ').size > 5) return null
        val lower = clean.lowercase(Locale.ENGLISH)
        return when {
            lower in setOf("summary", "professional summary", "profile", "career objective", "objective", "about me", "executive summary") -> Section.SUMMARY
            lower in setOf("work experience", "experience", "employment history", "professional experience", "career history", "work history") -> Section.EXPERIENCE
            lower in setOf("education", "academic background", "academic qualifications", "qualifications") -> Section.EDUCATION
            lower in setOf("technical skills", "tech stack", "technologies", "tools & technologies") -> Section.TECHNICAL_SKILLS
            lower in setOf("soft skills", "interpersonal skills", "core competencies") -> Section.SOFT_SKILLS
            lower in setOf("skills", "key skills", "skills & competencies", "areas of expertise") -> Section.SKILLS
            lower in setOf("certifications", "certificates", "licences", "licenses", "certifications & licences", "licenses & certifications") -> Section.CERTIFICATIONS
            lower in setOf("projects", "key projects", "selected projects", "academic projects", "capstone projects") -> Section.PROJECTS
            lower in setOf("languages", "language proficiency") -> Section.LANGUAGES
            lower in setOf("additional information", "additional", "volunteer work", "volunteering", "awards", "activities", "cca", "co-curricular activities", "interests", "references") -> Section.ADDITIONAL
            else -> null
        }
    }

    private fun parseExperiences(lines: List<String>): List<WorkExperience> {
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<WorkExperience>()
        var currentRole = ""
        var currentCompany = ""
        var currentStart = ""
        var currentEnd = ""
        var isCurrent = false
        val bullets = mutableListOf<String>()

        fun flush() {
            if (currentRole.isNotBlank() || currentCompany.isNotBlank() || bullets.isNotEmpty()) {
                result.add(
                    WorkExperience(
                        id = UUID.randomUUID().toString(),
                        jobTitle = currentRole.ifBlank { "Role" },
                        company = currentCompany,
                        startDate = currentStart,
                        endDate = currentEnd,
                        isCurrent = isCurrent,
                        bullets = bullets.toList()
                    )
                )
            }
            currentRole = ""
            currentCompany = ""
            currentStart = ""
            currentEnd = ""
            isCurrent = false
            bullets.clear()
        }

        for (line in lines) {
            val isBullet = bulletPrefixRegex.containsMatchIn(line)
            val dateMatch = dateRangeRegex.find(line)
            if (!isBullet && dateMatch != null) {
                flush()
                val start = dateMatch.groupValues[1].trim()
                val endRaw = dateMatch.groupValues[2].trim()
                currentStart = start
                isCurrent = endRaw.equals("present", ignoreCase = true) ||
                    endRaw.equals("current", ignoreCase = true) ||
                    endRaw.equals("now", ignoreCase = true)
                currentEnd = if (isCurrent) "" else endRaw
                val remainder = line.replace(dateMatch.value, "").trim().trim('|', '-', '–', '—', ',')
                val parts = remainder.split(Regex("\\s*[|@]|\\s+at\\s+", RegexOption.IGNORE_CASE), limit = 2)
                currentRole = parts.getOrNull(0).orEmpty().trim()
                currentCompany = parts.getOrNull(1).orEmpty().trim()
            } else if (isBullet) {
                val cleaned = line.replace(bulletPrefixRegex, "").trim()
                if (cleaned.isNotBlank()) bullets.add(cleaned)
            } else if (currentRole.isBlank()) {
                val parts = line.split(Regex("\\s*[|–—]|\\s+at\\s+", RegexOption.IGNORE_CASE), limit = 2)
                currentRole = parts.getOrNull(0).orEmpty().trim()
                currentCompany = parts.getOrNull(1).orEmpty().trim()
            } else if (currentCompany.isBlank() && line.length <= 65) {
                currentCompany = line
            } else {
                bullets.add(line)
            }
        }
        flush()
        return result
    }

    private fun parseEducations(lines: List<String>): List<Education> {
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<Education>()
        val yearRegex = Regex("""(19|20)\d{2}""")
        var i = 0
        while (i < lines.size) {
            val first = lines[i].replace(bulletPrefixRegex, "").trim()
            val gradYear = yearRegex.find(first)?.value.orEmpty()
            val cleanFirst = first.replace(dateRangeRegex, "").trim().trim('|', ',', '-')
            val next = lines.getOrNull(i + 1)?.takeIf {
                !yearRegex.containsMatchIn(it) || it.length < 40
            }
            val looksDegree = listOf("bachelor", "master", "diploma", "degree", "bsc", "msc", "phd", "honours", "hons", "a-level", "o-level")
                .any { cleanFirst.contains(it, ignoreCase = true) }

            val qualification: String
            val institution: String
            val fieldGrad: String
            if (looksDegree && next != null) {
                qualification = cleanFirst
                institution = next.replace(dateRangeRegex, "").trim()
                fieldGrad = gradYear.ifBlank { yearRegex.find(next)?.value.orEmpty() }
                i += 2
            } else {
                val parts = cleanFirst.split(Regex("\\s*[|–—,]\\s*"), limit = 2)
                institution = parts.getOrNull(0).orEmpty().trim()
                qualification = parts.getOrNull(1).orEmpty().trim()
                fieldGrad = gradYear
                i += 1
            }

            if (institution.isNotBlank() || qualification.isNotBlank()) {
                result.add(
                    Education(
                        id = UUID.randomUUID().toString(),
                        institution = institution,
                        qualification = qualification,
                        graduationDate = fieldGrad
                    )
                )
            }
        }
        return result
    }

    private fun parseProjects(lines: List<String>): List<ProjectItem> {
        if (lines.isEmpty()) return emptyList()
        val items = mutableListOf<ProjectItem>()
        lines.forEach { line ->
            val clean = line.replace(bulletPrefixRegex, "").trim()
            if (clean.isBlank()) return@forEach
            val split = clean.split(Regex("\\s*[:–—]\\s*"), limit = 2)
            if (split.size == 2 && split[0].length <= 50) {
                items.add(
                    ProjectItem(
                        id = UUID.randomUUID().toString(),
                        title = split[0].trim(),
                        description = split[1].trim()
                    )
                )
            } else if (items.isNotEmpty()) {
                val prev = items.last()
                items[items.lastIndex] = prev.copy(
                    description = listOf(prev.description, clean).filter { it.isNotBlank() }.joinToString(" ")
                )
            } else {
                items.add(
                    ProjectItem(
                        id = UUID.randomUUID().toString(),
                        title = clean.take(48),
                        description = if (clean.length > 48) clean else ""
                    )
                )
            }
        }
        return items
    }

    private fun splitSkillTokens(lines: List<String>): List<String> = lines
        .flatMap { line ->
            line.replace(bulletPrefixRegex, "")
                .replace(Regex("""^(?:Technical|Soft|Tools|Languages|Frameworks|Skills)\s*:\s*""", RegexOption.IGNORE_CASE), "")
                .split(Regex("[,;|•]"))
        }
        .map { it.trim() }
        .filter { it.length in 2..40 }
        .distinctBy { it.lowercase() }

    private fun isSoftSkill(skill: String): Boolean {
        val lower = skill.lowercase(Locale.ENGLISH)
        return softSkillKeywords.any { lower.contains(it) }
    }
}
