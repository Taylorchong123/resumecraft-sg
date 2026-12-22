package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.DateFormatPreference
import com.example.data.model.ResumeDocument
import com.example.domain.DateFormatter
import com.example.domain.ResumeSectionKey
import com.example.domain.TemplateFontStyle
import com.example.domain.TemplateHeaderAlign
import com.example.domain.TemplateSpec
import com.example.domain.ValidationUtils

/**
 * Live Compose A4 resume preview driven directly by the shared TemplateSpec
 * so typography, colours, rules, section order, headings, and bullet style
 * match ResumePdfGenerator output faithfully.
 */
@Composable
fun ResumeA4Sheet(
    resume: ResumeDocument,
    dateFormat: DateFormatPreference,
    modifier: Modifier = Modifier
) {
    val spec = remember(resume.templateId) { TemplateSpec.forTemplate(resume.templateId) }
    val primaryColor = Color(spec.primaryHex)
    val accentColor = Color(spec.accentHex)
    val bodyColor = Color(spec.bodyHex)
    val mutedColor = Color(spec.mutedHex)
    val ruleColor = spec.dividerHex?.let { Color(it) } ?: Color.Transparent
    val headingFont = if (spec.headingFont == TemplateFontStyle.SERIF) FontFamily.Serif else FontFamily.SansSerif
    val isCentered = spec.headerAlign == TemplateHeaderAlign.CENTER

    // Proportional preview spacing derived from the A4 pt dimensions
    val padX = (spec.marginXPt * 0.48f).dp
    val padTop = (spec.marginTopPt * 0.48f).dp
    val padBottom = (spec.marginBottomPt * 0.48f).dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFD3DCE6), RoundedCornerShape(6.dp)),
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (spec.headerBarHeightPt > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spec.headerBarHeightPt.dp)
                        .background(primaryColor)
                )
                if (spec.headerAccentLinePt > 0f) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = padX)
                            .fillMaxWidth()
                            .height(spec.headerAccentLinePt.dp)
                            .background(accentColor)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = padX, end = padX, top = padTop, bottom = padBottom)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
                    ) {
                        Text(
                            text = resume.personalInfo.fullName.ifBlank { "Your Full Name" },
                            fontFamily = headingFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = spec.nameSizePt.sp,
                            color = primaryColor,
                            textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
                        )
                        if (resume.personalInfo.targetRole.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = resume.personalInfo.targetRole,
                                fontSize = spec.roleSizePt.sp,
                                color = mutedColor,
                                textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
                            )
                        }
                        val contacts = buildList {
                            if (resume.personalInfo.location.isNotBlank()) add(resume.personalInfo.location.trim())
                            if (resume.personalInfo.phone.isNotBlank()) add(resume.personalInfo.phone.trim())
                            if (resume.personalInfo.email.isNotBlank()) add(resume.personalInfo.email.trim())
                            if (resume.personalInfo.linkedInUrl.isNotBlank()) add(ValidationUtils.normalizeUrlForDisplay(resume.personalInfo.linkedInUrl))
                            if (resume.personalInfo.portfolioUrl.isNotBlank()) add(ValidationUtils.normalizeUrlForDisplay(resume.personalInfo.portfolioUrl))
                        }
                        if (contacts.isNotEmpty()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = contacts.joinToString(spec.contactSeparator),
                                fontSize = (spec.contactSizePt + 0.4f).sp,
                                lineHeight = 13.sp,
                                color = mutedColor,
                                textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
                            )
                        }
                    }

                    if (spec.allowPhoto && resume.personalInfo.includePhoto && resume.personalInfo.photoUri.isNotBlank() && !isCentered) {
                        Spacer(Modifier.width(12.dp))
                        AsyncImage(
                            model = resume.personalInfo.photoUri,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .border(0.5.dp, Color(0xFFD3DCE6), RoundedCornerShape(3.dp))
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                if (spec.headerRulePt > 0f) {
                    HorizontalDivider(
                        thickness = spec.headerRulePt.dp,
                        color = if (spec.headerUsesAccentRule) accentColor else ruleColor
                    )
                }

                spec.resolveSections(resume.sectionOrder, resume.hiddenSections).forEach { key ->
                    when (key) {
                        ResumeSectionKey.SUMMARY -> if (resume.summary.isNotBlank()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            Text(
                                text = resume.summary.trim(),
                                fontSize = (spec.bodySizePt + 0.5f).sp,
                                lineHeight = (spec.bodyLineHeightPt + 1.0f).sp,
                                color = bodyColor
                            )
                        }
                        ResumeSectionKey.EXPERIENCE -> if (resume.experiences.isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            resume.experiences.forEach { exp ->
                                val range = DateFormatter.formatRange(exp.startDate, exp.endDate, exp.isCurrent, dateFormat)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = exp.jobTitle.ifBlank { "Job Title" },
                                        fontSize = (spec.itemTitleSizePt + 0.4f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bodyColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (range.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(text = range, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                    }
                                }
                                val sub = listOf(exp.company, exp.location).filter { it.isNotBlank() }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(text = sub, fontSize = (spec.itemMetaSizePt + 0.3f).sp, color = mutedColor)
                                }
                                Spacer(Modifier.height(2.dp))
                                exp.bullets.filter { it.isNotBlank() }.forEach { bullet ->
                                    Row(modifier = Modifier.padding(top = 1.5.dp)) {
                                        Text(
                                            text = "${spec.bulletGlyph}  ",
                                            fontSize = (spec.bodySizePt + 0.4f).sp,
                                            color = bodyColor
                                        )
                                        Text(
                                            text = bullet.trim(),
                                            fontSize = (spec.bodySizePt + 0.4f).sp,
                                            lineHeight = (spec.bodyLineHeightPt + 0.8f).sp,
                                            color = bodyColor,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(7.dp))
                            }
                        }
                        ResumeSectionKey.EDUCATION -> if (resume.educations.isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            resume.educations.forEach { edu ->
                                val deg = listOf(edu.qualification, edu.fieldOfStudy).filter { it.isNotBlank() }.joinToString(", ")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = deg.ifBlank { edu.institution },
                                        fontSize = (spec.itemTitleSizePt + 0.4f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bodyColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val d = DateFormatter.formatDate(edu.graduationDate, dateFormat)
                                    if (d.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(text = d, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                    }
                                }
                                val meta = listOf(edu.institution, edu.results).filter { it.isNotBlank() }.joinToString(" • ")
                                if (meta.isNotBlank()) Text(meta, fontSize = (spec.itemMetaSizePt + 0.3f).sp, color = mutedColor)
                                if (edu.highlights.isNotBlank()) {
                                    Text(edu.highlights.trim(), fontSize = (spec.bodySizePt + 0.3f).sp, lineHeight = (spec.bodyLineHeightPt + 0.5f).sp, color = bodyColor)
                                }
                                Spacer(Modifier.height(5.dp))
                            }
                        }
                        ResumeSectionKey.SKILLS -> if (resume.skills.allSkills().isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            if (resume.skills.technicalSkills.isNotEmpty()) {
                                Text(
                                    text = "Technical: ${resume.skills.technicalSkills.joinToString(", ")}",
                                    fontSize = (spec.bodySizePt + 0.4f).sp,
                                    lineHeight = (spec.bodyLineHeightPt + 0.8f).sp,
                                    color = bodyColor
                                )
                            }
                            if (resume.skills.industrySkills.isNotEmpty()) {
                                Text(
                                    text = "Domain: ${resume.skills.industrySkills.joinToString(", ")}",
                                    fontSize = (spec.bodySizePt + 0.4f).sp,
                                    lineHeight = (spec.bodyLineHeightPt + 0.8f).sp,
                                    color = bodyColor
                                )
                            }
                            if (resume.skills.softSkills.isNotEmpty()) {
                                Text(
                                    text = "Core Strengths: ${resume.skills.softSkills.joinToString(", ")}",
                                    fontSize = (spec.bodySizePt + 0.4f).sp,
                                    lineHeight = (spec.bodyLineHeightPt + 0.8f).sp,
                                    color = bodyColor
                                )
                            }
                        }
                        ResumeSectionKey.CERTIFICATIONS -> if (resume.certifications.isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            resume.certifications.forEach { cert ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cert.name, fontSize = (spec.itemTitleSizePt + 0.3f).sp, fontWeight = FontWeight.Bold, color = bodyColor, modifier = Modifier.weight(1f))
                                    val d = DateFormatter.formatDate(cert.dateObtained, dateFormat)
                                    if (d.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(d, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                    }
                                }
                                val meta = listOf(cert.issuingOrganisation, cert.credentialId).filter { it.isNotBlank() }.joinToString(" • ")
                                if (meta.isNotBlank()) Text(meta, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        ResumeSectionKey.PROJECTS -> if (resume.projects.isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            resume.projects.forEach { proj ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(proj.title, fontSize = (spec.itemTitleSizePt + 0.3f).sp, fontWeight = FontWeight.Bold, color = bodyColor, modifier = Modifier.weight(1f))
                                    if (proj.roleOrContext.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(proj.roleOrContext, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                    }
                                }
                                if (proj.description.isNotBlank()) {
                                    Text(proj.description.trim(), fontSize = (spec.bodySizePt + 0.3f).sp, lineHeight = (spec.bodyLineHeightPt + 0.5f).sp, color = bodyColor)
                                }
                                if (proj.technologies.isNotEmpty()) {
                                    Text("Technologies: ${proj.technologies.joinToString(", ")}", fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                }
                                if (proj.outcomes.isNotBlank()) {
                                    Text("Outcome: ${proj.outcomes.trim()}", fontSize = (spec.bodySizePt + 0.3f).sp, lineHeight = (spec.bodyLineHeightPt + 0.5f).sp, color = bodyColor)
                                }
                                Spacer(Modifier.height(5.dp))
                            }
                        }
                        ResumeSectionKey.LANGUAGES -> if (resume.languages.isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            Text(
                                text = resume.languages.filter { it.language.isNotBlank() }
                                    .joinToString(spec.contactSeparator) { "${it.language} (${it.proficiency})" },
                                fontSize = (spec.bodySizePt + 0.4f).sp,
                                color = bodyColor
                            )
                        }
                        ResumeSectionKey.ADDITIONAL -> if (resume.additionalInfo.isNotEmpty()) {
                            PreviewSectionHeading(spec, key, primaryColor, ruleColor, headingFont)
                            resume.additionalInfo.forEach { item ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = listOf(item.category, item.title).filter { it.isNotBlank() }.joinToString(": "),
                                        fontSize = (spec.itemTitleSizePt + 0.3f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bodyColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val d = DateFormatter.formatDate(item.date, dateFormat)
                                    if (d.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(d, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                    }
                                }
                                if (item.organisation.isNotBlank()) Text(item.organisation, fontSize = (spec.itemMetaSizePt + 0.2f).sp, color = mutedColor)
                                if (item.details.isNotBlank()) {
                                    Text(item.details.trim(), fontSize = (spec.bodySizePt + 0.3f).sp, lineHeight = (spec.bodyLineHeightPt + 0.5f).sp, color = bodyColor)
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewSectionHeading(
    spec: TemplateSpec,
    key: ResumeSectionKey,
    primaryColor: Color,
    ruleColor: Color,
    fontFamily: FontFamily
) {
    Spacer(Modifier.height(spec.sectionGapPt.dp))
    Text(
        text = spec.headingFor(key),
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = (spec.sectionHeadingSizePt + 0.3f).sp,
        letterSpacing = (spec.sectionLetterSpacing * 10f).sp,
        color = primaryColor
    )
    if (spec.sectionRulePt > 0f && ruleColor != Color.Transparent) {
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(thickness = spec.sectionRulePt.dp, color = ruleColor)
    }
    Spacer(Modifier.height(4.dp))
}
