package com.accessoryTools.teleprompter.presentation

import android.hardware.display.DisplayManager
import android.view.Display

/** Android-facing translation layer; the decision logic stays in the pure model. */

/** All connected displays plus presentation-category displays (Wi-Fi Display, HDMI, DisplayPort). */
fun DisplayManager.displayCandidates(): List<DisplayCandidate> {
    val connected = displays.toList()
    val presentation =
        runCatching { getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).toList() }
            .getOrDefault(emptyList())
    return (connected + presentation)
        .associateBy { it.displayId }
        .values
        .map { it.toCandidate() }
}

fun DisplayManager.presentationDisplayCandidates(): List<DisplayCandidate> =
    displayCandidates().filter { it.isPresentationCapable || it.type != DisplayKind.BUILT_IN }

private fun Display.toCandidate(): DisplayCandidate =
    DisplayCandidate(
        id = displayId,
        name = name,
        type = inferredType(),
        powerState = powerState(),
        isPresentationCapable = flags and Display.FLAG_PRESENTATION != 0,
        isSecure = flags and Display.FLAG_SECURE != 0,
    )

/**
 * The platform does not expose a public `Display.type`, so this is a label
 * heuristic only. It never affects [DisplaySnapshot.isPresentable].
 */
private fun Display.inferredType(): DisplayKind {
    val label = name.lowercase()
    return when {
        "hdmi" in label -> DisplayKind.HDMI
        "displayport" in label || "dp-" in label -> DisplayKind.DISPLAY_PORT
        "wifi" in label || "wireless" in label || "miracast" in label || "cast" in label -> DisplayKind.WIFI
        "virtual" in label || "overlay" in label -> DisplayKind.VIRTUAL
        displayId == Display.DEFAULT_DISPLAY -> DisplayKind.BUILT_IN
        else -> DisplayKind.UNKNOWN
    }
}

private fun Display.powerState(): DisplayPowerState {
    if (!isValid) return DisplayPowerState.INVALID
    return when (state) {
        Display.STATE_ON -> DisplayPowerState.ON
        Display.STATE_OFF -> DisplayPowerState.OFF
        Display.STATE_DOZE,
        Display.STATE_DOZE_SUSPEND,
        -> DisplayPowerState.DOZING
        else -> DisplayPowerState.UNKNOWN
    }
}
