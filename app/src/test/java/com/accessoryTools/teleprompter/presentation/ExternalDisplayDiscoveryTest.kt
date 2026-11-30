package com.accessoryTools.teleprompter.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalDisplayDiscoveryTest {
    private fun candidate(
        id: Int,
        name: String = "Display $id",
        type: DisplayKind = DisplayKind.HDMI,
        power: DisplayPowerState = DisplayPowerState.ON,
        presentation: Boolean = true,
        secure: Boolean = false,
    ) = DisplayCandidate(id, name, type, power, presentation, secure)

    @Test
    fun `snapshot maps availability and external flag`() {
        val snapshot = ExternalDisplayDiscovery.snapshot(candidate(0, "Phone", DisplayKind.BUILT_IN))
        assertFalse(snapshot.isExternal)
        assertEquals(DisplayAvailability.AVAILABLE, snapshot.availability)
        assertFalse(snapshot.isPresentable)

        val external = ExternalDisplayDiscovery.snapshot(candidate(7, "HDMI TV"))
        assertTrue(external.isExternal)
        assertEquals(DisplayAvailability.AVAILABLE, external.availability)
        assertTrue(external.isPresentable)
        assertEquals(DisplayKind.HDMI, external.type)
    }

    @Test
    fun `unavailable and removed displays are not presentable`() {
        val candidates =
            listOf(
                candidate(1, "Asleep", power = DisplayPowerState.OFF),
                candidate(2, "Dozing", power = DisplayPowerState.DOZING),
                candidate(3, "Unknown state", power = DisplayPowerState.UNKNOWN),
                candidate(4, "Unplugged", power = DisplayPowerState.INVALID),
                candidate(5, "Ready"),
            )
        val snapshots = ExternalDisplayDiscovery.snapshots(candidates)
        assertEquals(DisplayAvailability.UNAVAILABLE, snapshots.first { it.id == 1 }.availability)
        assertEquals(DisplayAvailability.UNAVAILABLE, snapshots.first { it.id == 2 }.availability)
        assertEquals(DisplayAvailability.UNAVAILABLE, snapshots.first { it.id == 3 }.availability)
        assertEquals(DisplayAvailability.REMOVED, snapshots.first { it.id == 4 }.availability)
        assertEquals(listOf(5), snapshots.filter { it.isPresentable }.map { it.id })
    }

    @Test
    fun `wifi displayport and virtual displays are all eligible when connected`() {
        val candidates =
            listOf(
                candidate(11, "Living-room TV", DisplayKind.WIFI),
                candidate(12, "DELL U2723QE", DisplayKind.DISPLAY_PORT),
                candidate(13, "Virtual monitor", DisplayKind.VIRTUAL),
            )
        assertEquals(
            listOf(11, 12, 13),
            ExternalDisplayDiscovery.presentable(candidates).map { it.id },
        )
    }

    @Test
    fun `selection honours an explicit id and falls back to first available`() {
        val candidates =
            listOf(
                candidate(3, "Third"),
                candidate(1, "First"),
                candidate(2, "Second"),
            )
        assertEquals(1, ExternalDisplayDiscovery.select(candidates, null)?.id)
        assertEquals(3, ExternalDisplayDiscovery.select(candidates, 3)?.id)
        assertNull(ExternalDisplayDiscovery.select(candidates, 99))
    }

    @Test
    fun `selection never returns an unavailable or default display`() {
        val candidates =
            listOf(
                candidate(0, "Built-in", DisplayKind.BUILT_IN),
                candidate(1, "Off", power = DisplayPowerState.OFF),
                candidate(2, "Removed", power = DisplayPowerState.INVALID),
            )
        assertNull(ExternalDisplayDiscovery.select(candidates, null))
        assertNull(ExternalDisplayDiscovery.select(candidates, 0))
        assertNull(ExternalDisplayDiscovery.select(candidates, 2))
    }

    @Test
    fun `secure display remains presentable but is flagged`() {
        val snapshot = ExternalDisplayDiscovery.snapshot(candidate(9, "Secure TV", secure = true))
        assertTrue(snapshot.isPresentable)
        assertTrue(snapshot.isSecure)
    }

    @Test
    fun `snapshots are deduplicated by id and ordered`() {
        val candidates =
            listOf(
                candidate(4, "First entry"),
                candidate(2, "Two"),
                candidate(4, "Duplicate entry"),
            )
        val snapshots = ExternalDisplayDiscovery.snapshots(candidates)
        assertEquals(listOf(2, 4), snapshots.map { it.id })
        assertEquals("Duplicate entry", snapshots.last().name)
    }

    @Test
    fun `matches only tracks the chosen presentable display`() {
        val selected = ExternalDisplayDiscovery.snapshot(candidate(6, " projector "))
        assertTrue(ExternalDisplayDiscovery.matches(selected, 6))
        assertFalse(ExternalDisplayDiscovery.matches(selected, 7))

        val removed =
            ExternalDisplayDiscovery.snapshot(candidate(6, "TV", power = DisplayPowerState.INVALID))
        assertFalse(ExternalDisplayDiscovery.matches(removed, 6))
    }

    @Test
    fun `blank names get a stable fallback`() {
        assertEquals("Display 12", ExternalDisplayDiscovery.snapshot(candidate(12, "")).name)
    }
}
