package com.accessoryTools.teleprompter.data

/** What the volume rocker does while the stage is on screen (v2.1 roadmap #12). */
enum class VolumeKeyMode(
    val key: String,
    val label: String,
) {
    SPEED("speed", "Speed"),
    SEEK("seek", "Seek"),
    NONE("none", "Off"),
    ;

    companion object {
        fun fromKey(key: String?): VolumeKeyMode? = entries.firstOrNull { it.key == key }
    }
}

/** What a tap on the reading stage does (controls stay reachable via their buttons). */
enum class TapZoneMode(
    val key: String,
    val label: String,
) {
    TOGGLE_CONTROLS("toggle_controls", "Show/hide controls"),
    PLAY_PAUSE("play_pause", "Play/pause"),
    SCRUB("scrub", "Scrub by tap position"),
    ;

    companion object {
        fun fromKey(key: String?): TapZoneMode? = entries.firstOrNull { it.key == key }
    }
}

/** What the primary foot-pedal / Bluetooth-remote button does. */
enum class FootPedalMode(
    val key: String,
    val label: String,
) {
    PLAY_PAUSE("play_pause", "Play/pause"),
    SEEK("seek", "Seek forward"),
    SPEED("speed", "Speed up"),
    ;

    companion object {
        fun fromKey(key: String?): FootPedalMode? = entries.firstOrNull { it.key == key }
    }
}

/** Resolved, device-agnostic input action. Kept independent of Android key codes. */
enum class InputAction {
    TOGGLE_PLAY,
    SEEK_BACK,
    SEEK_FORWARD,
    SPEED_UP,
    SPEED_DOWN,
    TOGGLE_CONTROLS,
    SCRUB,
    NONE,
}

fun resolveVolumeAction(
    mode: VolumeKeyMode,
    up: Boolean,
): InputAction =
    when (mode) {
        VolumeKeyMode.SPEED -> if (up) InputAction.SPEED_UP else InputAction.SPEED_DOWN
        VolumeKeyMode.SEEK -> if (up) InputAction.SEEK_FORWARD else InputAction.SEEK_BACK
        VolumeKeyMode.NONE -> InputAction.NONE
    }

fun resolveTapAction(mode: TapZoneMode): InputAction =
    when (mode) {
        TapZoneMode.TOGGLE_CONTROLS -> InputAction.TOGGLE_CONTROLS
        TapZoneMode.PLAY_PAUSE -> InputAction.TOGGLE_PLAY
        TapZoneMode.SCRUB -> InputAction.SCRUB
    }

fun resolveFootPedalAction(mode: FootPedalMode): InputAction =
    when (mode) {
        FootPedalMode.PLAY_PAUSE -> InputAction.TOGGLE_PLAY
        FootPedalMode.SEEK -> InputAction.SEEK_FORWARD
        FootPedalMode.SPEED -> InputAction.SPEED_UP
    }

/**
 * Current input bindings. Mirrors the singleton pattern already used by
 * PrompterSession; the app writes this from the persisted settings flow and
 * MainActivity reads it in [android.view.KeyEvent] handling.
 */
object InputMappingsState {
    @Volatile
    var volumeKeyMode: VolumeKeyMode = VolumeKeyMode.SPEED

    @Volatile
    var tapZoneMode: TapZoneMode = TapZoneMode.TOGGLE_CONTROLS

    @Volatile
    var footPedalMode: FootPedalMode = FootPedalMode.PLAY_PAUSE

    fun update(
        volumeKeyMode: VolumeKeyMode,
        tapZoneMode: TapZoneMode,
        footPedalMode: FootPedalMode,
    ) {
        this.volumeKeyMode = volumeKeyMode
        this.tapZoneMode = tapZoneMode
        this.footPedalMode = footPedalMode
    }
}
