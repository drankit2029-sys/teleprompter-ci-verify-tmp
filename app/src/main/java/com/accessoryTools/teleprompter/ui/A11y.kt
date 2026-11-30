package com.accessoryTools.teleprompter.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.accessoryTools.teleprompter.data.StageBackground
import com.accessoryTools.teleprompter.data.StageTextColor
import com.accessoryTools.teleprompter.data.argb
import kotlin.math.pow
import kotlin.math.roundToInt

/** Buffer kept between the editor caret and the visible IME, in dp. */
const val CARET_IME_BUFFER_DP = 64

/**
 * Extra pixels the editor content must scroll so the caret keeps a [bufferPx]
 * clearance above the visible keyboard. Zero when the IME is hidden
 * ([bufferPx] = 0) or the caret is already above the buffer zone.
 */
fun caretClearanceScrollDelta(
    caretBottomPx: Float,
    containerBottomPx: Float,
    bufferPx: Float,
): Int {
    if (bufferPx <= 0f || !caretBottomPx.isFinite() || !containerBottomPx.isFinite()) {
        return 0
    }
    return maxOf(0, (caretBottomPx + bufferPx - containerBottomPx).roundToInt())
}

/** Shared accessibility constants and pure helpers for the v2 accessibility pass. */
object A11y {
    /** Material/WCAG minimum touch target, in dp. */
    const val MIN_TOUCH_TARGET_DP = 48

    /** Extra multiplier applied by the Settings "Large text" toggle. */
    const val LARGE_TEXT_SCALE = 1.25f

    /** Upper bound for the combined system + app font scale (keeps layouts sane). */
    const val MAX_FONT_SCALE = 2.5f

    const val WCAG_AA_NORMAL = 4.5
    const val WCAG_AA_LARGE = 3.0

    /** XR readable-at-distance ceiling, in sp. Must not be raised. */
    const val XR_FONT_CEILING_SP = 140f

    const val LOW_CONTRAST_WARNING =
        "Low contrast: choose a lighter text colour or a darker background"
}

/** Returns at least [A11y.MIN_TOUCH_TARGET_DP] so cramped icon buttons get a full hit area. */
fun a11yTouchTarget(requestedDp: Int): Int = maxOf(A11y.MIN_TOUCH_TARGET_DP, requestedDp)

/** Combined font scale for the "Large text" toggle; invalid system values fall back to 1f. */
fun a11yFontScale(
    systemFontScale: Float,
    largeText: Boolean,
): Float {
    val system = if (systemFontScale.isFinite() && systemFontScale > 0f) systemFontScale else 1f
    return (if (largeText) system * A11y.LARGE_TEXT_SCALE else system).coerceAtMost(
        A11y.MAX_FONT_SCALE,
    )
}

private fun srgbChannel(value: Double): Double =
    if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

/** WCAG 2.1 relative luminance of an ARGB colour (alpha is intentionally ignored). */
fun relativeLuminance(argb: Int): Double {
    val r = srgbChannel((argb shr 16 and 0xFF) / 255.0)
    val g = srgbChannel((argb shr 8 and 0xFF) / 255.0)
    val b = srgbChannel((argb and 0xFF) / 255.0)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/** WCAG 2.1 contrast ratio (1.0 .. 21.0). */
fun contrastRatio(
    foregroundArgb: Int,
    backgroundArgb: Int,
): Double {
    val a = relativeLuminance(foregroundArgb)
    val b = relativeLuminance(backgroundArgb)
    val light = maxOf(a, b)
    val dark = minOf(a, b)
    return (light + 0.05) / (dark + 0.05)
}

/** 4.5:1 for normal text, 3:1 for large text (>= 18pt regular or 14pt bold). */
fun meetsWcagAa(
    foregroundArgb: Int,
    backgroundArgb: Int,
    largeText: Boolean = false,
): Boolean = contrastRatio(foregroundArgb, backgroundArgb) >= if (largeText) A11y.WCAG_AA_LARGE else A11y.WCAG_AA_NORMAL

/** Null when the preset pair passes WCAG AA, otherwise a user-visible warning. */
fun presetContrastWarning(
    text: StageTextColor,
    background: StageBackground,
): String? =
    if (text == StageTextColor.CUSTOM || background == StageBackground.CUSTOM) {
        null // custom colours are warned on by the editor itself
    } else if (meetsWcagAa(text.argb, background.argb)) {
        null
    } else {
        A11y.LOW_CONTRAST_WARNING
    }

/** Builds a stable, descriptive label for icon-only controls and merged items. */
fun a11yLabel(
    label: String,
    action: String? = null,
    state: String? = null,
): String =
    buildList {
        add(label.trim())
        action?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        state?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
    }.filter { it.isNotEmpty() }.joinToString(", ")

/**
 * One-stop semantics for interactive composables: descriptive label, optional
 * state (selected/checked/paused) and optional heading/live-region role.
 *
 * Callers must still supply the actual `onClick`/`onLongClick` labels where
 * Compose exposes them; this modifier supplies the screen-reader name/state.
 */
fun Modifier.a11ySemantics(
    label: String,
    action: String? = null,
    state: String? = null,
    isHeading: Boolean = false,
    liveRegionMode: LiveRegionMode? = null,
): Modifier =
    semantics(mergeDescendants = true) {
        contentDescription = a11yLabel(label, action, state)
        if (isHeading) heading()
        state?.takeIf { it.isNotEmpty() }?.let { stateDescription = it }
        liveRegionMode?.let { liveRegion = it }
    }

/**
 * High-contrast focus ring drawn with `border`, so it never needs to clip or
 * shift its content. Zero-width when unfocused; use alongside a 48dp target.
 */
@Composable
fun Modifier.a11yFocusRing(
    interactionSource: InteractionSource,
    color: Color = Neo.Teal,
    shape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(2.dp),
    width: Dp = 3.dp,
): Modifier {
    val focused by interactionSource.collectIsFocusedAsState()
    return border(if (focused) width else 0.dp, if (focused) color else Color.Transparent, shape)
}

/** Convenience overload for callers that do not need to share the source. */
@Composable
fun Modifier.a11yFocusRing(): Modifier {
    val source = remember { MutableInteractionSource() }
    return this.a11yFocusRing(source)
}
