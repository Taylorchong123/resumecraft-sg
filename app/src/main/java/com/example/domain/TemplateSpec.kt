package com.example.domain

import com.example.data.model.ResumeTemplateId

enum class ResumeSectionKey {
    SUMMARY,
    EXPERIENCE,
    EDUCATION,
    SKILLS,
    CERTIFICATIONS,
    PROJECTS,
    LANGUAGES,
    ADDITIONAL
}

enum class TemplateHeaderAlign {
    LEFT,
    CENTER
}

enum class TemplateFontStyle {
    SANS_SERIF,
    SERIF
}

/**
 * Single source of truth defining visual styling, typography, section ordering,
 * standard ATS headings, and layout dimensions shared across:
 *  - Templates gallery thumbnails
 *  - Live Compose A4 preview
 *  - Exported selectable-text A4 PDF
 */
data class TemplateSpec(
    val id: ResumeTemplateId,
    val primaryHex: Long,
    val accentHex: Long,
    val bodyHex: Long,
    val mutedHex: Long,
    val dividerHex: Long?,
    val headerBarHeightPt: Float,
    val headerAccentLinePt: Float,
    val headerRulePt: Float,
    val headerUsesAccentRule: Boolean,
    val sectionRulePt: Float,
    val headerAlign: TemplateHeaderAlign,
    val headingFont: TemplateFontStyle,
    val nameSizePt: Float,
    val roleSizePt: Float,
    val contactSizePt: Float,
    val sectionHeadingSizePt: Float,
    val sectionLetterSpacing: Float,
    val itemTitleSizePt: Float,
    val itemMetaSizePt: Float,
    val bodySizePt: Float,
    val bodyLineHeightPt: Float,
    val sectionGapPt: Float,
    val marginXPt: Float,
    val marginTopPt: Float,
    val marginBottomPt: Float,
    val bulletGlyph: String,
    val contactSeparator: String,
    val allowPhoto: Boolean,
    val sectionOrder: List<ResumeSectionKey>,
    val sectionHeadings: Map<ResumeSectionKey, String>
) {
    fun headingFor(key: ResumeSectionKey): String =
        sectionHeadings[key] ?: when (key) {
            ResumeSectionKey.SUMMARY -> "PROFESSIONAL SUMMARY"
            ResumeSectionKey.EXPERIENCE -> "WORK EXPERIENCE"
            ResumeSectionKey.EDUCATION -> "EDUCATION"
            ResumeSectionKey.SKILLS -> "SKILLS"
            ResumeSectionKey.CERTIFICATIONS -> "CERTIFICATIONS"
            ResumeSectionKey.PROJECTS -> "PROJECTS"
            ResumeSectionKey.LANGUAGES -> "LANGUAGES"
            ResumeSectionKey.ADDITIONAL -> "ADDITIONAL INFORMATION"
        }

    fun resolveSections(
        customOrder: List<String>,
        hiddenSections: List<String>
    ): List<ResumeSectionKey> {
        val hiddenSet = hiddenSections.mapNotNull { name ->
            ResumeSectionKey.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
        }.toSet()
        val ordered = if (customOrder.isEmpty()) {
            sectionOrder
        } else {
            val mapped = customOrder.mapNotNull { name ->
                ResumeSectionKey.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            }.distinct()
            mapped + sectionOrder.filterNot { it in mapped }
        }
        return ordered.filterNot { it in hiddenSet }
    }

    companion object {
        fun forTemplate(id: ResumeTemplateId): TemplateSpec = when (id) {
            // 1. IT & Technology
            ResumeTemplateId.MODERN_PROFESSIONAL -> TemplateSpec(
                id = id,
                primaryHex = 0xFF0F2942,
                accentHex = 0xFF0E7490,
                bodyHex = 0xFF111827,
                mutedHex = 0xFF475569,
                dividerHex = 0xFFCBD5E1,
                headerBarHeightPt = 6f,
                headerAccentLinePt = 1.5f,
                headerRulePt = 1.4f,
                headerUsesAccentRule = true,
                sectionRulePt = 0.75f,
                headerAlign = TemplateHeaderAlign.LEFT,
                headingFont = TemplateFontStyle.SANS_SERIF,
                nameSizePt = 21f,
                roleSizePt = 10.2f,
                contactSizePt = 8.6f,
                sectionHeadingSizePt = 9.8f,
                sectionLetterSpacing = 0.05f,
                itemTitleSizePt = 9.7f,
                itemMetaSizePt = 8.8f,
                bodySizePt = 9.1f,
                bodyLineHeightPt = 12.6f,
                sectionGapPt = 10f,
                marginXPt = 44f,
                marginTopPt = 40f,
                marginBottomPt = 40f,
                bulletGlyph = "•",
                contactSeparator = "  |  ",
                allowPhoto = false,
                sectionOrder = listOf(
                    ResumeSectionKey.SUMMARY,
                    ResumeSectionKey.SKILLS,
                    ResumeSectionKey.EXPERIENCE,
                    ResumeSectionKey.PROJECTS,
                    ResumeSectionKey.EDUCATION,
                    ResumeSectionKey.CERTIFICATIONS,
                    ResumeSectionKey.LANGUAGES,
                    ResumeSectionKey.ADDITIONAL
                ),
                sectionHeadings = mapOf(
                    ResumeSectionKey.SUMMARY to "PROFESSIONAL SUMMARY",
                    ResumeSectionKey.SKILLS to "TECHNICAL & CORE SKILLS",
                    ResumeSectionKey.EXPERIENCE to "WORK EXPERIENCE",
                    ResumeSectionKey.PROJECTS to "TECHNICAL PROJECTS",
                    ResumeSectionKey.EDUCATION to "EDUCATION",
                    ResumeSectionKey.CERTIFICATIONS to "CERTIFICATIONS",
                    ResumeSectionKey.LANGUAGES to "LANGUAGES",
                    ResumeSectionKey.ADDITIONAL to "ADDITIONAL INFORMATION"
                )
            )

            // 2. Finance & Banking
            ResumeTemplateId.CORPORATE_CLASSIC -> TemplateSpec(
                id = id,
                primaryHex = 0xFF111827,
                accentHex = 0xFF1E3A5F,
                bodyHex = 0xFF1F2937,
                mutedHex = 0xFF4B5563,
                dividerHex = 0xFF9CA3AF,
                headerBarHeightPt = 0f,
                headerAccentLinePt = 0f,
                headerRulePt = 1.2f,
                headerUsesAccentRule = true,
                sectionRulePt = 0.7f,
                headerAlign = TemplateHeaderAlign.CENTER,
                headingFont = TemplateFontStyle.SERIF,
                nameSizePt = 21f,
                roleSizePt = 10.0f,
                contactSizePt = 8.6f,
                sectionHeadingSizePt = 10.0f,
                sectionLetterSpacing = 0.06f,
                itemTitleSizePt = 9.6f,
                itemMetaSizePt = 8.8f,
                bodySizePt = 9.0f,
                bodyLineHeightPt = 12.4f,
                sectionGapPt = 9.5f,
                marginXPt = 48f,
                marginTopPt = 42f,
                marginBottomPt = 40f,
                bulletGlyph = "•",
                contactSeparator = "  |  ",
                allowPhoto = false,
                sectionOrder = listOf(
                    ResumeSectionKey.SUMMARY,
                    ResumeSectionKey.EXPERIENCE,
                    ResumeSectionKey.EDUCATION,
                    ResumeSectionKey.CERTIFICATIONS,
                    ResumeSectionKey.SKILLS,
                    ResumeSectionKey.PROJECTS,
                    ResumeSectionKey.LANGUAGES,
                    ResumeSectionKey.ADDITIONAL
                ),
                sectionHeadings = mapOf(
                    ResumeSectionKey.SUMMARY to "EXECUTIVE SUMMARY",
                    ResumeSectionKey.EXPERIENCE to "PROFESSIONAL EXPERIENCE",
                    ResumeSectionKey.EDUCATION to "EDUCATION",
                    ResumeSectionKey.CERTIFICATIONS to "CERTIFICATIONS & LICENCES",
                    ResumeSectionKey.SKILLS to "CORE COMPETENCIES",
                    ResumeSectionKey.PROJECTS to "KEY INITIATIVES",
                    ResumeSectionKey.LANGUAGES to "LANGUAGES",
                    ResumeSectionKey.ADDITIONAL to "ADDITIONAL INFORMATION"
                )
            )

            // 3. Administration & Operations (Strict Zero-Graphic ATS)
            ResumeTemplateId.MINIMALIST_ATS -> TemplateSpec(
                id = id,
                primaryHex = 0xFF000000,
                accentHex = 0xFF000000,
                bodyHex = 0xFF111111,
                mutedHex = 0xFF333333,
                dividerHex = null,
                headerBarHeightPt = 0f,
                headerAccentLinePt = 0f,
                headerRulePt = 0f,
                headerUsesAccentRule = false,
                sectionRulePt = 0f,
                headerAlign = TemplateHeaderAlign.LEFT,
                headingFont = TemplateFontStyle.SANS_SERIF,
                nameSizePt = 20f,
                roleSizePt = 10.0f,
                contactSizePt = 8.8f,
                sectionHeadingSizePt = 10.0f,
                sectionLetterSpacing = 0.02f,
                itemTitleSizePt = 9.6f,
                itemMetaSizePt = 8.9f,
                bodySizePt = 9.2f,
                bodyLineHeightPt = 12.8f,
                sectionGapPt = 11f,
                marginXPt = 46f,
                marginTopPt = 42f,
                marginBottomPt = 40f,
                bulletGlyph = "-",
                contactSeparator = "  |  ",
                allowPhoto = false,
                sectionOrder = listOf(
                    ResumeSectionKey.SUMMARY,
                    ResumeSectionKey.EXPERIENCE,
                    ResumeSectionKey.SKILLS,
                    ResumeSectionKey.EDUCATION,
                    ResumeSectionKey.CERTIFICATIONS,
                    ResumeSectionKey.LANGUAGES,
                    ResumeSectionKey.PROJECTS,
                    ResumeSectionKey.ADDITIONAL
                ),
                sectionHeadings = mapOf(
                    ResumeSectionKey.SUMMARY to "PROFESSIONAL SUMMARY",
                    ResumeSectionKey.EXPERIENCE to "WORK EXPERIENCE",
                    ResumeSectionKey.SKILLS to "SKILLS",
                    ResumeSectionKey.EDUCATION to "EDUCATION",
                    ResumeSectionKey.CERTIFICATIONS to "CERTIFICATIONS",
                    ResumeSectionKey.LANGUAGES to "LANGUAGES",
                    ResumeSectionKey.PROJECTS to "KEY PROJECTS",
                    ResumeSectionKey.ADDITIONAL to "ADDITIONAL INFORMATION"
                )
            )

            // 4. Engineering & Technical
            ResumeTemplateId.EXPERIENCED_PROFESSIONAL -> TemplateSpec(
                id = id,
                primaryHex = 0xFF16324F,
                accentHex = 0xFF475569,
                bodyHex = 0xFF0F172A,
                mutedHex = 0xFF475569,
                dividerHex = 0xFF94A3B8,
                headerBarHeightPt = 4f,
                headerAccentLinePt = 0f,
                headerRulePt = 1.1f,
                headerUsesAccentRule = false,
                sectionRulePt = 0.85f,
                headerAlign = TemplateHeaderAlign.LEFT,
                headingFont = TemplateFontStyle.SANS_SERIF,
                nameSizePt = 20f,
                roleSizePt = 9.8f,
                contactSizePt = 8.5f,
                sectionHeadingSizePt = 9.6f,
                sectionLetterSpacing = 0.05f,
                itemTitleSizePt = 9.5f,
                itemMetaSizePt = 8.7f,
                bodySizePt = 9.0f,
                bodyLineHeightPt = 12.2f,
                sectionGapPt = 9.0f,
                marginXPt = 42f,
                marginTopPt = 38f,
                marginBottomPt = 38f,
                bulletGlyph = "–",
                contactSeparator = "  |  ",
                allowPhoto = false,
                sectionOrder = listOf(
                    ResumeSectionKey.SUMMARY,
                    ResumeSectionKey.CERTIFICATIONS,
                    ResumeSectionKey.SKILLS,
                    ResumeSectionKey.EXPERIENCE,
                    ResumeSectionKey.PROJECTS,
                    ResumeSectionKey.EDUCATION,
                    ResumeSectionKey.LANGUAGES,
                    ResumeSectionKey.ADDITIONAL
                ),
                sectionHeadings = mapOf(
                    ResumeSectionKey.SUMMARY to "PROFESSIONAL SUMMARY",
                    ResumeSectionKey.CERTIFICATIONS to "CERTIFICATIONS & LICENCES",
                    ResumeSectionKey.SKILLS to "TECHNICAL SKILLS",
                    ResumeSectionKey.EXPERIENCE to "WORK EXPERIENCE",
                    ResumeSectionKey.PROJECTS to "ENGINEERING PROJECTS",
                    ResumeSectionKey.EDUCATION to "EDUCATION",
                    ResumeSectionKey.LANGUAGES to "LANGUAGES",
                    ResumeSectionKey.ADDITIONAL to "ADDITIONAL INFORMATION"
                )
            )

            // 5. Fresh Graduates
            ResumeTemplateId.FRESH_GRADUATE -> TemplateSpec(
                id = id,
                primaryHex = 0xFF1E3A5F,
                accentHex = 0xFF2B6CB0,
                bodyHex = 0xFF1F2933,
                mutedHex = 0xFF52606D,
                dividerHex = 0xFFCBD5E1,
                headerBarHeightPt = 3.5f,
                headerAccentLinePt = 0f,
                headerRulePt = 1.0f,
                headerUsesAccentRule = true,
                sectionRulePt = 0.7f,
                headerAlign = TemplateHeaderAlign.LEFT,
                headingFont = TemplateFontStyle.SANS_SERIF,
                nameSizePt = 21f,
                roleSizePt = 10.0f,
                contactSizePt = 8.6f,
                sectionHeadingSizePt = 9.7f,
                sectionLetterSpacing = 0.045f,
                itemTitleSizePt = 9.6f,
                itemMetaSizePt = 8.8f,
                bodySizePt = 9.1f,
                bodyLineHeightPt = 12.6f,
                sectionGapPt = 10f,
                marginXPt = 44f,
                marginTopPt = 40f,
                marginBottomPt = 40f,
                bulletGlyph = "•",
                contactSeparator = "  |  ",
                allowPhoto = true,
                sectionOrder = listOf(
                    ResumeSectionKey.SUMMARY,
                    ResumeSectionKey.EDUCATION,
                    ResumeSectionKey.PROJECTS,
                    ResumeSectionKey.EXPERIENCE,
                    ResumeSectionKey.SKILLS,
                    ResumeSectionKey.CERTIFICATIONS,
                    ResumeSectionKey.LANGUAGES,
                    ResumeSectionKey.ADDITIONAL
                ),
                sectionHeadings = mapOf(
                    ResumeSectionKey.SUMMARY to "CAREER SUMMARY",
                    ResumeSectionKey.EDUCATION to "EDUCATION",
                    ResumeSectionKey.PROJECTS to "ACADEMIC & KEY PROJECTS",
                    ResumeSectionKey.EXPERIENCE to "INTERNSHIPS & EXPERIENCE",
                    ResumeSectionKey.SKILLS to "SKILLS",
                    ResumeSectionKey.CERTIFICATIONS to "CERTIFICATIONS",
                    ResumeSectionKey.LANGUAGES to "LANGUAGES",
                    ResumeSectionKey.ADDITIONAL to "CO-CURRICULAR & ACTIVITIES"
                )
            )
        }
    }
}
