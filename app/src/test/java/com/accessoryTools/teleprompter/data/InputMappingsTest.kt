package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class InputMappingsTest {
    @Test
    fun volumeRockerModesResolveToActions() {
        assertEquals(InputAction.SPEED_UP, resolveVolumeAction(VolumeKeyMode.SPEED, true))
        assertEquals(InputAction.SPEED_DOWN, resolveVolumeAction(VolumeKeyMode.SPEED, false))
        assertEquals(InputAction.SEEK_FORWARD, resolveVolumeAction(VolumeKeyMode.SEEK, true))
        assertEquals(InputAction.SEEK_BACK, resolveVolumeAction(VolumeKeyMode.SEEK, false))
        assertEquals(InputAction.NONE, resolveVolumeAction(VolumeKeyMode.NONE, true))
        assertEquals(InputAction.NONE, resolveVolumeAction(VolumeKeyMode.NONE, false))
    }

    @Test
    fun tapAndFootPedalModesResolveToActions() {
        assertEquals(InputAction.TOGGLE_CONTROLS, resolveTapAction(TapZoneMode.TOGGLE_CONTROLS))
        assertEquals(InputAction.TOGGLE_PLAY, resolveTapAction(TapZoneMode.PLAY_PAUSE))
        assertEquals(InputAction.SCRUB, resolveTapAction(TapZoneMode.SCRUB))
        assertEquals(InputAction.TOGGLE_PLAY, resolveFootPedalAction(FootPedalMode.PLAY_PAUSE))
        assertEquals(InputAction.SEEK_FORWARD, resolveFootPedalAction(FootPedalMode.SEEK))
        assertEquals(InputAction.SPEED_UP, resolveFootPedalAction(FootPedalMode.SPEED))
    }

    @Test
    fun allModeKeysRoundTripAndUnknownKeysFallBack() {
        VolumeKeyMode.entries.forEach { assertEquals(it, VolumeKeyMode.fromKey(it.key)) }
        TapZoneMode.entries.forEach { assertEquals(it, TapZoneMode.fromKey(it.key)) }
        FootPedalMode.entries.forEach { assertEquals(it, FootPedalMode.fromKey(it.key)) }
        assertEquals(null, VolumeKeyMode.fromKey("unknown"))
        assertEquals(null, TapZoneMode.fromKey(null))
        assertEquals(null, FootPedalMode.fromKey(""))
    }

    @Test
    fun stateHoldsTheLastWrittenBindings() {
        InputMappingsState.update(VolumeKeyMode.SEEK, TapZoneMode.SCRUB, FootPedalMode.SPEED)
        assertEquals(VolumeKeyMode.SEEK, InputMappingsState.volumeKeyMode)
        assertEquals(TapZoneMode.SCRUB, InputMappingsState.tapZoneMode)
        assertEquals(FootPedalMode.SPEED, InputMappingsState.footPedalMode)
        InputMappingsState.update(VolumeKeyMode.SPEED, TapZoneMode.TOGGLE_CONTROLS, FootPedalMode.PLAY_PAUSE)
    }
}
