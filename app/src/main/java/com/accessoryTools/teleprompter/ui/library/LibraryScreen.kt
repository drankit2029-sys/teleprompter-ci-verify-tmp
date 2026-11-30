package com.accessoryTools.teleprompter.ui.library

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.accessoryTools.teleprompter.BuildConfig
import com.accessoryTools.teleprompter.ads.BannerAdSlot
import com.accessoryTools.teleprompter.data.LibrarySort
import com.accessoryTools.teleprompter.data.Script
import com.accessoryTools.teleprompter.data.ScriptImportException
import com.accessoryTools.teleprompter.data.filterScripts
import com.accessoryTools.teleprompter.data.formatDuration
import com.accessoryTools.teleprompter.data.readingSeconds
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.ui.ActionDropdownMenu
import com.accessoryTools.teleprompter.ui.EditTagsDialog
import com.accessoryTools.teleprompter.ui.MoveToFolderDialog
import com.accessoryTools.teleprompter.ui.Neo
import com.accessoryTools.teleprompter.ui.NeoButtonShape
import com.accessoryTools.teleprompter.ui.NeoCornerDialog
import com.accessoryTools.teleprompter.ui.NeoCornerExtraLarge
import com.accessoryTools.teleprompter.ui.NeoCornerLarge
import com.accessoryTools.teleprompter.ui.NeoCornerMedium
import com.accessoryTools.teleprompter.ui.NeoDialogShape
import com.accessoryTools.teleprompter.ui.NeoMenuShape
import com.accessoryTools.teleprompter.ui.NeoPanel
import com.accessoryTools.teleprompter.ui.NewFolderDialog
import com.accessoryTools.teleprompter.ui.SheetAction
import com.accessoryTools.teleprompter.ui.a11yFocusRing
import com.accessoryTools.teleprompter.ui.a11yLabel
import com.accessoryTools.teleprompter.ui.a11yTouchTarget
import com.accessoryTools.teleprompter.ui.isCompactWidthScreen
import com.accessoryTools.teleprompter.ui.isShortLandscape
import com.accessoryTools.teleprompter.ui.neoFrame
import com.accessoryTools.teleprompter.ui.neoMenuItem
import com.accessoryTools.teleprompter.ui.neoShadow
import com.accessoryTools.teleprompter.ui.rememberWindowWidthDp
import com.accessoryTools.teleprompter.ui.wheelScroll
import kotlinx.coroutines.launch

private val LibraryWideBreakpoint = 760.dp
private val LibraryMaxWidth = 1240.dp
private val CardMinWidth = 310.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    scripts: List<Script>,
    loading: Boolean,
    initialSort: LibrarySort,
    initialFavoritesOnly: Boolean,
    onSortChanged: (LibrarySort) -> Unit,
    onFavoritesChanged: (Boolean) -> Unit,
    onNewScript: () -> Unit,
    onOpenScript: (String) -> Unit,
    onPresent: (Script) -> Unit,
    onToggleFavorite: (Script) -> Unit,
    onDuplicate: (Script) -> Unit,
    onShare: (Script) -> Unit,
    onDelete: (Script) -> Unit,
    onRestore: (String) -> Unit,
    onSettings: () -> Unit,
    onImportUris: suspend (List<Uri>) -> Pair<Int, List<String>>,
    onImportClipboard: suspend () -> Boolean,
    onExportPdf: suspend (Script, Uri) -> Unit = { _, _ -> },
    onSharePdf: (Script) -> Unit = {},
    folders: List<String> = emptyList(),
    tags: List<String> = emptyList(),
    onSetFolder: (Script, String?) -> Unit = { _, _ -> },
    onAddTag: (Script, String) -> Unit = { _, _ -> },
    onRemoveTag: (Script, String) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var query by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(initialSort) }
    var favoritesOnly by rememberSaveable { mutableStateOf(initialFavoritesOnly) }
    var recentOnly by rememberSaveable { mutableStateOf(false) }
    var folderFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var tagFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<Script?>(null) }
    var tagsTarget by remember { mutableStateOf<Script?>(null) }
    var showNewFolder by remember { mutableStateOf(false) }
    var pdfExportTarget by remember { mutableStateOf<Script?>(null) }

    LaunchedEffect(initialSort, initialFavoritesOnly) {
        sort = initialSort
        favoritesOnly = initialFavoritesOnly
    }

    val visibleScripts by remember(scripts, query, favoritesOnly, recentOnly, folderFilter, tagFilter, sort) {
        derivedStateOf {
            filterScripts(
                scripts = scripts,
                query = query,
                favoritesOnly = favoritesOnly,
                folder = folderFilter,
                tag = tagFilter,
                sort = sort,
                recentOnly = recentOnly,
            )
        }
    }

    val hasActiveFilters =
        query.isNotBlank() || favoritesOnly || recentOnly || folderFilter != null || tagFilter != null

    /**
     * The Recent view forces "Recently read". Leaving it (toggle off or Clear)
     * returns to the normal "Recently edited" order so the library never looks
     * like it is still filtered.
     */
    fun leaveRecentView() {
        if (sort == LibrarySort.RECENT) {
            sort = LibrarySort.UPDATED
            onSortChanged(sort)
        }
    }

    fun toggleRecent() {
        if (!recentOnly && sort != LibrarySort.RECENT) {
            sort = LibrarySort.RECENT
            onSortChanged(sort)
        }
        recentOnly = !recentOnly
        if (!recentOnly) {
            leaveRecentView()
        }
    }

    fun clearFilters() {
        query = ""
        favoritesOnly = false
        recentOnly = false
        leaveRecentView()
        folderFilter = null
        tagFilter = null
        onFavoritesChanged(false)
    }

    fun showError(error: Throwable) {
        val message = (error as? ScriptImportException)?.message ?: "Could not import the selected file."
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isEmpty()) return@rememberLauncherForActivityResult
            importing = true
            scope.launch {
                runCatching { onImportUris(uris) }
                    .onSuccess { (count, errors) ->
                        when {
                            count > 0 ->
                                snackbarHostState.showSnackbar(
                                    if (count == 1) "Imported 1 script" else "Imported $count scripts",
                                )
                            errors.isNotEmpty() ->
                                snackbarHostState.showSnackbar(errors.first())
                            else ->
                                snackbarHostState.showSnackbar("Could not import the selected file(s).")
                        }
                    }.onFailure(::showError)
                importing = false
            }
        }

    fun startImport() {
        if (importing) return
        importLauncher.launch(
            arrayOf(
                "text/plain",
                "text/markdown",
                "text/html",
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.oasis.opendocument.text",
                "application/rtf",
                "application/octet-stream",
            ),
        )
    }

    val pdfExportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            val target = pdfExportTarget
            pdfExportTarget = null
            if (uri != null && target != null) {
                scope.launch {
                    runCatching { onExportPdf(target, uri) }
                        .onSuccess { snackbarHostState.showSnackbar("PDF exported") }
                        .onFailure {
                            snackbarHostState.showSnackbar(
                                "Export failed: ${it.message ?: "unknown error"}",
                            )
                        }
                }
            }
        }

    fun startPaste() {
        if (pasting) return
        pasting = true
        scope.launch {
            runCatching { onImportClipboard() }
                .onSuccess { imported ->
                    snackbarHostState.showSnackbar(
                        if (imported) "Pasted script from clipboard" else "Clipboard is empty",
                    )
                }.onFailure(::showError)
            pasting = false
        }
    }

    fun deleteWithUndo(script: Script) {
        onDelete(script)
        scope.launch {
            val result =
                snackbarHostState.showSnackbar(
                    message = "Deleted ${script.title}",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) {
                onRestore(script.id)
            }
        }
    }

    val windowWidth = rememberWindowWidthDp()
    val compactWidth = isCompactWidthScreen()
    val shortLandscape = isShortLandscape()
    val wide = windowWidth >= LibraryWideBreakpoint
    val gridState = rememberLazyGridState()
    val isScrolling by remember { derivedStateOf { gridState.isScrollInProgress } }
    val showHeader by remember(compactWidth, searchFocused) {
        derivedStateOf {
            if (!compactWidth) {
                true
            } else {
                !searchFocused && gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 64
            }
        }
    }

    Scaffold(
        containerColor = Neo.Paper,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            BannerAdSlot(
                enabled = !importing && !pasting && !searchFocused,
                rotationDeferred = isScrolling,
            )
        },
        floatingActionButton = {
            if (!shortLandscape) {
                Box(
                    modifier =
                        if (BuildConfig.AD_FREE) {
                            Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                ),
                            )
                        } else {
                            Modifier
                        },
                ) {
                    NeoFab(
                        busy = importing || pasting,
                        onClick = { showCreateSheet = true },
                    )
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
            if (shortLandscape) {
                val railScroll = rememberScrollState()
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .width(248.dp)
                                .fillMaxHeight()
                                .verticalScroll(railScroll)
                                .wheelScroll(railScroll),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LibraryHeader(
                            count = scripts.size,
                            compact = true,
                            onSettings = onSettings,
                        )
                        NeoSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            onFocusChange = { searchFocused = it },
                        )
                        NeoPrimaryButton(
                            label = "New script",
                            icon = Icons.Default.Add,
                            onClick = { showCreateSheet = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FilterChipStrip(
                            favoritesOnly = favoritesOnly,
                            onFavoritesToggle = {
                                favoritesOnly = !favoritesOnly
                                onFavoritesChanged(favoritesOnly)
                            },
                            recentOnly = recentOnly,
                            onRecentToggle = ::toggleRecent,
                            sort = sort,
                            onSortChange = {
                                sort = it
                                onSortChanged(it)
                            },
                            folders = folders,
                            selectedFolder = folderFilter,
                            onFolderSelected = { folderFilter = it },
                            onNewFolder = { showNewFolder = true },
                            tags = tags,
                            selectedTag = tagFilter,
                            onTagSelected = { tagFilter = it },
                            hasActiveFilters = hasActiveFilters,
                            onClearFilters = ::clearFilters,
                        )
                    }
                    LibraryGridContent(
                        scripts = scripts,
                        visibleScripts = visibleScripts,
                        loading = loading,
                        hasActiveFilters = hasActiveFilters,
                        gridState = gridState,
                        minCardWidth = 232.dp,
                        onClearFilters = ::clearFilters,
                        onNewScript = onNewScript,
                        onImport = ::startImport,
                        onPaste = ::startPaste,
                        onOpenScript = onOpenScript,
                        onPresent = onPresent,
                        onToggleFavorite = onToggleFavorite,
                        onDuplicate = onDuplicate,
                        onShare = onShare,
                        onSharePdf = onSharePdf,
                        onExportPdf = { script ->
                            pdfExportTarget = script
                            pdfExportLauncher.launch(pdfFileName(script.title))
                        },
                        onDelete = ::deleteWithUndo,
                        onMoveToFolder = { moveTarget = it },
                        onEditTags = { tagsTarget = it },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = LibraryMaxWidth)
                            .padding(horizontal = if (wide) 24.dp else 16.dp),
                ) {
                    AnimatedVisibility(
                        visible = showHeader,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        LibraryHeader(
                            count = scripts.size,
                            compact = compactWidth,
                            onSettings = onSettings,
                            modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
                        )
                    }
                    NeoSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        onFocusChange = { searchFocused = it },
                        modifier = Modifier.padding(top = if (showHeader) 0.dp else 10.dp, bottom = 10.dp),
                    )
                    FilterChipStrip(
                        favoritesOnly = favoritesOnly,
                        onFavoritesToggle = {
                            favoritesOnly = !favoritesOnly
                            onFavoritesChanged(favoritesOnly)
                        },
                        recentOnly = recentOnly,
                        onRecentToggle = ::toggleRecent,
                        sort = sort,
                        onSortChange = {
                            sort = it
                            onSortChanged(it)
                        },
                        folders = folders,
                        selectedFolder = folderFilter,
                        onFolderSelected = { folderFilter = it },
                        onNewFolder = { showNewFolder = true },
                        tags = tags,
                        selectedTag = tagFilter,
                        onTagSelected = { tagFilter = it },
                        hasActiveFilters = hasActiveFilters,
                        onClearFilters = ::clearFilters,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    LibraryGridContent(
                        scripts = scripts,
                        visibleScripts = visibleScripts,
                        loading = loading,
                        hasActiveFilters = hasActiveFilters,
                        gridState = gridState,
                        minCardWidth = if (wide) CardMinWidth else 340.dp,
                        onClearFilters = ::clearFilters,
                        onNewScript = onNewScript,
                        onImport = ::startImport,
                        onPaste = ::startPaste,
                        onOpenScript = onOpenScript,
                        onPresent = onPresent,
                        onToggleFavorite = onToggleFavorite,
                        onDuplicate = onDuplicate,
                        onShare = onShare,
                        onSharePdf = onSharePdf,
                        onExportPdf = { script ->
                            pdfExportTarget = script
                            pdfExportLauncher.launch(pdfFileName(script.title))
                        },
                        onDelete = ::deleteWithUndo,
                        onMoveToFolder = { moveTarget = it },
                        onEditTags = { tagsTarget = it },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
            modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
            containerColor = Neo.White,
            contentColor = Neo.Ink,
            shape = NeoDialogShape,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Create script",
                    style = MaterialTheme.typography.titleMedium,
                    color = Neo.Ink,
                    modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
                )
                CreateSheetRow(
                    title = "Blank script",
                    subtitle = "Start writing in the editor with autosave",
                    icon = Icons.Default.Edit,
                    highlighted = true,
                    onClick = {
                        showCreateSheet = false
                        onNewScript()
                    },
                )
                CreateSheetRow(
                    title = "Paste from clipboard",
                    subtitle = "Turn copied text into a ready-to-present script",
                    icon = Icons.Default.Add,
                    onClick = {
                        showCreateSheet = false
                        startPaste()
                    },
                )
                CreateSheetRow(
                    title = "Import file",
                    subtitle = "TXT, Markdown, HTML, DOCX, ODT, RTF, or PDF",
                    icon = Icons.Default.Send,
                    onClick = {
                        showCreateSheet = false
                        startImport()
                    },
                )
            }
        }
    }

    moveTarget?.let { target ->
        MoveToFolderDialog(
            script = target,
            folders = folders,
            onDismiss = { moveTarget = null },
            onSave = { folder ->
                onSetFolder(target, folder)
                moveTarget = null
            },
        )
    }

    tagsTarget?.let { target ->
        EditTagsDialog(
            script = target,
            onDismiss = { tagsTarget = null },
            onAddTag = { tag -> onAddTag(target, tag) },
            onRemoveTag = { tag -> onRemoveTag(target, tag) },
        )
    }

    if (showNewFolder) {
        NewFolderDialog(
            scripts = scripts,
            onDismiss = { showNewFolder = false },
            onCreate = { folder, script ->
                onSetFolder(script, folder)
                folderFilter = folder
                showNewFolder = false
            },
        )
    }
}

@Composable
private fun LibraryHeader(
    count: Int,
    compact: Boolean,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Teleprompter",
                style =
                    if (compact) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                color = Neo.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (count == 1) "1 script on device" else "$count scripts on device",
                style = MaterialTheme.typography.bodySmall,
                color = Neo.MutedInk,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        NeoSquareIconButton(
            icon = Icons.Default.Settings,
            contentDescription = a11yLabel("Settings", "button"),
            onClick = onSettings,
        )
    }
}

@Composable
private fun NeoSquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(NeoCornerMedium)
    Box(modifier = modifier.neoFrame(cornerRadius = NeoCornerMedium, borderWidth = 2.dp, shadowOffset = 2.dp)) {
        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .clip(shape)
                    .background(Neo.White)
                    .a11yFocusRing()
                    .clickable(
                        role = Role.Button,
                        onClick = onClick,
                    )
                    .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Neo.Ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NeoSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(shape)
                .background(Neo.White)
                .border(2.dp, Neo.Ink, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = Neo.MutedInk,
            modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search titles and scripts…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Neo.MutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Neo.Ink),
                cursorBrush = SolidColor(Neo.Ink),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChange(it.isFocused) }
                        .semantics { contentDescription = "Search scripts" },
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Neo.SoftSurface)
                        .clickable(
                            role = Role.Button,
                            onClick = { onQueryChange("") },
                        )
                        .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = Neo.Ink,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterChipStrip(
    favoritesOnly: Boolean,
    onFavoritesToggle: () -> Unit,
    recentOnly: Boolean,
    onRecentToggle: () -> Unit,
    sort: LibrarySort,
    onSortChange: (LibrarySort) -> Unit,
    folders: List<String>,
    selectedFolder: String?,
    onFolderSelected: (String?) -> Unit,
    onNewFolder: () -> Unit,
    tags: List<String>,
    selectedTag: String?,
    onTagSelected: (String?) -> Unit,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var folderMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var moreTagsOpen by remember { mutableStateOf(false) }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeoFilterPill(
            label = "Favorites",
            selected = favoritesOnly,
            leadingIcon = if (favoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            onClick = onFavoritesToggle,
        )

        NeoFilterPill(
            label = "Recent",
            selected = recentOnly,
            onClick = onRecentToggle,
        )

        Box {
            NeoFilterPill(
                label = selectedFolder?.let { "Folder: $it" } ?: "Folder",
                selected = selectedFolder != null,
                trailingDropdown = true,
                onClick = { folderMenuOpen = true },
            )
            DropdownMenu(
                expanded = folderMenuOpen,
                onDismissRequest = { folderMenuOpen = false },
                modifier = Modifier,
                shape = NeoMenuShape,
                containerColor = Neo.White,
                tonalElevation = 0.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(2.dp, Neo.Ink),
            ) {
                DropdownMenuItem(
                    modifier = Modifier.neoMenuItem(),
                    text = { Text("All folders") },
                    onClick = {
                        onFolderSelected(null)
                        folderMenuOpen = false
                    },
                )
                folders.forEach { folder ->
                    DropdownMenuItem(
                        modifier = Modifier.neoMenuItem(),
                        text = { Text(folder) },
                        onClick = {
                            onFolderSelected(folder)
                            folderMenuOpen = false
                        },
                    )
                }
                HorizontalDivider(color = Neo.SubtleBorder)
                DropdownMenuItem(
                    modifier = Modifier.neoMenuItem(),
                    text = { Text("New folder…", fontWeight = FontWeight.Bold) },
                    onClick = {
                        folderMenuOpen = false
                        onNewFolder()
                    },
                )
            }
        }

        val inlineTags = tags.take(3)
        inlineTags.forEach { tag ->
            val active = selectedTag.equals(tag, ignoreCase = true)
            NeoFilterPill(
                label = "#$tag",
                selected = active,
                onClick = { onTagSelected(if (active) null else tag) },
            )
        }

        if (tags.size > inlineTags.size) {
            Box {
                val extraActive = selectedTag != null && inlineTags.none { it.equals(selectedTag, ignoreCase = true) }
                NeoFilterPill(
                    label = if (extraActive) "#$selectedTag" else "+${tags.size - inlineTags.size} tags",
                    selected = extraActive,
                    trailingDropdown = true,
                    onClick = { moreTagsOpen = true },
                )
                DropdownMenu(
                    expanded = moreTagsOpen,
                    onDismissRequest = { moreTagsOpen = false },
                    modifier = Modifier,
                    shape = NeoMenuShape,
                    containerColor = Neo.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(2.dp, Neo.Ink),
                ) {
                    DropdownMenuItem(
                        modifier = Modifier.neoMenuItem(),
                        text = { Text("All tags") },
                        onClick = {
                            onTagSelected(null)
                            moreTagsOpen = false
                        },
                    )
                    tags.forEach { tag ->
                        DropdownMenuItem(
                            modifier = Modifier.neoMenuItem(),
                            text = { Text("#$tag") },
                            onClick = {
                                onTagSelected(tag)
                                moreTagsOpen = false
                            },
                        )
                    }
                }
            }
        }

        Box {
            NeoFilterPill(
                label = sort.label,
                selected = false,
                trailingDropdown = true,
                onClick = { sortMenuOpen = true },
            )
            DropdownMenu(
                expanded = sortMenuOpen,
                onDismissRequest = { sortMenuOpen = false },
                modifier = Modifier,
                shape = NeoMenuShape,
                containerColor = Neo.White,
                tonalElevation = 0.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(2.dp, Neo.Ink),
            ) {
                LibrarySort.entries.forEach { option ->
                    DropdownMenuItem(
                        modifier = Modifier.neoMenuItem(),
                        text = {
                            Text(
                                text = option.label,
                                fontWeight = if (option == sort) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSortChange(option)
                            sortMenuOpen = false
                        },
                    )
                }
            }
        }

        if (hasActiveFilters) {
            NeoFilterPill(
                label = "Clear",
                selected = false,
                leadingIcon = Icons.Default.Close,
                subtle = true,
                onClick = onClearFilters,
            )
        }
    }
}

@Composable
private fun NeoFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    trailingDropdown: Boolean = false,
    subtle: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    val bg =
        when {
            selected -> Neo.Yellow
            subtle -> Neo.SoftSurface
            else -> Neo.White
        }
    val borderColor = if (selected || !subtle) Neo.Ink else Neo.SubtleBorder
    val borderWidth = if (selected) 2.dp else 1.5.dp

    Box(modifier = Modifier.padding(end = if (selected) 2.dp else 0.dp, bottom = if (selected) 2.dp else 0.dp)) {
        if (selected) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .offset(x = 2.dp, y = 2.dp)
                        .clip(shape)
                        .background(Neo.Ink),
            )
        }
        Row(
            modifier =
                Modifier
                    .heightIn(min = 36.dp)
                    .clip(shape)
                    .background(bg)
                    .border(borderWidth, borderColor, shape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .semantics {
                        stateDescription = if (selected) "Selected" else "Not selected"
                    },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = Neo.Ink,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Neo.Ink,
                maxLines = 1,
            )
            if (trailingDropdown) {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = Neo.Ink,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryGridContent(
    scripts: List<Script>,
    visibleScripts: List<Script>,
    loading: Boolean,
    hasActiveFilters: Boolean,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    minCardWidth: androidx.compose.ui.unit.Dp,
    onClearFilters: () -> Unit,
    onNewScript: () -> Unit,
    onImport: () -> Unit,
    onPaste: () -> Unit,
    onOpenScript: (String) -> Unit,
    onPresent: (Script) -> Unit,
    onToggleFavorite: (Script) -> Unit,
    onDuplicate: (Script) -> Unit,
    onShare: (Script) -> Unit,
    onSharePdf: (Script) -> Unit,
    onExportPdf: (Script) -> Unit,
    onDelete: (Script) -> Unit,
    onMoveToFolder: (Script) -> Unit,
    onEditTags: (Script) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        loading && scripts.isEmpty() -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Neo.Ink)
            }
        }

        visibleScripts.isEmpty() -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                EmptyLibrary(
                    hasAnyScripts = scripts.isNotEmpty(),
                    hasActiveFilters = hasActiveFilters,
                    onClearFilters = onClearFilters,
                    onNewScript = onNewScript,
                    onImport = onImport,
                    onPaste = onPaste,
                )
            }
        }

        else -> {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = minCardWidth),
                modifier = modifier,
                contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visibleScripts, key = { it.id }) { script ->
                    ScriptCard(
                        script = script,
                        onOpen = { onOpenScript(script.id) },
                        onPresent = { onPresent(script) },
                        onToggleFavorite = { onToggleFavorite(script) },
                        onDuplicate = { onDuplicate(script) },
                        onShare = { onShare(script) },
                        onSharePdf = { onSharePdf(script) },
                        onExportPdf = { onExportPdf(script) },
                        onDelete = { onDelete(script) },
                        onMoveToFolder = { onMoveToFolder(script) },
                        onEditTags = { onEditTags(script) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScriptCard(
    script: Script,
    onOpen: () -> Unit,
    onPresent: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onSharePdf: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit,
    onMoveToFolder: () -> Unit,
    onEditTags: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val preview =
        remember(script.content) {
            script.content
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(3)
                .joinToString(" ")
        }
    val isEmptyDraft = script.words == 0

    NeoPanel(
        color = Neo.White,
        borderWidth = 2.dp,
        shadowOffset = 3.dp,
        contentPadding = 14.dp,
        cornerRadius = 12.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .a11yFocusRing()
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClickLabel = "Edit ${script.title}",
                    onClick = onOpen,
                ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = script.title.ifBlank { "Untitled script" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Neo.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = metadata(script),
                        style = MaterialTheme.typography.bodySmall,
                        color = Neo.MutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier =
                        Modifier
                            .size(36.dp)
                            .semantics {
                                contentDescription =
                                    if (script.favorite) "Remove from favorites" else "Add to favorites"
                            },
                ) {
                    Icon(
                        imageVector = if (script.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (script.favorite) Neo.Danger else Neo.MutedInk,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier =
                            Modifier
                                .size(36.dp)
                                .semantics { contentDescription = "More actions for ${script.title}" },
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = null,
                            tint = Neo.Ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    ActionDropdownMenu(
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        actions =
                            listOf(
                                SheetAction("Move to folder", null, { menuOpen = false; onMoveToFolder() }),
                                SheetAction("Edit tags", null, { menuOpen = false; onEditTags() }),
                                SheetAction("Duplicate", null, { menuOpen = false; onDuplicate() }),
                                SheetAction("Share", Icons.Default.Share, { menuOpen = false; onShare() }),
                                SheetAction("Share PDF", Icons.Default.Send, { menuOpen = false; onSharePdf() }),
                                SheetAction("Export PDF", null, { menuOpen = false; onExportPdf() }),
                                SheetAction(
                                    label = "Delete",
                                    icon = Icons.Default.Delete,
                                    onClick = { menuOpen = false; onDelete() },
                                    dividerBefore = true,
                                ),
                            ),
                    )
                }
            }

            if (preview.isNotEmpty()) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = Neo.Ink.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = "Empty draft — tap card to start writing",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = Neo.MutedInk,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    script.folder?.let { folder ->
                        MetaTagPill(text = folder)
                    }
                    val visibleTags = script.tags.take(3)
                    visibleTags.forEach { tag ->
                        MetaTagPill(text = "#$tag")
                    }
                    if (script.tags.size > visibleTags.size) {
                        MetaTagPill(text = "+${script.tags.size - visibleTags.size}")
                    }
                }

                if (isEmptyDraft) {
                    OutlinedButton(
                        onClick = onOpen,
                        modifier =
                            Modifier
                                .heightIn(min = 38.dp)
                                .neoFrame(cornerRadius = NeoCornerMedium, borderWidth = 0.dp),
                        shape = NeoButtonShape,
                        border = BorderStroke(1.5.dp, Neo.SubtleBorder),
                        colors =
                            ButtonDefaults.outlinedButtonColors(
                                containerColor = Neo.SoftSurface,
                                contentColor = Neo.MutedInk,
                            ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    NeoPrimaryButton(
                        label = "Present",
                        icon = Icons.Default.PlayArrow,
                        onClick = onPresent,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaTagPill(text: String) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Neo.SoftSurface)
                .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Neo.Ink.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NeoPrimaryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(NeoCornerMedium)
    Box(modifier = modifier.neoFrame(cornerRadius = NeoCornerMedium, borderWidth = 2.dp, shadowOffset = 2.dp)) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = 38.dp)
                    .clip(shape)
                    .background(Neo.Yellow)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Neo.Ink,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Neo.Ink,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NeoFab(
    busy: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(NeoCornerExtraLarge)
    Box(modifier = Modifier.neoFrame(cornerRadius = NeoCornerExtraLarge, borderWidth = 2.dp)) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = 50.dp)
                    .clip(shape)
                    .background(Neo.Yellow)
                    .a11yFocusRing()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Create, paste, or import a script"
                    }.clickable(role = Role.Button, enabled = !busy, onClick = onClick)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Neo.Ink,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = Neo.Ink,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = if (busy) "Working…" else "New",
                style = MaterialTheme.typography.labelLarge,
                color = Neo.Ink,
            )
        }
    }
}

@Composable
private fun CreateSheetRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(NeoCornerLarge)
    Row(
        modifier =
            Modifier
                .padding(end = 2.dp, bottom = 2.dp)
                .neoShadow(cornerRadius = NeoCornerLarge, offset = 2.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(if (highlighted) Neo.Yellow else Neo.Paper)
                .border(2.dp, Neo.Ink, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Neo.White)
                    .border(1.5.dp, Neo.Ink, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Neo.Ink,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = Neo.Ink)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = Neo.MutedInk)
        }
    }
}

@Composable
private fun EmptyLibrary(
    hasAnyScripts: Boolean,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    onNewScript: () -> Unit,
    onImport: () -> Unit,
    onPaste: () -> Unit,
) {
    NeoPanel(
        color = Neo.White,
        modifier = Modifier.widthIn(max = 420.dp).padding(vertical = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (hasAnyScripts) "No matching scripts" else "No scripts yet",
                style = MaterialTheme.typography.titleMedium,
                color = Neo.Ink,
            )
            Text(
                text =
                    if (hasAnyScripts) {
                        "Try a different search or clear your active filters."
                    } else {
                        "Write a blank script, paste from your clipboard, or import a document."
                    },
                style = MaterialTheme.typography.bodySmall,
                color = Neo.MutedInk,
            )
            if (hasAnyScripts && hasActiveFilters) {
                NeoPrimaryButton(
                    label = "Clear filters",
                    icon = Icons.Default.Close,
                    onClick = onClearFilters,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoPrimaryButton(
                        label = "New script",
                        icon = Icons.Default.Add,
                        onClick = onNewScript,
                    )
                    OutlinedButton(
                        onClick = onImport,
                        modifier = Modifier.neoFrame(cornerRadius = NeoCornerMedium, borderWidth = 0.dp),
                        shape = NeoButtonShape,
                        border = BorderStroke(1.5.dp, Neo.Ink),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Neo.Ink),
                    ) {
                        Text("Import")
                    }
                    OutlinedButton(
                        onClick = onPaste,
                        modifier = Modifier.neoFrame(cornerRadius = NeoCornerMedium, borderWidth = 0.dp),
                        shape = NeoButtonShape,
                        border = BorderStroke(1.5.dp, Neo.Ink),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Neo.Ink),
                    ) {
                        Text("Paste")
                    }
                }
            }
        }
    }
}

private fun pdfFileName(title: String): String =
    title
        .trim()
        .replace(Regex("[^A-Za-z0-9._ -]"), "_")
        .replace(Regex("\\s+"), " ")
        .take(60)
        .ifBlank { "script" } + ".pdf"

private fun metadata(script: Script): String {
    val duration = formatDuration(readingSeconds(script.words, PrompterSession.speedWpm))
    val relative =
        DateUtils.getRelativeTimeSpanString(
            script.updatedAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        )
    return "${script.words} words · $duration · $relative"
}
