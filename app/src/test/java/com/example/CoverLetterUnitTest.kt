package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAtsDeepReview
import com.example.ai.AiCoverLetterHelper
import com.example.ai.AiResumeService
import com.example.ai.AiSuggestionResult
import com.example.ai.AiWritingTask
import com.example.ai.CoverLetterGenerationResult
import com.example.data.local.AppDatabase
import com.example.data.local.ResumeJsonCodec
import com.example.data.model.CoverLetterAction
import com.example.data.model.CoverLetterDocument
import com.example.data.model.PersonalInfo
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.model.WorkExperience
import com.example.data.repository.CoverLetterRepository
import com.example.data.repository.ResumeRepository
import com.example.pdf.CoverLetterPdfGenerator
import com.example.ui.screens.coverletter.CoverLetterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoverLetterUnitTest {

    private lateinit var context: Context
    private lateinit var codec: ResumeJsonCodec
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeCoverLetterAiService : AiResumeService {
        override val isFirebaseConfigured: Boolean = true
        var lastAction: CoverLetterAction? = null
        var nextCoverLetterResult: Result<CoverLetterGenerationResult> = Result.success(
            CoverLetterGenerationResult(
                coverLetterText = "Dear Hiring Manager,\n\nI am writing to express my strong interest in the Business Analyst role at DBS Bank. Through my experience analysing operational workflows and organising stakeholder workshops in Singapore, I have developed a practical approach to process improvement.\n\nThank you for considering my application.\n\nYours sincerely,\nWei Ming Tan",
                wordCount = 52,
                notes = listOf("Confirm your earliest start date before sending.")
            )
        )

        override suspend fun generateSuggestion(
            task: AiWritingTask,
            resume: ResumeDocument,
            sourceText: String,
            jobDescription: String
        ): Result<AiSuggestionResult> = Result.failure(UnsupportedOperationException())

        override suspend fun reviewAtsWithAi(
            resume: ResumeDocument,
            jobDescription: String
        ): Result<AiAtsDeepReview> = Result.failure(UnsupportedOperationException())

        override suspend fun reviewAtsTextWithAi(
            sourceLabel: String,
            resumeText: String,
            jobDescription: String
        ): Result<AiAtsDeepReview> = Result.failure(UnsupportedOperationException())

        override suspend fun generateCoverLetter(
            action: CoverLetterAction,
            draft: CoverLetterDocument,
            resume: ResumeDocument?
        ): Result<CoverLetterGenerationResult> {
            lastAction = action
            return nextCoverLetterResult
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        codec = ResumeJsonCodec()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleResume(): ResumeDocument = ResumeDocument(
        id = "resume-1",
        title = "Senior BA Resume",
        templateId = ResumeTemplateId.CORPORATE_CLASSIC,
        personalInfo = PersonalInfo(
            fullName = "Wei Ming Tan",
            email = "weiming.tan@example.sg",
            phone = "+65 9123 4567",
            location = "Singapore",
            linkedInUrl = "https://linkedin.com/in/weimingtan"
        ),
        summary = "Business analyst experienced in banking operations and process optimisation.",
        experiences = listOf(
            WorkExperience(
                jobTitle = "Business Analyst",
                company = "UOB",
                location = "Singapore",
                startDate = "2022-01",
                isCurrent = true,
                bullets = listOf("Analysed settlement workflows and coordinated UAT across teams.")
            )
        )
    )

    @Test
    fun `buildPrompt covers all 5 actions, anti-fabrication, optional fields and NRIC redaction`() {
        val resume = sampleResume()
        val draft = CoverLetterDocument(
            resumeId = resume.id,
            jobTitle = "Senior Business Analyst",
            companyName = "DBS Bank",
            jobDescription = "Lead requirements gathering and stakeholder workshops. Ref S1234567A.",
            companyInfo = "Focuses on digital banking programmes across ASEAN.",
            hiringManagerName = "Ms Rachel Lim",
            additionalHighlights = "Available on one month's notice.",
            content = "Dear Ms Lim,\n\nDraft paragraph."
        )

        CoverLetterAction.entries.forEach { action ->
            val prompt = AiCoverLetterHelper.buildPrompt(
                action = action,
                draft = draft,
                resume = resume,
                resumeContext = "Business Analyst at UOB, NRIC S9876543Z"
            )
            assertTrue("Missing action label for $action", prompt.contains(action.label))
            assertTrue("Missing Singapore English rule", prompt.contains("UK spelling"))
            assertTrue("Missing anti-fabrication rule", prompt.contains("NEVER invent"))
            assertTrue("Missing hiring manager", prompt.contains("Ms Rachel Lim"))
            assertTrue("Missing company info", prompt.contains("ASEAN"))
            assertTrue("Missing applicant highlights", prompt.contains("one month's notice"))
            assertFalse("NRIC from JD must be redacted", prompt.contains("S1234567A"))
            assertFalse("NRIC from resume must be redacted", prompt.contains("S9876543Z"))
            if (action != CoverLetterAction.GENERATE) {
                assertTrue("Refinement action $action should include existing draft", prompt.contains("Draft paragraph."))
            }
        }
    }

    @Test
    fun `parseCoverLetterJson parses text, word count and notes`() {
        val raw = """
            {
              "coverLetterText": "Dear Hiring Manager,\n\nThank you for reviewing my application for the role.\n\nYours sincerely,\nAlex",
              "notes": ["Add your notice period if requested.", ""]
            }
        """.trimIndent()
        val parsed = AiCoverLetterHelper.parseCoverLetterJson(raw)
        assertTrue(parsed.coverLetterText.startsWith("Dear Hiring Manager,"))
        assertEquals(15, parsed.wordCount)
        assertEquals(listOf("Add your notice period if requested."), parsed.notes)
    }

    @Test
    fun `CoverLetterPdfGenerator produces 1 page for concise letter and multi-page for long letter`() {
        val resume = sampleResume()
        val conciseParagraph = "I bring practical experience in analysing business requirements, facilitating stakeholder workshops, and supporting smooth operational transitions within Singapore financial institutions."
        val conciseLetter = CoverLetterDocument(
            jobTitle = "Senior Business Analyst",
            companyName = "DBS Bank",
            hiringManagerName = "Ms Rachel Lim",
            content = buildString {
                appendLine("Dear Ms Lim,")
                appendLine()
                appendLine(conciseParagraph)
                appendLine()
                appendLine(conciseParagraph)
                appendLine()
                appendLine(conciseParagraph)
                appendLine()
                appendLine("Yours sincerely,")
                appendLine("Wei Ming Tan")
            }
        )

        ResumeTemplateId.entries.forEach { template ->
            val pages = CoverLetterPdfGenerator.countPages(conciseLetter, resume, template)
            assertEquals("Concise letter should fit on 1 A4 page for $template", 1, pages)
        }

        val longBody = (1..26).joinToString("\n\n") { idx ->
            "Paragraph $idx: $conciseParagraph $conciseParagraph"
        }
        val longLetter = conciseLetter.copy(content = longBody)
        assertTrue(
            "Long cover letter must overflow to at least 2 A4 pages",
            CoverLetterPdfGenerator.countPages(longLetter, resume, ResumeTemplateId.MINIMALIST_ATS) >= 2
        )

        // Verify standalone (no linked resume) cover letter also lays out cleanly on 1 A4 page
        assertEquals(
            "Standalone concise letter should fit on 1 A4 page",
            1,
            CoverLetterPdfGenerator.countPages(conciseLetter, resume = null, templateId = ResumeTemplateId.MINIMALIST_ATS)
        )
    }

    @Test
    fun `Room CoverLetterRepository CRUD keeps resumes untouched and allows multiple letters per resume`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val resumeRepo = ResumeRepository(db.resumeDao(), codec)
            val coverRepo = CoverLetterRepository(db.coverLetterDao())
            val resume = resumeRepo.createBlankResume("Master Resume", ResumeTemplateId.MODERN_PROFESSIONAL)

            val letter1 = coverRepo.saveCoverLetter(
                CoverLetterDocument(
                    resumeId = resume.id,
                    jobTitle = "Product Manager",
                    companyName = "Grab",
                    content = "Draft 1"
                )
            )
            val letter2 = coverRepo.saveCoverLetter(
                CoverLetterDocument(
                    resumeId = resume.id,
                    jobTitle = "Program Manager",
                    companyName = "GovTech",
                    content = "Draft 2"
                )
            )
            assertEquals(2, coverRepo.observeByResumeId(resume.id).first().size)

            val updated = coverRepo.saveCoverLetter(letter1.copy(content = "Edited Draft 1"))
            assertEquals("Edited Draft 1", coverRepo.getCoverLetter(updated.id)?.content)

            coverRepo.deleteCoverLetter(letter2.id)
            assertEquals(1, coverRepo.observeAll().first().size)
            assertNotNull("Deleting a cover letter must not delete the linked resume", resumeRepo.getResume(resume.id))

            // Deleting the resume must also not delete saved cover letters
            resumeRepo.deleteResume(resume.id)
            assertNotNull("Cover letter should persist independently of resume deletion", coverRepo.getCoverLetter(letter1.id))
        } finally {
            db.close()
        }
    }

    @Test
    fun `MIGRATION_1_2 creates cover_letters table while preserving v1 resumes rows`() {
        val dbName = "migration_v1_v2_test.db"
        context.deleteDatabase(dbName)

        // Create a v1 schema manually with one resume row
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `resumes` (
                            `id` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `templateId` TEXT NOT NULL,
                            `isDemo` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            `contentJson` TEXT NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO resumes (id, title, templateId, isDemo, updatedAt, contentJson) VALUES ('r1', 'Saved V1 Resume', 'MINIMALIST_ATS', 0, 1000, '{}')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val v1Db = helper.writableDatabase
        AppDatabase.MIGRATION_1_2.migrate(v1Db)

        v1Db.query("SELECT title FROM resumes WHERE id = 'r1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Saved V1 Resume", cursor.getString(0))
        }
        v1Db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'cover_letters'").use { cursor ->
            assertTrue("cover_letters table must exist after MIGRATION_1_2", cursor.moveToFirst())
        }
        v1Db.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `CoverLetterViewModel validates required fields, supports standalone creation, AI refine and save`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val resumeRepo = ResumeRepository(db.resumeDao(), codec)
            val coverRepo = CoverLetterRepository(db.coverLetterDao())
            val fakeAi = FakeCoverLetterAiService()
            val vm = CoverLetterViewModel(coverRepo, resumeRepo, fakeAi)
            vm.uiState.first { !it.isLoading }

            vm.startNew(resumeId = null)
            // Attempt generate without required fields
            vm.runAiAction(CoverLetterAction.GENERATE)
            assertNotNull(vm.uiState.value.jobTitleError)
            assertNotNull(vm.uiState.value.companyNameError)
            assertNotNull(vm.uiState.value.jobDescriptionError)
            assertNull(fakeAi.lastAction)

            // Fill required fields and generate standalone cover letter
            vm.updateJobTitle("Business Analyst")
            vm.updateCompanyName("DBS Bank")
            vm.updateJobDescription("Gather requirements and improve workflows.")
            vm.runAiAction(CoverLetterAction.GENERATE)

            assertEquals(CoverLetterAction.GENERATE, fakeAi.lastAction)
            assertTrue(vm.uiState.value.draft.content.contains("DBS Bank"))
            assertEquals(1, vm.uiState.value.aiNotes.size)

            // Manual edit + save
            vm.updateContent("Dear Hiring Manager,\n\nManually edited cover letter.\n\nRegards,\nAlex")
            vm.saveCoverLetter()
            val savedList = coverRepo.observeAll().first()
            assertEquals(1, savedList.size)
            assertNull(savedList.first().resumeId)
            assertEquals("Business Analyst", savedList.first().jobTitle)
            assertTrue(savedList.first().content.contains("Manually edited"))
        } finally {
            db.close()
        }
    }
}
