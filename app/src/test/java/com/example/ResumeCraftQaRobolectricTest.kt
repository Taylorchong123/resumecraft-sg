package com.example

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAtsDeepReview
import com.example.ai.AiResumeService
import com.example.ai.AiSuggestionItem
import com.example.ai.AiSuggestionResult
import com.example.ai.AiWritingTask
import com.example.ai.SuggestionDecision
import com.example.data.local.AppDatabase
import com.example.data.local.ResumeJsonCodec
import com.example.data.model.DateFormatPreference
import com.example.data.model.Education
import com.example.data.model.PersonalInfo
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.model.WorkExperience
import com.example.data.repository.DemoResumeFactory
import com.example.data.repository.ResumeRepository
import com.example.domain.ValidationUtils
import com.example.pdf.ResumePdfGenerator
import com.example.ui.screens.editor.ResumeEditorViewModel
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
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ResumeCraftQaRobolectricTest {

    private lateinit var context: Context
    private lateinit var codec: ResumeJsonCodec
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeAiService : AiResumeService {
        override val isFirebaseConfigured: Boolean = true
        var nextResult: AiSuggestionResult? = null

        override suspend fun generateSuggestion(
            task: AiWritingTask,
            resume: ResumeDocument,
            sourceText: String,
            jobDescription: String
        ): Result<AiSuggestionResult> =
            nextResult?.let { Result.success(it) }
                ?: Result.failure(IllegalStateException("No stubbed AI result"))

        override suspend fun reviewAtsWithAi(
            resume: ResumeDocument,
            jobDescription: String
        ): Result<AiAtsDeepReview> = Result.failure(UnsupportedOperationException())

        override suspend fun reviewAtsTextWithAi(
            sourceLabel: String,
            resumeText: String,
            jobDescription: String
        ): Result<AiAtsDeepReview> = Result.failure(UnsupportedOperationException())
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

    private fun newInMemoryRepo(): Pair<AppDatabase, ResumeRepository> {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return db to ResumeRepository(db.resumeDao(), codec)
    }

    @Test
    fun `flows 1 to 6 - create edit experiences educations templates save and reopen`() = runTest {
        val (db, repo) = newInMemoryRepo()
        try {
            // 1. Create a new resume (and verify blank title fallback)
            val createdBlank = repo.createBlankResume("   ", ResumeTemplateId.MINIMALIST_ATS)
            assertEquals("Untitled Resume", createdBlank.title)

            val created = repo.createBlankResume("QA Engineer SG", ResumeTemplateId.MODERN_PROFESSIONAL)
            val fakeAi = FakeAiService()
            val vm = ResumeEditorViewModel(created.id, repo, fakeAi)
            vm.uiState.first { !it.isLoading }

            // 2. Edit personal info
            vm.updatePersonalInfo {
                PersonalInfo(
                    fullName = "Wei Jie Tan",
                    targetRole = "Senior QA Engineer",
                    email = "weijie.tan@example.sg",
                    phone = "+65 9123 4567",
                    location = "Singapore",
                    linkedInUrl = "linkedin.com/in/weijietan",
                    portfolioUrl = "weijietan.dev"
                )
            }

            // 3. Add multiple work experiences and reorder
            vm.addExperience(
                WorkExperience(
                    id = "exp-1",
                    jobTitle = "QA Engineer",
                    company = "DBS Bank",
                    location = "Singapore",
                    startDate = "2020-01",
                    endDate = "2022-06",
                    bullets = listOf("Built automated regression suite.", "Reduced release defects.")
                )
            )
            vm.addExperience(
                WorkExperience(
                    id = "exp-2",
                    jobTitle = "Lead QA Engineer",
                    company = "GovTech Singapore",
                    location = "Singapore",
                    startDate = "2022-07",
                    isCurrent = true,
                    bullets = listOf("Led mobile QA automation across Android and iOS.")
                )
            )
            vm.moveExperience(index = 1, delta = -1)
            assertEquals("exp-2", vm.uiState.value.resume!!.experiences.first().id)

            // 4. Add and remove education records
            vm.addEducation(
                Education(
                    id = "edu-1",
                    institution = "National University of Singapore",
                    qualification = "B.Comp (Hons)",
                    fieldOfStudy = "Computer Science",
                    graduationDate = "2019-06"
                )
            )
            vm.addEducation(
                Education(
                    id = "edu-2",
                    institution = "Singapore Polytechnic",
                    qualification = "Diploma",
                    fieldOfStudy = "Information Technology",
                    graduationDate = "2015-05"
                )
            )
            assertEquals(2, vm.uiState.value.resume!!.educations.size)
            vm.deleteEducation("edu-2")
            assertEquals(1, vm.uiState.value.resume!!.educations.size)
            assertEquals("edu-1", vm.uiState.value.resume!!.educations.first().id)

            // Case-insensitive skill deduplication
            vm.addSkill("technical", "Kotlin")
            vm.addSkill("technical", "kotlin")
            assertEquals(1, vm.uiState.value.resume!!.skills.technicalSkills.size)

            // 5. Switch through all 5 templates without losing any data
            ResumeTemplateId.entries.forEach { tpl ->
                vm.updateTemplate(tpl)
                val current = vm.uiState.value.resume!!
                assertEquals(tpl, current.templateId)
                assertEquals("Wei Jie Tan", current.personalInfo.fullName)
                assertEquals(2, current.experiences.size)
                assertEquals(1, current.educations.size)
            }

            // 6. Save and reopen
            vm.flushSave()
            val reopened = repo.getResume(created.id)
            assertNotNull(reopened)
            assertEquals("QA Engineer SG", reopened!!.title)
            assertEquals(ResumeTemplateId.entries.last(), reopened.templateId)
            assertEquals("Wei Jie Tan", reopened.personalInfo.fullName)
            assertEquals(2, reopened.experiences.size)
            assertEquals("exp-2", reopened.experiences[0].id)
            assertEquals(1, reopened.educations.size)
            assertEquals(listOf("Kotlin"), reopened.skills.technicalSkills)
        } finally {
            db.close()
        }
    }

    @Test
    fun `partial AI bullet acceptance preserves untouched bullets`() = runTest {
        val (db, repo) = newInMemoryRepo()
        try {
            val doc = repo.createBlankResume("AI Merge Check", ResumeTemplateId.MINIMALIST_ATS)
            val exp = WorkExperience(
                id = "exp-merge",
                jobTitle = "Operations Analyst",
                company = "PSA Singapore",
                startDate = "2021-01",
                isCurrent = true,
                bullets = listOf(
                    "Handled daily container scheduling reports.",
                    "Coordinated with shipping lines on berth delays."
                )
            )
            repo.saveResume(doc.copy(experiences = listOf(exp)))

            val fakeAi = FakeAiService().apply {
                nextResult = AiSuggestionResult(
                    overviewNote = "Rewrote bullets using Singapore English.",
                    items = listOf(
                        AiSuggestionItem(
                            id = "item-1",
                            label = "Bullet 1",
                            originalText = "Handled daily container scheduling reports.",
                            suggestedText = "Prepared daily container scheduling reports to track vessel turnaround.",
                            category = "bullet",
                            decision = SuggestionDecision.PENDING
                        ),
                        AiSuggestionItem(
                            id = "item-2",
                            label = "Bullet 2",
                            originalText = "Coordinated with shipping lines on berth delays.",
                            suggestedText = "Liaised with shipping lines to resolve berth schedule delays.",
                            category = "bullet",
                            decision = SuggestionDecision.PENDING
                        )
                    )
                )
            }

            val vm = ResumeEditorViewModel(doc.id, repo, fakeAi)
            vm.uiState.first { !it.isLoading }
            vm.requestAiHelp(
                task = AiWritingTask.MEASURABLE_ACHIEVEMENT,
                sourceText = exp.bullets.joinToString("\n"),
                targetExperienceId = "exp-merge"
            )
            // Accept only bullet 1, reject bullet 2
            vm.acceptAiItem("item-1")
            vm.rejectAiItem("item-2")
            vm.acceptAiSuggestion()

            val updatedBullets = vm.uiState.value.resume!!.experiences.first().bullets
            assertEquals(2, updatedBullets.size)
            assertEquals(
                "Prepared daily container scheduling reports to track vessel turnaround.",
                updatedBullets[0]
            )
            assertEquals(
                "Coordinated with shipping lines on berth delays.",
                updatedBullets[1]
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `flow 7 - generate one-page and multi-page PDFs and wrap long URL tokens`() {
        // Long unbreakable token wrapping check
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
        val longUrl = "https://github.com/singapore-engineering-portfolio/" + "very-long-segment-".repeat(8) + "end"
        val lines = ResumePdfGenerator.wrapText(longUrl, paint, maxWidth = 140f)
        assertTrue("Expected long URL to wrap into multiple lines", lines.size > 2)
        lines.forEach { line ->
            assertTrue(
                "Wrapped line should fit maxWidth or be single char: ${line.length}",
                paint.measureText(line) <= 140f || line.length == 1
            )
        }

        // One-page pagination across all 5 templates using real Skia font metrics
        val baseDemo = DemoResumeFactory.createSingaporeDemoResume(ResumeTemplateId.MINIMALIST_ATS)
        val onePageResume = baseDemo.copy(
            experiences = baseDemo.experiences.take(1).map { it.copy(bullets = it.bullets.take(2)) },
            certifications = emptyList(),
            projects = emptyList(),
            additionalInfo = emptyList()
        )
        ResumeTemplateId.entries.forEach { tpl ->
            val pages = ResumePdfGenerator.countPages(
                context = context,
                resume = onePageResume.copy(templateId = tpl),
                dateFormat = DateFormatPreference.MMM_YYYY
            )
            assertEquals("Expected concise resume to fit cleanly on 1 A4 page for $tpl", 1, pages)
        }

        // Multi-page pagination with heavy experience history and long unbreakable URL
        val manyExperiences = (1..12).map { idx ->
            WorkExperience(
                id = "multi-$idx",
                jobTitle = "Senior Systems Engineer $idx",
                company = "Singapore Tech Holdings $idx",
                location = "Singapore",
                startDate = "${2010 + idx}-01",
                endDate = "${2011 + idx}-12",
                bullets = listOf(
                    "Designed and maintained high-availability microservices supporting enterprise banking workflows across Singapore and ASEAN.",
                    "Collaborated with security, compliance, and infrastructure teams to ensure MAS TRM alignment across production deployments.",
                    "Documented system architecture and automated verification pipelines at $longUrl"
                )
            )
        }
        val multiPageResume = onePageResume.copy(
            title = "Multi Page Engineering CV",
            templateId = ResumeTemplateId.EXPERIENCED_PROFESSIONAL,
            experiences = manyExperiences
        )
        val multiPages = ResumePdfGenerator.countPages(
            context = context,
            resume = multiPageResume,
            dateFormat = DateFormatPreference.MMM_YYYY
        )
        assertTrue("Expected heavy engineering CV to paginate onto multiple pages (got $multiPages)", multiPages >= 2)
    }

    @Test
    fun `flow 8 - shareable PDF FileProvider URI and intent flags`() {
        val resume = DemoResumeFactory.createSingaporeDemoResume(ResumeTemplateId.MODERN_PROFESSIONAL)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdfFile = File(exportDir, "QA_Share_ResumeCraftSG.pdf").apply {
            writeBytes("%PDF-1.4\n%%EOF\n".toByteArray(Charsets.US_ASCII))
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        assertEquals("content", uri.scheme)
        assertTrue(uri.toString().contains("fileprovider"))

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${resume.personalInfo.fullName} - Resume")
            clipData = ClipData.newRawUri("Resume PDF", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        assertEquals("application/pdf", shareIntent.type)
        assertEquals(uri, shareIntent.clipData?.getItemAt(0)?.uri)
        assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        pdfFile.delete()
    }

    @Test
    fun `flow 9 - missing and invalid input validation`() = runTest {
        // Title validation
        assertNotNull(ValidationUtils.validateResumeTitle(""))
        assertNotNull(ValidationUtils.validateResumeTitle("   "))
        assertNotNull(ValidationUtils.validateResumeTitle("A"))
        assertNull(ValidationUtils.validateResumeTitle("Software Engineer CV"))

        // Contact validation (optional when blank, validated when present)
        assertTrue(ValidationUtils.isValidEmail(""))
        assertTrue(ValidationUtils.isValidEmail("alex.tan@nus.edu.sg"))
        assertFalse(ValidationUtils.isValidEmail("not-an-email"))

        assertTrue(ValidationUtils.isValidPhone(""))
        assertTrue(ValidationUtils.isValidPhone("+65 9876 5432"))
        assertFalse(ValidationUtils.isValidPhone("abc"))

        assertTrue(ValidationUtils.isValidUrl(""))
        assertTrue(ValidationUtils.isValidUrl("https://linkedin.com/in/alextan"))
        assertFalse(ValidationUtils.isValidUrl("htp://bad url"))

        // Date and date-range validation
        assertTrue(ValidationUtils.isValidResumeDate(""))
        assertTrue(ValidationUtils.isValidResumeDate("2024-01"))
        assertTrue(ValidationUtils.isValidResumeDate("Jan 2024"))
        assertTrue(ValidationUtils.isValidResumeDate("2023"))
        assertTrue(ValidationUtils.isValidResumeDate("Present"))
        assertFalse(ValidationUtils.isValidResumeDate("2024-13"))
        assertFalse(ValidationUtils.isValidResumeDate("1899-05"))
        assertFalse(ValidationUtils.isValidResumeDate("Someday"))

        assertTrue(ValidationUtils.isDateRangeValid("2021-01", "2023-06", isCurrent = false))
        assertTrue(ValidationUtils.isDateRangeValid("2023-06", "2023-06", isCurrent = false))
        assertTrue(ValidationUtils.isDateRangeValid("2023-06", "2020-01", isCurrent = true))
        assertFalse(ValidationUtils.isDateRangeValid("2023-06", "2021-01", isCurrent = false))

        // Repository guards blank title on save
        val (db, repo) = newInMemoryRepo()
        try {
            val doc = ResumeDocument(id = "blank-title-id", title = "   ")
            repo.saveResume(doc)
            val saved = repo.getResume("blank-title-id")
            assertEquals("Untitled Resume", saved?.title)
        } finally {
            db.close()
        }
    }

    @Test
    fun `flow 10 - app restart preserves saved data in file-backed Room database`() = runTest {
        val dbFile = File(context.filesDir, "qa_restart_test.db").apply {
            parentFile?.mkdirs()
            delete()
        }
        val savedId: String
        // First app session
        val dbSession1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo1 = ResumeRepository(dbSession1.resumeDao(), codec)
            val created = repo1.createBlankResume("Restart Persistence CV", ResumeTemplateId.CORPORATE_CLASSIC)
            savedId = created.id
            repo1.saveResume(
                created.copy(
                    personalInfo = PersonalInfo(
                        fullName = "Mei Ling Chua",
                        targetRole = "Senior Financial Analyst",
                        email = "meiling@example.sg"
                    ),
                    summary = "Analysed regional APAC portfolios across Singapore banking desks.",
                    experiences = listOf(
                        WorkExperience(
                            id = "e1",
                            jobTitle = "Financial Analyst",
                            company = "OCBC Bank",
                            startDate = "2020-03",
                            isCurrent = true,
                            bullets = listOf("Prepared quarterly risk dashboards.")
                        )
                    )
                )
            )
        } finally {
            dbSession1.close()
        }

        // Second app session (fresh DB instance pointing to same file)
        val dbSession2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = ResumeRepository(dbSession2.resumeDao(), codec)
            val loaded = repo2.getResume(savedId)
            assertNotNull("Resume must survive DB close & reopen", loaded)
            assertEquals("Restart Persistence CV", loaded!!.title)
            assertEquals(ResumeTemplateId.CORPORATE_CLASSIC, loaded.templateId)
            assertEquals("Mei Ling Chua", loaded.personalInfo.fullName)
            assertEquals("OCBC Bank", loaded.experiences.single().company)
        } finally {
            dbSession2.close()
            dbFile.delete()
            File("${dbFile.absolutePath}-wal").delete()
            File("${dbFile.absolutePath}-shm").delete()
        }
    }
}
