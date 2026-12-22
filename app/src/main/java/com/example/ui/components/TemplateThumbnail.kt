package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ResumeTemplateId
import com.example.domain.ResumeSectionKey
import com.example.domain.TemplateHeaderAlign
import com.example.domain.TemplateSpec

/**
 * Clean architectural A4 thumbnail derived directly from TemplateSpec
 * so the gallery accurately previews each Singapore industry template.
 */
@Composable
fun TemplateThumbnail(
    templateId: ResumeTemplateId,
    modifier: Modifier = Modifier
) {
    val spec = remember(templateId) { TemplateSpec.forTemplate(templateId) }
    val primary = Color(spec.primaryHex)
    val accent = Color(spec.accentHex)
    val muted = Color(spec.mutedHex).copy(alpha = 0.5f)
    val body = Color(spec.bodyHex).copy(alpha = 0.24f)
    val rule = spec.dividerHex?.let { Color(it) } ?: Color.Transparent
    val isCentered = spec.headerAlign == TemplateHeaderAlign.CENTER

    Box(
        modifier = modifier
            .aspectRatio(210f / 297f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFD5DDE6), RoundedCornerShape(8.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (spec.headerBarHeightPt > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spec.headerBarHeightPt.coerceAtLeast(3f).dp)
                        .background(primary)
                )
                if (spec.headerAccentLinePt > 0f) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 9.dp)
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(accent)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isCentered) 48.dp else 54.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(primary)
                )
                Spacer(Modifier.height(2.5.dp))
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(2.2.dp)
                        .background(muted)
                )
                Spacer(Modifier.height(2.5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (isCentered) 0.82f else 0.94f)
                        .height(1.8.dp)
                        .background(muted.copy(alpha = 0.45f))
                )
                Spacer(Modifier.height(4.dp))
                if (spec.headerRulePt > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(if (spec.headerUsesAccentRule) accent else rule)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.5.dp)
            ) {
                spec.sectionOrder.take(4).forEach { section ->
                    val lines = when (section) {
                        ResumeSectionKey.EXPERIENCE, ResumeSectionKey.PROJECTS -> 3
                        ResumeSectionKey.SUMMARY -> 2
                        ResumeSectionKey.SKILLS, ResumeSectionKey.CERTIFICATIONS -> 2
                        else -> 2
                    }
                    MiniSection(
                        headingWidth = when (section) {
                            ResumeSectionKey.CERTIFICATIONS -> 40.dp
                            ResumeSectionKey.SUMMARY -> 30.dp
                            else -> 34.dp
                        },
                        headingColor = primary,
                        ruleColor = rule,
                        lines = lines,
                        bodyColor = body
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniSection(
    headingWidth: androidx.compose.ui.unit.Dp,
    headingColor: Color,
    ruleColor: Color,
    lines: Int,
    bodyColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(headingWidth)
                .height(2.8.dp)
                .background(headingColor.copy(alpha = 0.9f))
        )
        if (ruleColor != Color.Transparent) {
            Spacer(Modifier.height(1.5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.7.dp)
                    .background(ruleColor)
            )
        }
        Spacer(Modifier.height(2.dp))
        repeat(lines) { idx ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (idx == lines - 1) 0.68f else 0.96f)
                        .height(2.0.dp)
                        .background(bodyColor)
                )
            }
            Spacer(Modifier.height(1.8.dp))
        }
    }
}
