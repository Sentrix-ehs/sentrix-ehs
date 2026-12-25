package com.example.ui.assistant

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Branded Navy-Purple + Lime-Green iCLEAN Takasago Assistant Palette
private val AssistantNavy = Color(0xFF141536)
private val AssistantPurple = Color(0xFF3E1D7A)
private val AssistantLime = Color(0xFF84CC16)
private val AssistantGreen = Color(0xFF22C55E)
private val AssistantAmber = Color(0xFFF59E0B)
private val AssistantRed = Color(0xFFEF4444)

/**
 * Permanent, non-obstructive, dismissible Interactive Animated EHS Assistant Panel.
 * Features the green-helmet iCLEAN Takasago anime safety officer mascot with lightweight
 * Compose micro-animations (breathing float, pointing nudge, status pulse) and static fallback.
 */
@Composable
fun EhsAssistantBar(
    state: EhsAssistantState,
    isDismissed: Boolean,
    onDismiss: () -> Unit,
    onExpand: () -> Unit,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = expressionAccentColor(state.expression)
    val badgeIcon = expressionIcon(state.expression)

    AnimatedContent(
        targetState = isDismissed,
        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))) },
        label = "ehs_assistant_collapse",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) { dismissed ->
        if (dismissed) {
            // Compact non-obstructive minimized pill so the assistant can always be reopened in 1 tap
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AssistantNavy,
                    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.75f)),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .clickable(onClick = onExpand)
                        .testTag("ehs_assistant_reopen_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SafeMascotPortrait(
                            drawableRes = state.expression.drawableRes,
                            contentDescription = "Open iCLEAN EHS Assistant",
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, AssistantLime, CircleShape)
                        )
                        Text(
                            text = "EHS Assistant · ${state.expression.statusBadge}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }
            }
        } else {
            ExpandedEhsAssistantCard(
                state = state,
                accentColor = accentColor,
                badgeIcon = badgeIcon,
                onDismiss = onDismiss,
                onPrimaryAction = onPrimaryAction
            )
        }
    }
}

@Composable
private fun ExpandedEhsAssistantCard(
    state: EhsAssistantState,
    accentColor: Color,
    badgeIcon: ImageVector,
    onDismiss: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    val bgBrush = remember {
        Brush.horizontalGradient(colors = listOf(AssistantNavy, AssistantPurple))
    }
    val stripBrush = remember(accentColor) {
        Brush.horizontalGradient(colors = listOf(AssistantLime, accentColor))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ehs_assistant_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
        ) {
            // Crisp top lime-green / status accent strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(stripBrush)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Green-Helmet iCLEAN Mascot Portrait
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Crisp expression accent ring
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = 2.dp,
                                color = accentColor.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(16.dp)
                            )
                    )
                    AnimatedContent(
                        targetState = state.expression,
                        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))) },
                        label = "mascot_expression_swap"
                    ) { expr ->
                        SafeMascotPortrait(
                            drawableRes = expr.drawableRes,
                            contentDescription = "iCLEAN Takasago EHS Assistant (${expr.statusBadge})",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    // Tiny expression corner indicator badge
                    Surface(
                        shape = CircleShape,
                        color = accentColor,
                        border = BorderStroke(1.5.dp, AssistantNavy),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Contextual Speech Content + Missing Docs + Direct Action
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentColor.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = state.expression.statusBadge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (accentColor == AssistantRed) Color(0xFFFCA5A5) else AssistantLime,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = state.moduleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("ehs_assistant_dismiss_button")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Minimize EHS Assistant",
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!state.detailHint.isNullOrBlank()) {
                        Text(
                            text = state.detailHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD8B4FE),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (state.missingItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.missingItems.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFECFCCB),
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!state.actionLabel.isNullOrBlank() && state.actionType != AssistantQuickActionType.NONE) {
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = onPrimaryAction,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AssistantLime,
                                contentColor = AssistantNavy
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("ehs_assistant_action_button")
                        ) {
                            Text(
                                text = state.actionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeMascotPortrait(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val safeRes = if (drawableRes != 0) drawableRes else MascotExpression.STATIC_FALLBACK_RES
    Image(
        painter = painterResource(id = safeRes),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

private fun expressionAccentColor(expression: MascotExpression): Color = when (expression) {
    MascotExpression.WELCOME -> AssistantLime
    MascotExpression.UPLOAD_REQUIRED -> AssistantLime
    MascotExpression.PENDING_UPDATE -> AssistantAmber
    MascotExpression.OVERDUE -> AssistantRed
    MascotExpression.SUCCESS -> AssistantGreen
    MascotExpression.DOCUMENT_VERIFIED -> AssistantGreen
    MascotExpression.IMPORTANT_ALERT -> AssistantRed
}

private fun expressionIcon(expression: MascotExpression): ImageVector = when (expression) {
    MascotExpression.WELCOME -> Icons.Filled.WavingHand
    MascotExpression.UPLOAD_REQUIRED -> Icons.Filled.CloudUpload
    MascotExpression.PENDING_UPDATE -> Icons.Filled.Schedule
    MascotExpression.OVERDUE -> Icons.Filled.Error
    MascotExpression.SUCCESS -> Icons.Filled.CheckCircle
    MascotExpression.DOCUMENT_VERIFIED -> Icons.Filled.Verified
    MascotExpression.IMPORTANT_ALERT -> Icons.Filled.PanTool
}
