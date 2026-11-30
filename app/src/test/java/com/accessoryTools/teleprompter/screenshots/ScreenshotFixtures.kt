package com.accessoryTools.teleprompter.screenshots

import androidx.compose.runtime.Composable
import com.accessoryTools.teleprompter.data.LibrarySort
import com.accessoryTools.teleprompter.data.Script
import com.accessoryTools.teleprompter.data.StageSettings
import com.accessoryTools.teleprompter.formfactor.DeviceCapabilities
import com.accessoryTools.teleprompter.formfactor.LocalDeviceCapabilities
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.ui.TeleprompterTheme
import com.github.takahirom.roborazzi.captureRoboImage

/** Shared, deterministic UI state for all Roborazzi store-screenshot tests. */
object ScreenshotFixtures {
    const val SAMPLE_TITLE = "Product launch keynote"
    const val SAMPLE_CONTENT =
        "# Opening\nWelcome to the launch. [pause] Take a breath.\n" +
            "**Bold** promise, *italic* aside, and [note]a quiet cue[/note].\n" +
            "# Closing\nThank you. Questions?"

    val scripts: List<Script> =
        listOf(
            Script(
                id = "shot-1",
                title = SAMPLE_TITLE,
                content = SAMPLE_CONTENT,
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_100_000L,
                lastOpenedAt = 1_700_000_200_000L,
                folder = "Work",
                tags = listOf("keynote", "draft"),
            ),
            Script(
                id = "shot-2",
                title = "Weekly standup",
                content = "# Agenda\nWins, blockers, focus for the week.\n[Pause] Questions?",
                createdAt = 1_699_000_000_000L,
                updatedAt = 1_699_000_100_000L,
                lastOpenedAt = 1_699_000_200_000L,
                favorite = true,
                folder = "Work",
                tags = listOf("team"),
            ),
            Script(
                id = "shot-3",
                title = "Podcast intro",
                content = "Welcome back. # Topic one [note]smile[/note] and away we go.",
                createdAt = 1_698_000_000_000L,
                updatedAt = 1_698_000_100_000L,
                lastOpenedAt = 1_698_000_200_000L,
                folder = "Personal",
                tags = listOf("audio"),
            ),
        )

    val defaultSort: LibrarySort = LibrarySort.UPDATED

    fun phone(): DeviceCapabilities =
        DeviceCapabilities(
            isDesktop = false,
            isXr = false,
            isLargeScreen = false,
            pictureInPictureSupported = true,
            crossAppOverlaySupported = true,
        )

    fun compact(): DeviceCapabilities =
        phone()

    fun tablet(): DeviceCapabilities =
        phone().copy(isLargeScreen = true)

    fun desktop(): DeviceCapabilities =
        DeviceCapabilities(
            isDesktop = true,
            isXr = false,
            isLargeScreen = true,
            pictureInPictureSupported = false,
            crossAppOverlaySupported = true,
        )

    fun xr(): DeviceCapabilities =
        DeviceCapabilities(
            isDesktop = false,
            isXr = true,
            isLargeScreen = true,
            pictureInPictureSupported = false,
            crossAppOverlaySupported = false,
        )

    /** Load deterministic stage state before capturing a StageScreen. */
    fun prepareStage(settings: StageSettings = StageSettings()) {
        PrompterSession.loadScript(
            id = "shot-stage",
            title = SAMPLE_TITLE,
            content = SAMPLE_CONTENT,
            startProgress = 0.08f,
            stage = settings,
        )
    }

    /**
     * Roborazzi writes relative to the Gradle module directory, so [path] should
     * start with `play-store/screenshots-v2/...`.
     */
    fun capture(
        path: String,
        capabilities: DeviceCapabilities = phone(),
        content: @Composable () -> Unit,
    ) {
        captureRoboImage(filePath = path) {
            TeleprompterTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalDeviceCapabilities provides capabilities,
                ) {
                    content()
                }
            }
        }
    }
}
