package com.accessoryTools.teleprompter.presentation

/**
 * Framework-free display model used by the external-display prompter.
 *
 * The Android-facing adapter ([displayCandidates]) only translates platform
 * `Display` objects into these values; every rule about what is presentable
 * lives here so it can be exercised by JVM unit tests.
 */

/** Best-effort classification: Android does not expose a public display subtype. */
enum class DisplayKind {
    BUILT_IN,
    HDMI,
    WIFI,
    DISPLAY_PORT,
    VIRTUAL,
    UNKNOWN,
}

/** Power state reported by the platform, plus the invalid/disconnected case. */
enum class DisplayPowerState {
    ON,
    OFF,
    DOZING,
    UNKNOWN,
    INVALID,
}

enum class DisplayAvailability {
    AVAILABLE,
    UNAVAILABLE,
    REMOVED,
}

/** Pure input to [ExternalDisplayDiscovery]; no Android types are involved. */
data class DisplayCandidate(
    val id: Int,
    val name: String,
    val type: DisplayKind = DisplayKind.UNKNOWN,
    val powerState: DisplayPowerState = DisplayPowerState.ON,
    val isPresentationCapable: Boolean = false,
    val isSecure: Boolean = false,
)

/** Pure, testable view of a display as offered to the user. */
data class DisplaySnapshot(
    val id: Int,
    val name: String,
    val isExternal: Boolean,
    val availability: DisplayAvailability,
    val type: DisplayKind,
    val isPresentationCapable: Boolean,
    val isSecure: Boolean,
) {
    /** Only valid, powered-on, non-default displays can host a Presentation. */
    val isPresentable: Boolean
        get() = isExternal && availability == DisplayAvailability.AVAILABLE
}

object ExternalDisplayDiscovery {
    const val DEFAULT_DISPLAY_ID = 0

    fun snapshot(candidate: DisplayCandidate): DisplaySnapshot {
        val availability =
            when (candidate.powerState) {
                DisplayPowerState.ON -> DisplayAvailability.AVAILABLE
                DisplayPowerState.INVALID -> DisplayAvailability.REMOVED
                DisplayPowerState.OFF,
                DisplayPowerState.DOZING,
                DisplayPowerState.UNKNOWN,
                -> DisplayAvailability.UNAVAILABLE
            }
        return DisplaySnapshot(
            id = candidate.id,
            name = candidate.name.ifBlank { "Display ${candidate.id}" },
            isExternal = candidate.id != DEFAULT_DISPLAY_ID,
            availability = availability,
            type = candidate.type,
            isPresentationCapable = candidate.isPresentationCapable,
            isSecure = candidate.isSecure,
        )
    }

    /** De-duplicates by id (same display can be returned by several categories). */
    fun snapshots(candidates: List<DisplayCandidate>): List<DisplaySnapshot> =
        candidates
            .associateBy { it.id }
            .values
            .sortedBy { it.id }
            .map(::snapshot)

    fun presentable(candidates: List<DisplayCandidate>): List<DisplaySnapshot> =
        snapshots(candidates).filter { it.isPresentable }

    /**
     * Resolves the display to present on. An explicit id wins but must still be
     * currently presentable; otherwise the first available external display is
     * used. Returns null when there is nothing to present on.
     */
    fun select(
        candidates: List<DisplayCandidate>,
        displayId: Int?,
    ): DisplaySnapshot? {
        val all = snapshots(candidates)
        return if (displayId == null) {
            all.firstOrNull { it.isPresentable }
        } else {
            all.firstOrNull { it.id == displayId && it.isPresentable }
        }
    }

    /** True while [snapshot] is still the requested, presentable display. */
    fun matches(
        snapshot: DisplaySnapshot,
        displayId: Int,
    ): Boolean = snapshot.id == displayId && snapshot.isPresentable
}
