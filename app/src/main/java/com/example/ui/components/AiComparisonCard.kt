package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiSuggestionItem
import com.example.ai.SuggestionDecision
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

/**
 * Reusable side-by-side Original vs AI-Improved comparison card allowing users to
 * Accept, Reject, or Edit each individual AI suggestion before applying it.
 */
@Composable
fun SideBySideSuggestionItemCard(
    item: AiSuggestionItem,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onEdit: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isEditing by remember(item.id) { mutableStateOf(false) }
    var draftText by remember(item.id, item.suggestedText) { mutableStateOf(item.suggestedText) }

    val borderColor = when (item.decision) {
        SuggestionDecision.ACCEPTED -> SuccessGreen.copy(alpha = 0.55f)
        SuggestionDecision.REJECTED -> ErrorRed.copy(alpha = 0.35f)
        SuggestionDecision.PENDING -> MaterialTheme.colorScheme.outlineVariant
    }

    val categoryBadge = when (item.category) {
        "technical_skill" -> "Technical Skill"
        "soft_skill" -> "Soft Skill"
        "summary" -> "Summary"
        "bullet" -> "Experience Bullet"
        else -> "Suggestion"
    }

    EditorialCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = borderColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = categoryBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (item.decision) {
                    SuggestionDecision.ACCEPTED -> StatusPill(
                        text = "Accepted",
                        containerColor = SuccessContainer,
                        contentColor = SuccessGreen,
                        icon = Icons.Outlined.Check
                    )
                    SuggestionDecision.REJECTED -> StatusPill(
                        text = "Rejected",
                        containerColor = ErrorContainer,
                        contentColor = ErrorRed,
                        icon = Icons.Outlined.Close
                    )
                    SuggestionDecision.PENDING -> StatusPill(text = "Review")
                }
            }

            // Side-by-side Original vs AI-Improved columns
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Original column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "ORIGINAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.originalText.ifBlank { "(New addition — none in original)" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // AI-Improved column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SuccessContainer.copy(alpha = 0.35f))
                        .border(1.dp, SuccessGreen.copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "AI-IMPROVED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SuccessGreen
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.suggestedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (item.rationale.isNotBlank()) {
                Text(
                    text = "Why: ${item.rationale}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Inline editor when user clicks Edit
            if (isEditing) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    label = { Text("Edit suggestion before accepting") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("ai_edit_input_${item.id}")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            draftText = item.suggestedText
                            isEditing = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                onEdit(item.id, draftText.trim())
                                isEditing = false
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("ai_save_edit_${item.id}")
                    ) {
                        Text("Save Edit")
                    }
                }
            } else {
                // Per-item Accept / Edit / Reject action row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onReject(item.id) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("ai_reject_${item.id}")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Reject", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            draftText = item.suggestedText
                            isEditing = true
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("ai_edit_${item.id}")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Edit", maxLines = 1)
                    }
                    Button(
                        onClick = { onAccept(item.id) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("ai_accept_${item.id}")
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Accept", maxLines = 1)
                    }
                }
            }
        }
    }
}
