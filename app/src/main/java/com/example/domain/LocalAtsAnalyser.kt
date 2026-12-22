package com.example.domain

import com.example.data.model.ResumeDocument
import java.util.Locale

enum class SectionAttentionStatus(val label: String) {
    NEEDS_ATTENTION("Needs Attention"),
    PARTIAL("Partial"),
    GOOD("Looks Good")
}

data class AtsCategoryResult(
    val title: String,
    val score: Int,
    val explanation: String
)

data class AtsSectionAttention(
    val sectionName: String,
    val status: SectionAttentionStatus,
    val detail: String
)

data class AtsImprovement(
    val title: String,
    val detail: String,
    val jobDescriptionLink: String,
    val section: String,
    val priority: String
)

data class AtsAnalysisReport(
    val sourceLabel: String,
    val overallScore: Int,
    val alignmentLabel: String,
    val hasJobDescription: Boolean,
    val detectedJobTitle: String?,
    val detectedRequiredYears: Int?,
    val matchedKeywords: List<String>,
    val missingKeywords: List<String>,
    val stuffedKeywords: List<String>,
    val matchedSkills: List<String>,
    val missingSkills: List<String>,
    val categories: List<AtsCategoryResult>,
    val sectionsNeedingAttention: List<AtsSectionAttention>,
    val improvements: List<AtsImprovement>,
    val singaporeChecks: List<String>,
    val antiStuffingNote: String = "Only include terms that reflect your genuine experience. Repeating keywords unnaturally can hurt readability and recruiter trust.",
    val disclaimer: String = "This transparent check estimates formatting clarity and alignment with the supplied job description. It does not predict hiring outcomes or guarantee ATS acceptance or interviews."
)

object LocalAtsAnalyser {

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "you", "will", "have",
        "your", "our", "all", "not", "but", "can", "has", "was", "were", "who", "what",
        "when", "where", "how", "more", "about", "into", "over", "such", "their", "them",
        "they", "been", "being", "than", "then", "also", "very", "both", "each", "other",
        "some", "any", "per", "via", "able", "well", "role", "team", "work", "working",
        "years", "year", "experience", "strong", "good", "skills", "required", "preferred",
        "including", "across", "within", "support", "ensure", "based", "related", "using",
        "must", "plus", "etc", "job", "description", "company", "singapore", "position",
        "responsibilities", "requirements", "qualifications", "candidate", "apply", "opportunity",
        "build", "drive", "key", "day", "time", "full", "part", "office", "hybrid", "remote",
        "looking", "seeking", "join", "great", "benefits", "salary", "competitive", "degree",
        "minimum", "least", "relevant", "proven", "track", "record", "ability", "excellent",
        "hiring", "successful", "applicant", "please", "send", "resume", "cv", "only", "shortlisted",
        "notified", "regret", "inform", "permanent", "contract", "months", "month", "week",
        "hands", "knowledge", "understanding", "familiar", "familiarity", "proficiency", "proficient"
    )

    private val knownSkillPhrases = listOf(
        // Technical & Data
        "sql", "python", "java", "kotlin", "javascript", "typescript", "c#", "c++", "go", "rust",
        "react", "angular", "vue", "node.js", "spring boot", "django", "flask", "fastapi",
        "android", "ios", "swift", "flutter", "jetpack compose", "rest api", "graphql", "microservices",
        "aws", "azure", "gcp", "google cloud", "docker", "kubernetes", "terraform", "ci/cd",
        "jenkins", "git", "github", "gitlab", "linux", "tableau", "power bi", "excel", "vba",
        "sas", "r", "spark", "airflow", "snowflake", "bigquery", "postgresql", "mysql", "mongodb",
        "redis", "kafka", "elasticsearch", "machine learning", "deep learning", "nlp", "data analysis",
        "data visualisation", "data visualization", "cybersecurity", "siem", "iso 27001", "sap", "erp",
        "salesforce", "jira", "confluence", "figma", "autocad", "solidworks", "revit", "matlab",
        // Finance, Compliance & Ops
        "financial modelling", "financial modeling", "financial reporting", "forecasting", "budgeting",
        "reconciliation", "accounts payable", "accounts receivable", "audit", "internal audit",
        "risk management", "kyc", "aml", "mas compliance", "ifrs", "gaap", "paynow", "swift",
        "treasury", "procurement", "supply chain", "logistics", "inventory management", "payroll",
        "hris", "talent acquisition", "vendor management", "sop", "process improvement", "lean six sigma",
        // Soft & Leadership
        "stakeholder management", "project management", "agile", "scrum", "communication",
        "presentation", "negotiation", "leadership", "mentoring", "problem solving",
        "analytical thinking", "cross-functional", "customer service", "client management",
        "change management", "time management", "strategic planning", "collaboration",
        "attention to detail", "conflict resolution", "bilingual", "mandarin"
    )

    private val qualificationTerms = listOf(
        "phd", "doctorate", "master", "masters", "mba", "bachelor", "bachelors", "degree",
        "diploma", "higher nitec", "nitec", "computer science", "information technology",
        "software engineering", "data science", "finance", "accountancy", "accounting",
        "economics", "business administration", "engineering", "mechanical", "electrical",
        "civil engineering", "human resources", "marketing", "supply chain", "statistics",
        "mathematics", "pmp", "cfa", "cpa", "acca", "ca singapore", "isca", "itil", "cissp",
        "cism", "cisa", "aws certified", "azure certified", "scrum master", "prince2",
        "six sigma", "lean six sigma", "shrm", "ihrp"
    )

    private val strongActionVerbs = setOf(
        "achieved", "automated", "built", "coordinated", "created", "delivered", "designed",
        "developed", "drove", "enhanced", "established", "executed", "facilitated", "generated",
        "implemented", "improved", "increased", "initiated", "launched", "led", "managed",
        "optimised", "optimized", "partnered", "planned", "prepared", "reduced", "resolved",
        "scaled", "spearheaded", "standardised", "standardized", "streamlined", "trained",
        "transformed", "validated", "analysed", "analyzed", "authored", "drafted", "architected",
        "administered", "maintained", "negotiated", "audited", "reconciled", "supported"
    )

    private val sensitivePatterns = listOf(
        Regex("""\b[STFGM]\d{7}[A-Z]\b""", RegexOption.IGNORE_CASE) to "NRIC/FIN number detected",
        Regex("""\b(date of birth|dob|d\.o\.b)\b""", RegexOption.IGNORE_CASE) to "Date of birth mention detected",
        Regex("""\b(marital status|married|single|divorced)\b""", RegexOption.IGNORE_CASE) to "Marital status mention detected",
        Regex("""\b(nric|fin number|ic no)\b""", RegexOption.IGNORE_CASE) to "NRIC/FIN reference detected"
    )

    private val roleKeywords = setOf(
        "engineer", "developer", "analyst", "manager", "specialist", "executive", "coordinator",
        "associate", "consultant", "architect", "designer", "officer", "administrator", "assistant",
        "accountant", "auditor", "director", "lead", "head", "intern", "graduate", "scientist",
        "technician", "supervisor", "controller", "planner", "recruiter", "representative"
    )

    fun analyse(resume: ResumeDocument, jobDescription: String): AtsAnalysisReport {
        val resumeText = buildResumePlainText(resume)
        val headerTitles = buildList {
            if (resume.personalInfo.targetRole.isNotBlank()) add(resume.personalInfo.targetRole)
            resume.experiences.take(3).forEach { if (it.jobTitle.isNotBlank()) add(it.jobTitle) }
        }
        val skillsText = resume.skills.allSkills().joinToString(" ")
        val qualificationsText = buildString {
            resume.educations.forEach {
                appendLine("${it.qualification} ${it.fieldOfStudy} ${it.institution} ${it.highlights}")
            }
            resume.certifications.forEach { appendLine("${it.name} ${it.issuingOrganisation}") }
        }
        val experienceText = buildString {
            resume.experiences.forEach {
                appendLine("${it.jobTitle} ${it.company}")
                it.bullets.forEach { b -> appendLine(b) }
            }
            resume.projects.forEach {
                appendLine("${it.title} ${it.description} ${it.outcomes}")
            }
        }
        val allBullets = resume.experiences.flatMap { it.bullets }.filter { it.isNotBlank() }

        return runComprehensiveAnalysis(
            sourceLabel = resume.title,
            resumeText = resumeText,
            jobDescription = jobDescription,
            candidateTitles = headerTitles,
            skillsText = skillsText,
            qualificationsText = qualificationsText,
            experienceText = experienceText,
            bullets = allBullets,
            structuredResume = resume,
            extractionWarning = null
        )
    }

    fun analyseText(
        sourceLabel: String,
        resumeText: String,
        jobDescription: String,
        extractionWarning: String? = null
    ): AtsAnalysisReport {
        val lines = resumeText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val headerTitles = lines.take(10)
        val inferredBullets = lines.filter { line ->
            line.startsWith("•") || line.startsWith("-") || line.startsWith("*") || line.length in 35..260
        }.map { it.trimStart('•', '-', '*', ' ') }

        return runComprehensiveAnalysis(
            sourceLabel = sourceLabel,
            resumeText = resumeText,
            jobDescription = jobDescription,
            candidateTitles = headerTitles,
            skillsText = resumeText,
            qualificationsText = resumeText,
            experienceText = resumeText,
            bullets = inferredBullets,
            structuredResume = null,
            extractionWarning = extractionWarning
        )
    }

    private fun runComprehensiveAnalysis(
        sourceLabel: String,
        resumeText: String,
        jobDescription: String,
        candidateTitles: List<String>,
        skillsText: String,
        qualificationsText: String,
        experienceText: String,
        bullets: List<String>,
        structuredResume: ResumeDocument?,
        extractionWarning: String?
    ): AtsAnalysisReport {
        val hasJd = jobDescription.isNotBlank()
        val resumeLower = resumeText.lowercase(Locale.ENGLISH)
        val jdLower = jobDescription.lowercase(Locale.ENGLISH)
        val wordCount = ResumeFileExtractor.countWords(resumeText)

        // 1. Keyword Relevance (with anti-keyword-stuffing detection)
        val jdKeywords = extractKeywords(jobDescription)
        val matchedKeywords = mutableListOf<String>()
        val missingKeywords = mutableListOf<String>()
        val stuffedKeywords = mutableListOf<String>()

        for (kw in jdKeywords) {
            val count = countTermOccurrences(resumeLower, kw)
            if (count > 0) {
                matchedKeywords.add(kw)
                val density = if (wordCount > 0) count.toFloat() / wordCount else 0f
                if (count >= 7 || (wordCount >= 80 && density >= 0.045f)) {
                    stuffedKeywords.add(kw)
                }
            } else {
                missingKeywords.add(kw)
            }
        }
        val rawKeywordScore = if (!hasJd || jdKeywords.isEmpty()) 0
        else ((matchedKeywords.size.toFloat() / jdKeywords.size.toFloat()) * 100f).toInt()
        val keywordScore = (rawKeywordScore - (stuffedKeywords.size * 6)).coerceIn(0, 100)

        // 2. Skills Matching
        val jdSkills = knownSkillPhrases.filter { containsWholeTerm(jdLower, it) }
        val matchedSkills = jdSkills.filter {
            containsWholeTerm(skillsText.lowercase(Locale.ENGLISH), it) || containsWholeTerm(resumeLower, it)
        }
        val missingSkills = jdSkills.filterNot { it in matchedSkills }
        val skillsCountInResume = structuredResume?.skills?.allSkills()?.size
            ?: knownSkillPhrases.count { containsWholeTerm(resumeLower, it) }
        val skillsScore = when {
            jdSkills.isNotEmpty() -> ((matchedSkills.size.toFloat() / jdSkills.size.toFloat()) * 100f).toInt()
            hasJd -> keywordScore
            else -> (skillsCountInResume * 14).coerceIn(0, 100)
        }.coerceIn(0, 100)

        // 3. Job Title Relevance
        val detectedJobTitle = if (hasJd) detectTargetJobTitle(jobDescription) else null
        val titleScore = if (detectedJobTitle != null) {
            val targetTokens = significantTokens(detectedJobTitle)
            val bestMatchRatio = candidateTitles.maxOfOrNull { title ->
                val lower = title.lowercase(Locale.ENGLISH)
                if (lower.contains(detectedJobTitle.lowercase(Locale.ENGLISH))) 1f
                else if (targetTokens.isEmpty()) 0f
                else targetTokens.count { containsWholeTerm(lower, it) }.toFloat() / targetTokens.size
            } ?: 0f
            val bodyMention = targetTokens.count { containsWholeTerm(resumeLower, it) }.toFloat() /
                targetTokens.size.coerceAtLeast(1)
            ((maxOf(bestMatchRatio, bodyMention * 0.65f)) * 100f).toInt().coerceIn(0, 100)
        } else if (candidateTitles.any { it.isNotBlank() }) {
            75
        } else {
            35
        }

        // 4. Qualifications Matching
        val jdQuals = qualificationTerms.filter { containsWholeTerm(jdLower, it) }
        val qualLower = qualificationsText.lowercase(Locale.ENGLISH)
        val matchedQuals = jdQuals.filter { containsWholeTerm(qualLower, it) || containsWholeTerm(resumeLower, it) }
        val missingQuals = jdQuals.filterNot { it in matchedQuals }
        val hasEduSection = structuredResume?.educations?.isNotEmpty()
            ?: Regex("""\b(education|university|polytechnic|bachelor|master|diploma|degree)\b""", RegexOption.IGNORE_CASE).containsMatchIn(resumeText)
        val qualScore = when {
            jdQuals.isNotEmpty() -> ((matchedQuals.size.toFloat() / jdQuals.size.toFloat()) * 100f).toInt()
            hasEduSection -> 85
            else -> 35
        }.coerceIn(0, 100)

        // 5. Experience Relevance
        val requiredYears = if (hasJd) detectRequiredYears(jobDescription) else null
        val resumeYears = estimateYearsOfExperience(resumeText, structuredResume)
        val actionVerbCount = bullets.count { bullet ->
            val firstWord = bullet.trim().split(Regex("\\s+")).firstOrNull()
                ?.lowercase(Locale.ENGLISH)?.replace(Regex("[^a-z]"), "") ?: ""
            firstWord in strongActionVerbs
        }
        val metricCount = bullets.count { bullet ->
            Regex("""\d+%|\$\d+|S\$\d+|\b\d+\s*(hours|hrs|days|weeks|months|years|users|clients|projects|teams|staff|people|percent|x)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(bullet)
        }
        val expTextLower = experienceText.lowercase(Locale.ENGLISH)
        val jdDomainOverlap = if (jdKeywords.isEmpty()) 0.7f else {
            jdKeywords.count { countTermOccurrences(expTextLower, it) > 0 }.toFloat() / jdKeywords.size
        }
        val yearsFactor = when {
            requiredYears == null -> 0.85f
            resumeYears == null -> 0.55f
            resumeYears >= requiredYears -> 1f
            resumeYears >= requiredYears - 1 -> 0.8f
            else -> (resumeYears.toFloat() / requiredYears.coerceAtLeast(1)).coerceIn(0.3f, 0.75f)
        }
        val verbFactor = if (bullets.isEmpty()) 0.35f else (actionVerbCount.toFloat() / bullets.size).coerceIn(0f, 1f)
        val metricFactor = if (bullets.isEmpty()) 0.25f else (metricCount.toFloat() / bullets.size.coerceAtLeast(1) * 1.4f).coerceIn(0f, 1f)
        val hasExpContent = structuredResume?.let { it.experiences.isNotEmpty() || it.projects.isNotEmpty() }
            ?: (Regex("""\b(experience|employment|work history|career|projects?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(resumeText) && wordCount >= 80)
        val experienceScore = if (!hasExpContent) {
            25
        } else {
            ((jdDomainOverlap * 40f) + (yearsFactor * 25f) + (verbFactor * 20f) + (metricFactor * 15f))
                .toInt().coerceIn(0, 100)
        }

        // 6. Resume Structure
        val hasContact = if (structuredResume != null) {
            structuredResume.personalInfo.fullName.isNotBlank() &&
                structuredResume.personalInfo.email.isNotBlank() &&
                structuredResume.personalInfo.phone.isNotBlank()
        } else {
            hasEmail(resumeText) && hasPhone(resumeText)
        }
        val hasSummary = structuredResume?.let { it.summary.trim().length >= 40 }
            ?: Regex("""\b(summary|profile|objective|about me)\b""", RegexOption.IGNORE_CASE).containsMatchIn(resumeText)
        val hasSkillsHeading = structuredResume?.let { it.skills.allSkills().size >= 3 }
            ?: Regex("""\b(skills|competencies|technical skills|tools)\b""", RegexOption.IGNORE_CASE).containsMatchIn(resumeText)
        val lengthOk = wordCount in 180..1200

        val structureHits = listOf(hasContact, hasSummary, hasExpContent, hasEduSection, hasSkillsHeading).count { it }
        val structureScore = (((structureHits / 5f) * 80f) + if (lengthOk) 20f else 8f)
            .toInt().coerceIn(0, 100)

        // 7. ATS Parsing Compatibility
        var parsingScore = 100
        val parsingNotes = mutableListOf<String>()
        if (structuredResume != null) {
            if (!structuredResume.templateId.isAtsStrictSingleColumn) {
                parsingScore -= 25
                parsingNotes.add("Switch to a single-column template for cleaner reading order.")
            }
            if (structuredResume.personalInfo.includePhoto) {
                parsingScore -= 10
                parsingNotes.add("Profile photo is enabled; disabling it improves strict ATS compatibility.")
            }
            if (structuredResume.personalInfo.email.isNotBlank() && !ValidationUtils.isValidEmail(structuredResume.personalInfo.email)) {
                parsingScore -= 15
                parsingNotes.add("Check email format so automated parsers extract it cleanly.")
            }
        } else {
            if (!extractionWarning.isNullOrBlank()) {
                parsingScore -= 35
                parsingNotes.add("Limited selectable text detected; scanned or image-only PDFs often fail ATS parsing.")
            }
            if (!hasEmail(resumeText)) {
                parsingScore -= 15
                parsingNotes.add("No standard email address was detected in the extracted text.")
            }
            if (!hasPhone(resumeText)) {
                parsingScore -= 10
                parsingNotes.add("No phone number was detected in the extracted text.")
            }
            val unusualChars = resumeText.count { it.code in 0x2500..0x27BF || it == '\uFFFD' }
            if (resumeText.isNotEmpty() && unusualChars.toFloat() / resumeText.length > 0.015f) {
                parsingScore -= 15
                parsingNotes.add("Heavy decorative symbols or box-drawing characters may disrupt ATS parsing.")
            }
        }
        val sensitiveWarnings = sensitivePatterns.mapNotNull { (regex, label) ->
            if (regex.containsMatchIn(resumeText)) label else null
        }
        if (sensitiveWarnings.isNotEmpty()) {
            parsingScore -= 20
        }
        parsingScore = parsingScore.coerceIn(0, 100)

        // Overall weighted compatibility score
        val overallScore = if (!hasJd) {
            (structureScore * 0.30f + parsingScore * 0.30f + experienceScore * 0.20f + skillsScore * 0.10f + qualScore * 0.10f).toInt()
        } else {
            (
                keywordScore * 0.22f +
                    skillsScore * 0.20f +
                    titleScore * 0.12f +
                    qualScore * 0.10f +
                    experienceScore * 0.16f +
                    structureScore * 0.10f +
                    parsingScore * 0.10f
                ).toInt()
        }.coerceIn(0, 100)

        val alignmentLabel = when {
            overallScore >= 80 -> "Strong alignment"
            overallScore >= 60 -> "Moderate alignment"
            overallScore >= 40 -> "Needs targeted refinement"
            else -> "Early draft / major gaps"
        }

        val categories = buildList {
            add(
                AtsCategoryResult(
                    title = "Keyword Relevance",
                    score = if (hasJd) keywordScore else structureScore,
                    explanation = when {
                        !hasJd -> "Paste a target job description to evaluate keyword alignment."
                        jdKeywords.isEmpty() -> "Could not extract specific keywords; try pasting the full requirements section."
                        stuffedKeywords.isNotEmpty() -> "Matched ${matchedKeywords.size}/${jdKeywords.size} terms, but ${stuffedKeywords.joinToString(", ")} appear very frequently—aim for natural phrasing."
                        else -> "Matched ${matchedKeywords.size} of ${jdKeywords.size} key terms from the job description."
                    }
                )
            )
            add(
                AtsCategoryResult(
                    title = "Skills Matching",
                    score = skillsScore,
                    explanation = when {
                        jdSkills.isNotEmpty() -> "Matched ${matchedSkills.size}/${jdSkills.size} identified hard and soft skills from the job description."
                        hasJd -> "No predefined skill terms were isolated; check Keyword Relevance for exact tool names."
                        else -> "$skillsCountInResume recognisable skills found in your resume."
                    }
                )
            )
            add(
                AtsCategoryResult(
                    title = "Job Title Relevance",
                    score = titleScore,
                    explanation = when {
                        detectedJobTitle != null -> "Compared against inferred role \"$detectedJobTitle\" from the job description."
                        candidateTitles.any { it.isNotBlank() } -> "Resume includes a clear role heading. Paste a job description to compare title fit."
                        else -> "Add a clear target role headline under your name to clarify your role focus."
                    }
                )
            )
            add(
                AtsCategoryResult(
                    title = "Qualifications Matching",
                    score = qualScore,
                    explanation = when {
                        jdQuals.isNotEmpty() -> "Matched ${matchedQuals.size}/${jdQuals.size} education or certification terms mentioned in the job description."
                        hasEduSection -> "Education section present. No specific degree/cert terms were required in the job description."
                        else -> "No education or qualification section was detected."
                    }
                )
            )
            add(
                AtsCategoryResult(
                    title = "Experience Relevance",
                    score = experienceScore,
                    explanation = buildString {
                        if (requiredYears != null) {
                            append("JD asks for ~$requiredYears+ yrs")
                            if (resumeYears != null) append(" (est. $resumeYears yrs found). ") else append(". ")
                        }
                        if (bullets.isNotEmpty()) {
                            append("$actionVerbCount/${bullets.size} points start with action verbs; $metricCount include concrete figures.")
                        } else {
                            append("Add bulleted responsibilities and verified outcomes to demonstrate relevant impact.")
                        }
                    }
                )
            )
            add(
                AtsCategoryResult(
                    title = "Resume Structure",
                    score = structureScore,
                    explanation = "$structureHits of 5 core sections detected (~$wordCount words). Standard headings help both ATS and recruiters scan rapidly."
                )
            )
            add(
                AtsCategoryResult(
                    title = "ATS Parsing Compatibility",
                    score = parsingScore,
                    explanation = if (parsingNotes.isEmpty() && sensitiveWarnings.isEmpty()) {
                        "Readable single-column layout with selectable text and clean Singapore contact details."
                    } else {
                        (parsingNotes + sensitiveWarnings).joinToString(" ")
                    }
                )
            )
        }

        // Sections that require attention
        val sectionsAttention = listOf(
            AtsSectionAttention(
                sectionName = "Contact & Header",
                status = when {
                    !hasContact -> SectionAttentionStatus.NEEDS_ATTENTION
                    detectedJobTitle != null && titleScore < 55 -> SectionAttentionStatus.PARTIAL
                    else -> SectionAttentionStatus.GOOD
                },
                detail = when {
                    !hasContact -> "Ensure your name, valid email, and phone number appear cleanly at the top."
                    detectedJobTitle != null && titleScore < 55 -> "Your headline does not closely mirror \"$detectedJobTitle\"—update it only if it accurately reflects your target role."
                    else -> "Contact details and headline are clearly structured."
                }
            ),
            AtsSectionAttention(
                sectionName = "Professional Summary",
                status = if (!hasSummary) SectionAttentionStatus.NEEDS_ATTENTION else if (hasJd && titleScore < 60) SectionAttentionStatus.PARTIAL else SectionAttentionStatus.GOOD,
                detail = when {
                    !hasSummary -> "Add a concise 2–4 line summary aligning your real background with the role."
                    hasJd && titleScore < 60 -> "Summary exists; align your focus truthfully with the priorities stated in the job description."
                    else -> "Summary section is present and scannable."
                }
            ),
            AtsSectionAttention(
                sectionName = "Work Experience",
                status = when {
                    !hasExpContent || experienceScore < 50 -> SectionAttentionStatus.NEEDS_ATTENTION
                    experienceScore < 75 -> SectionAttentionStatus.PARTIAL
                    else -> SectionAttentionStatus.GOOD
                },
                detail = when {
                    !hasExpContent -> "No work experience or project descriptions were detected."
                    experienceScore < 50 -> "Experience bullets show limited overlap with the JD or lack action verbs and verified outcomes."
                    experienceScore < 75 -> "Highlight relevant projects, tools, and factual outcomes that match the role's responsibilities."
                    else -> "Experience section demonstrates clear structure and relevant detail."
                }
            ),
            AtsSectionAttention(
                sectionName = "Skills",
                status = when {
                    !hasSkillsHeading || skillsScore < 45 -> SectionAttentionStatus.NEEDS_ATTENTION
                    missingSkills.isNotEmpty() -> SectionAttentionStatus.PARTIAL
                    else -> SectionAttentionStatus.GOOD
                },
                detail = when {
                    !hasSkillsHeading -> "Add a dedicated Skills section so technical and soft skills are easy to scan."
                    missingSkills.isNotEmpty() -> "Missing JD skill mentions: ${missingSkills.take(4).joinToString(", ")} (only include skills you genuinely hold)."
                    else -> "Skills section covers the identified competencies well."
                }
            ),
            AtsSectionAttention(
                sectionName = "Education & Qualifications",
                status = when {
                    !hasEduSection || qualScore < 45 -> SectionAttentionStatus.NEEDS_ATTENTION
                    missingQuals.isNotEmpty() -> SectionAttentionStatus.PARTIAL
                    else -> SectionAttentionStatus.GOOD
                },
                detail = when {
                    !hasEduSection -> "Include your highest qualification, institution, and graduation year."
                    missingQuals.isNotEmpty() -> "The JD references ${missingQuals.take(3).joinToString(", ")}—verify if you hold equivalent credentials."
                    else -> "Qualifications section is complete and aligned."
                }
            ),
            AtsSectionAttention(
                sectionName = "Formatting & SG Privacy",
                status = when {
                    parsingScore < 65 || sensitiveWarnings.isNotEmpty() -> SectionAttentionStatus.NEEDS_ATTENTION
                    parsingScore < 90 -> SectionAttentionStatus.PARTIAL
                    else -> SectionAttentionStatus.GOOD
                },
                detail = when {
                    sensitiveWarnings.isNotEmpty() -> "${sensitiveWarnings.joinToString(", ")}. Omit NRIC, DOB, and marital status for Singapore applications."
                    !extractionWarning.isNullOrBlank() -> extractionWarning
                    parsingNotes.isNotEmpty() -> parsingNotes.joinToString(" ")
                    else -> "Clean ATS-friendly layout with no sensitive personal data detected."
                }
            )
        )

        // Recommended improvements — every item explicitly explains how it relates to the supplied JD
        val improvements = buildList {
            if (!extractionWarning.isNullOrBlank()) {
                add(
                    AtsImprovement(
                        title = "Use a selectable-text PDF or DOCX file",
                        detail = "Re-export your resume as a text-selectable PDF or standard Word (.docx) document instead of a scanned image.",
                        jobDescriptionLink = "Employer ATS software must read your text accurately before comparing any requirements from the supplied job description.",
                        section = "Formatting & Parsing",
                        priority = "High"
                    )
                )
            }
            if (sensitiveWarnings.isNotEmpty()) {
                add(
                    AtsImprovement(
                        title = "Remove sensitive personal information",
                        detail = "${sensitiveWarnings.joinToString(", ")}. In Singapore, omit NRIC/FIN, date of birth, and marital status.",
                        jobDescriptionLink = "Standard Singapore job descriptions do not ask for NRIC or marital details; keeping only job-relevant content helps reviewers focus on your suitability.",
                        section = "Formatting & SG Privacy",
                        priority = "High"
                    )
                )
            }
            if (stuffedKeywords.isNotEmpty()) {
                add(
                    AtsImprovement(
                        title = "Reduce repetitive keyword usage",
                        detail = "Terms repeated very frequently (${stuffedKeywords.take(4).joinToString(", ")}) may read unnaturally. Use each term naturally in context instead of repeating it.",
                        jobDescriptionLink = "While these terms appear in the supplied job description, repeating them excessively can look like keyword stuffing to hiring managers.",
                        section = "Keyword Relevance",
                        priority = "High"
                    )
                )
            }
            if (missingSkills.isNotEmpty()) {
                val sample = missingSkills.take(5).joinToString(", ")
                add(
                    AtsImprovement(
                        title = "Clarify matching skills in your Skills section",
                        detail = "If you genuinely have hands-on experience, name tools/competencies explicitly (e.g. $sample) rather than using vague labels.",
                        jobDescriptionLink = "The supplied job description specifically lists $sample among its target skills or capabilities.",
                        section = "Skills",
                        priority = "High"
                    )
                )
            }
            if (missingKeywords.isNotEmpty() && missingSkills.size < 4) {
                val sample = missingKeywords.filterNot { it in missingSkills }.take(5).joinToString(", ")
                if (sample.isNotBlank()) {
                    add(
                        AtsImprovement(
                            title = "Weave relevant role terms naturally into experience",
                            detail = "Where truthful to your work history, use clear wording matching: $sample. Do not add terms for experience you lack.",
                            jobDescriptionLink = "These terms recur across the supplied job description's responsibilities and requirements.",
                            section = "Work Experience",
                            priority = "Medium"
                        )
                    )
                }
            }
            if (detectedJobTitle != null && titleScore < 70) {
                add(
                    AtsImprovement(
                        title = "Align your headline with the target role",
                        detail = "If your background fits, reflect the role focus in your headline or first summary line without exaggerating your seniority or past job titles.",
                        jobDescriptionLink = "The supplied job description targets a \"$detectedJobTitle\" profile; clear role framing helps recruiters verify fit within seconds.",
                        section = "Contact & Header",
                        priority = "Medium"
                    )
                )
            }
            if (missingQuals.isNotEmpty()) {
                val sample = missingQuals.take(4).joinToString(", ")
                add(
                    AtsImprovement(
                        title = "Highlight relevant education or certifications",
                        detail = "List completed degrees, diplomas, or active certifications clearly with issuing organisations. If you do not hold $sample, emphasise equivalent verified training or experience.",
                        jobDescriptionLink = "The supplied job description mentions $sample as a required or preferred qualification.",
                        section = "Education & Qualifications",
                        priority = "Medium"
                    )
                )
            }
            if (bullets.isNotEmpty() && actionVerbCount < bullets.size / 2) {
                add(
                    AtsImprovement(
                        title = "Open bullets with clear action verbs",
                        detail = "Replace passive phrasing like \"Responsible for\" with verbs such as Led, Delivered, Optimised, Analysed, or Coordinated.",
                        jobDescriptionLink = if (detectedJobTitle != null) {
                            "Clear ownership verbs help demonstrate you can perform the core responsibilities listed for \"$detectedJobTitle\"."
                        } else {
                            "Action-led bullets make it easier for recruiters to map your past duties to the supplied job description."
                        },
                        section = "Work Experience",
                        priority = "Medium"
                    )
                )
            }
            if (bullets.isNotEmpty() && metricCount == 0) {
                add(
                    AtsImprovement(
                        title = "Add verified scope or outcomes where accurate",
                        detail = "Include factual indicators (e.g. volume handled, turnaround time, team size, or % change) only when you know the true figure.",
                        jobDescriptionLink = if (requiredYears != null) {
                            "The supplied job description looks for ~$requiredYears+ years of impact; concrete scope helps substantiate the depth of your experience."
                        } else {
                            "Measurable results give hiring managers objective evidence of how well you delivered against expectations in the job description."
                        },
                        section = "Work Experience",
                        priority = "Low"
                    )
                )
            }
            if (!hasSummary) {
                add(
                    AtsImprovement(
                        title = "Add a focused Professional Summary",
                        detail = "Write 2–4 truthful sentences summarising your domain focus, core tools, and career goals.",
                        jobDescriptionLink = if (detectedJobTitle != null) {
                            "A tailored opening immediately connects your background to the \"$detectedJobTitle\" job description."
                        } else {
                            "A brief summary frames which parts of your experience relate most closely to the supplied job description."
                        },
                        section = "Professional Summary",
                        priority = "Medium"
                    )
                )
            }
            if (!lengthOk) {
                add(
                    AtsImprovement(
                        title = if (wordCount < 180) "Expand sparse resume details" else "Tighten lengthy sections",
                        detail = if (wordCount < 180) {
                            "Your resume has roughly $wordCount words. Elaborate on real tasks, tools used, and outcomes."
                        } else {
                            "Your resume has roughly $wordCount words. Trim older or unrelated details to keep the most relevant points prominent."
                        },
                        jobDescriptionLink = "Right-sizing content ensures the responsibilities most relevant to the supplied job description stand out clearly.",
                        section = "Resume Structure",
                        priority = "Low"
                    )
                )
            }
        }

        val sgChecks = listOf(
            if (sensitiveWarnings.isEmpty()) "PASS: No NRIC, DOB, or marital status detected"
            else "WARN: ${sensitiveWarnings.joinToString(", ")}",
            if (structuredResume?.personalInfo?.includePhoto != true) "PASS: Photo disabled (recommended for ATS)"
            else "INFO: Photo enabled (optional in Singapore)",
            if (structuredResume == null || structuredResume.templateId.isAtsStrictSingleColumn) "PASS: Single-column ATS-safe structure"
            else "WARN: Non-single-column template selected",
            if (hasContact) "PASS: Email and phone contact details detected"
            else "INFO: Add both email and phone number"
        )

        return AtsAnalysisReport(
            sourceLabel = sourceLabel,
            overallScore = overallScore,
            alignmentLabel = alignmentLabel,
            hasJobDescription = hasJd,
            detectedJobTitle = detectedJobTitle,
            detectedRequiredYears = requiredYears,
            matchedKeywords = matchedKeywords.take(28),
            missingKeywords = missingKeywords.take(28),
            stuffedKeywords = stuffedKeywords,
            matchedSkills = matchedSkills.take(20),
            missingSkills = missingSkills.take(20),
            categories = categories,
            sectionsNeedingAttention = sectionsAttention,
            improvements = improvements,
            singaporeChecks = sgChecks
        )
    }

    internal fun detectTargetJobTitle(jd: String): String? {
        val explicitPatterns = listOf(
            Regex("""(?im)^(?:job\s+title|position|role)\s*[:\-–]\s*(.{3,60})$"""),
            Regex("""(?i)\b(?:looking\s+for|hiring|seeking)\s+(?:an?\s+)?([A-Z][A-Za-z/&+\- ]{2,45}?(?:engineer|developer|analyst|manager|specialist|executive|coordinator|associate|consultant|architect|designer|officer|administrator|assistant|accountant|auditor|lead|scientist|technician|supervisor|planner|recruiter))\b""")
        )
        for (pattern in explicitPatterns) {
            val hit = pattern.find(jd)?.groupValues?.getOrNull(1)?.trim()
                ?.trimEnd('.', ',', ';', '!')
            if (!hit.isNullOrBlank() && hit.length in 3..55) return hit
        }
        val firstLines = jd.lines().map { it.trim() }.filter { it.isNotBlank() }.take(3)
        return firstLines.firstOrNull { line ->
            val words = line.lowercase(Locale.ENGLISH).split(Regex("\\s+"))
            words.size in 1..6 && words.any { it in roleKeywords }
        }?.trimEnd('.', ',', ':')
    }

    internal fun detectRequiredYears(jd: String): Int? {
        val regex = Regex("""\b(\d{1,2})\s*\+?\s*(?:to\s*\d{1,2}\s*)?years?(?:\s+of)?\s+(?:relevant\s+|work\s+|working\s+|hands-on\s+)?experience\b""", RegexOption.IGNORE_CASE)
        val match = regex.find(jd) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 1..25 }
    }

    private fun estimateYearsOfExperience(resumeText: String, structured: ResumeDocument?): Int? {
        val explicitMatch = Regex("""\b(\d{1,2})\+?\s*years?\s+(?:of\s+)?experience\b""", RegexOption.IGNORE_CASE).find(resumeText)
        val explicitYears = explicitMatch?.groupValues?.get(1)?.toIntOrNull()
        val yearRegex = Regex("""\b(19|20)\d{2}\b""")
        val yearsFound = if (structured != null && structured.experiences.isNotEmpty()) {
            structured.experiences.flatMap { exp ->
                val list = mutableListOf<Int>()
                yearRegex.find(exp.startDate)?.value?.toIntOrNull()?.let(list::add)
                if (exp.isCurrent) list.add(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR))
                else yearRegex.find(exp.endDate)?.value?.toIntOrNull()?.let(list::add)
                list
            }
        } else {
            emptyList()
        }
        val spanYears = if (yearsFound.size >= 2) (yearsFound.max() - yearsFound.min()).coerceIn(0, 40) else null
        return listOfNotNull(explicitYears, spanYears).maxOrNull()
    }

    private fun extractKeywords(jd: String): List<String> {
        if (jd.isBlank()) return emptyList()
        val freq = mutableMapOf<String, Int>()
        val tokenRegex = Regex("""[A-Za-z][A-Za-z0-9+#./-]{1,}""")
        tokenRegex.findAll(jd).forEach { match ->
            val raw = match.value.trimEnd('.', '-', ',', '/').lowercase(Locale.ENGLISH)
            if ((raw.length >= 3 || raw in setOf("go", "r", "c#", "qa", "bi", "hr", "ui", "ux", "ai", "ml")) &&
                raw !in stopWords && !raw.all { it.isDigit() }
            ) {
                freq[raw] = (freq[raw] ?: 0) + 1
            }
        }
        // Include high-signal multi-word phrases found in the JD
        val jdLower = jd.lowercase(Locale.ENGLISH)
        knownSkillPhrases.filter { ' ' in it && containsWholeTerm(jdLower, it) }.forEach { phrase ->
            freq[phrase] = (freq[phrase] ?: 0) + 3
        }
        return freq.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key.length })
            .map { it.key }
            .take(32)
    }

    private fun significantTokens(text: String): List<String> =
        text.lowercase(Locale.ENGLISH)
            .split(Regex("[^a-z0-9+#]+"))
            .filter { it.length >= 2 && it !in stopWords }

    private fun containsWholeTerm(haystackLower: String, termLower: String): Boolean {
        if (termLower.isBlank()) return false
        val escaped = Regex.escape(termLower)
        val regex = Regex("""(?<![a-z0-9])$escaped(?![a-z0-9])""")
        return regex.containsMatchIn(haystackLower)
    }

    private fun countTermOccurrences(haystackLower: String, termLower: String): Int {
        if (termLower.isBlank()) return 0
        val exactRegex = Regex("""(?<![a-z0-9])${Regex.escape(termLower)}(?![a-z0-9])""")
        val exactCount = exactRegex.findAll(haystackLower).count()
        if (exactCount > 0) return exactCount
        val stem = simpleStem(termLower)
        if (stem.length >= 4 && stem != termLower) {
            val stemRegex = Regex("""(?<![a-z0-9])${Regex.escape(stem)}[a-z]{0,4}(?![a-z0-9])""")
            return stemRegex.findAll(haystackLower).count()
        }
        return 0
    }

    private fun simpleStem(word: String): String = when {
        word.endsWith("ing") && word.length > 6 -> word.dropLast(3)
        word.endsWith("tion") && word.length > 6 -> word.dropLast(3)
        word.endsWith("ment") && word.length > 6 -> word.dropLast(4)
        word.endsWith("ed") && word.length > 5 -> word.dropLast(2)
        word.endsWith("es") && word.length > 5 -> word.dropLast(2)
        word.endsWith("s") && word.length > 4 -> word.dropLast(1)
        else -> word
    }

    private fun hasEmail(text: String): Boolean =
        Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""").containsMatchIn(text)

    private fun hasPhone(text: String): Boolean =
        Regex("""(\+65[\s\-]?)?[689]\d{3}[\s\-]?\d{4}|\+\d{1,3}[\s\-]?\d{6,12}""").containsMatchIn(text)

    internal fun buildResumePlainText(resume: ResumeDocument): String = buildString {
        appendLine(resume.personalInfo.fullName)
        appendLine(resume.personalInfo.targetRole)
        appendLine(resume.personalInfo.email)
        appendLine(resume.personalInfo.phone)
        appendLine(resume.personalInfo.location)
        appendLine(resume.summary)
        resume.experiences.forEach {
            appendLine("${it.jobTitle} ${it.company} ${it.location}")
            it.bullets.forEach { b -> appendLine(b) }
        }
        resume.educations.forEach {
            appendLine("${it.qualification} ${it.fieldOfStudy} ${it.institution} ${it.results} ${it.highlights}")
        }
        appendLine(resume.skills.allSkills().joinToString(" "))
        resume.certifications.forEach { appendLine("${it.name} ${it.issuingOrganisation}") }
        resume.projects.forEach {
            appendLine("${it.title} ${it.roleOrContext} ${it.description} ${it.technologies.joinToString(" ")} ${it.outcomes}")
        }
        resume.languages.forEach { appendLine("${it.language} ${it.proficiency}") }
        resume.additionalInfo.forEach { appendLine("${it.category} ${it.title} ${it.organisation} ${it.details}") }
    }
}
