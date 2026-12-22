package com.example

import com.example.ai.AiImportHelper
import com.example.data.model.ResumeTemplateId
import com.example.domain.ResumeFileExtractor
import com.example.domain.ResumeSectionKey
import com.example.domain.ResumeSectionParser
import com.example.domain.TemplateSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResumeImportUnitTest {

    @Test
    fun `validateResumeBytes accepts valid PDF and DOCX and rejects bad files`() {
        val validPdf = "%PDF-1.4\nBT /F1 12 Tf (Hello) Tj ET\n%%EOF".toByteArray(StandardCharsets.US_ASCII)
        assertNull(ResumeFileExtractor.validateResumeBytes("cv.pdf", "pdf", "application/pdf", validPdf))

        val validDocx = buildMinimalDocxBytes("John Tan\njohn.tan@example.sg")
        assertNull(
            ResumeFileExtractor.validateResumeBytes(
                "cv.docx",
                "docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                validDocx
            )
        )

        assertNotNull(ResumeFileExtractor.validateResumeBytes("empty.pdf", "pdf", "application/pdf", ByteArray(0)))
        assertNotNull(ResumeFileExtractor.validateResumeBytes("photo.png", "png", "image/png", byteArrayOf(1, 2, 3, 4)))
        assertNotNull(ResumeFileExtractor.validateResumeBytes("legacy.doc", "doc", "application/msword", byteArrayOf(1, 2, 3, 4)))
        assertNotNull(ResumeFileExtractor.validateResumeBytes("broken.pdf", "pdf", "application/pdf", "not a pdf".toByteArray()))
        assertNotNull(
            ResumeFileExtractor.validateResumeBytes(
                "huge.pdf",
                "pdf",
                "application/pdf",
                ByteArray(11 * 1024 * 1024) { '%'.code.toByte() }
            )
        )
    }

    @Test
    fun `parseDocxBytes and parsePdfBytes extract readable text accurately`() {
        val docxBytes = buildMinimalDocxBytes("Wei Ming Tan\nSenior Software Engineer\nSingapore")
        val docxText = ResumeFileExtractor.parseDocxBytes(docxBytes)
        assertTrue(docxText.contains("Wei Ming Tan"))
        assertTrue(docxText.contains("Senior Software Engineer"))
        assertTrue(docxText.contains("Singapore"))

        val pdfBytes = "%PDF-1.4\nBT (Rachel Lim) Tj (Product Manager) Tj ET\n%%EOF".toByteArray(StandardCharsets.ISO_8859_1)
        val pdfText = ResumeFileExtractor.parsePdfBytes(pdfBytes)
        assertTrue(pdfText.contains("Rachel Lim"))
        assertTrue(pdfText.contains("Product Manager"))
    }

    @Test
    fun `NRIC redaction masks Singapore identifiers before AI calls`() {
        val input = "Contact: alex@example.sg | NRIC: S1234567A | FIN: G7654321Z"
        val redacted = AiImportHelper.redactSensitiveIdentifiers(input)
        assertFalse(redacted.contains("S1234567A"))
        assertFalse(redacted.contains("G7654321Z"))
        assertTrue(redacted.contains("[REDACTED-ID]"))
        assertTrue(redacted.contains("alex@example.sg"))
    }

    @Test
    fun `ResumeSectionParser extracts all 10 sections and flags missing details`() {
        val sample = """
            Daniel Koh
            Retail Operations Executive
            daniel.koh@example.sg | +65 9123 4567 | Singapore
            linkedin.com/in/danielkoh-sg

            Summary
            Dedicated retail operations executive with POS support experience in Singapore.

            Work Experience
            Operations Executive | FairPrice Group | Jan 2022 - Present
            - Managed POS system maintenance and troubleshooting for daily store operations.
            - Trained new cashiers on inventory reconciliation workflows.

            Education
            Diploma in Business Studies
            Temasek Polytechnic 2021

            Technical Skills
            POS Systems, Excel, SAP

            Soft Skills
            Stakeholder Management, Problem Solving

            Certifications
            WSQ Food Safety Level 1 | SkillsFuture | 2022

            Projects
            Queue Reduction Pilot: Reorganised checkout lane rostering during peak hours.

            Languages
            English (Native), Mandarin (Professional)

            Additional Information
            Volunteer Coordinator at local community centre.
        """.trimIndent()

        val parsed = ResumeSectionParser.parseToResume(sample, "Daniel_Koh_CV.pdf", "/tmp/ref.pdf")
        val doc = parsed.document
        assertEquals("Daniel Koh", doc.personalInfo.fullName)
        assertEquals("daniel.koh@example.sg", doc.personalInfo.email)
        assertTrue(doc.summary.contains("POS support"))
        assertEquals(1, doc.experiences.size)
        assertTrue(doc.experiences.first().isCurrent)
        assertEquals(2, doc.experiences.first().bullets.size)
        assertEquals(1, doc.educations.size)
        assertTrue(doc.skills.technicalSkills.contains("POS Systems"))
        assertTrue(doc.skills.softSkills.contains("Problem Solving"))
        assertEquals(1, doc.certifications.size)
        assertEquals(1, doc.projects.size)
        assertEquals(2, doc.languages.size)
        assertEquals(1, doc.additionalInfo.size)
        assertEquals("/tmp/ref.pdf", doc.sourceFilePath)
        assertEquals(sample, doc.originalExtractedText)
        assertTrue("All core fields present so unconfirmed list should be empty", parsed.unconfirmedItems.isEmpty())

        // Missing info should be flagged, never invented
        val minimal = ResumeSectionParser.parseToResume("Just some notes about sales", "notes.pdf")
        assertTrue(minimal.document.personalInfo.fullName.isBlank())
        assertTrue(minimal.unconfirmedItems.isNotEmpty())
    }

    @Test
    fun `AiImportHelper parses structured resume JSON preserving unmapped notes`() {
        val rawJson = """
            {
              "personalInfo": {
                "fullName": "Nurul Aisyah",
                "targetRole": "HR Executive",
                "email": "nurul@example.sg",
                "phone": "+65 8111 2222",
                "location": "Singapore",
                "linkedInUrl": "linkedin.com/in/nurul",
                "portfolioUrl": ""
              },
              "summary": "Organised HR executive supporting recruitment and onboarding.",
              "experiences": [
                {
                  "jobTitle": "HR Executive",
                  "company": "Changi Airport Group",
                  "location": "Singapore",
                  "startDate": "2022-03",
                  "endDate": "",
                  "isCurrent": true,
                  "bullets": ["Coordinated interviews across 3 departments."]
                }
              ],
              "educations": [
                {
                  "institution": "SMU",
                  "qualification": "Bachelor of Business Management",
                  "fieldOfStudy": "HR",
                  "graduationDate": "2021-05",
                  "results": "",
                  "highlights": ""
                }
              ],
              "technicalSkills": ["Workday", "Excel"],
              "softSkills": ["Communication"],
              "industrySkills": ["Singapore Employment Act"],
              "certifications": [],
              "projects": [],
              "languages": [{"language": "English", "proficiency": "Native"}],
              "additionalInfo": [],
              "unconfirmedItems": ["Confirm graduation honours classification."],
              "unmappedNotes": ["Awarded Staff Service Star 2023"]
            }
        """.trimIndent()

        val result = AiImportHelper.parseStructuredResumeJson(
            rawJson = rawJson,
            sourceFileName = "Nurul_CV.docx",
            savedOriginalPath = "/data/imports/ref.docx",
            originalExtractedText = "Raw text preserved"
        )
        assertTrue(result.parsedByAi)
        assertEquals("Nurul Aisyah", result.document.personalInfo.fullName)
        assertEquals(listOf("Workday", "Excel"), result.document.skills.technicalSkills)
        assertEquals(listOf("Confirm graduation honours classification."), result.unconfirmedItems)
        assertTrue(result.document.additionalInfo.any { it.details.contains("Staff Service Star 2023") })
        assertEquals("/data/imports/ref.docx", result.document.sourceFilePath)
        assertEquals("Raw text preserved", result.document.originalExtractedText)
    }

    @Test
    fun `AiImportHelper parses job tailor JSON accurately`() {
        val rawJson = """
            {
              "matchScore": 90,
              "scoreLabel": "Good Match",
              "summary": "Strong React and JavaScript alignment.",
              "keywords": [
                {"keyword": "React", "matched": true},
                {"keyword": "SaaS", "matched": false}
              ],
              "requirements": [{"text": "Confident communicator", "matched": true}],
              "responsibilities": [{"text": "Communicate with customers directly", "matched": true}],
              "emphasisNotes": ["Highlight full-stack projects first."],
              "suggestions": [
                {
                  "label": "Bullet 1",
                  "originalText": "Responsible for maintaining POS system and fixing problems.",
                  "suggestedText": "Managed POS system maintenance and troubleshooting, minimising system downtime.",
                  "rationale": "Stronger action verb without fabricating metrics.",
                  "category": "bullet"
                }
              ],
              "followUpQuestions": ["How many POS terminals did you support?"]
            }
        """.trimIndent()

        val analysis = AiImportHelper.parseJobTailorJson(rawJson)
        assertEquals(90, analysis.matchScore)
        assertEquals("Good Match", analysis.scoreLabel)
        assertEquals(2, analysis.keywords.size)
        assertTrue(analysis.keywords.first { it.keyword == "React" }.matched)
        assertFalse(analysis.keywords.first { it.keyword == "SaaS" }.matched)
        assertEquals(1, analysis.requirements.size)
        assertEquals(1, analysis.responsibilities.size)
        assertEquals(1, analysis.suggestions.size)
    }

    @Test
    fun `TemplateSpec resolveSections respects custom order and hidden sections`() {
        val spec = TemplateSpec.forTemplate(ResumeTemplateId.MODERN_PROFESSIONAL)
        val resolved = spec.resolveSections(
            customOrder = listOf("PROJECTS", "SKILLS", "EXPERIENCE"),
            hiddenSections = listOf("LANGUAGES", "ADDITIONAL")
        )
        assertEquals(ResumeSectionKey.PROJECTS, resolved[0])
        assertEquals(ResumeSectionKey.SKILLS, resolved[1])
        assertEquals(ResumeSectionKey.EXPERIENCE, resolved[2])
        assertFalse(resolved.contains(ResumeSectionKey.LANGUAGES))
        assertFalse(resolved.contains(ResumeSectionKey.ADDITIONAL))
        assertTrue(resolved.contains(ResumeSectionKey.EDUCATION))
    }

    private fun buildMinimalDocxBytes(plainText: String): ByteArray {
        val paragraphs = plainText.lines().joinToString("") { line ->
            "<w:p><w:r><w:t>${line.replace("&", "&amp;")}</w:t></w:r></w:p>"
        }
        val xml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
            <w:body>$paragraphs</w:body>
            </w:document>""".trimIndent()
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("word/document.xml"))
            zos.write(xml.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }
}
