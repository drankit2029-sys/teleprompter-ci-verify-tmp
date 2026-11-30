package com.accessoryTools.teleprompter.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Refined Neo-brutalist palette: warm paper canvas, crisp ink strokes,
 * and a single bold yellow accent (eliminating the legacy teal/magenta clash).
 */
object Neo {
    val Ink = Color(0xFF161616)
    val Paper = Color(0xFFFBF9EE)
    val White = Color(0xFFFFFDF7)
    val Yellow = Color(0xFFFFE033)
    val MutedInk = Color(0xFF5C5C55)
    val SoftSurface = Color(0xFFF0EDDC)
    val SubtleBorder = Color(0xFFD6D2BE)
    val Danger = Color(0xFFD03030)

    // Retained symbol names for source compatibility across utility/a11y call sites.
    val Teal = Ink
    val Magenta = Danger
}

private val TeleprompterColors =
    lightColorScheme(
        primary = Neo.Yellow,
        onPrimary = Neo.Ink,
        primaryContainer = Neo.Yellow,
        onPrimaryContainer = Neo.Ink,
        secondary = Neo.SoftSurface,
        onSecondary = Neo.Ink,
        secondaryContainer = Neo.Yellow,
        onSecondaryContainer = Neo.Ink,
        tertiary = Neo.Ink,
        onTertiary = Neo.White,
        tertiaryContainer = Neo.SoftSurface,
        onTertiaryContainer = Neo.Ink,
        background = Neo.Paper,
        onBackground = Neo.Ink,
        surface = Neo.White,
        onSurface = Neo.Ink,
        surfaceVariant = Neo.SoftSurface,
        onSurfaceVariant = Neo.MutedInk,
        surfaceContainer = Neo.White,
        surfaceContainerHigh = Neo.SoftSurface,
        surfaceContainerHighest = Neo.Paper,
        outline = Neo.Ink,
        outlineVariant = Neo.SubtleBorder,
        error = Neo.Danger,
        onError = Neo.White,
        errorContainer = Color(0xFFFDE8E8),
        onErrorContainer = Neo.Ink,
        scrim = Neo.Ink,
        inverseSurface = Neo.Ink,
        inverseOnSurface = Neo.White,
        inversePrimary = Neo.Yellow,
    )

private val NeoShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(18.dp),
    )

private val BaseTypography = Typography()

private val NeoTypography =
    Typography(
        displayLarge = BaseTypography.displayLarge.neo(56.sp, FontWeight.Black, 60.sp),
        displayMedium = BaseTypography.displayMedium.neo(46.sp, FontWeight.Black, 50.sp),
        displaySmall = BaseTypography.displaySmall.neo(38.sp, FontWeight.Black, 42.sp),
        headlineLarge = BaseTypography.headlineLarge.neo(32.sp, FontWeight.ExtraBold, 38.sp),
        headlineMedium = BaseTypography.headlineMedium.neo(26.sp, FontWeight.ExtraBold, 32.sp),
        headlineSmall = BaseTypography.headlineSmall.neo(22.sp, FontWeight.ExtraBold, 28.sp),
        titleLarge = BaseTypography.titleLarge.neo(20.sp, FontWeight.ExtraBold, 26.sp),
        titleMedium = BaseTypography.titleMedium.neo(16.sp, FontWeight.Bold, 22.sp),
        titleSmall = BaseTypography.titleSmall.neo(14.sp, FontWeight.Bold, 19.sp),
        bodyLarge = BaseTypography.bodyLarge.neo(16.sp, FontWeight.Normal, 22.sp),
        bodyMedium = BaseTypography.bodyMedium.neo(14.sp, FontWeight.Normal, 20.sp),
        bodySmall = BaseTypography.bodySmall.neo(12.sp, FontWeight.Normal, 17.sp),
        labelLarge = BaseTypography.labelLarge.neo(13.sp, FontWeight.Bold, 17.sp, 0.2.sp),
        labelMedium = BaseTypography.labelMedium.neo(12.sp, FontWeight.SemiBold, 16.sp, 0.2.sp),
        labelSmall = BaseTypography.labelSmall.neo(11.sp, FontWeight.SemiBold, 14.sp, 0.3.sp),
    )

private fun TextStyle.neo(
    size: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight,
    line: androidx.compose.ui.unit.TextUnit,
    letterSpacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
): TextStyle =
    copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = size,
        fontWeight = weight,
        lineHeight = line,
        letterSpacing = letterSpacing,
    )

/**
 * [largeText] applies the Settings toggle as an extra font-scale multiplier.
 * All text declared in `sp` (including Material typography and the prompter)
 * reflows through `LocalDensity.fontScale`; the system setting is preserved.
 */
@Composable
fun TeleprompterTheme(
    largeText: Boolean = false,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scaledDensity =
        remember(density.density, density.fontScale, largeText) {
            Density(density.density, a11yFontScale(density.fontScale, largeText))
        }
    MaterialTheme(
        colorScheme = TeleprompterColors,
        typography = NeoTypography,
        shapes = NeoShapes,
    ) {
        CompositionLocalProvider(LocalDensity provides scaledDensity, content = content)
    }
}

/**
 * Refined Neo-brutalist card: rounded corners, crisp 2dp ink border, and a
 * clean offset shadow that matches the card's corner radius.
 */
@Composable
fun NeoPanel(
    modifier: Modifier = Modifier,
    color: Color = Neo.White,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 3.dp,
    contentPadding: Dp = 14.dp,
    cornerRadius: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(modifier = modifier.padding(end = shadowOffset, bottom = shadowOffset)) {
        if (shadowOffset > 0.dp) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .offset(x = shadowOffset, y = shadowOffset)
                        .clip(shape)
                        .background(Neo.Ink),
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(color)
                    .border(borderWidth, Neo.Ink, shape)
                    .padding(contentPadding),
            content = content,
        )
    }
}

// ---------------------------------------------------------------------------
// Shared Neo chrome. Every dialog, sheet, menu and button uses these tokens so
// the rounded corners + offset ink shadow stay identical across screens.
// Radii mirror `NeoShapes` above (6/8/12/14/18dp); no new colours are added.
// ---------------------------------------------------------------------------

val NeoCornerSmall: Dp = 6.dp
val NeoCornerMedium: Dp = 8.dp
val NeoCornerLarge: Dp = 12.dp
val NeoCornerExtraLarge: Dp = 14.dp
val NeoCornerDialog: Dp = 18.dp

val NeoDialogShape: Shape = RoundedCornerShape(NeoCornerDialog)
val NeoPanelShape: Shape = RoundedCornerShape(NeoCornerLarge)
val NeoButtonShape: Shape = RoundedCornerShape(NeoCornerMedium)
val NeoMenuShape: Shape = RoundedCornerShape(NeoCornerLarge)
val NeoMenuItemShape: Shape = RoundedCornerShape(NeoCornerSmall)

/** Neo palette shown in the stage colour-picker swatches. The legacy teal and
 * magenta swatches map to `Neo.Teal` (= Ink) and `Neo.Magenta` (= Danger); both
 * aliases are kept for source compatibility, so the list holds only distinct
 * colours. */
val NeoSwatchColors: List<Color> =
    listOf(
        Neo.Ink,
        Neo.MutedInk,
        Neo.Danger,
        Neo.Yellow,
        Neo.SoftSurface,
        Neo.SubtleBorder,
        Neo.Paper,
        Neo.White,
    )

/**
 * Draws the flat, offset ink shadow used by Neo panels. The caller reserves the
 * space (normally via [neoFrame], or `padding(end, bottom)` for M3-popup roots).
 */
fun Modifier.neoShadow(
    cornerRadius: Dp = NeoCornerLarge,
    offset: Dp = 3.dp,
    color: Color = Neo.Ink,
): Modifier =
    drawBehind {
        val shift = offset.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(shift, shift),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
        )
    }

/**
 * Rounded Neo outline: reserves room for the offset ink shadow, paints the
 * shadow, draws the content, then strokes the ink border on top. Using
 * `drawWithContent` keeps the border visible even when the host (an M3 dialog
 * Surface or Button) paints its own rounded background.
 */
fun Modifier.neoFrame(
    cornerRadius: Dp = NeoCornerLarge,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 3.dp,
    borderColor: Color = Neo.Ink,
    shadowColor: Color = Neo.Ink,
): Modifier =
    this
        .padding(end = shadowOffset, bottom = shadowOffset)
        .drawWithContent {
            val radius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            val shift = shadowOffset.toPx()
            if (shift > 0f) {
                drawRoundRect(
                    color = shadowColor,
                    topLeft = Offset(shift, shift),
                    size = Size(size.width, size.height),
                    cornerRadius = radius,
                )
            }
            drawContent()
            if (borderWidth > 0.dp) {
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = radius,
                    style = Stroke(width = borderWidth.toPx()),
                )
            }
        }

/** Rounded, subtly outlined M3 menu row; keeps the stock ripple and 48dp bounds. */
fun Modifier.neoMenuItem(): Modifier =
    this
        .clip(NeoMenuItemShape)
        .drawWithContent {
            drawContent()
            val inset = 0.5.dp.toPx()
            drawRoundRect(
                color = Neo.SubtleBorder,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(NeoCornerSmall.toPx(), NeoCornerSmall.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

/** Raised button tone. Primary is the signature yellow; Danger is the red destructive action. */
enum class NeoButtonTone {
    Primary,
    Danger,
    Neutral,
}

@Composable
fun NeoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: NeoButtonTone = NeoButtonTone.Primary,
    cornerRadius: Dp = NeoCornerMedium,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val container =
        when (tone) {
            NeoButtonTone.Primary -> Neo.Yellow
            NeoButtonTone.Danger -> Neo.Danger
            NeoButtonTone.Neutral -> Neo.SoftSurface
        }
    val foreground =
        when (tone) {
            NeoButtonTone.Danger -> Neo.White
            else -> Neo.Ink
        }
    Button(
        onClick = onClick,
        modifier =
            modifier.neoFrame(
                cornerRadius = cornerRadius,
                borderWidth = 2.dp,
                shadowOffset = 2.dp,
                borderColor = if (enabled) Neo.Ink else Neo.SubtleBorder,
                shadowColor = if (enabled) Neo.Ink else Color.Transparent,
            ),
        enabled = enabled,
        shape = RoundedCornerShape(cornerRadius),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = foreground,
                disabledContainerColor = Neo.SoftSurface,
                disabledContentColor = Neo.MutedInk,
            ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun NeoOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = NeoCornerMedium,
    borderColor: Color = Neo.Ink,
    borderWidth: Dp = 2.dp,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier =
            modifier.neoFrame(
                cornerRadius = cornerRadius,
                borderWidth = 0.dp, // M3 draws the border; neoFrame only adds the shadow.
                shadowOffset = 2.dp,
                shadowColor = if (enabled) Neo.Ink else Color.Transparent,
            ),
        enabled = enabled,
        shape = RoundedCornerShape(cornerRadius),
        colors =
            ButtonDefaults.outlinedButtonColors(
                containerColor = Neo.White,
                contentColor = Neo.Ink,
                disabledContainerColor = Neo.SoftSurface,
                disabledContentColor = Neo.MutedInk,
            ),
        border =
            BorderStroke(
                borderWidth,
                if (enabled) borderColor else Neo.SubtleBorder,
            ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun NeoTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = NeoCornerMedium,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier =
            modifier.border(
                1.5.dp,
                if (enabled) Neo.SubtleBorder else Color.Transparent,
                RoundedCornerShape(cornerRadius),
            ),
        enabled = enabled,
        shape = RoundedCornerShape(cornerRadius),
        colors =
            ButtonDefaults.textButtonColors(
                contentColor = Neo.Ink,
                disabledContentColor = Neo.MutedInk,
            ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}
