package com.accessoryTools.teleprompter.ui.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.accessoryTools.teleprompter.AppInfo
import com.accessoryTools.teleprompter.BuildConfig
import com.accessoryTools.teleprompter.ads.BannerAdSlot
import com.accessoryTools.teleprompter.ads.ConsentManager
import com.accessoryTools.teleprompter.data.DisplayPreset
import com.accessoryTools.teleprompter.data.FootPedalMode
import com.accessoryTools.teleprompter.data.TapZoneMode
import com.accessoryTools.teleprompter.data.VolumeKeyMode
import com.accessoryTools.teleprompter.formfactor.LocalDeviceCapabilities
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.ui.Neo
import com.accessoryTools.teleprompter.ui.NeoButton
import com.accessoryTools.teleprompter.ui.NeoCornerDialog
import com.accessoryTools.teleprompter.ui.NeoCornerExtraLarge
import com.accessoryTools.teleprompter.ui.NeoCornerMedium
import com.accessoryTools.teleprompter.ui.NeoDialogShape
import com.accessoryTools.teleprompter.ui.NeoOutlinedButton
import com.accessoryTools.teleprompter.ui.NeoPanel
import com.accessoryTools.teleprompter.ui.neoFrame
import com.accessoryTools.teleprompter.ui.rememberWindowWidthDp
import com.accessoryTools.teleprompter.ui.wheelScroll
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val SettingsMaxWidth = 900.dp

/** Shared 48dp minimum for all buttons (M3 TextButton/OutlinedButton default to ~40dp). */
private val A11yButton = Modifier.heightIn(min = 48.dp)

@Composable
fun SettingsScreen(
    largeText: Boolean,
    onLargeTextChanged: (Boolean) -> Unit,
    defaultDisplayPreset: DisplayPreset,
    volumeKeyMode: VolumeKeyMode,
    tapZoneMode: TapZoneMode,
    footPedalMode: FootPedalMode,
    onDefaultDisplayPresetChanged: (DisplayPreset) -> Unit,
    onVolumeKeyModeChanged: (VolumeKeyMode) -> Unit,
    onTapZoneModeChanged: (TapZoneMode) -> Unit,
    onFootPedalModeChanged: (FootPedalMode) -> Unit,
    overlayPermissionGranted: Boolean,
    overlayRunning: Boolean,
    projectionActive: Boolean,
    onBack: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onBackup: suspend (Uri) -> Int,
    onRestore: suspend (Uri) -> Int,
    onOpenPrivacyPolicy: () -> Unit,
    onShowPrivacyOptions: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var backingUp by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    val windowWidth = rememberWindowWidthDp()
    val contentMaxWidth = if (windowWidth >= 1280.dp) 1_440.dp else SettingsMaxWidth
    val scroll = rememberScrollState()

    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                scope.launch {
                    backingUp = true
                    runCatching { onBackup(uri) }
                        .onSuccess { count ->
                            snackbarHostState.showSnackbar(
                                if (count == 1) "Backed up 1 script" else "Backed up $count scripts",
                            )
                        }.onFailure {
                            snackbarHostState.showSnackbar("Backup failed: ${it.message ?: "unknown error"}")
                        }
                    backingUp = false
                }
            }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    restoring = true
                    runCatching { onRestore(uri) }
                        .onSuccess { count ->
                            snackbarHostState.showSnackbar(
                                if (count == 1) "Restored 1 script" else "Restored $count scripts",
                            )
                        }.onFailure {
                            snackbarHostState.showSnackbar("Restore failed: ${it.message ?: "unknown error"}")
                        }
                    restoring = false
                }
            }
        }

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            BannerAdSlot(enabled = !backingUp && !restoring)
        },
        topBar = {
            Surface(
                color = Neo.Yellow,
                shape = MaterialTheme.shapes.large,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .background(Neo.Paper)
                                .neoFrame(cornerRadius = NeoCornerMedium, shadowOffset = 2.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Neo.Ink)
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(
                            text = "SETTINGS",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Neo.Ink,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "Reading defaults, overlay, backup, and app info",
                            style = MaterialTheme.typography.labelSmall,
                            color = Neo.Ink.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = contentMaxWidth)
                        .verticalScroll(scroll)
                        .wheelScroll(scroll)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ReadingDefaultsCard(
                    largeText = largeText,
                    onLargeTextChanged = onLargeTextChanged,
                )
                DisplayAndControlsCard(
                    defaultDisplayPreset = defaultDisplayPreset,
                    volumeKeyMode = volumeKeyMode,
                    tapZoneMode = tapZoneMode,
                    footPedalMode = footPedalMode,
                    onDefaultDisplayPresetChanged = onDefaultDisplayPresetChanged,
                    onVolumeKeyModeChanged = onVolumeKeyModeChanged,
                    onTapZoneModeChanged = onTapZoneModeChanged,
                    onFootPedalModeChanged = onFootPedalModeChanged,
                )
                OverlayCard(
                    overlayPermissionGranted = overlayPermissionGranted,
                    overlayRunning = overlayRunning,
                    projectionActive = projectionActive,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onStartOverlay = onStartOverlay,
                    onStopOverlay = onStopOverlay,
                )
                BackupCard(
                    backingUp = backingUp,
                    restoring = restoring,
                    onBackup = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        backupLauncher.launch("teleprompter-backup-$stamp.zip")
                    },
                    onRestore = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                )
                AboutCard(
                    onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                    onShowPrivacyOptions = onShowPrivacyOptions,
                )
                Text(
                    text =
                        "Teleprompter keeps scripts in app-private storage on this device. " +
                            "Scripts stay local; ads are served by Google AdMob in the library and settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DisplayAndControlsCard(
    defaultDisplayPreset: DisplayPreset,
    volumeKeyMode: VolumeKeyMode,
    tapZoneMode: TapZoneMode,
    footPedalMode: FootPedalMode,
    onDefaultDisplayPresetChanged: (DisplayPreset) -> Unit,
    onVolumeKeyModeChanged: (VolumeKeyMode) -> Unit,
    onTapZoneModeChanged: (TapZoneMode) -> Unit,
    onFootPedalModeChanged: (FootPedalMode) -> Unit,
) {
    SettingsCard(title = "Display & controls") {
        Text(
            text = "The default look is used for new scripts. Every script can override it on the Look tab.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingChoiceRow(
            label = "Default display preset",
            options = DisplayPreset.entries.map { it.label },
            selectedIndex = DisplayPreset.entries.indexOf(defaultDisplayPreset),
            onSelect = { onDefaultDisplayPresetChanged(DisplayPreset.entries[it]) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        SettingChoiceRow(
            label = "Volume keys",
            options = VolumeKeyMode.entries.map { it.label },
            selectedIndex = VolumeKeyMode.entries.indexOf(volumeKeyMode),
            onSelect = { onVolumeKeyModeChanged(VolumeKeyMode.entries[it]) },
        )
        SettingChoiceRow(
            label = "Tap on stage",
            options = TapZoneMode.entries.map { it.label },
            selectedIndex = TapZoneMode.entries.indexOf(tapZoneMode),
            onSelect = { onTapZoneModeChanged(TapZoneMode.entries[it]) },
        )
        SettingChoiceRow(
            label = "Foot pedal / remote",
            options = FootPedalMode.entries.map { it.label },
            selectedIndex = FootPedalMode.entries.indexOf(footPedalMode),
            onSelect = { onFootPedalModeChanged(FootPedalMode.entries[it]) },
        )
    }
}

@Composable
private fun SettingChoiceRow(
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { index, option ->
                FilterChip(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    label = { Text(option, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun ReadingDefaultsCard(
    largeText: Boolean,
    onLargeTextChanged: (Boolean) -> Unit,
) {
    SettingsCard(title = "Reading defaults") {
        Text(
            text = "These values apply when you open a script. You can still adjust them on the stage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SliderRow(
            label = "Speed",
            valueLabel = "${PrompterSession.speedWpm.roundToInt()} wpm",
            value = PrompterSession.speedWpm,
            valueRange = 40f..260f,
            steps = 21,
            onValueChange = PrompterSession::updateSpeedWpm,
        )
        SliderRow(
            label = "Text size",
            valueLabel = "${PrompterSession.fontSizeSp.roundToInt()} sp",
            value = PrompterSession.fontSizeSp,
            valueRange = 18f..100f,
            steps = 40,
            onValueChange = PrompterSession::updateFontSizeSp,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Adaptive contrast"
                        stateDescription =
                            if (PrompterSession.adaptiveContrastEnabled) "On" else "Off"
                    },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Adaptive contrast", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "Sample the screen below and pick light or dark text automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = PrompterSession.adaptiveContrastEnabled,
                onCheckedChange = PrompterSession::updateAdaptiveContrastEnabled,
            )
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Large text"
                        stateDescription = if (largeText) "On" else "Off"
                    },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Large text", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text =
                        "Make all text about 25% larger on top of the system font size. " +
                            "Use this when system text scaling is not enough.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = largeText, onCheckedChange = onLargeTextChanged)
        }
    }
}

@Composable
private fun OverlayCard(
    overlayPermissionGranted: Boolean,
    overlayRunning: Boolean,
    projectionActive: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
) {
    SettingsCard(title = "Transparent overlay") {
        val capabilities = LocalDeviceCapabilities.current
        if (!capabilities.showOverlayEntry) {
            Text(
                text =
                    "XR focus stage: system overlays and picture-in-picture are not available " +
                        "on XR. Present your script full-screen instead; manual text and " +
                        "background colours remain available on the stage's Look tab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text =
                    when {
                        overlayRunning && projectionActive -> "Overlay is live with adaptive contrast."
                        overlayRunning -> "Overlay is live with manual high-contrast colors."
                        overlayPermissionGranted -> "Display-over-other-apps permission is granted."
                        else -> "Display-over-other-apps permission is required."
                    },
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (overlayRunning) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (overlayRunning) {
                    NeoButton(onClick = onStopOverlay, modifier = A11yButton) { Text("Stop overlay") }
                } else {
                    NeoButton(
                        onClick = onStartOverlay,
                        enabled = overlayPermissionGranted,
                        modifier = A11yButton,
                    ) {
                        Text("Start overlay")
                    }
                }
                if (!overlayPermissionGranted) {
                    NeoOutlinedButton(onClick = onRequestOverlayPermission, modifier = A11yButton) {
                        Text("Grant permission")
                    }
                }
            }
            Text(
                text =
                    "While the overlay is running, open any camera or third-party app. " +
                        "The script stays above it, touches pass through the text, and the " +
                        "floating bar can be dragged out of the way.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BackupCard(
    backingUp: Boolean,
    restoring: Boolean,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    SettingsCard(title = "Backup and restore") {
        Text(
            text =
                "Back up every script to a ZIP file you choose, or restore a previous " +
                    "backup. Restoring merges scripts and skips exact copies.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NeoOutlinedButton(
                onClick = onBackup,
                enabled = !backingUp && !restoring,
                modifier = A11yButton,
            ) {
                if (backingUp) {
                    CircularProgressIndicator(
                        modifier =
                            Modifier
                                .size(18.dp)
                                .semantics {
                                    contentDescription = "Backing up"
                                    liveRegion = LiveRegionMode.Polite
                                },
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Back up")
                }
            }
            NeoOutlinedButton(
                onClick = onRestore,
                enabled = !backingUp && !restoring,
                modifier = A11yButton,
            ) {
                if (restoring) {
                    CircularProgressIndicator(
                        modifier =
                            Modifier
                                .size(18.dp)
                                .semantics {
                                    contentDescription = "Restoring"
                                    liveRegion = LiveRegionMode.Polite
                                },
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Restore")
                }
            }
        }
    }
}

@Composable
private fun AboutCard(
    onOpenPrivacyPolicy: () -> Unit,
    onShowPrivacyOptions: () -> Unit,
) {
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    SettingsCard(title = "About") {
        Text(
            text = "Teleprompter ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text =
                "Local-first by design. Scripts, settings, and reading progress stay in " +
                    "this app's private storage. There are no accounts or analytics. " +
                    "Ads are served by Google AdMob in the library and settings; ad requests " +
                    "go to Google over the network.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Developer: ${AppInfo.DEVELOPER_NAME} · ${AppInfo.CONTACT_EMAIL}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Imports: TXT, Markdown, HTML, DOCX, ODT, RTF, PDF, and clipboard text.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NeoOutlinedButton(onClick = onOpenPrivacyPolicy, modifier = A11yButton) {
                Text("Privacy policy")
            }
            if (ConsentManager.privacyOptionsRequired) {
                NeoOutlinedButton(onClick = onShowPrivacyOptions, modifier = A11yButton) {
                    Text("Ad privacy options")
                }
            }
            NeoOutlinedButton(onClick = { showPrivacy = true }, modifier = A11yButton) {
                Text("Privacy summary")
            }
            NeoOutlinedButton(onClick = { showLicenses = true }, modifier = A11yButton) {
                Text("Licenses")
            }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
            shape = NeoDialogShape,
            containerColor = Neo.White,
            tonalElevation = 0.dp,
            titleContentColor = Neo.Ink,
            textContentColor = Neo.Ink,
            confirmButton = {
                NeoButton(onClick = { showPrivacy = false }, modifier = A11yButton) {
                    Text("Close")
                }
            },
            title = { Text("Privacy") },
            text = {
                Text(
                    "Teleprompter stores scripts, settings, and reading progress only in " +
                        "this app's private storage on your device. It does not collect " +
                        "analytics or telemetry, and script text is never sent to an ad " +
                        "network.\n\n" +
                        "The library and settings screens request ads from Google AdMob. " +
                        "AdMob may process device information, approximate location, and " +
                        "advertising identifiers according to Google's policies " +
                        "(policies.google.com/technologies/partner-sites). In the EEA, UK, " +
                        "and Switzerland, personalized ads require your consent, which you " +
                        "can change at any time via \"Ad privacy options\". No ads are " +
                        "requested in the editor, while scripts are being saved, or during " +
                        "prompter, picture-in-picture, and transparent-overlay sessions.\n\n" +
                        "Backup and export files are written only where you choose. Android " +
                        "system backup is disabled. The transparent overlay uses Android's " +
                        "display-over-other-apps permission. Adaptive contrast uses screen " +
                        "capture only to estimate scene brightness; frames are processed in " +
                        "memory and are never saved or transmitted.\n\n" +
                        "Removing the app removes its private scripts. Export a backup first " +
                        "if you want to keep them. Full policy: ${AppInfo.PRIVACY_POLICY_URL}",
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
            shape = NeoDialogShape,
            containerColor = Neo.White,
            tonalElevation = 0.dp,
            titleContentColor = Neo.Ink,
            textContentColor = Neo.Ink,
            confirmButton = {
                NeoButton(onClick = { showLicenses = false }, modifier = A11yButton) {
                    Text("Close")
                }
            },
            title = { Text("Licenses") },
            text = {
                Text(
                    "Teleprompter is built with Kotlin, AndroidX, Jetpack Compose, Material " +
                        "Components, Kotlin Coroutines, and AndroidX DataStore, licensed under " +
                        "the Apache License 2.0. Material Icons are provided by Google under " +
                        "the Apache License 2.0.\n\n" +
                        "The Google Mobile Ads SDK and Google User Messaging Platform are used " +
                        "under Google's SDK terms.\n\n" +
                        "Android is a trademark of Google LLC. No analytics or third-party " +
                        "tracking SDKs are included.",
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    NeoPanel(
        modifier = Modifier.fillMaxWidth(),
        color = Neo.White,
        contentPadding = 18.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier =
                Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {
                    contentDescription = label
                    stateDescription = valueLabel
                },
        )
    }
}
