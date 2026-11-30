package com.accessoryTools.teleprompter.data

/**
 * Named display presets (v2.1 roadmap #10). A preset is a complete, repeatable
 * "look": colours, type, focus position and readability aids. Presets are an
 * editable starting point — changing any individual look setting afterwards is
 * a per-script override, exactly like the existing colour/font controls.
 */
enum class DisplayPreset(
    val key: String,
    val label: String,
) {
    STUDIO("studio", "Studio"),
    OUTDOOR("outdoor", "Outdoor"),
    BEAM_SPLITTER("beam_splitter", "Beam splitter"),
    PRESENTATION("presentation", "Presentation"),
    ;

    companion object {
        fun fromKey(key: String?): DisplayPreset? = entries.firstOrNull { it.key == key }
    }
}

/** The concrete values a preset applies. Pure data so it is JVM-testable. */
data class DisplayPresetLook(
    val textColor: StageTextColor,
    val background: StageBackground,
    val font: StageFont,
    val fontSizeSp: Float,
    val focusFraction: Float,
    val edgeAlpha: Float,
    val lineSpacing: Float,
    val mirrorHorizontal: Boolean,
    val textOutline: Boolean,
    val readingScrim: Boolean,
    val letterSpacingEm: Float,
)

fun DisplayPreset.look(): DisplayPresetLook =
    when (this) {
        DisplayPreset.STUDIO ->
            DisplayPresetLook(
                textColor = StageTextColor.WARM_WHITE,
                background = StageBackground.BLACK,
                font = StageFont.SANS,
                fontSizeSp = 46f,
                focusFraction = 0.3f,
                edgeAlpha = 0.28f,
                lineSpacing = 1.34f,
                mirrorHorizontal = false,
                textOutline = false,
                readingScrim = true,
                letterSpacingEm = 0f,
            )

        DisplayPreset.OUTDOOR ->
            DisplayPresetLook(
                textColor = StageTextColor.WHITE,
                background = StageBackground.BLACK,
                font = StageFont.SANS_MEDIUM,
                fontSizeSp = 54f,
                focusFraction = 0.32f,
                edgeAlpha = 0.18f,
                lineSpacing = 1.3f,
                mirrorHorizontal = false,
                // Bright ambient light and complex backgrounds need the outline.
                textOutline = true,
                readingScrim = true,
                letterSpacingEm = 0.01f,
            )

        DisplayPreset.BEAM_SPLITTER ->
            DisplayPresetLook(
                textColor = StageTextColor.WARM_WHITE,
                background = StageBackground.BLACK,
                font = StageFont.SANS_MEDIUM,
                fontSizeSp = 44f,
                focusFraction = 0.35f,
                edgeAlpha = 0.3f,
                lineSpacing = 1.4f,
                // A beam splitter reflects the panel, so the text is mirrored.
                mirrorHorizontal = true,
                textOutline = false,
                readingScrim = true,
                letterSpacingEm = 0f,
            )

        DisplayPreset.PRESENTATION ->
            DisplayPresetLook(
                textColor = StageTextColor.INK,
                background = StageBackground.PAPER,
                font = StageFont.SERIF,
                fontSizeSp = 40f,
                focusFraction = 0.3f,
                edgeAlpha = 0.28f,
                lineSpacing = 1.4f,
                mirrorHorizontal = false,
                textOutline = false,
                readingScrim = false,
                letterSpacingEm = 0.01f,
            )
    }

/** Applies a preset to a stage, recording which preset was the starting point. */
fun StageSettings.applyDisplayPreset(preset: DisplayPreset): StageSettings {
    val look = preset.look()
    return copy(
        displayPreset = preset,
        textColor = look.textColor,
        background = look.background,
        font = look.font,
        fontSizeSp = look.fontSizeSp,
        focusFraction = look.focusFraction,
        edgeAlpha = look.edgeAlpha,
        lineSpacing = look.lineSpacing,
        mirrorHorizontal = look.mirrorHorizontal,
        textOutline = look.textOutline,
        readingScrim = look.readingScrim,
        letterSpacingEm = look.letterSpacingEm,
    ).sanitized()
}
