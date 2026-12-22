package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import com.example.data.model.DateFormatPreference
import com.example.data.model.ResumeDocument
import com.example.domain.DateFormatter
import com.example.domain.ResumeSectionKey
import com.example.domain.TemplateFontStyle
import com.example.domain.TemplateHeaderAlign
import com.example.domain.TemplateSpec
import com.example.domain.ValidationUtils
import java.io.File
import java.io.FileOutputStream

/**
 * Generates crisp A4 (595 x 842 pt) PDFs using native PdfDocument Canvas text commands
 * driven by the shared TemplateSpec so exported PDFs match the live Compose preview
 * and retain 100% selectable, ATS-parseable vector text.
 */
object ResumePdfGenerator {
    const val A4_WIDTH_PT = 595
    const val A4_HEIGHT_PT = 842
    private const val FOOTER_RESERVE_PT = 22f

    fun generateToCacheFile(
        context: Context,
        resume: ResumeDocument,
        dateFormat: DateFormatPreference
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = resume.personalInfo.fullName.ifBlank { resume.title }
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "Resume" }
            .take(48)
        val outFile = File(exportDir, "${safeName}_ResumeCraftSG.pdf")
        FileOutputStream(outFile).use { stream ->
            writePdf(context, resume, dateFormat, stream)
        }
        return outFile
    }

    internal fun countPages(
        context: Context,
        resume: ResumeDocument,
        dateFormat: DateFormatPreference
    ): Int {
        val spec = TemplateSpec.forTemplate(resume.templateId)
        val paints = createPaints(spec)
        return runLayoutPass(
            context = context,
            resume = resume,
            dateFormat = dateFormat,
            spec = spec,
            paints = paints,
            doc = null,
            totalPagesKnown = 1
        )
    }

    fun writePdf(
        context: Context,
        resume: ResumeDocument,
        dateFormat: DateFormatPreference,
        outputStream: FileOutputStream
    ) {
        val spec = TemplateSpec.forTemplate(resume.templateId)
        val paints = createPaints(spec)
        val totalPages = runLayoutPass(
            context = context,
            resume = resume,
            dateFormat = dateFormat,
            spec = spec,
            paints = paints,
            doc = null,
            totalPagesKnown = 1
        )

        val doc = PdfDocument()
        try {
            runLayoutPass(
                context = context,
                resume = resume,
                dateFormat = dateFormat,
                spec = spec,
                paints = paints,
                doc = doc,
                totalPagesKnown = totalPages
            )
            doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private data class PdfPaints(
        val name: TextPaint,
        val role: TextPaint,
        val contact: TextPaint,
        val section: TextPaint,
        val itemTitle: TextPaint,
        val itemMeta: TextPaint,
        val body: TextPaint,
        val footer: TextPaint,
        val sectionRule: Paint,
        val headerRule: Paint,
        val topBar: Paint,
        val accentBar: Paint
    )

    private fun createPaints(spec: TemplateSpec): PdfPaints {
        val primary = spec.primaryHex.toInt()
        val accent = spec.accentHex.toInt()
        val body = spec.bodyHex.toInt()
        val muted = spec.mutedHex.toInt()
        val divider = spec.dividerHex?.toInt() ?: Color.TRANSPARENT

        val headingTypeface = if (spec.headingFont == TemplateFontStyle.SERIF) {
            Typeface.SERIF
        } else {
            Typeface.SANS_SERIF
        }
        val bodyTypeface = Typeface.SANS_SERIF

        return PdfPaints(
            name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = spec.nameSizePt
                typeface = Typeface.create(headingTypeface, Typeface.BOLD)
            },
            role = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = spec.roleSizePt
                typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
            },
            contact = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = spec.contactSizePt
                typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
            },
            section = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = spec.sectionHeadingSizePt
                typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                letterSpacing = spec.sectionLetterSpacing
            },
            itemTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = body
                textSize = spec.itemTitleSizePt
                typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
            },
            itemMeta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = spec.itemMetaSizePt
                typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
            },
            body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = body
                textSize = spec.bodySizePt
                typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
            },
            footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 7.8f
                typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
            },
            sectionRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = divider
                strokeWidth = spec.sectionRulePt
            },
            headerRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (spec.headerUsesAccentRule) accent else divider
                strokeWidth = spec.headerRulePt
            },
            topBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
            },
            accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
            }
        )
    }

    /**
     * Single unified layout routine used for both page counting (doc == null)
     * and final PDF rendering (doc != null) so pagination and footers are exact.
     */
    private fun runLayoutPass(
        context: Context,
        resume: ResumeDocument,
        dateFormat: DateFormatPreference,
        spec: TemplateSpec,
        paints: PdfPaints,
        doc: PdfDocument?,
        totalPagesKnown: Int
    ): Int {
        val marginX = spec.marginXPt
        val marginTop = spec.marginTopPt
        val maxY = A4_HEIGHT_PT - spec.marginBottomPt - FOOTER_RESERVE_PT
        val contentWidth = A4_WIDTH_PT - marginX * 2f

        var pageNumber = 0
        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var cursorY = marginTop

        fun drawFooterIfNeeded() {
            if (doc != null && totalPagesKnown > 1 && currentPage != null) {
                val label = "Page $pageNumber of $totalPagesKnown"
                val labelW = paints.footer.measureText(label)
                canvas?.drawText(
                    label,
                    A4_WIDTH_PT - marginX - labelW,
                    A4_HEIGHT_PT - 20f,
                    paints.footer
                )
                val maxNameW = (contentWidth - labelW - 14f).coerceAtLeast(40f)
                val rawName = resume.personalInfo.fullName.ifBlank { resume.title }
                val safeName = ellipsizeToWidth(rawName, paints.footer, maxNameW)
                canvas?.drawText(safeName, marginX, A4_HEIGHT_PT - 20f, paints.footer)
            }
        }

        fun startNewPage() {
            if (pageNumber > 0) drawFooterIfNeeded()
            currentPage?.let { doc?.finishPage(it) }
            pageNumber += 1
            if (doc != null) {
                val info = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
                val page = doc.startPage(info)
                currentPage = page
                canvas = page.canvas
                canvas?.drawColor(Color.WHITE)
            }
            cursorY = marginTop
        }

        fun checkBreak(neededHeight: Float) {
            if (cursorY + neededHeight > maxY) {
                startNewPage()
            }
        }

        fun sectionHeader(key: ResumeSectionKey) {
            val heading = spec.headingFor(key)
            // Reserve enough vertical space for heading + rule + at least the start of the first item
            // so section headings are never orphaned at the bottom of a page.
            checkBreak(spec.sectionGapPt + 58f)
            cursorY += spec.sectionGapPt
            canvas?.drawText(heading, marginX, cursorY, paints.section)
            if (spec.sectionRulePt > 0f && spec.dividerHex != null) {
                cursorY += 4f
                canvas?.drawLine(marginX, cursorY, A4_WIDTH_PT - marginX, cursorY, paints.sectionRule)
                cursorY += 11.5f
            } else {
                cursorY += 11.5f
            }
        }

        fun wrapped(
            text: String,
            paint: TextPaint,
            x: Float = marginX,
            maxW: Float = contentWidth,
            lineHeight: Float = spec.bodyLineHeightPt
        ) {
            wrapText(text, paint, maxW).forEach { line ->
                checkBreak(lineHeight + 2f)
                canvas?.drawText(line, x, cursorY, paint)
                cursorY += lineHeight
            }
        }

        fun titleWithRightDate(title: String, date: String) {
            val dateW = if (date.isNotBlank()) paints.itemMeta.measureText(date) else 0f
            val maxTitleW = (contentWidth - dateW - 12f).coerceAtLeast(100f)
            val lines = wrapText(title, paints.itemTitle, maxTitleW)
            checkBreak(lines.size * 12.6f + 4f)
            lines.forEachIndexed { idx, line ->
                canvas?.drawText(line, marginX, cursorY, paints.itemTitle)
                if (idx == 0 && date.isNotBlank()) {
                    canvas?.drawText(date, A4_WIDTH_PT - marginX - dateW, cursorY, paints.itemMeta)
                }
                cursorY += 12.6f
            }
        }

        fun bulletLine(text: String) {
            val bulletX = marginX + 3f
            val textX = marginX + 13f
            val maxTextW = contentWidth - 13f
            val lines = wrapText(text, paints.body, maxTextW)
            // Keep short bullets (up to 3 lines) together on the same page
            if (lines.size <= 3) {
                checkBreak(lines.size * spec.bodyLineHeightPt + 2f)
            }
            lines.forEachIndexed { idx, line ->
                checkBreak(spec.bodyLineHeightPt)
                if (idx == 0) {
                    canvas?.drawText(spec.bulletGlyph, bulletX, cursorY, paints.body)
                }
                canvas?.drawText(line, textX, cursorY, paints.body)
                cursorY += spec.bodyLineHeightPt - 0.3f
            }
            cursorY += 1.4f
        }

        startNewPage()

        // Optional top bar & accent hairline matching TemplateSpec
        if (spec.headerBarHeightPt > 0f) {
            canvas?.drawRect(0f, 0f, A4_WIDTH_PT.toFloat(), spec.headerBarHeightPt, paints.topBar)
            if (spec.headerAccentLinePt > 0f) {
                canvas?.drawRect(
                    marginX,
                    spec.headerBarHeightPt,
                    A4_WIDTH_PT - marginX,
                    spec.headerBarHeightPt + spec.headerAccentLinePt,
                    paints.accentBar
                )
            }
        }

        val isCentered = spec.headerAlign == TemplateHeaderAlign.CENTER
        var headerTextWidth = contentWidth
        var photoBottomY: Float? = null

        if (doc != null && spec.allowPhoto && resume.personalInfo.includePhoto &&
            resume.personalInfo.photoUri.isNotBlank() && !isCentered
        ) {
            val bitmap = loadBitmapSafe(context, resume.personalInfo.photoUri)
            if (bitmap != null) {
                val photoSize = 54f
                val photoTop = cursorY - 8f
                val dest = RectF(
                    A4_WIDTH_PT - marginX - photoSize,
                    photoTop,
                    A4_WIDTH_PT - marginX,
                    photoTop + photoSize
                )
                canvas?.drawBitmap(bitmap, null, dest, null)
                headerTextWidth = contentWidth - photoSize - 14f
                photoBottomY = photoTop + photoSize
                bitmap.recycle()
            }
        } else if (doc == null && spec.allowPhoto && resume.personalInfo.includePhoto &&
            resume.personalInfo.photoUri.isNotBlank() && !isCentered
        ) {
            headerTextWidth = contentWidth - 68f
            photoBottomY = cursorY - 8f + 54f
        }

        val displayName = resume.personalInfo.fullName.ifBlank { "Your Name" }
        wrapText(displayName, paints.name, headerTextWidth).forEach { line ->
            val x = if (isCentered) (A4_WIDTH_PT - paints.name.measureText(line)) / 2f else marginX
            canvas?.drawText(line, x, cursorY + 11f, paints.name)
            cursorY += spec.nameSizePt + 3f
        }

        if (resume.personalInfo.targetRole.isNotBlank()) {
            wrapText(resume.personalInfo.targetRole, paints.role, headerTextWidth).forEach { line ->
                val x = if (isCentered) (A4_WIDTH_PT - paints.role.measureText(line)) / 2f else marginX
                canvas?.drawText(line, x, cursorY + 3f, paints.role)
                cursorY += spec.roleSizePt + 3.2f
            }
        }

        val contacts = buildList {
            if (resume.personalInfo.location.isNotBlank()) add(resume.personalInfo.location.trim())
            if (resume.personalInfo.phone.isNotBlank()) add(resume.personalInfo.phone.trim())
            if (resume.personalInfo.email.isNotBlank()) add(resume.personalInfo.email.trim())
            if (resume.personalInfo.linkedInUrl.isNotBlank()) add(ValidationUtils.normalizeUrlForDisplay(resume.personalInfo.linkedInUrl))
            if (resume.personalInfo.portfolioUrl.isNotBlank()) add(ValidationUtils.normalizeUrlForDisplay(resume.personalInfo.portfolioUrl))
        }
        if (contacts.isNotEmpty()) {
            wrapText(contacts.joinToString(spec.contactSeparator), paints.contact, headerTextWidth).forEach { line ->
                val x = if (isCentered) (A4_WIDTH_PT - paints.contact.measureText(line)) / 2f else marginX
                canvas?.drawText(line, x, cursorY + 3f, paints.contact)
                cursorY += spec.contactSizePt + 3.0f
            }
        }

        photoBottomY?.let { bottom ->
            if (cursorY < bottom) cursorY = bottom
        }
        cursorY += 6f
        if (spec.headerRulePt > 0f) {
            canvas?.drawLine(marginX, cursorY, A4_WIDTH_PT - marginX, cursorY, paints.headerRule)
            cursorY += 8f
        } else {
            cursorY += 4f
        }

        spec.resolveSections(resume.sectionOrder, resume.hiddenSections).forEach { key ->
            when (key) {
                ResumeSectionKey.SUMMARY -> if (resume.summary.isNotBlank()) {
                    sectionHeader(key)
                    wrapped(resume.summary.trim(), paints.body)
                    cursorY += 3f
                }
                ResumeSectionKey.EXPERIENCE -> if (resume.experiences.isNotEmpty()) {
                    sectionHeader(key)
                    resume.experiences.forEach { exp ->
                        // Keep role title, company/location line, and start of bullets together
                        checkBreak(48f)
                        val dateStr = DateFormatter.formatRange(exp.startDate, exp.endDate, exp.isCurrent, dateFormat)
                        titleWithRightDate(exp.jobTitle.ifBlank { "Role" }, dateStr)
                        val sub = listOf(exp.company, exp.location).filter { it.isNotBlank() }.joinToString(" • ")
                        if (sub.isNotBlank()) wrapped(sub, paints.itemMeta, lineHeight = 11.6f)
                        cursorY += 2f
                        exp.bullets.filter { it.isNotBlank() }.forEach { bulletLine(it.trim()) }
                        cursorY += 5f
                    }
                }
                ResumeSectionKey.EDUCATION -> if (resume.educations.isNotEmpty()) {
                    sectionHeader(key)
                    resume.educations.forEach { edu ->
                        val dateStr = DateFormatter.formatDate(edu.graduationDate, dateFormat)
                        val deg = listOf(edu.qualification, edu.fieldOfStudy).filter { it.isNotBlank() }.joinToString(", ")
                        titleWithRightDate(deg.ifBlank { edu.institution }, dateStr)
                        val meta = listOf(edu.institution, edu.results).filter { it.isNotBlank() }.joinToString(" • ")
                        if (meta.isNotBlank()) wrapped(meta, paints.itemMeta, lineHeight = 11.6f)
                        if (edu.highlights.isNotBlank()) wrapped(edu.highlights.trim(), paints.body, lineHeight = 11.9f)
                        cursorY += 4f
                    }
                }
                ResumeSectionKey.SKILLS -> if (resume.skills.allSkills().isNotEmpty()) {
                    sectionHeader(key)
                    if (resume.skills.technicalSkills.isNotEmpty()) {
                        wrapped("Technical: ${resume.skills.technicalSkills.joinToString(", ")}", paints.body)
                    }
                    if (resume.skills.industrySkills.isNotEmpty()) {
                        wrapped("Domain: ${resume.skills.industrySkills.joinToString(", ")}", paints.body)
                    }
                    if (resume.skills.softSkills.isNotEmpty()) {
                        wrapped("Core Strengths: ${resume.skills.softSkills.joinToString(", ")}", paints.body)
                    }
                    cursorY += 3f
                }
                ResumeSectionKey.CERTIFICATIONS -> if (resume.certifications.isNotEmpty()) {
                    sectionHeader(key)
                    resume.certifications.forEach { cert ->
                        val dateStr = DateFormatter.formatDate(cert.dateObtained, dateFormat)
                        titleWithRightDate(cert.name, dateStr)
                        val meta = listOf(cert.issuingOrganisation, cert.credentialId).filter { it.isNotBlank() }.joinToString(" • ")
                        if (meta.isNotBlank()) wrapped(meta, paints.itemMeta, lineHeight = 11.6f)
                        cursorY += 3f
                    }
                }
                ResumeSectionKey.PROJECTS -> if (resume.projects.isNotEmpty()) {
                    sectionHeader(key)
                    resume.projects.forEach { proj ->
                        titleWithRightDate(proj.title, proj.roleOrContext)
                        if (proj.description.isNotBlank()) wrapped(proj.description.trim(), paints.body, lineHeight = 12.1f)
                        if (proj.technologies.isNotEmpty()) {
                            wrapped("Technologies: ${proj.technologies.joinToString(", ")}", paints.itemMeta, lineHeight = 11.6f)
                        }
                        if (proj.outcomes.isNotBlank()) {
                            wrapped("Outcome: ${proj.outcomes.trim()}", paints.body, lineHeight = 12.1f)
                        }
                        cursorY += 4f
                    }
                }
                ResumeSectionKey.LANGUAGES -> if (resume.languages.isNotEmpty()) {
                    sectionHeader(key)
                    val text = resume.languages
                        .filter { it.language.isNotBlank() }
                        .joinToString(spec.contactSeparator) { "${it.language} (${it.proficiency})" }
                    wrapped(text, paints.body)
                    cursorY += 3f
                }
                ResumeSectionKey.ADDITIONAL -> if (resume.additionalInfo.isNotEmpty()) {
                    sectionHeader(key)
                    resume.additionalInfo.forEach { item ->
                        val dateStr = DateFormatter.formatDate(item.date, dateFormat)
                        val heading = listOf(item.category, item.title).filter { it.isNotBlank() }.joinToString(": ")
                        titleWithRightDate(heading, dateStr)
                        if (item.organisation.isNotBlank()) wrapped(item.organisation, paints.itemMeta, lineHeight = 11.6f)
                        if (item.details.isNotBlank()) wrapped(item.details.trim(), paints.body, lineHeight = 12.0f)
                        cursorY += 3f
                    }
                }
            }
        }

        drawFooterIfNeeded()
        currentPage?.let { doc?.finishPage(it) }
        return pageNumber
    }

    internal fun wrapText(text: String, paint: TextPaint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        val safeMax = maxWidth.coerceAtLeast(24f)
        text.split('\n').forEach { paragraph ->
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return@forEach
            var current = StringBuilder()
            fun emitLongToken(token: String) {
                var chunk = StringBuilder()
                for (ch in token) {
                    val test = chunk.toString() + ch
                    if (chunk.isNotEmpty() && paint.measureText(test) > safeMax) {
                        result.add(chunk.toString())
                        chunk = StringBuilder().append(ch)
                    } else {
                        chunk.append(ch)
                    }
                }
                if (chunk.isNotEmpty()) {
                    current = chunk
                }
            }
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= safeMax) {
                    if (current.isNotEmpty()) current.append(' ')
                    current.append(word)
                } else {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current = StringBuilder()
                    }
                    if (paint.measureText(word) <= safeMax) {
                        current.append(word)
                    } else {
                        emitLongToken(word)
                    }
                }
            }
            if (current.isNotEmpty()) {
                result.add(current.toString())
            }
        }
        return result
    }

    private fun ellipsizeToWidth(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private fun loadBitmapSafe(context: Context, uriString: String): Bitmap? = runCatching {
        val uri = Uri.parse(uriString)
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()
}
