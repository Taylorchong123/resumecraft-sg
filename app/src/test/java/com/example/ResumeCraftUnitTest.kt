package com.example

import com.example.data.local.ResumeJsonCodec
import com.example.data.model.BackupPayload
import com.example.data.model.DateFormatPreference
import com.example.data.model.ResumeDocument
import com.example.data.repository.DemoResumeFactory
import com.example.domain.CompletionCalculator
import com.example.domain.DateFormatter
import com.example.domain.LocalAtsAnalyser
import com.example.domain.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeCraftUnitTest {

    @Test
    fun completionCalculator_blankResumeIsZero() {
        val doc = ResumeDocument(id = "blank", title = "Blank")
        val completion = CompletionCalculator.calculate(doc)
        assertEquals(0, completion.percent)
        assertEquals(0, completion.completedSections)
    }

    @Test
    fun completionCalculator_demoResumeIsComplete() {
        val demo = DemoResumeFactory.createSingaporeDemoResume()
        val completion = CompletionCalculator.calculate(demo)
        assertEquals(100, completion.percent)
        assertEquals(9, completion.completedSections)
    }

    @Test
    fun dateFormatter_formatsConsistentSingaporeDates() {
        assertEquals("Mar 2023", DateFormatter.formatDate("2023-03", DateFormatPreference.MMM_YYYY))
        assertEquals("03/2023", DateFormatter.formatDate("2023-03", DateFormatPreference.MM_YYYY))
        assertEquals("2023", DateFormatter.formatDate("2023-03", DateFormatPreference.YYYY))
        assertEquals("Mar 2023 – Present", DateFormatter.formatRange("2023-03", "", true, DateFormatPreference.MMM_YYYY))
    }

    @Test
    fun validationUtils_checksEmailPhoneAndUrl() {
        assertTrue(ValidationUtils.isValidEmail("weiming.tan@example.sg"))
        assertFalse(ValidationUtils.isValidEmail("not-an-email"))
        assertTrue(ValidationUtils.isValidPhone("+65 9123 4567"))
        assertTrue(ValidationUtils.isValidUrl("linkedin.com/in/weiming"))
        assertEquals("Title", ValidationUtils.validateResumeTitle("Title")?.let { "err" } ?: "Title")
        assertNotNull(ValidationUtils.validateResumeTitle(""))
    }

    @Test
    fun localAtsAnalyser_detectsKeywordsAndSensitiveFields() {
        val demo = DemoResumeFactory.createSingaporeDemoResume()
        val jd = "Looking for a Senior Business Analyst skilled in SQL, Tableau, Kubernetes, and PayNow compliance."
        val report = LocalAtsAnalyser.analyse(demo, jd)

        assertTrue(report.matchedKeywords.contains("sql"))
        assertTrue(report.matchedKeywords.contains("paynow"))
        assertTrue(report.missingKeywords.contains("kubernetes"))
        assertTrue(report.singaporeChecks.any { it.startsWith("PASS: No NRIC") })
        assertTrue(report.disclaimer.contains("does not predict hiring outcomes"))

        val withNric = demo.copy(summary = "${demo.summary} NRIC: S1234567A")
        val flaggedReport = LocalAtsAnalyser.analyse(withNric, jd)
        assertTrue(flaggedReport.singaporeChecks.any { it.startsWith("WARN:") })
    }

    @Test
    fun jsonCodec_roundTripsBackupPayload() {
        val codec = ResumeJsonCodec()
        val demo = DemoResumeFactory.createSingaporeDemoResume()
        val encoded = codec.encodeBackup(BackupPayload(resumes = listOf(demo)))
        val decoded = codec.decodeBackup(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.resumes.size)
        assertEquals(demo.personalInfo.fullName, decoded.resumes.first().personalInfo.fullName)
        assertEquals(demo.experiences.size, decoded.resumes.first().experiences.size)
    }

    @Test
    fun templateSpecs_coverAllSectionsAndStaySingleColumnAts() {
        val allSections = com.example.domain.ResumeSectionKey.entries.toSet()
        com.example.data.model.ResumeTemplateId.entries.forEach { id ->
            val spec = com.example.domain.TemplateSpec.forTemplate(id)
            assertTrue("Template $id must be single-column ATS-safe", id.isAtsStrictSingleColumn)
            assertEquals("Template $id must include every section once", allSections, spec.sectionOrder.toSet())
            assertEquals("Template $id must have no duplicate sections", allSections.size, spec.sectionOrder.size)
            assertTrue("Template $id margins must be positive", spec.marginXPt > 30f && spec.marginTopPt > 30f)
        }
    }

    @Test
    fun switchingTemplates_preservesAllResumeData() {
        val original = DemoResumeFactory.createSingaporeDemoResume()
        com.example.data.model.ResumeTemplateId.entries.forEach { target ->
            val switched = original.copy(templateId = target)
            assertEquals(target, switched.templateId)
            assertEquals(original.personalInfo, switched.personalInfo)
            assertEquals(original.summary, switched.summary)
            assertEquals(original.experiences, switched.experiences)
            assertEquals(original.educations, switched.educations)
            assertEquals(original.skills, switched.skills)
            assertEquals(original.certifications, switched.certifications)
            assertEquals(original.projects, switched.projects)
            assertEquals(original.languages, switched.languages)
            assertEquals(original.additionalInfo, switched.additionalInfo)
        }
    }

    @Test
    fun aiWritingTasks_includeAllSixCapabilitiesAndItemStates() {
        val tasks = com.example.ai.AiWritingTask.entries.toSet()
        assertEquals(6, tasks.size)
        assertTrue(tasks.contains(com.example.ai.AiWritingTask.PROFESSIONAL_SUMMARY))
        assertTrue(tasks.contains(com.example.ai.AiWritingTask.STAR_METHOD))
        assertTrue(tasks.contains(com.example.ai.AiWritingTask.MEASURABLE_ACHIEVEMENT))
        assertTrue(tasks.contains(com.example.ai.AiWritingTask.SUGGEST_SKILLS))
        assertTrue(tasks.contains(com.example.ai.AiWritingTask.GRAMMAR_POLISH))
        assertTrue(tasks.contains(com.example.ai.AiWritingTask.TAILOR_TO_JOB))

        val original = com.example.ai.AiSuggestionItem(
            id = "s1",
            label = "Bullet 1",
            originalText = "Handled weekly reports.",
            suggestedText = "Prepared weekly operational reports to support stakeholder reviews.",
            category = "bullet"
        )
        assertEquals(com.example.ai.SuggestionDecision.PENDING, original.decision)
        val edited = original.copy(suggestedText = "Prepared weekly SQL reports for 5 team leads.")
        val accepted = edited.copy(decision = com.example.ai.SuggestionDecision.ACCEPTED)
        assertEquals("Handled weekly reports.", accepted.originalText)
        assertEquals(com.example.ai.SuggestionDecision.ACCEPTED, accepted.decision)
    }

    @Test
    fun localAtsAnalyser_evaluatesAllSevenDimensionsAndLinksJd() {
        val demo = DemoResumeFactory.createSingaporeDemoResume()
        val jd = """
            Position: Senior Business Analyst
            Requirements:
            - Minimum 3+ years of relevant experience in stakeholder management and data analysis.
            - Strong SQL, Tableau, Kubernetes, and PayNow compliance knowledge.
            - Bachelor degree in Computer Science or Finance; PMP preferred.
        """.trimIndent()
        val report = LocalAtsAnalyser.analyse(demo, jd)

        assertEquals(7, report.categories.size)
        assertEquals(
            setOf(
                "Keyword Relevance",
                "Skills Matching",
                "Job Title Relevance",
                "Qualifications Matching",
                "Experience Relevance",
                "Resume Structure",
                "ATS Parsing Compatibility"
            ),
            report.categories.map { it.title }.toSet()
        )
        assertEquals("Senior Business Analyst", report.detectedJobTitle)
        assertEquals(3, report.detectedRequiredYears)
        assertTrue(report.matchedSkills.contains("sql"))
        assertTrue(report.missingSkills.contains("kubernetes"))
        assertTrue(report.sectionsNeedingAttention.isNotEmpty())
        assertTrue(report.improvements.isNotEmpty())
        assertTrue(report.improvements.all { it.jobDescriptionLink.isNotBlank() })
        assertTrue(report.disclaimer.contains("guarantee ATS acceptance"))
        assertTrue(report.antiStuffingNote.contains("genuine experience"))
    }

    @Test
    fun localAtsAnalyser_flagsKeywordStuffingAndAnalysesUploadedText() {
        val stuffedResumeText = buildString {
            appendLine("Alex Tan")
            appendLine("alex.tan@example.sg | +65 9123 4567")
            appendLine("Summary: SQL specialist focused on SQL pipelines and SQL dashboards.")
            appendLine("Experience: SQL SQL SQL SQL SQL SQL SQL SQL analyst delivering reports.")
            appendLine("Education: Bachelor of Computing, NUS")
            appendLine("Skills: SQL, Python, Communication")
        }
        val jd = "Position: Data Analyst\nRequired: SQL, Python, Power BI, and stakeholder management."
        val report = LocalAtsAnalyser.analyseText("alex_resume.pdf", stuffedResumeText, jd)

        assertEquals(7, report.categories.size)
        assertTrue(report.stuffedKeywords.contains("sql"))
        assertTrue(report.improvements.any { it.title.contains("repetitive", ignoreCase = true) })
        assertTrue(report.missingKeywords.contains("power bi"))
    }

    @Test
    fun resumeFileExtractor_parsesDocxAndPdfText() {
        // Build minimal in-memory DOCX zip
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("word/document.xml"))
            val xml = "<w:document><w:body><w:p><w:r><w:t>Mei Lin Chua</w:t></w:r></w:p><w:p><w:r><w:t>Finance Analyst &amp; CPA</w:t></w:r></w:p></w:body></w:document>"
            zos.write(xml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val docxText = com.example.domain.ResumeFileExtractor.parseDocxBytes(baos.toByteArray())
        assertTrue(docxText.contains("Mei Lin Chua"))
        assertTrue(docxText.contains("Finance Analyst & CPA"))

        // Minimal PDF with uncompressed text stream
        val pdfBytes = "%PDF-1.4\n1 0 obj << /Length 44 >> stream\nBT (Software Engineer Kotlin) Tj ET\nendstream endobj\n%%EOF".toByteArray(Charsets.ISO_8859_1)
        val pdfText = com.example.domain.ResumeFileExtractor.parsePdfBytes(pdfBytes)
        assertTrue(pdfText.contains("Software Engineer Kotlin"))
    }
}

