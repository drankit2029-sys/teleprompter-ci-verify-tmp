package com.accessoryTools.teleprompter.presentation

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.accessoryTools.teleprompter.TeleprompterApp
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.ui.TeleprompterTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Phone-side controller for a [PrompterPresentation]. The script itself renders
 * on the chosen external display; this Activity only owns discovery, lifecycle
 * and the play/pause/restart controls.
 */
private sealed interface ExternalDisplayUiState {
    data object Checking : ExternalDisplayUiState

    data class Presenting(
        val displayId: Int,
        val displayName: String,
    ) : ExternalDisplayUiState

    data class NoDisplay(
        val detail: String,
    ) : ExternalDisplayUiState

    data class Disconnected(
        val displayName: String,
    ) : ExternalDisplayUiState

    data class Failed(
        val message: String,
    ) : ExternalDisplayUiState
}

class ExternalDisplayActivity : ComponentActivity() {

    private var uiState by mutableStateOf<ExternalDisplayUiState>(ExternalDisplayUiState.Checking)
    private var presentation: PrompterPresentation? = null
    private var presentedName: String = ""
    private var started = false
    private var listenerRegistered = false
    private var displayManager: DisplayManager? = null
    private var requestedDisplayId: Int? = null
    private var scriptIdToRestore: String? = null
    private var maxTextWidthDp: Int = DEFAULT_MAX_TEXT_WIDTH_DP
    private var readableAtDistance: Boolean = false

    private val displayListener =
        object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) {
                if (presentation?.display?.displayId == displayId) {
                    onPresentationLost()
                }
            }

            override fun onDisplayChanged(displayId: Int) {
                val active = presentation ?: return
                if (active.display.displayId == displayId && !active.display.isValid) {
                    onPresentationLost()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        displayManager = getSystemService(DisplayManager::class.java)
        requestedDisplayId =
            if (intent.extras?.containsKey(EXTRA_DISPLAY_ID) == true) {
                intent.getIntExtra(EXTRA_DISPLAY_ID, -1)
            } else {
                null
            }
        scriptIdToRestore = intent.getStringExtra(EXTRA_SCRIPT_ID)?.takeIf { it.isNotBlank() }
        maxTextWidthDp =
            intent
                .getIntExtra(EXTRA_MAX_TEXT_WIDTH_DP, DEFAULT_MAX_TEXT_WIDTH_DP)
                .coerceIn(MIN_MAX_TEXT_WIDTH_DP, MAX_MAX_TEXT_WIDTH_DP)
        readableAtDistance = intent.getBooleanExtra(EXTRA_READABLE_AT_DISTANCE, false)

        setContent {
            TeleprompterTheme {
                ExternalDisplayController(
                    state = uiState,
                    onPlayPause = { PrompterSession.togglePlay() },
                    onRestart = { PrompterSession.restart() },
                    onRetry = ::presentIfPossible,
                    onClose = ::closePresentation,
                )
            }
        }
        restoreScriptIfNeeded()
    }

    override fun onStart() {
        super.onStart()
        started = true
        val manager = displayManager
        if (manager != null && !listenerRegistered) {
            manager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
            listenerRegistered = true
        }
        presentIfPossible()
    }

    override fun onStop() {
        started = false
        dismissPresentation()
        uiState = ExternalDisplayUiState.Checking
        if (listenerRegistered) {
            runCatching { displayManager?.unregisterDisplayListener(displayListener) }
            listenerRegistered = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        dismissPresentation()
        super.onDestroy()
    }

    /** Optional cold-start restore: the session is normally already loaded by MainActivity. */
    private fun restoreScriptIfNeeded() {
        val id = scriptIdToRestore ?: return
        if (PrompterSession.scriptId == id) return
        val app = applicationContext as? TeleprompterApp ?: return
        lifecycleScope.launch {
            val script = app.scripts.getScript(id)
            if (script != null) {
                withContext(Dispatchers.Main.immediate) {
                    PrompterSession.loadScript(
                        id = script.id,
                        title = script.title,
                        content = script.content,
                        startProgress = script.lastPosition,
                        stage = script.stage,
                        bookmarks = script.bookmarks,
                    )
                }
            }
        }
    }

    private fun presentIfPossible() {
        if (!started || isFinishing || isDestroyed) return
        val manager = displayManager ?: return
        val candidates = manager.displayCandidates()
        val selected = ExternalDisplayDiscovery.select(candidates, requestedDisplayId)
        if (selected == null) {
            uiState =
                ExternalDisplayUiState.NoDisplay(
                    if (requestedDisplayId == null) {
                        "No external display is available. Connect HDMI/DisplayPort, or start a Wi-Fi Display session in system settings, then try again."
                    } else {
                        "Display $requestedDisplayId is not connected or is unavailable."
                    },
                )
            return
        }
        val display =
            manager.getDisplay(selected.id)
                ?: run {
                    uiState = ExternalDisplayUiState.NoDisplay("Display ${selected.name} disappeared before presenting.")
                    return
                }
        dismissPresentation()
        presentedName = selected.name
        val created =
            PrompterPresentation(
                hostContext = this,
                display = display,
                maxTextWidthDp = maxTextWidthDp,
                readableAtDistance = readableAtDistance,
                onDismissed = { dismissed ->
                    if (presentation === dismissed) {
                        presentation = null
                        uiState = ExternalDisplayUiState.Disconnected(presentedName)
                    }
                },
            )
        presentation = created
        uiState = ExternalDisplayUiState.Presenting(selected.id, selected.name)
        runCatching { created.show() }.onFailure { error ->
            presentation = null
            uiState =
                ExternalDisplayUiState.Failed(
                    error.message ?: "The system could not open a Presentation window on ${selected.name}.",
                )
        }
    }

    private fun dismissPresentation() {
        presentation?.dismissSafely()
        presentation = null
    }

    private fun onPresentationLost() {
        presentation?.dismissSafely()
        presentation = null
        uiState = ExternalDisplayUiState.Disconnected(presentedName)
    }

    private fun closePresentation() {
        PrompterSession.setPlayback(false)
        finish()
    }

    companion object {
        /** Optional; when omitted the first available external display is used. */
        const val EXTRA_DISPLAY_ID = "com.accessoryTools.teleprompter.extra.DISPLAY_ID"

        /** Optional; lets the Activity restore the script after process death. */
        const val EXTRA_SCRIPT_ID = "com.accessoryTools.teleprompter.extra.SCRIPT_ID"

        const val EXTRA_MAX_TEXT_WIDTH_DP = "com.accessoryTools.teleprompter.extra.MAX_TEXT_WIDTH_DP"
        const val EXTRA_READABLE_AT_DISTANCE = "com.accessoryTools.teleprompter.extra.READABLE_AT_DISTANCE"

        private const val DEFAULT_MAX_TEXT_WIDTH_DP = 1_920
        private const val MIN_MAX_TEXT_WIDTH_DP = 600
        private const val MAX_MAX_TEXT_WIDTH_DP = 4_000

        /** Explicit entry point for MainActivity / a future UI control. */
        fun launch(
            context: Context,
            scriptId: String? = null,
            displayId: Int? = null,
        ) {
            val intent = Intent(context, ExternalDisplayActivity::class.java)
            if (scriptId != null) intent.putExtra(EXTRA_SCRIPT_ID, scriptId)
            if (displayId != null) intent.putExtra(EXTRA_DISPLAY_ID, displayId)
            context.startActivity(intent)
        }
    }
}

@Composable
private fun ExternalDisplayController(
    state: ExternalDisplayUiState,
    onPlayPause: () -> Unit,
    onRestart: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val playing = PrompterSession.isPlaying
    val presenting = state is ExternalDisplayUiState.Presenting
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "External display",
            style = MaterialTheme.typography.headlineSmall,
        )
        val status =
            when (state) {
                ExternalDisplayUiState.Checking -> "Checking connected displays…"
                is ExternalDisplayUiState.Presenting ->
                    "Presenting \"${PrompterSession.scriptTitle}\" on ${state.displayName} (display ${state.displayId})"
                is ExternalDisplayUiState.NoDisplay -> state.detail
                is ExternalDisplayUiState.Disconnected -> "${state.displayName} disconnected. Reconnect it and try again."
                is ExternalDisplayUiState.Failed -> state.message
            }
        Text(
            text = status,
            style = MaterialTheme.typography.bodyLarge,
            modifier =
                Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = status
                },
        )
        if (presenting) {
            Text(
                text = "Phone controls the script; the display shows the stage only.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onPlayPause,
                modifier =
                    Modifier.semantics {
                        contentDescription = if (playing) "Pause script on external display" else "Play script on external display"
                    },
            ) {
                Text(if (playing) "Pause" else "Play")
            }
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier.semantics { contentDescription = "Restart script on external display" },
            ) {
                Text("Restart")
            }
        }
        OutlinedButton(
            onClick = onRetry,
            modifier = Modifier.semantics { contentDescription = "Search for an external display again" },
        ) {
            Text("Find display")
        }
        TextButton(
            onClick = onClose,
            modifier = Modifier.semantics { contentDescription = "Stop presenting on the external display" },
        ) {
            Text("Stop presenting")
        }
    }
}
