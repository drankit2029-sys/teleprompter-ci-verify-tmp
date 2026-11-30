package com.accessoryTools.teleprompter.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.accessoryTools.teleprompter.data.DisplayPreset
import com.accessoryTools.teleprompter.data.FootPedalMode
import com.accessoryTools.teleprompter.data.OverlayArea
import com.accessoryTools.teleprompter.data.StageSettings
import com.accessoryTools.teleprompter.data.StageTextColor
import com.accessoryTools.teleprompter.data.applyDisplayPreset
import com.accessoryTools.teleprompter.data.TapZoneMode
import com.accessoryTools.teleprompter.data.VolumeKeyMode
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.ui.OverlayAreaEditor
import com.accessoryTools.teleprompter.ui.StageScreen
import com.accessoryTools.teleprompter.ui.editor.EditorScreen
import com.accessoryTools.teleprompter.ui.library.LibraryScreen
import com.accessoryTools.teleprompter.ui.settings.SettingsScreen
import com.accessoryTools.teleprompter.screenshots.ScreenshotFixtures as Fixtures
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [35],
    qualifiers = "w673dp-h653dp-normal-notlong-notround-any-440dpi-keyshidden-nonav",
)
class FoldableUnfoldedSweep {
    private fun library(
        favoritesOnly: Boolean = false,
        path: String = "play-store/screenshots-v2/foldables/unfolded/portrait/01-library.png",
    ) {
        Fixtures.capture(path, capabilities = Fixtures.tablet()) {
            LibraryScreen(
                scripts = Fixtures.scripts,
                loading = false,
                initialSort = Fixtures.defaultSort,
                initialFavoritesOnly = favoritesOnly,
                onSortChanged = {},
                onFavoritesChanged = {},
                onNewScript = {},
                onOpenScript = {},
                onPresent = {},
                onToggleFavorite = {},
                onDuplicate = {},
                onShare = {},
                onDelete = {},
                onRestore = {},
                onSettings = {},
                onImportUris = { Pair(0, emptyList()) },
                onImportClipboard = { true },
                folders = listOf("Work", "Personal"),
                tags = listOf("keynote", "draft", "team", "audio"),
            )
        }
    }

    @Test
    fun libraryPortrait() = library()

    @Test
    fun libraryFavoritesPortrait() =
        library(
            favoritesOnly = true,
            path = "play-store/screenshots-v2/foldables/unfolded/portrait/01b-library-favorites.png",
        )

    @Test
    fun editorPortrait() {
        Fixtures.capture(
            "play-store/screenshots-v2/foldables/unfolded/portrait/02-editor.png",
            capabilities = Fixtures.tablet(),
        ) {
            EditorScreen(
                script = Fixtures.scripts.first(),
                onBack = { _, _ -> },
                onAutosave = { _, _ -> },
                onPresent = { _, _ -> },
                onShare = { _, _ -> },
                onExport = { _, _, _, _ -> },
                folders = listOf("Work", "Personal"),
            )
        }
    }

    @Test
    fun settingsPortrait() {
        Fixtures.capture(
            "play-store/screenshots-v2/foldables/unfolded/portrait/08-settings.png",
            capabilities = Fixtures.tablet(),
        ) {
            SettingsScreen(
                largeText = false,
                onLargeTextChanged = {},
                defaultDisplayPreset = DisplayPreset.STUDIO,
                volumeKeyMode = VolumeKeyMode.SPEED,
                tapZoneMode = TapZoneMode.TOGGLE_CONTROLS,
                footPedalMode = FootPedalMode.PLAY_PAUSE,
                onDefaultDisplayPresetChanged = {},
                onVolumeKeyModeChanged = {},
                onTapZoneModeChanged = {},
                onFootPedalModeChanged = {},
                overlayPermissionGranted = true,
                overlayRunning = false,
                projectionActive = false,
                onBack = {},
                onRequestOverlayPermission = {},
                onStartOverlay = {},
                onStopOverlay = {},
                onBackup = { 2 },
                onRestore = { 2 },
                onOpenPrivacyPolicy = {},
                onShowPrivacyOptions = {},
            )
        }
    }

    private fun stage(
        path: String,
        settings: StageSettings = StageSettings(),
        pip: Boolean = false,
        overlayRunning: Boolean = false,
    ) {
        Fixtures.prepareStage(settings)
        Fixtures.capture(path, capabilities = Fixtures.tablet()) {
            StageScreen(
                isInPip = pip,
                pipSupported = true,
                overlayRunning = overlayRunning,
                onExit = {},
                onEnterPip = {},
                onStartOverlay = {},
                onStopOverlay = {},
            )
        }
    }

    @Test
    fun stagePlaybackPortrait() =
        stage("play-store/screenshots-v2/foldables/unfolded/portrait/03-stage-playback.png")

    @Test
    fun stageReadabilityPortrait() =
        stage(
            "play-store/screenshots-v2/foldables/unfolded/portrait/04-stage-readability.png",
            StageSettings(
                focusLine = true,
                textOutline = true,
                readingScrim = true,
                letterSpacingEm = 0.08f,
                mirrorHorizontal = true,
                textColor = StageTextColor.AMBER,
            ),
        )

    @Test
    fun stagePresentationPortrait() =
        stage(
            "play-store/screenshots-v2/foldables/unfolded/portrait/05-stage-presentation.png",
            StageSettings().applyDisplayPreset(DisplayPreset.PRESENTATION),
        )

    @Test
    fun stagePipPortrait() =
        stage(
            "play-store/screenshots-v2/foldables/unfolded/portrait/09-stage-pip.png",
            pip = true,
        )

    private fun overlayArea(path: String) {
        PrompterSession.updateOverlayArea(OverlayArea.CENTER)
        Fixtures.capture(path, capabilities = Fixtures.tablet()) {
            Box(Modifier.fillMaxSize().background(Color(0xFFF4EFE4))) {
                OverlayAreaEditor()
            }
        }
    }

    @Test
    fun overlayAreaPortrait() =
        overlayArea("play-store/screenshots-v2/foldables/unfolded/portrait/07-overlay-area.png")

    @Test
    @Config(qualifiers = "+land")
    fun libraryLandscape() {
        Fixtures.capture(
            "play-store/screenshots-v2/foldables/unfolded/landscape/01-library.png",
            capabilities = Fixtures.tablet(),
        ) {
            LibraryScreen(
                scripts = Fixtures.scripts,
                loading = false,
                initialSort = Fixtures.defaultSort,
                initialFavoritesOnly = false,
                onSortChanged = {},
                onFavoritesChanged = {},
                onNewScript = {},
                onOpenScript = {},
                onPresent = {},
                onToggleFavorite = {},
                onDuplicate = {},
                onShare = {},
                onDelete = {},
                onRestore = {},
                onSettings = {},
                onImportUris = { Pair(0, emptyList()) },
                onImportClipboard = { true },
                folders = listOf("Work", "Personal"),
                tags = listOf("keynote", "draft", "team", "audio"),
            )
        }
    }

    @Test
    @Config(qualifiers = "+land")
    fun editorLandscape() {
        Fixtures.capture(
            "play-store/screenshots-v2/foldables/unfolded/landscape/02-editor.png",
            capabilities = Fixtures.tablet(),
        ) {
            EditorScreen(
                script = Fixtures.scripts.first(),
                onBack = { _, _ -> },
                onAutosave = { _, _ -> },
                onPresent = { _, _ -> },
                onShare = { _, _ -> },
                onExport = { _, _, _, _ -> },
                folders = listOf("Work", "Personal"),
            )
        }
    }

    @Test
    @Config(qualifiers = "+land")
    fun stagePlaybackLandscape() =
        stage("play-store/screenshots-v2/foldables/unfolded/landscape/03-stage-playback.png")

    @Test
    @Config(qualifiers = "+land")
    fun stageReadabilityLandscape() =
        stage(
            "play-store/screenshots-v2/foldables/unfolded/landscape/04-stage-readability.png",
            StageSettings(
                focusLine = true,
                textOutline = true,
                readingScrim = true,
                letterSpacingEm = 0.08f,
                mirrorHorizontal = true,
                textColor = StageTextColor.AMBER,
            ),
        )

    @Test
    @Config(qualifiers = "+land")
    fun overlayAreaLandscape() =
        overlayArea("play-store/screenshots-v2/foldables/unfolded/landscape/07-overlay-area.png")
}
