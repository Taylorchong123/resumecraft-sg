package com.example.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.example.data.model.CoverLetterDocument
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.domain.TemplateFontStyle
import com.example.domain.TemplateSpec
import com.example.domain.ValidationUtils
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates clean, selectable-text A4 (595 x 842 pt) business-letter PDFs for cover letters,
 * reusing ResumePdfGenerator's text wrapping and TemplateSpec styling so cover letters match
 * the user's selected resume template.
 */
object CoverLetterPdfGenerator {

    private const val A4_WIDTH_PT = ResumePdfGenerator.A4_WIDTH_PT
    private const val A4_HEIGHT_PT = ResumePdfGenerator.A4_HEIGHT_PT
    private const val FOOTER_RESERVE_PT = 24f

    fun generateToCacheFile(
        context: Context,
        coverLetter: CoverLetterDocument,
        resume: ResumeDocument?,
        templateId: ResumeTemplateId = resume?.templateId ?: ResumeTemplateId.MINIMALIST_ATS
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeCompany = coverLetter.companyName
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "CoverLetter" }
            .take(36)
        val outFile = File(exportDir, "${safeCompany}_CoverLetter_ResumeCraftSG.pdf")
        FileOutputStream(outFile).use { stream ->
            writePdf(coverLetter, resume, templateId, stream)
        }
        return outFile
    }

    internal fun countPages(
        coverLetter: CoverLetterDocument,
        resume: ResumeDocument?,
        templateId: ResumeTemplateId = resume?.templateId ?: ResumeTemplateId.MINIMALIST_ATS
    ): Int {
        val spec = TemplateSpec.forTemplate(templateId)
        val paints = createPaints(spec)
        return runLayoutPass(coverLetter, resume, spec, paints, doc = null, totalPagesKnown = 1)
    }

    fun writePdf(
        coverLetter: CoverLetterDocument,
        resume: ResumeDocument?,
        templateId: ResumeTemplateId,
        outputStream: FileOutputStream
    ) {
        val spec = TemplateSpec.forTemplate(templateId)
        val paints = createPaints(spec)
        val totalPages = runLayoutPass(coverLetter, resume, spec, paints, doc = null, totalPagesKnown = 1)
        val doc = PdfDocument()
        try {
            runLayoutPass(coverLetter, resume, spec, paints, doc = doc, totalPagesKnown = totalPages)
            doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private data class LetterPaints(
        val name: TextPaint,
        val contact: TextPaint,
        val meta: TextPaint,
        val subject: TextPaint,
        val body: TextPaint,
        val footer: TextPaint,
        val topBar: Paint,
        val rule: Paint
    )

    private fun createPaints(spec: TemplateSpec): LetterPaints {
        val primary = spec.primaryHex.toInt()
        val accent = spec.accentHex.toInt()
        val bodyColor = spec.bodyHex.toInt()
        val muted = spec.mutedHex.toInt()
        val headingTypeface = if (spec.headingFont == TemplateFontStyle.SERIF) Typeface.SERIF else Typeface.SANS_SERIF
        return LetterPaints(
            name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = 18.5f
                typeface = Typeface.create(headingTypeface, Typeface.BOLD)
            },
            contact = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 8.8f
                typeface = Typeface.SANS_SERIF
            },
            meta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bodyColor
                textSize = 10f
                typeface = Typeface.SANS_SERIF
            },
            subject = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = 10.6f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            },
            body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bodyColor
                textSize = 10.2f
                typeface = Typeface.SANS_SERIF
            },
            footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 8f
                typeface = Typeface.SANS_SERIF
            },
            topBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (spec.headerUsesAccentRule) accent else primary
            },
            rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (spec.headerUsesAccentRule) accent else (spec.dividerHex?.toInt() ?: Color.LTGRAY)
                strokeWidth = 1.2f
            }
        )
    }

    private fun runLayoutPass(
        coverLetter: CoverLetterDocument,
        resume: ResumeDocument?,
        spec: TemplateSpec,
        paints: LetterPaints,
        doc: PdfDocument?,
        totalPagesKnown: Int
    ): Int {
        val marginX = 52f
        val marginTop = 52f
        val contentWidth = A4_WIDTH_PT - marginX * 2f
        val maxY = A4_HEIGHT_PT - 48f - FOOTER_RESERVE_PT

        var pageNumber = 0
        var currentPage: PdfDocument.Page? = null
        var canvas = currentPage?.canvas
        var cursorY = marginTop

        fun drawFooterIfNeeded() {
            if (doc != null && totalPagesKnown > 1 && currentPage != null) {
                val label = "Page $pageNumber of $totalPagesKnown"
                val labelW = paints.footer.measureText(label)
                canvas?.drawText(label, A4_WIDTH_PT - marginX - labelW, A4_HEIGHT_PT - 22f, paints.footer)
                val sender = resume?.personalInfo?.fullName?.takeIf { it.isNotBlank() } ?: "Cover Letter"
                canvas?.drawText(sender, marginX, A4_HEIGHT_PT - 22f, paints.footer)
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

        fun checkBreak(needed: Float) {
            if (cursorY + needed > maxY) startNewPage()
        }

        fun drawWrapped(text: String, paint: TextPaint, lineHeight: Float) {
            ResumePdfGenerator.wrapText(text, paint, contentWidth).forEach { line ->
                checkBreak(lineHeight + 2f)
                canvas?.drawText(line, marginX, cursorY, paint)
                cursorY += lineHeight
            }
        }

        startNewPage()

        if (spec.headerBarHeightPt > 0f) {
            canvas?.drawRect(0f, 0f, A4_WIDTH_PT.toFloat(), spec.headerBarHeightPt, paints.topBar)
        }

        // Sender header block (contact details when available)
        val senderName = resume?.personalInfo?.fullName?.trim().orEmpty()
        if (senderName.isNotBlank()) {
            drawWrapped(senderName, paints.name, lineHeight = 22f)
        }
        val contacts = resume?.personalInfo?.let { info ->
            buildList {
                if (info.location.isNotBlank()) add(info.location.trim())
                if (info.phone.isNotBlank()) add(info.phone.trim())
                if (info.email.isNotBlank()) add(info.email.trim())
                if (info.linkedInUrl.isNotBlank()) add(ValidationUtils.normalizeUrlForDisplay(info.linkedInUrl))
            }
        }.orEmpty()
        if (contacts.isNotEmpty()) {
            drawWrapped(contacts.joinToString("  •  "), paints.contact, lineHeight = 13f)
        }
        cursorY += 4f
        canvas?.drawLine(marginX, cursorY, A4_WIDTH_PT - marginX, cursorY, paints.rule)
        cursorY += 22f

        // Date (Singapore business letter style: 22 December 2026)
        val dateText = SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(Date(coverLetter.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis()))
        drawWrapped(dateText, paints.meta, lineHeight = 14.5f)
        cursorY += 12f

        // Recipient block
        val recipient = coverLetter.hiringManagerName.trim().ifBlank { "Hiring Manager" }
        drawWrapped(recipient, paints.meta, lineHeight = 14f)
        if (coverLetter.companyName.isNotBlank()) {
            drawWrapped(coverLetter.companyName.trim(), paints.meta, lineHeight = 14f)
        }
        cursorY += 14f

        // Subject line
        if (coverLetter.jobTitle.isNotBlank()) {
            drawWrapped("Re: Application for ${coverLetter.jobTitle.trim()}", paints.subject, lineHeight = 15.5f)
            cursorY += 12f
        }

        // Body paragraphs preserving intentional blank-line spacing
        val paragraphs = coverLetter.content
            .replace("\r\n", "\n")
            .split(Regex("\n\\s*\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (paragraphs.isEmpty() && coverLetter.content.isNotBlank()) {
            drawWrapped(coverLetter.content.trim(), paints.body, lineHeight = 15.2f)
        } else {
            paragraphs.forEachIndexed { idx, para ->
                para.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                    drawWrapped(line, paints.body, lineHeight = 15.2f)
                }
                if (idx < paragraphs.lastIndex) cursorY += 10f
            }
        }

        drawFooterIfNeeded()
        currentPage?.let { doc?.finishPage(it) }
        return pageNumber
    }
}
