package com.accessoryTools.teleprompter.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.accessoryTools.teleprompter.data.DisplayPreset
import com.accessoryTools.teleprompter.data.InputAction
import com.accessoryTools.teleprompter.data.InputMappingsState
import com.accessoryTools.teleprompter.data.StageAlignment
import com.accessoryTools.teleprompter.data.StageBackground
import com.accessoryTools.teleprompter.data.StageFont
import com.accessoryTools.teleprompter.data.StageSettings
import com.accessoryTools.teleprompter.data.StageTextColor
import com.accessoryTools.teleprompter.data.StageWeight
import com.accessoryTools.teleprompter.data.argb
import com.accessoryTools.teleprompter.data.isReadableTextColorOn
import com.accessoryTools.teleprompter.data.resolveTapAction
import com.accessoryTools.teleprompter.formfactor.LocalDeviceCapabilities
import com.accessoryTools.teleprompter.prompter.PrompterMath
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.prompter.PrompterStage
import com.accessoryTools.teleprompter.prompter.StageTypefaces
import com.accessoryTools.teleprompter.ui.Neo
import java.util.Locale
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private val WideChromeBreakpoint = 600.dp
private val WideChromeMaxWidth = 1_100.dp
private const val MAX_CUE_ROWS = 40


private fun panelColor(): Color = Neo.Paper

private enum class StageTab(
    val label: String,
) {
    PLAYBACK("Playback"),
    TEXT("Text"),
    LOOK("Look"),
    WINDOW("Window"),
    CUES("Cues"),
}

@Composable
fun StageScreen(
    isInPip: Boolean,
    pipSupported: Boolean,
    overlayRunning: Boolean,
    onExit: () -> Unit,
    onEnterPip: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
) {
    val capabilities = LocalDeviceCapabilities.current
    val windowWidth = rememberWindowWidthDp()
    // At >=1280dp do not leave ~900px of empty gutters; handheld caps stay intact.
    val chromeMaxWidth = if (windowWidth >= 1280.dp) 1_920.dp else WideChromeMaxWidth
    val stageTextWidthDp =
        when {
            capabilities.isXr -> 2_400
            windowWidth >= 1280.dp -> 1_920
            else -> capabilities.maxStageTextWidthDp
        }
    var showChrome by rememberSaveable { mutableStateOf(!isInPip) }
    DisposableEffect(Unit) {
        // Keyboard / remote "toggle controls" requests from MainActivity.
        PrompterSession.onToggleControlsRequested = { showChrome = !showChrome }
        onDispose { PrompterSession.onToggleControlsRequested = null }
    }
    var selectedTabIndex by rememberSaveable { mutableStateOf(0) }
    var wasPlayingBeforeScrub by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    val locked = PrompterSession.locked
    // Locking must not strand a half-finished scrub (chrome disappears while the
    // slider is capturing the gesture). Pausing only when a scrub was in flight.
    LaunchedEffect(locked) {
        if (locked && scrubbing) {
            scrubbing = false
            wasPlayingBeforeScrub = false
            PrompterSession.setPlayback(false)
        }
    }

    LaunchedEffect(locked) {
        if (!isInPip) {
            showChrome = !locked
        }
    }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(PrompterSession.effectiveBackgroundArgb)),
    ) {
        val wide = maxWidth >= WideChromeBreakpoint
        val isLandscape = maxWidth > maxHeight
        val maxWidthDp = maxWidth
        val maxHeightDp = maxHeight
        // The side panel is a landscape layout; portrait (including Expanded-width
        // tablets like the 10") always uses the bottom control panel.
        val useSidePanel = isLandscape
        val sidePanelDefault =
            when {
                maxWidthDp >= 840.dp -> 380f
                maxWidthDp >= 640.dp -> 320f
                else -> 260f
            }
        val sidePanelWidthDp =
            rememberSaveable(useSidePanel) {
                mutableFloatStateOf(sidePanelDefault)
            }
        val sidePanelWidth = sidePanelWidthDp.floatValue.dp
        val panelFraction =
            rememberSaveable(isLandscape) {
                mutableFloatStateOf(if (isLandscape) 0.66f else 0.46f)
            }
        val maxHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val panelMaxHeight = maxHeight * panelFraction.floatValue
        // In side-panel mode the stage must render only the script column —
        // anything else renders centered under the panel and gets clipped.
        val stageModifier =
            if (useSidePanel) {
                // Clamp: a saved 560dp panel width must never produce a negative width.
                Modifier
                    .fillMaxHeight()
                    .width(
                        (
                            maxWidth - sidePanelWidthDp.floatValue.dp -
                                A11y.MIN_TOUCH_TARGET_DP.dp
                        ).coerceAtLeast(1.dp),
                    )
            } else {
                Modifier.fillMaxSize()
            }
        PrompterStage(
            modifier = stageModifier.safeDrawingPadding(),
            compact = isInPip,
            maxTextWidthDp = stageTextWidthDp,
            readableAtDistance = capabilities.isXr,
        )
        if (!isInPip) {
            Box(
                modifier =
                    stageModifier
                        .pointerInput(PrompterSession.isPlaying, locked) {
                            if (!locked && !PrompterSession.isPlaying) {
                                // Drag-to-scrub with an inertial fling on release,
                                // like a scrollable list.
                                val velocityTracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        PrompterSession.scrollByPixels(-dragAmount)
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        PrompterSession.startFling(velocityTracker.calculateVelocity().y)
                                    },
                                    onDragCancel = {
                                        velocityTracker.resetTracking()
                                    },
                                )
                            }
                        }.pointerInput(locked) {
                            detectTapGestures(
                                onTap = { position ->
                                    if (!PrompterSession.locked) {
                                        when (resolveTapAction(InputMappingsState.tapZoneMode)) {
                                            InputAction.TOGGLE_CONTROLS -> showChrome = !showChrome
                                            InputAction.TOGGLE_PLAY -> PrompterSession.togglePlay()
                                            // Vertical position on the stage maps to script progress.
                                            InputAction.SCRUB ->
                                                PrompterSession.seekToProgress(
                                                    (position.y / size.height.toFloat()).coerceIn(0f, 1f),
                                                )
                                            else -> Unit
                                        }
                                    }
                                },
                                onLongPress = {
                                    if (PrompterSession.locked) {
                                        PrompterSession.setControlLocked(false)
                                    }
                                },
                            )
                        }.onWheelDelta { delta ->
                            // Mouse-wheel / trackpad scrubbing mirrors drag-to-scrub.
                            if (!locked && !PrompterSession.isPlaying) {
                                PrompterSession.scrollByPixels(delta)
                            }
                        }.semantics {
                            contentDescription =
                                "Script stage. Tap to show or hide the controls; long press to unlock."
                            customActions =
                                listOf(
                                    CustomAccessibilityAction("Toggle controls") {
                                        if (!PrompterSession.locked) {
                                            showChrome = !showChrome
                                        }
                                        true
                                    },
                                    CustomAccessibilityAction("Unlock controls") {
                                        PrompterSession.setControlLocked(false)
                                        true
                                    },
                                )
                        },
            )
            if (showChrome && !locked) {
                if (useSidePanel) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .padding(
                                    horizontal = if (wide) 24.dp else 8.dp,
                                    vertical = 8.dp,
                                ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Transparent column: chrome only, taps fall through to the stage below.
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            TopChrome(
                                wide = wide,
                                onExit = onExit,
                                showXrNotice = capabilities.isXr,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = chromeMaxWidth),
                            )
                        }
                        VerticalPanelResizeHandle(
                            widthDp = sidePanelWidthDp,
                            modifier = Modifier.fillMaxHeight(),
                        )
                        // Side panel is a narrow single column: never the two-column layout.
                        StagePanel(
                            wide = false,
                            sidePanel = true,
                            selectedTabIndex = selectedTabIndex,
                            onSelectTab = { selectedTabIndex = it },
                            panelMaxHeight = maxHeightDp,
                            pipSupported = pipSupported,
                            overlayRunning = overlayRunning,
                            scrubbing = scrubbing,
                            onScrubStart = {
                                if (!scrubbing) {
                                    scrubbing = true
                                    wasPlayingBeforeScrub = PrompterSession.isPlaying
                                    if (wasPlayingBeforeScrub) {
                                        PrompterSession.setPlayback(false)
                                    }
                                }
                            },
                            onScrubEnd = {
                                if (scrubbing) {
                                    if (wasPlayingBeforeScrub) {
                                        PrompterSession.setPlayback(true)
                                    }
                                    scrubbing = false
                                    wasPlayingBeforeScrub = false
                                }
                            },
                            onExit = onExit,
                            onEnterPip = onEnterPip,
                            onStartOverlay = onStartOverlay,
                            onStopOverlay = onStopOverlay,
                            modifier =
                                Modifier
                                    .width(sidePanelWidth)
                                    .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .padding(
                                    horizontal = if (wide) 24.dp else 8.dp,
                                    vertical = 10.dp,
                                ),
                    ) {
                        TopChrome(
                            wide = wide,
                            onExit = onExit,
                            showXrNotice = capabilities.isXr,
                            modifier =
                                Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .widthIn(max = chromeMaxWidth)
                                    .fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        PanelResizeHandle(
                            fraction = panelFraction,
                            maxHeightPx = maxHeightPx,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        StagePanel(
                        wide = wide,
                        selectedTabIndex = selectedTabIndex,
                        onSelectTab = { selectedTabIndex = it },
                        panelMaxHeight = panelMaxHeight,
                        pipSupported = pipSupported,
                        overlayRunning = overlayRunning,
                        scrubbing = scrubbing,
                        onScrubStart = {
                            if (!scrubbing) {
                                scrubbing = true
                                wasPlayingBeforeScrub = PrompterSession.isPlaying
                                if (wasPlayingBeforeScrub) {
                                    PrompterSession.setPlayback(false)
                                }
                            }
                        },
                        onScrubEnd = {
                            if (scrubbing) {
                                if (wasPlayingBeforeScrub) {
                                    PrompterSession.setPlayback(true)
                                }
                                scrubbing = false
                                wasPlayingBeforeScrub = false
                            }
                        },
                        onExit = onExit,
                        onEnterPip = onEnterPip,
                        onStartOverlay = onStartOverlay,
                                onStopOverlay = onStopOverlay,
                                modifier =
                                    Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .widthIn(max = chromeMaxWidth)
                                        .fillMaxWidth(),
                        )
                    }
                }
            }
            if (locked) {
                LockedBadge(
                    onUnlock = { PrompterSession.setControlLocked(false) },
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .safeDrawingPadding()
                            .padding(top = 14.dp),
                )
            }
            if (PrompterSession.countdownRemaining > 0) {
                CountdownOverlay(
                    remaining = PrompterSession.countdownRemaining,
                    onCancel = PrompterSession::togglePlay,
                )
            }
            if (PrompterSession.cuePauseActive) {
                CuePauseIndicator(
                    remaining = PrompterSession.cuePauseRemainingSeconds,
                    onPlayNow = PrompterSession::togglePlay,
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .safeDrawingPadding()
                            .padding(top = 12.dp),
                )
            }
            if (PrompterSession.isAtEnd && !PrompterSession.loopEnabled && !locked) {
                EndOverlay(
                    onReplay = PrompterSession::togglePlay,
                    onExit = onExit,
                )
            }
        }
    }
}

@Composable
private fun TopChrome(
    wide: Boolean,
    onExit: () -> Unit,
    showXrNotice: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp),
        color = Neo.Yellow,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (wide) 16.dp else 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = PrompterSession.scriptTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text =
                        "${PrompterSession.speedWpm.roundToInt()} WPM  ·  " +
                            "${(PrompterSession.progress * 100).roundToInt()}%  ·  " +
                            "${formatClock(PrompterSession.remainingSeconds)} left",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showXrNotice) {
                    Text(
                        text = "XR focus stage · system overlay / PiP unavailable",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            NeoOutlinedButton(onClick = PrompterSession::toggleLock) {
                Text("Lock")
            }
            NeoOutlinedButton(onClick = onExit) {
                Text("Exit")
            }
        }
    }
}

@Composable
private fun VerticalPanelResizeHandle(
    widthDp: androidx.compose.runtime.MutableFloatState,
    modifier: Modifier = Modifier,
) {
    val minWidth = 240f
    val maxWidth = 560f
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .width(A11y.MIN_TOUCH_TARGET_DP.dp)
                .fillMaxHeight()
                .focusable(interactionSource = interactionSource)
                .a11yFocusRing(interactionSource)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        // Dragging left widens the panel, dragging right narrows it.
                        widthDp.floatValue =
                            (widthDp.floatValue - dragAmount / density.density)
                                .coerceIn(minWidth, maxWidth)
                    }
                }.semantics {
                    contentDescription = "Resize side panel. Drag left or right to resize."
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Widen side panel") {
                                widthDp.floatValue =
                                    (widthDp.floatValue + 16f).coerceIn(minWidth, maxWidth)
                                true
                            },
                            CustomAccessibilityAction("Narrow side panel") {
                                widthDp.floatValue =
                                    (widthDp.floatValue - 16f).coerceIn(minWidth, maxWidth)
                                true
                            },
                        )
                },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .width(14.dp)
                    .height(56.dp)
                    .background(Neo.Paper)
                    .border(2.dp, Neo.Ink),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                repeat(3) {
                    Box(modifier = Modifier.size(7.dp, 3.dp).background(Neo.Ink))
                }
            }
        }
    }
}

@Composable
private fun PanelResizeHandle(
    fraction: androidx.compose.runtime.MutableFloatState,
    maxHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(A11y.MIN_TOUCH_TARGET_DP.dp)
                .focusable(interactionSource = interactionSource)
                .a11yFocusRing(interactionSource)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        fraction.floatValue =
                            (fraction.floatValue + (-dragAmount / maxHeightPx.coerceAtLeast(1f)))
                                .coerceIn(0.35f, 0.92f)
                    }
                }.semantics {
                    contentDescription = "Resize controls panel. Drag up or down to resize."
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Expand controls panel") {
                                fraction.floatValue = (fraction.floatValue + 0.05f).coerceIn(0.35f, 0.92f)
                                true
                            },
                            CustomAccessibilityAction("Shrink controls panel") {
                                fraction.floatValue = (fraction.floatValue - 0.05f).coerceIn(0.35f, 0.92f)
                                true
                            },
                        )
                },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .width(56.dp)
                    .height(14.dp)
                    .background(Neo.Paper)
                    .border(2.dp, Neo.Ink),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) {
                    Box(modifier = Modifier.size(3.dp, 7.dp).background(Neo.Ink))
                }
            }
        }
    }
}

@Composable
private fun StagePanel(
    wide: Boolean,
    selectedTabIndex: Int,
    onSelectTab: (Int) -> Unit,
    panelMaxHeight: Dp,
    sidePanel: Boolean = false,
    pipSupported: Boolean,
    overlayRunning: Boolean,
    scrubbing: Boolean,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onExit: () -> Unit,
    onEnterPip: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = StageTab.entries
    val selectedTab = tabs[selectedTabIndex.coerceIn(0, tabs.lastIndex)]
    val contentScroll = rememberScrollState()
    LaunchedEffect(selectedTab) {
        contentScroll.scrollTo(0)
    }
    Surface(
        modifier =
            if (sidePanel) {
                modifier.fillMaxHeight().neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp)
            } else {
                // Default hugs the controls; the grip above can grow the cap up to
                // panelMaxHeight, and the content scrolls past the cap.
                modifier
                    .heightIn(max = panelMaxHeight)
                    .neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp)
            },
        color = panelColor(),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(if (wide) 12.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 6.dp),
        ) {
            ProgressScrubber(
                scrubbing = scrubbing,
                onScrubStart = onScrubStart,
                onScrubEnd = onScrubEnd,
            )
            TransportRow()
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val scrollableTabs = maxWidth < 400.dp
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .then(if (scrollableTabs) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                            .padding(bottom = 2.dp)
                            .semantics { isTraversalGroup = true },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = tab == selectedTab
                        val tabMod = if (scrollableTabs) Modifier.widthIn(min = 72.dp) else Modifier.weight(1f)
                        if (selected) {
                            NeoButton(
                                onClick = { onSelectTab(index) },
                                modifier = tabMod,
                                contentPadding = tightPadding(),
                            ) {
                                Text(
                                    tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        } else {
                            NeoOutlinedButton(
                                onClick = { onSelectTab(index) },
                                modifier = tabMod,
                                contentPadding = tightPadding(),
                            ) {
                                Text(
                                    tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(top = 6.dp)
                        .verticalScroll(contentScroll)
                        .wheelScroll(contentScroll),
                verticalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 8.dp),
            ) {
                when (selectedTab) {
                    StageTab.PLAYBACK -> {
                        PlaybackSettings(wide = wide)
                    }

                    StageTab.TEXT -> {
                        TextSettings(wide = wide)
                    }

                    StageTab.LOOK -> {
                        LookSettings(wide = wide)
                    }

                    StageTab.WINDOW -> {
                        WindowSettings(
                            wide = wide,
                            pipSupported = pipSupported,
                            overlayRunning = overlayRunning,
                            onExit = onExit,
                            onEnterPip = onEnterPip,
                            onStartOverlay = onStartOverlay,
                            onStopOverlay = onStopOverlay,
                        )
                    }

                    StageTab.CUES -> {
                        CueSettings(wide = wide)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressScrubber(
    scrubbing: Boolean,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Position",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text =
                    "${formatClock((PrompterSession.totalSeconds * PrompterSession.progress).roundToInt())} / " +
                        formatClock(PrompterSession.totalSeconds),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = PrompterSession.progress,
            onValueChange = {
                if (!scrubbing) {
                    onScrubStart()
                }
                PrompterSession.seekToProgress(it)
            },
            onValueChangeFinished = onScrubEnd,
            modifier =
                Modifier.semantics {
                    contentDescription = "Script position"
                    stateDescription = "${(PrompterSession.progress * 100).roundToInt()} percent"
                },
        )
    }
}

@Composable
private fun TransportRow() {
    val playbackState =
        when {
            PrompterSession.countdownRemaining > 0 ->
                "Starting in ${PrompterSession.countdownRemaining} seconds"
            PrompterSession.isAtEnd -> "Replay"
            PrompterSession.isPlaying -> "Playing"
            else -> "Paused"
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { isTraversalGroup = true },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NeoButton(
            onClick = PrompterSession::togglePlay,
            modifier =
                Modifier
                    .weight(1.25f)
                    .semantics {
                        stateDescription = playbackState
                        liveRegion = LiveRegionMode.Polite
                    },
            contentPadding = tightPadding(),
        ) {
            Text(
                text =
                    when {
                        PrompterSession.countdownRemaining > 0 -> "Cancel"
                        PrompterSession.isAtEnd -> "Replay"
                        PrompterSession.isPlaying -> "Pause"
                        else -> "Play"
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        NeoOutlinedButton(
            onClick = { PrompterSession.seekBySeconds(-SEEK_SECONDS) },
            modifier = Modifier.weight(1f),
            contentPadding = tightPadding(),
        ) {
            Text("−5s", maxLines = 1, style = MaterialTheme.typography.labelMedium)
        }
        NeoOutlinedButton(
            onClick = { PrompterSession.seekBySeconds(SEEK_SECONDS) },
            modifier = Modifier.weight(1f),
            contentPadding = tightPadding(),
        ) {
            Text("+5s", maxLines = 1, style = MaterialTheme.typography.labelMedium)
        }
        NeoOutlinedButton(
            onClick = PrompterSession::restart,
            modifier = Modifier.weight(1f),
            contentPadding = tightPadding(),
        ) {
            Text(
                "Restart",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun PlaybackSettings(wide: Boolean) {
    val left: @Composable () -> Unit = {
        ScrubControl(
            label = "Speed",
            valueText = "${PrompterSession.speedWpm.roundToInt()} WPM",
            detail = speedDetail(),
            value = PrompterSession.speedWpm,
            valueRange = StageSettings.MIN_WPM..StageSettings.MAX_WPM,
            step = 5f,
            defaultValue = 140f,
            onValueChange = PrompterSession::updateSpeedWpm,
        )
        SpeedPresets()
    }
    val right: @Composable () -> Unit = {
        ChoiceRow(
            label = "Countdown",
            options = listOf("Off", "3s", "5s"),
            selectedIndex =
                when (PrompterSession.countdownSeconds) {
                    0 -> 0
                    3 -> 1
                    else -> 2
                },
            onSelect = { index ->
                PrompterSession.updateCountdownSeconds(
                    when (index) {
                        0 -> 0
                        1 -> 3
                        else -> 5
                    },
                )
            },
        )
        ToggleRow(
            label = "Loop at end",
            checked = PrompterSession.loopEnabled,
            onCheckedChange = PrompterSession::updateLoopEnabled,
        )
        ToggleRow(
            label = "Keep screen awake",
            checked = PrompterSession.keepAwakeEnabled,
            onCheckedChange = PrompterSession::updateKeepAwakeEnabled,
        )
    }
    TwoColumn(wide = wide, left = left, right = right)
}

@Composable
private fun SpeedPresets() {
    val presets = listOf(100f, 120f, 140f, 160f, 180f, 220f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Presets",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            presets.forEach { preset ->
                val selected = (PrompterSession.speedWpm - preset).absoluteValue < 1f
                val chipPadding = PaddingValues(horizontal = 2.dp, vertical = 14.dp)
                val presetModifier =
                    Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "${preset.roundToInt()} WPM"
                            this.selected = selected
                        }
                val chipText =
                    @Composable {
                        Text(
                            preset.roundToInt().toString(),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                if (selected) {
                    NeoButton(
                        onClick = { PrompterSession.updateSpeedWpm(preset) },
                        modifier = presetModifier,
                        contentPadding = chipPadding,
                    ) {
                        chipText()
                    }
                } else {
                    NeoOutlinedButton(
                        onClick = { PrompterSession.updateSpeedWpm(preset) },
                        modifier = presetModifier,
                        contentPadding = chipPadding,
                    ) {
                        chipText()
                    }
                }
            }
        }
    }
}

private fun fontsDirFiles(context: android.content.Context): List<java.io.File> {
    val dir = java.io.File(context.filesDir, "fonts")
    val all = dir.listFiles() ?: return emptyList()
    return all
        .filter { it.extension.equals("ttf", true) || it.extension.equals("otf", true) }
        .sortedBy { it.name.lowercase() }
}

@Composable
private fun FontPickerRow() {
    val context = LocalContext.current
    var installedFonts by remember { mutableStateOf(fontsDirFiles(context)) }
    val chosen = PrompterSession.stageFont
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) {
                return@rememberLauncherForActivityResult
            }
            runCatching {
                val displayName =
                    runCatching {
                        context.contentResolver
                            .query(
                                uri,
                                arrayOf(OpenableColumns.DISPLAY_NAME),
                                null,
                                null,
                                null,
                            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                    }.getOrNull() ?: uri.lastPathSegment ?: "custom-font"
                val stream = context.contentResolver.openInputStream(uri)
                val stored =
                    stream?.use { input -> StageTypefaces.importFont(input, displayName) }
                if (stored != null) {
                    PrompterSession.updateStageCustomFont(stored)
                }
            }
            installedFonts = fontsDirFiles(context)
        }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Font",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val builtIns =
                listOf(
                    StageFont.SANS to "Sans",
                    StageFont.SERIF to "Serif",
                    StageFont.MONO to "Mono",
                    StageFont.SANS_LIGHT to "Light",
                    StageFont.SANS_MEDIUM to "Medium",
                    StageFont.SANS_CONDENSED to "Condensed",
                    StageFont.SANS_SMALLCAPS to "Smallcaps",
                    StageFont.SERIF_MEDIUM to "Serif Med",
                    StageFont.CURSIVE to "Cursive",
                    StageFont.CASUAL to "Casual",
                )
            builtIns.forEach { (font, label) ->
                val selected = chosen == font
                FontChoiceButton(label, selected) { PrompterSession.updateStageFont(font) }
            }
            installedFonts.forEach { file ->
                val fileName = file.name
                val name = StageTypefaces.displayName(fileName)
                val selected = chosen == StageFont.CUSTOM && PrompterSession.customFontFile == fileName
                val deleteInteraction = remember(fileName) { MutableInteractionSource() }
                Row(
                    modifier = Modifier.border(if (selected) 2.dp else 1.dp, Neo.Ink),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FontChoiceButton(name, selected) {
                        PrompterSession.updateStageCustomFont(fileName)
                    }
                    IconButton(
                        onClick = {
                            if (StageTypefaces.deleteFont(fileName) &&
                                PrompterSession.customFontFile == fileName
                            ) {
                                PrompterSession.updateStageCustomFont(null)
                            }
                            installedFonts = fontsDirFiles(context)
                        },
                        modifier =
                            Modifier
                                .size(A11y.MIN_TOUCH_TARGET_DP.dp)
                                .clip(RoundedCornerShape(NeoCornerMedium))
                                .background(Neo.White)
                                .border(1.5.dp, Neo.Ink, RoundedCornerShape(NeoCornerMedium))
                                .a11yFocusRing(deleteInteraction),
                        interactionSource = deleteInteraction,
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Remove font $name",
                            tint = Neo.Ink,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            NeoOutlinedButton(
                onClick = {
                    importLauncher.launch(
                        arrayOf(
                            "font/ttf",
                            "application/x-font-ttf",
                            "font/otf",
                            "application/vnd.ms-opentype",
                            "application/x-font",
                        ),
                    )
                },
                contentPadding = compactPadding(),
            ) {
                Text("+ Add font", maxLines = 1)
            }
        }
    }
}

@Composable
private fun FontChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    if (selected) {
        NeoButton(
            onClick = onClick,
            contentPadding = compactPadding(),
        ) {
            Text(label, maxLines = 1)
        }
    } else {
        NeoOutlinedButton(
            onClick = onClick,
            contentPadding = compactPadding(),
        ) {
            Text(label, maxLines = 1)
        }
    }
}

@Composable
private fun TextSettings(wide: Boolean) {
    val left: @Composable () -> Unit = {
        ScrubControl(
            label = "Text size",
            valueText = "${PrompterSession.fontSizeSp.roundToInt()} sp",
            value = PrompterSession.fontSizeSp,
            valueRange = StageSettings.MIN_FONT_SP..StageSettings.MAX_FONT_SP,
            step = 2f,
            defaultValue = 46f,
            onValueChange = PrompterSession::updateFontSizeSp,
        )
        ScrubControl(
            label = "Line spacing",
            valueText = String.format(Locale.US, "%.2f×", PrompterSession.lineSpacing),
            value = PrompterSession.lineSpacing,
            valueRange = StageSettings.MIN_LINE_SPACING..StageSettings.MAX_LINE_SPACING,
            step = 0.05f,
            defaultValue = 1.34f,
            onValueChange = PrompterSession::updateLineSpacing,
            decimals = 2,
        )
        ScrubControl(
            label = "Side margins",
            valueText = "${PrompterSession.marginDp.roundToInt()} dp",
            value = PrompterSession.marginDp,
            valueRange = StageSettings.MIN_MARGIN_DP..StageSettings.MAX_MARGIN_DP,
            step = 2f,
            defaultValue = 28f,
            onValueChange = PrompterSession::updateMarginDp,
        )
    }
    val right: @Composable () -> Unit = {
        FontPickerRow()
        ChoiceRow(
            label = "Weight",
            options = listOf("Regular", "Medium", "Bold"),
            selectedIndex =
                when (PrompterSession.stageWeight) {
                    StageWeight.REGULAR -> 0
                    StageWeight.MEDIUM -> 1
                    StageWeight.BOLD -> 2
                },
            onSelect = { index ->
                PrompterSession.updateStageWeight(
                    when (index) {
                        0 -> StageWeight.REGULAR
                        1 -> StageWeight.MEDIUM
                        else -> StageWeight.BOLD
                    },
                )
            },
        )
        ChoiceRow(
            label = "Alignment",
            options = listOf("Center", "Left", "Right"),
            selectedIndex =
                when (PrompterSession.stageAlignment) {
                    StageAlignment.CENTER -> 0
                    StageAlignment.LEFT -> 1
                    StageAlignment.RIGHT -> 2
                },
            onSelect = { index ->
                PrompterSession.updateStageAlignment(
                    when (index) {
                        0 -> StageAlignment.CENTER
                        1 -> StageAlignment.LEFT
                        else -> StageAlignment.RIGHT
                    },
                )
            },
        )
    }
    TwoColumn(wide = wide, left = left, right = right)
}

@Composable
private fun LookSettings(wide: Boolean) {
    var showTextPicker by remember { mutableStateOf(false) }
    var showBackgroundPicker by remember { mutableStateOf(false) }
    val left: @Composable () -> Unit = {
        val presets = DisplayPreset.entries
        ChoiceRow(
            label = "Display preset",
            options = presets.map { it.label },
            selectedIndex = presets.indexOfFirst { it == PrompterSession.displayPreset },
            onSelect = { index -> PrompterSession.applyDisplayPreset(presets[index]) },
        )
        ColorPicker(
            label = "Text color",
            options =
                StageTextColor.entries.filter {
                    it != StageTextColor.CUSTOM &&
                        isReadableTextColorOn(it, PrompterSession.backgroundPreset)
                },
            selected = PrompterSession.textColorPreset,
            labelFor = { it.displayName() },
            colorFor = { Color(it.argb) },
            onSelect = PrompterSession::updateTextColorPreset,
            customSelected = PrompterSession.textColorPreset == StageTextColor.CUSTOM,
            customColor = Color(PrompterSession.customTextArgb),
            onCustom = { showTextPicker = true },
        )
        ColorPicker(
            label = "Background",
            options =
                StageBackground.entries.filter {
                    it != StageBackground.CUSTOM &&
                        isReadableTextColorOn(PrompterSession.textColorPreset, it)
                },
            selected = PrompterSession.backgroundPreset,
            labelFor = { it.displayName() },
            colorFor = { Color(it.argb) },
            onSelect = PrompterSession::updateBackgroundPreset,
            customSelected = PrompterSession.backgroundPreset == StageBackground.CUSTOM,
            customColor = Color(PrompterSession.customBackgroundArgb),
            onCustom = { showBackgroundPicker = true },
        )
    }
    val right: @Composable () -> Unit = {
        ScrubControl(
            label = "Focus line",
            valueText = "${(PrompterSession.focusFraction * 100f).roundToInt()}%",
            value = PrompterSession.focusFraction,
            valueRange = StageSettings.MIN_FOCUS..StageSettings.MAX_FOCUS,
            step = 0.01f,
            defaultValue = 0.3f,
            onValueChange = PrompterSession::updateFocusFraction,
            percentValue = true,
        )
        ScrubControl(
            label = "Edge fade",
            valueText = "${((1f - PrompterSession.gradientEdgeAlpha) * 100f).roundToInt()}%",
            value = 1f - PrompterSession.gradientEdgeAlpha,
            valueRange = 0f..1f,
            step = 0.05f,
            defaultValue = 0.72f,
            onValueChange = { PrompterSession.updateGradientEdgeAlpha(1f - it) },
            percentValue = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ToggleButton(
                label = "Mirror ↔",
                selected = PrompterSession.mirrorHorizontal,
                onClick = PrompterSession::toggleMirrorHorizontal,
                modifier = Modifier.weight(1f),
            )
            ToggleButton(
                label = "Mirror ↕",
                selected = PrompterSession.mirrorVertical,
                onClick = PrompterSession::toggleMirrorVertical,
                modifier = Modifier.weight(1f),
            )
        }
        ToggleRow(
            label = "Adaptive contrast",
            checked = PrompterSession.adaptiveContrastEnabled,
            onCheckedChange = PrompterSession::updateAdaptiveContrastEnabled,
        )
        ScrubControl(
            label = "Letter spacing",
            valueText = String.format(Locale.US, "%+.2f em", PrompterSession.letterSpacingEm),
            value = PrompterSession.letterSpacingEm,
            valueRange = StageSettings.MIN_LETTER_SPACING_EM..StageSettings.MAX_LETTER_SPACING_EM,
            step = 0.01f,
            defaultValue = 0f,
            decimals = 2,
            onValueChange = PrompterSession::updateLetterSpacingEm,
        )
        ToggleRow(
            label = "Focus line",
            checked = PrompterSession.focusLine,
            onCheckedChange = PrompterSession::updateFocusLine,
        )
        ToggleRow(
            label = "Text outline",
            checked = PrompterSession.textOutline,
            onCheckedChange = PrompterSession::updateTextOutline,
        )
        ToggleRow(
            label = "Reading scrim",
            checked = PrompterSession.readingScrim,
            onCheckedChange = PrompterSession::updateReadingScrim,
        )
    }
    TwoColumn(wide = wide, left = left, right = right)
    if (showTextPicker) {
        CustomColourDialog(
            title = "Text colour",
            initialColor = PrompterSession.customTextArgb,
            editingText = true,
            otherArgb = PrompterSession.effectiveBackgroundArgb,
            onColorChanged = PrompterSession::updateCustomTextColor,
            onDismissRequest = { showTextPicker = false },
        )
    }
    if (showBackgroundPicker) {
        CustomColourDialog(
            title = "Background colour",
            initialColor = PrompterSession.customBackgroundArgb,
            editingText = false,
            otherArgb = PrompterSession.effectiveTextColorArgb,
            onColorChanged = PrompterSession::updateCustomBackgroundColor,
            onDismissRequest = { showBackgroundPicker = false },
        )
    }
}

@Composable
private fun CuePauseIndicator(
    remaining: Int,
    onPlayNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Paused — cue. Resuming automatically in $remaining seconds."
                    liveRegion = LiveRegionMode.Polite
                },
        color = Neo.Yellow,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Paused — cue",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = Neo.Ink,
            )
            if (remaining > 0) {
                Text(text = "${remaining}s", style = MaterialTheme.typography.labelMedium, color = Neo.Ink)
            }
            NeoOutlinedButton(onClick = onPlayNow) { Text("Play now", maxLines = 1) }
        }
    }
}

@Composable
private fun CueSettings(wide: Boolean) {
    val left: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "BOOKMARKS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            if (PrompterSession.bookmarks.isEmpty()) {
                Text(
                    text = "No bookmarks yet. Add one in the editor at the text cursor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                PrompterSession.bookmarks.forEach { bookmark ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = bookmark.label,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        NeoOutlinedButton(
                            onClick = { PrompterSession.seekToBookmark(bookmark) },
                            contentPadding = compactPadding(),
                        ) {
                            Text(
                                "Jump",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
    val right: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleRow(
                label = "Hide note text",
                checked = PrompterSession.notesHidden,
                onCheckedChange = PrompterSession::updateNotesHidden,
            )
            Text(
                text = "CUES",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Tap a cue to seek. Pause cues resume automatically; Play overrides them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (PrompterSession.cues.isEmpty()) {
                Text(
                    text = "No cues detected in this script.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                PrompterSession.cues.take(MAX_CUE_ROWS).forEach { cue ->
                    val percent =
                        (
                            PrompterMath.progressForOffset(cue.offset, PrompterSession.script.length) *
                                100f
                        ).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${cue.displayLabel} · $percent%",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        NeoOutlinedButton(
                            onClick = { PrompterSession.seekToCue(cue) },
                            contentPadding = compactPadding(),
                        ) {
                            Text(
                                "Jump",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                if (PrompterSession.cues.size > MAX_CUE_ROWS) {
                    Text(
                        text = "+${PrompterSession.cues.size - MAX_CUE_ROWS} more cues",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    TwoColumn(wide = wide, left = left, right = right)
}

@Composable
private fun WindowSettings(
    wide: Boolean,
    pipSupported: Boolean,
    overlayRunning: Boolean,
    onExit: () -> Unit,
    onEnterPip: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
) {
    val capabilities = LocalDeviceCapabilities.current
    val left: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (pipSupported && capabilities.showPictureInPictureEntry) {
                NeoOutlinedButton(
                    onClick = onEnterPip,
                    modifier = Modifier.weight(1f),
                    contentPadding = compactPadding(),
                ) {
                    Text("Picture-in-picture", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(
                    text = "Picture-in-picture is not available here; the full-screen stage still works.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            NeoOutlinedButton(
                onClick = PrompterSession::requestPresentExternal,
                modifier = Modifier.weight(1f),
                contentPadding = compactPadding(),
            ) {
                Text("External display", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (capabilities.showOverlayEntry) {
                NeoOutlinedButton(
                    onClick = if (overlayRunning) onStopOverlay else onStartOverlay,
                    modifier = Modifier.weight(1f),
                    contentPadding = compactPadding(),
                ) {
                    Text(
                        text = if (overlayRunning) "Stop overlay" else "Transparent overlay",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text =
                        "XR focus stage: system overlays are not available. " +
                            "Use the full-screen stage and the manual colours on the Look tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToggleRow(
            label = "Keep screen awake",
            checked = PrompterSession.keepAwakeEnabled,
            onCheckedChange = PrompterSession::updateKeepAwakeEnabled,
        )
    }
    val right: @Composable () -> Unit = {
        val statusText =
            when {
                capabilities.isXr ->
                    "XR focus stage: system overlay and picture-in-picture are not available " +
                        "on XR. Keep this panel in view; manual foreground and background " +
                        "colours remain available on the Look tab."
                overlayRunning ->
                    "Overlay is live. Open your camera app; touches pass through the script."
                !pipSupported ->
                    "Overlay keeps the script above another app. Picture-in-picture is " +
                        "not available on this device."
                else ->
                    "Overlay keeps the script above another app. Picture-in-picture is the " +
                        "fallback when overlays are blocked."
            }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier.semantics {
                    contentDescription = "Overlay status. $statusText"
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NeoOutlinedButton(
                onClick = {
                    PrompterSession.restart()
                    PrompterSession.setControlLocked(false)
                },
                modifier = Modifier.weight(1f),
                contentPadding = compactPadding(),
            ) {
                Text("Reset position", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            NeoOutlinedButton(
                onClick = onExit,
                modifier = Modifier.weight(1f),
                contentPadding = compactPadding(),
            ) {
                Text("Exit stage", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TwoColumn(wide = wide, left = left, right = right)
        OverlayAreaEditor(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun TwoColumn(
    wide: Boolean,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                left()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                right()
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            left()
            right()
        }
    }
}

@Composable
private fun ScrubControl(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    defaultValue: Float,
    onValueChange: (Float) -> Unit,
    detail: String? = null,
    decimals: Int = 0,
    percentValue: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    var showInput by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    TrackDialogOpen(showInput)
    val change: (Float) -> Unit = { raw ->
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        val quantized =
            ((clamped / step).roundToInt() * step).coerceIn(
                valueRange.start,
                valueRange.endInclusive,
            )
        onValueChange(quantized)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
                modifier =
                    Modifier
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .combinedClickable(
                            onClick = {
                                inputText =
                                    if (percentValue) {
                                        (value * 100f).roundToInt().toString()
                                    } else {
                                        String.format(Locale.US, "%.${decimals}f", value)
                                    }
                                showInput = true
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onValueChange(defaultValue)
                            },
                        ).semantics {
                            contentDescription = a11yLabel("$label value", "Tap to edit", valueText)
                            role = Role.Button
                            customActions =
                                listOf(
                                    CustomAccessibilityAction("Reset to default") {
                                        onValueChange(defaultValue)
                                        true
                                    },
                                )
                        },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val decreaseInteraction = remember { MutableInteractionSource() }
            NeoOutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    change(value - step)
                },
                modifier =
                    Modifier
                        .size(A11y.MIN_TOUCH_TARGET_DP.dp)
                        .a11yFocusRing(decreaseInteraction)
                        .semantics { contentDescription = "Decrease $label" },
                interactionSource = decreaseInteraction,
                contentPadding = PaddingValues(0.dp),
            ) {
                Text("−", style = MaterialTheme.typography.titleMedium)
            }
            Slider(
                value = value,
                onValueChange = change,
                valueRange = valueRange,
                modifier =
                    Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "$label slider"
                            stateDescription = valueText
                        },
            )
            val increaseInteraction = remember { MutableInteractionSource() }
            NeoOutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    change(value + step)
                },
                modifier =
                    Modifier
                        .size(A11y.MIN_TOUCH_TARGET_DP.dp)
                        .a11yFocusRing(increaseInteraction)
                        .semantics { contentDescription = "Increase $label" },
                interactionSource = increaseInteraction,
                contentPadding = PaddingValues(0.dp),
            ) {
                Text("+", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showInput) {
        AlertDialog(
            onDismissRequest = { showInput = false },
            modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
            shape = NeoDialogShape,
            containerColor = Neo.White,
            tonalElevation = 0.dp,
            titleContentColor = Neo.Ink,
            textContentColor = Neo.Ink,
            title = { Text("Set $label", modifier = Modifier.semantics { heading() }) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    singleLine = true,
                    label = { Text("Enter $label") },
                    keyboardOptions =
                        androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                        ),
                    suffix = { Text(if (percentValue) "%" else "") },
                )
            },
            confirmButton = {
                NeoButton(
                    onClick = {
                        inputText.toFloatOrNull()?.let { parsed ->
                            change(if (percentValue) parsed / 100f else parsed)
                        }
                        showInput = false
                    },
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                NeoOutlinedButton(onClick = { showInput = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { isTraversalGroup = true },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEachIndexed { index, option ->
                FilterChip(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    label = {
                        Text(option, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp),
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .a11ySemantics(label, state = if (checked) "On" else "Off"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ToggleButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonModifier =
        modifier.semantics {
            contentDescription = label
            this.selected = selected
        }
    if (selected) {
        NeoButton(onClick = onClick, modifier = buttonModifier, contentPadding = compactPadding()) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        NeoOutlinedButton(onClick = onClick, modifier = buttonModifier, contentPadding = compactPadding()) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun <T> ColorPicker(
    label: String,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    colorFor: (T) -> Color,
    onSelect: (T) -> Unit,
    customSelected: Boolean = false,
    customColor: Color? = null,
    onCustom: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { isTraversalGroup = true },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val optionLabel = labelFor(option)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // The visual swatch stays 34dp; the surrounding hit area is full-height
                    // and column-width so dense rows never overlap the 48dp targets.
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp)
                                .clip(RoundedCornerShape(NeoCornerMedium))
                                .background(Neo.White)
                                .border(
                                    1.5.dp,
                                    if (isSelected) Neo.Ink else Neo.SubtleBorder,
                                    RoundedCornerShape(NeoCornerMedium),
                                )
                                .clickable { onSelect(option) }
                                .semantics {
                                    contentDescription = optionLabel
                                    this.selected = isSelected
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colorFor(option))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color =
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                        shape = CircleShape,
                                    ),
                        )
                    }
                    Text(
                        text = optionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (customColor != null && onCustom != null) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp)
                                .clip(RoundedCornerShape(NeoCornerMedium))
                                .background(Neo.White)
                                .border(
                                    1.5.dp,
                                    if (customSelected) Neo.Ink else Neo.SubtleBorder,
                                    RoundedCornerShape(NeoCornerMedium),
                                )
                                .clickable { onCustom() }
                                .semantics {
                                    contentDescription = "Custom colour"
                                    this.selected = customSelected
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(customColor)
                                    .border(
                                        width = if (customSelected) 3.dp else 1.dp,
                                        color =
                                            if (customSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                        shape = CircleShape,
                                    ),
                        )
                    }
                    Text(
                        text = "Custom",
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (customSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LockedBadge(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp)
                .semantics {
                    contentDescription = "Locked. Long press anywhere to unlock."
                    liveRegion = LiveRegionMode.Polite
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Unlock") {
                                onUnlock()
                                true
                            },
                        )
                }.combinedClickable(
                    onClick = { },
                    onLongClick = onUnlock,
                ),
        color = Neo.Yellow,
        shape = MaterialTheme.shapes.large,
    ) {
        Text(
            text = "Locked · hold anywhere to unlock",
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            style = MaterialTheme.typography.labelLarge,
            color = Neo.Ink,
        )
    }
}

@Composable
private fun CountdownOverlay(
    remaining: Int,
    onCancel: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClickLabel = "Cancel countdown",
                    onClick = onCancel,
                ).a11yFocusRing(interactionSource)
                .semantics {
                    contentDescription = "Starting in $remaining seconds. Tap to cancel."
                    liveRegion = LiveRegionMode.Polite
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Cancel countdown") {
                                onCancel()
                                true
                            },
                        )
                },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = remaining.toString(),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Black,
                color = Neo.Yellow,
            )
            Text(
                text = "Tap to cancel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EndOverlay(
    onReplay: () -> Unit,
    onExit: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Neo.White,
            shape = MaterialTheme.shapes.large,
            modifier =
                Modifier
                    .widthIn(max = 360.dp)
                    .neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp)
                    .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "End of script",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Finished in ${formatClock(PrompterSession.totalSeconds)}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NeoButton(
                        onClick = onReplay,
                        modifier = Modifier.weight(1f),
                        contentPadding = compactPadding(),
                    ) {
                        Text("Replay")
                    }
                    NeoOutlinedButton(
                        onClick = onExit,
                        modifier = Modifier.weight(1f),
                        contentPadding = compactPadding(),
                    ) {
                        Text("Exit")
                    }
                }
            }
        }
    }
}

private fun StageTextColor.displayName(): String =
    when (this) {
        StageTextColor.WARM_WHITE -> "Warm"
        StageTextColor.WHITE -> "White"
        StageTextColor.AMBER -> "Amber"
        StageTextColor.MINT -> "Mint"
        StageTextColor.INK -> "Ink"
        StageTextColor.CUSTOM -> "Custom"
    }

private fun StageBackground.displayName(): String =
    when (this) {
        StageBackground.BLACK -> "Black"
        StageBackground.CHARCOAL -> "Charcoal"
        StageBackground.NAVY -> "Navy"
        StageBackground.FOREST -> "Forest"
        StageBackground.PAPER -> "Paper"
        StageBackground.CUSTOM -> "Custom"
    }

private fun speedDetail(): String {
    val total = PrompterSession.totalSeconds.coerceAtLeast(1)
    val pxPerSecond =
        if (PrompterSession.contentHeightPx > 0f) {
            PrompterSession.contentHeightPx / total
        } else {
            0f
        }
    return "${pxPerSecond.roundToInt()} px/s · ${formatClock(total)} total"
}

private fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3_600
    val minutes = (safe % 3_600) / 60
    val remainder = safe % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainder)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, remainder)
    }
}

// labelMedium/bodyMedium line height is ~20sp, so 14dp vertical padding keeps
// every button at or above the 48dp minimum touch target.
private fun compactPadding(): PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 14.dp)

private fun tightPadding(): PaddingValues = PaddingValues(horizontal = 4.dp, vertical = 14.dp)

private const val SEEK_SECONDS = 5f

@Composable
private fun CustomColourDialog(
    title: String,
    initialColor: Int,
    editingText: Boolean,
    otherArgb: Int,
    onColorChanged: (Int) -> Unit,
    onDismissRequest: () -> Unit,
) {
    TrackDialogOpen(true)
    val initialHsv =
        remember(initialColor) {
            FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor, it) }
        }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val argb =
        remember(hue, saturation, value) {
            android.graphics.Color.HSVToColor(255, floatArrayOf(hue, saturation, value))
        }
    // Only Neo palette tokens remain here: the old teal/magenta swatches map to
    // Neo.Teal (= Ink) and Neo.Magenta (= Danger); richer colours are still
    // reachable from the hue/saturation/value sliders above.
    val presets = NeoSwatchColors.map { it.toArgb() }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
        shape = NeoDialogShape,
        containerColor = Neo.White,
        tonalElevation = 0.dp,
        titleContentColor = Neo.Ink,
        textContentColor = Neo.Ink,
        confirmButton = {
            NeoButton(onClick = onDismissRequest) { Text("Done") }
        },
        title = {
            Text(
                text = title.uppercase(),
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(NeoPanelShape)
                            .background(Color(argb))
                            .border(3.dp, Neo.Ink, NeoPanelShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = String.format("#%06X", 0xFFFFFF and argb),
                        fontWeight = FontWeight.Black,
                        color =
                            if ((
                                    (argb shr 16 and 0xFF) * 0.2126f +
                                        (argb shr 8 and 0xFF) * 0.7152f +
                                        (argb and 0xFF) * 0.0722f
                                ) > 140f
                            ) {
                                Color.Black
                            } else {
                                Color.White
                            },
                    )
                }
                val fg = if (editingText) argb else otherArgb
                val bg = if (editingText) otherArgb else argb
                if (!meetsWcagAa(fg, bg)) {
                    Text(
                        text = A11y.LOW_CONTRAST_WARNING,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Text(
                    text = "HUE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                Slider(
                    value = hue,
                    onValueChange = { newHue ->
                        hue = newHue
                        onColorChanged(android.graphics.Color.HSVToColor(255, floatArrayOf(newHue, saturation, value)))
                    },
                    valueRange = 0f..360f,
                    modifier =
                        Modifier.semantics {
                            contentDescription = "Hue slider"
                            stateDescription = "${hue.roundToInt()} degrees"
                        },
                )
                Text(
                    text = "SATURATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                Slider(
                    value = saturation,
                    onValueChange = { newSat ->
                        saturation = newSat
                        onColorChanged(android.graphics.Color.HSVToColor(255, floatArrayOf(hue, newSat, value)))
                    },
                    valueRange = 0f..1f,
                    modifier =
                        Modifier.semantics {
                            contentDescription = "Saturation slider"
                            stateDescription = "${(saturation * 100f).roundToInt()} percent"
                        },
                )
                Text(
                    text = "VALUE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                Slider(
                    value = value,
                    onValueChange = { newValue ->
                        value = newValue
                        onColorChanged(android.graphics.Color.HSVToColor(255, floatArrayOf(hue, saturation, newValue)))
                    },
                    valueRange = 0f..1f,
                    modifier =
                        Modifier.semantics {
                            contentDescription = "Value slider"
                            stateDescription = "${(value * 100f).roundToInt()} percent"
                        },
                )
                Text(
                    text = "PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth().semantics { isTraversalGroup = true },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.take(4).forEach { preset ->
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp)
                                    .clickable {
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(preset, hsv)
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        value = hsv[2]
                                        onColorChanged(preset)
                                    }.semantics {
                                        contentDescription =
                                            "Colour preset #${String.format("%06X", 0xFFFFFF and preset)}"
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(NeoCornerSmall))
                                        .background(Color(preset))
                                        .border(2.dp, Neo.Ink, RoundedCornerShape(NeoCornerSmall)),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().semantics { isTraversalGroup = true },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.drop(4).forEach { preset ->
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = A11y.MIN_TOUCH_TARGET_DP.dp)
                                    .clickable {
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(preset, hsv)
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        value = hsv[2]
                                        onColorChanged(preset)
                                    }.semantics {
                                        contentDescription =
                                            "Colour preset #${String.format("%06X", 0xFFFFFF and preset)}"
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(NeoCornerSmall))
                                        .background(Color(preset))
                                        .border(2.dp, Neo.Ink, RoundedCornerShape(NeoCornerSmall)),
                            )
                        }
                    }
                }
            }
        },
    )
}
