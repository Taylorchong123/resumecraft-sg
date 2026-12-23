package com.example.ui.screens.coverletter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CoverLetterDocument
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.domain.TemplateFontStyle
import com.example.domain.TemplateSpec
import com.example.domain.ValidationUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean white A4 business-letter preview mirroring CoverLetterPdfGenerator and TemplateSpec.
 */
@Composable
fun CoverLetterPreviewCard(
    coverLetter: CoverLetterDocument,
    resume: ResumeDocument?,
    templateId: ResumeTemplateId,
    modifier: Modifier = Modifier
) {
    val spec = remember(templateId) { TemplateSpec.forTemplate(templateId) }
    val primaryColor = Color(spec.primaryHex)
    val accentColor = Color(spec.accentHex)
    val bodyColor = Color(spec.bodyHex)
    val mutedColor = Color(spec.mutedHex)
    val ruleColor = if (spec.headerUsesAccentRule) accentColor else Color(spec.dividerHex ?: 0xFFCBD5E1)
    val headingFont = if (spec.headingFont == TemplateFontStyle.SERIF) FontFamily.Serif else FontFamily.SansSerif
    val formattedDate = remember(coverLetter.updatedAt) {
        SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(
            Date(coverLetter.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis())
        )
    }

    val contacts = remember(resume) {
        resume?.personalInfo?.let { info ->
            buildList {
                if (info.location.isNotBlank()) add(info.location.trim())
                if (info.phone.isNotBlank()) add(info.phone.trim())
                if (info.email.isNotBlank()) add(info.email.trim())
                if (info.linkedInUrl.isNotBlank()) add(ValidationUtils.normalizeUrlForDisplay(info.linkedInUrl))
            }
        }.orEmpty()
    }

    val paragraphs = remember(coverLetter.content) {
        coverLetter.content
            .replace("\r\n", "\n")
            .split(Regex("\n\\s*\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(6.dp)),
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (spec.headerBarHeightPt > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spec.headerBarHeightPt.dp.coerceAtLeast(4.dp))
                        .background(if (spec.headerUsesAccentRule) accentColor else primaryColor)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                val senderName = resume?.personalInfo?.fullName?.trim().orEmpty()
                if (senderName.isNotBlank()) {
                    Text(
                        text = senderName,
                        fontFamily = headingFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = primaryColor
                    )
                }
                if (contacts.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = contacts.joinToString("  •  "),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = mutedColor
                    )
                }
                if (senderName.isNotBlank() || contacts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                }
                HorizontalDivider(thickness = 1.dp, color = ruleColor)
                Spacer(Modifier.height(16.dp))

                Text(
                    text = formattedDate,
                    fontSize = 11.sp,
                    color = bodyColor
                )
                Spacer(Modifier.height(10.dp))

                Text(
                    text = coverLetter.hiringManagerName.trim().ifBlank { "Hiring Manager" },
                    fontSize = 11.sp,
                    color = bodyColor
                )
                if (coverLetter.companyName.isNotBlank()) {
                    Text(
                        text = coverLetter.companyName.trim(),
                        fontSize = 11.sp,
                        color = bodyColor
                    )
                }

                if (coverLetter.jobTitle.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Re: Application for ${coverLetter.jobTitle.trim()}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor
                    )
                }

                Spacer(Modifier.height(12.dp))
                if (paragraphs.isEmpty()) {
                    Text(
                        text = coverLetter.content.ifBlank { "Your generated or written cover letter will appear here." },
                        fontSize = 11.sp,
                        lineHeight = 16.5.sp,
                        color = if (coverLetter.content.isBlank()) mutedColor else bodyColor
                    )
                } else {
                    paragraphs.forEachIndexed { idx, para ->
                        Text(
                            text = para,
                            fontSize = 11.sp,
                            lineHeight = 16.5.sp,
                            color = bodyColor
                        )
                        if (idx < paragraphs.lastIndex) {
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}
