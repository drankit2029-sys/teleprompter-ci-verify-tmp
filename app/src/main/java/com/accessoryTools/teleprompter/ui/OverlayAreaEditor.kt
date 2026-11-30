package com.accessoryTools.teleprompter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.accessoryTools.teleprompter.data.OverlayArea
import com.accessoryTools.teleprompter.prompter.PrompterSession
import kotlin.math.abs

private enum class AreaDragMode {
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

private val AreaShape = RoundedCornerShape(14.dp)
private val AreaChipShape = RoundedCornerShape(10.dp)

/**
 * The Stage's view of the overlay area. Its visuals deliberately mirror
 * `PrompterOverlayView.drawAdjustmentOverlay` (the handles shown when **Area**
 * is pressed on the floating bar): dimmed surroundings, a rounded ink-shadowed
 * area with a yellow border, and rounded yellow corner handles with ink strokes.
 */
@Composable
fun OverlayAreaEditor(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "OVERLAY AREA",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text =
                "Choose where the script floats. Drag the box to move it; drag a corner to resize. " +
                    "Changes apply live to a running overlay.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val interactionSource = remember { MutableInteractionSource() }
        val applyDrag: (AreaDragMode, Float, Float) -> Unit = { mode, dx, dy ->
            PrompterSession.updateOverlayArea(PrompterSession.overlayArea.applyDrag(mode, dx, dy))
            PrompterSession.persistOverlayArea()
        }
        Box(modifier = Modifier.fillMaxWidth().padding(end = 3.dp, bottom = 3.dp)) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .offset(x = 3.dp, y = 3.dp)
                        .clip(AreaShape)
                        .background(Neo.Ink),
            )
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(AreaShape)
                        .background(Neo.Paper)
                        .border(2.dp, Neo.Ink, AreaShape)
                        .focusable(interactionSource = interactionSource)
                        .a11yFocusRing(interactionSource)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val bounds = Size(size.width.toFloat(), size.height.toFloat())
                                val rect = PrompterSession.overlayArea.toPreviewRect(bounds)
                                val threshold = 24.dp.toPx()
                                val mode = hitMode(down.position, rect, threshold)
                                if (mode == null) {
                                    // Outside the interactive area: let the panel
                                    // scroll, as if this control were not here.
                                    return@awaitEachGesture
                                }
                                if (
                                    mode == AreaDragMode.MOVE &&
                                    rect.width >= bounds.width * 0.85f &&
                                    rect.height >= bounds.height * 0.85f
                                ) {
                                    // Near-full overlay area: dragging it barely moves anything, and
                                    // swallowing every touch here would make the whole panel
                                    // unscrollable on compact screens. Let taps/drags scroll instead.
                                    return@awaitEachGesture
                                }
                                var dragMode = mode
                                var previousPosition = down.position
                                down.consume()
                                drag(down.id) { change ->
                                    val delta = change.position - previousPosition
                                    previousPosition = change.position
                                    if (abs(delta.x) > 0.5f || abs(delta.y) > 0.5f) {
                                        val dx = delta.x / bounds.width.coerceAtLeast(1f)
                                        val dy = delta.y / bounds.height.coerceAtLeast(1f)
                                        PrompterSession.updateOverlayArea(
                                            PrompterSession.overlayArea.applyDrag(dragMode, dx, dy),
                                        )
                                    }
                                    change.consume()
                                }
                                PrompterSession.persistOverlayArea()
                            }
                        }.semantics {
                            contentDescription =
                                "Overlay area preview. Drag inside to move the script area; " +
                                    "drag a corner to resize it."
                            customActions =
                                listOf(
                                    CustomAccessibilityAction("Move area left") {
                                        applyDrag(AreaDragMode.MOVE, -0.05f, 0f)
                                        true
                                    },
                                    CustomAccessibilityAction("Move area right") {
                                        applyDrag(AreaDragMode.MOVE, 0.05f, 0f)
                                        true
                                    },
                                    CustomAccessibilityAction("Move area up") {
                                        applyDrag(AreaDragMode.MOVE, 0f, -0.05f)
                                        true
                                    },
                                    CustomAccessibilityAction("Move area down") {
                                        applyDrag(AreaDragMode.MOVE, 0f, 0.05f)
                                        true
                                    },
                                    CustomAccessibilityAction("Enlarge area") {
                                        applyDrag(AreaDragMode.BOTTOM_RIGHT, 0.05f, 0.05f)
                                        true
                                    },
                                    CustomAccessibilityAction("Shrink area") {
                                        applyDrag(AreaDragMode.TOP_LEFT, 0.05f, 0.05f)
                                        true
                                    },
                                )
                        },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawAreaPreview(
                        area = PrompterSession.overlayArea,
                        size = size,
                        handleRadius = 12.dp.toPx(),
                    )
                }
            }
        }
        NeoAreaHint("Drag inside to move · corners to resize")
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .semantics { isTraversalGroup = true },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoAreaChip("Full", PrompterSession.overlayArea == OverlayArea.FULL) {
                PrompterSession.updateOverlayArea(OverlayArea.FULL)
                PrompterSession.persistOverlayArea()
            }
            NeoAreaChip("Top", PrompterSession.overlayArea == OverlayArea.TOP_HALF) {
                PrompterSession.updateOverlayArea(OverlayArea.TOP_HALF)
                PrompterSession.persistOverlayArea()
            }
            NeoAreaChip("Bottom", PrompterSession.overlayArea == OverlayArea.BOTTOM_HALF) {
                PrompterSession.updateOverlayArea(OverlayArea.BOTTOM_HALF)
                PrompterSession.persistOverlayArea()
            }
            NeoAreaChip("Center", PrompterSession.overlayArea == OverlayArea.CENTER) {
                PrompterSession.updateOverlayArea(OverlayArea.CENTER)
                PrompterSession.persistOverlayArea()
            }
            NeoAreaChip("Reset", selected = false) {
                PrompterSession.updateOverlayArea(OverlayArea.FULL)
                PrompterSession.persistOverlayArea()
            }
        }
    }
}

@Composable
private fun NeoAreaHint(text: String) {
    Box(modifier = Modifier.padding(end = 3.dp, bottom = 3.dp)) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = 3.dp, y = 3.dp)
                    .clip(AreaChipShape)
                    .background(Neo.Ink),
        )
        Box(
            modifier =
                Modifier
                    .clip(AreaChipShape)
                    .background(Neo.Yellow)
                    .border(1.5.dp, Neo.Ink, AreaChipShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Neo.Ink,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun NeoAreaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(modifier = Modifier.padding(end = 3.dp, bottom = 3.dp)) {
        if (selected) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .offset(x = 3.dp, y = 3.dp)
                        .clip(AreaChipShape)
                        .background(Neo.Ink),
            )
        }
        Box(
            modifier =
                Modifier
                    .heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp)
                    .clip(AreaChipShape)
                    .background(if (selected) Neo.Yellow else Neo.White)
                    .border(1.5.dp, Neo.Ink, AreaChipShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Neo.Ink,
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "$label overlay area preset" },
            )
        }
    }
}

private fun OverlayArea.toPreviewRect(bounds: Size) =
    androidx.compose.ui.geometry.Rect(
        left = left * bounds.width,
        top = top * bounds.height,
        right = right * bounds.width,
        bottom = bottom * bounds.height,
    )

private fun hitMode(
    position: Offset,
    rect: androidx.compose.ui.geometry.Rect,
    threshold: Float,
): AreaDragMode? {
    val corners =
        listOf(
            AreaDragMode.TOP_LEFT to Offset(rect.left, rect.top),
            AreaDragMode.TOP_RIGHT to Offset(rect.right, rect.top),
            AreaDragMode.BOTTOM_LEFT to Offset(rect.left, rect.bottom),
            AreaDragMode.BOTTOM_RIGHT to Offset(rect.right, rect.bottom),
        )
    return corners
        .map { (mode, point) -> mode to abs(position.x - point.x) + abs(position.y - point.y) }
        .filter { (_, distance) -> distance <= threshold * 2f }
        .minByOrNull { (_, distance) -> distance }
        ?.first
        ?: if (rect.contains(position)) AreaDragMode.MOVE else null
}

private fun OverlayArea.applyDrag(
    mode: AreaDragMode,
    dx: Float,
    dy: Float,
): OverlayArea {
    val minSize = OverlayArea.MIN_SIZE
    return when (mode) {
        AreaDragMode.MOVE -> {
            val width = right - left
            val height = bottom - top
            val newLeft = (left + dx).coerceIn(0f, 1f - width)
            val newTop = (top + dy).coerceIn(0f, 1f - height)
            OverlayArea(newLeft, newTop, newLeft + width, newTop + height)
        }

        AreaDragMode.TOP_LEFT -> {
            OverlayArea(
                left = (left + dx).coerceIn(0f, right - minSize),
                top = (top + dy).coerceIn(0f, bottom - minSize),
                right = right,
                bottom = bottom,
            )
        }

        AreaDragMode.TOP_RIGHT -> {
            OverlayArea(
                left = left,
                top = (top + dy).coerceIn(0f, bottom - minSize),
                right = (right + dx).coerceIn(left + minSize, 1f),
                bottom = bottom,
            )
        }

        AreaDragMode.BOTTOM_LEFT -> {
            OverlayArea(
                left = (left + dx).coerceIn(0f, right - minSize),
                top = top,
                right = right,
                bottom = (bottom + dy).coerceIn(top + minSize, 1f),
            )
        }

        AreaDragMode.BOTTOM_RIGHT -> {
            OverlayArea(
                left = left,
                top = top,
                right = (right + dx).coerceIn(left + minSize, 1f),
                bottom = (bottom + dy).coerceIn(top + minSize, 1f),
            )
        }
    }
}

/** Same visual language as the overlay's live area-adjustment handles. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAreaPreview(
    area: OverlayArea,
    size: Size,
    handleRadius: Float,
) {
    drawRect(color = Neo.Paper)
    val grid = Neo.SubtleBorder
    val step = size.width / 7f
    var x = step
    while (x < size.width) {
        drawLine(grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }

    val rect = area.toPreviewRect(size)
    val dim = Neo.Ink.copy(alpha = 0.42f)
    drawRect(dim, topLeft = Offset(0f, 0f), size = Size(size.width, rect.top))
    drawRect(dim, topLeft = Offset(0f, rect.bottom), size = Size(size.width, size.height - rect.bottom))
    drawRect(dim, topLeft = Offset(0f, rect.top), size = Size(rect.left, rect.height))
    drawRect(dim, topLeft = Offset(rect.right, rect.top), size = Size(size.width - rect.right, rect.height))

    val radius = 14.dp.toPx()
    val corner = CornerRadius(radius)
    // Offset ink shadow, then the rounded selected area.
    drawRoundRect(
        color = Neo.Ink,
        topLeft = Offset(rect.left + 3.dp.toPx(), rect.top + 3.dp.toPx()),
        size = Size(rect.width, rect.height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = Neo.Yellow.copy(alpha = 0.18f),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = Neo.Ink,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = corner,
        style = Stroke(width = 2.dp.toPx()),
    )
    val inset = 3.dp.toPx()
    drawRoundRect(
        color = Neo.Yellow,
        topLeft = Offset(rect.left + inset, rect.top + inset),
        size = Size(rect.width - inset * 2f, rect.height - inset * 2f),
        cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f)),
        style = Stroke(width = 2.dp.toPx()),
    )

    // Reading hint lines inside the selected region.
    val lineLeft = rect.left + rect.width * 0.1f
    val lineRight = rect.right - rect.width * 0.1f
    repeat(5) { index ->
        val lineY = rect.top + rect.height * (0.22f + index * 0.14f)
        if (lineY < rect.bottom - 8f) {
            drawLine(
                color = Neo.Ink.copy(alpha = 0.45f),
                start = Offset(lineLeft, lineY),
                end = Offset(lineRight - rect.width * (index % 2) * 0.16f, lineY),
                strokeWidth = 3.dp.toPx(),
            )
        }
    }

    // Rounded yellow handles with an ink stroke — exactly the overlay's grips.
    listOf(
        Offset(rect.left, rect.top),
        Offset(rect.right, rect.top),
        Offset(rect.left, rect.bottom),
        Offset(rect.right, rect.bottom),
    ).forEach { cornerPoint ->
        val topLeft = Offset(cornerPoint.x - handleRadius, cornerPoint.y - handleRadius)
        val handleSize = Size(handleRadius * 2f, handleRadius * 2f)
        val handleCorner = CornerRadius(7.dp.toPx())
        drawRoundRect(
            color = Neo.Yellow,
            topLeft = topLeft,
            size = handleSize,
            cornerRadius = handleCorner,
        )
        drawRoundRect(
            color = Neo.Ink,
            topLeft = topLeft,
            size = handleSize,
            cornerRadius = handleCorner,
            style = Stroke(width = 2.5.dp.toPx()),
        )
    }
}
