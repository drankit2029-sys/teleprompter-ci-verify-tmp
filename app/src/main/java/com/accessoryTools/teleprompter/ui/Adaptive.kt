package com.accessoryTools.teleprompter.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Coarse width classes (dp), mirroring the Material 3 guidance. */
enum class AdaptiveWidth {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

/**
 * Current window (not whole-device) size in dp. This follows multi-window
 * resizes, desktop window management and XR panel changes, unlike
 * `LocalConfiguration.screenWidthDp`.
 */
@Composable
fun rememberWindowWidthDp(): Dp {
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    return with(density) { size.width.toDp() }
}

@Composable
fun rememberWindowHeightDp(): Dp {
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    return with(density) { size.height.toDp() }
}

@Composable
fun rememberAdaptiveWidth(): AdaptiveWidth {
    val widthDp = rememberWindowWidthDp()
    return when {
        widthDp < 600.dp -> AdaptiveWidth.COMPACT
        widthDp < 840.dp -> AdaptiveWidth.MEDIUM
        else -> AdaptiveWidth.EXPANDED
    }
}

@Composable
fun isLandscapeScreen(): Boolean = rememberWindowWidthDp() > rememberWindowHeightDp()

/** Landscape with a very tight height budget (typically under 480 dp). */
@Composable
fun isShortLandscape(): Boolean = isLandscapeScreen() && rememberWindowHeightDp() < 480.dp

/** Phones in portrait: below the 600 dp compact width threshold. */
@Composable
fun isCompactWidthScreen(): Boolean = rememberWindowWidthDp() < 600.dp

/** Short height windows (small phones / handset landscape): tighten vertical chrome. */
@Composable
fun isCompactHeightScreen(): Boolean = rememberWindowHeightDp() < 600.dp
