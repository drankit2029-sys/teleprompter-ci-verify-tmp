package com.accessoryTools.teleprompter.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** One row in the compact vertical overflow menu. Icons are decorative; the label is the accessible name. */
data class SheetAction(
    val label: String,
    val icon: ImageVector?,
    val onClick: () -> Unit,
    val description: String? = null,
    /** Draws the original menu's separator above this row. */
    val dividerBefore: Boolean = false,
)

private val CompactMenuMaxHeight = 320.dp
private val CompactRowHeight = 40.dp
private val CompactRowFontSize = 12.sp

/**
 * The original vertical overflow list, kept small enough for a 360dp phone:
 * dense 40dp rows, 12sp labels and a 320dp-capped, scrollable menu. Material 3's
 * [DropdownMenuItem] still owns each row (D-pad/keyboard focus, ripple, role and
 * TalkBack name), and [TrackDialogOpen] stands the Activity's stage shortcuts
 * down while the menu is open.
 */
@Composable
fun ActionDropdownMenu(
    expanded: Boolean,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackDialogOpen(expanded)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier.heightIn(max = CompactMenuMaxHeight),
        scrollState = rememberScrollState(),
        shape = NeoMenuShape,
        containerColor = Neo.White,
        tonalElevation = 0.dp,
        // A drawBehind shadow would paint over the popup; use the M3 elevation shadow.
        shadowElevation = 6.dp,
        border = BorderStroke(2.dp, Neo.Ink),
    ) {
        actions.forEach { action ->
            if (action.dividerBefore) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp), color = Neo.SubtleBorder)
            }
            val leadingIcon: (@Composable () -> Unit)? =
                action.icon?.let { icon ->
                    { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                }
            DropdownMenuItem(
                text = {
                    Text(
                        text = action.label,
                        fontSize = CompactRowFontSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = action.onClick,
                leadingIcon = leadingIcon,
                modifier =
                    Modifier
                        .compactMenuRow(CompactRowHeight)
                        .neoMenuItem()
                        .semantics {
                            contentDescription = action.description ?: a11yLabel(action.label, "action")
                        },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * Fit a stock M3 menu row (which forces a 48dp minimum height) into a shorter
 * slot. The inner clickable node keeps its full 48dp logical bounds, so dense
 * rows do not sacrifice the larger D-pad/TalkBack touch area.
 */
private fun Modifier.compactMenuRow(height: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val slotHeight = minOf(placeable.height, height.toPx().roundToInt())
        layout(placeable.width, slotHeight) {
            placeable.placeRelative(0, (slotHeight - placeable.height) / 2)
        }
    }
