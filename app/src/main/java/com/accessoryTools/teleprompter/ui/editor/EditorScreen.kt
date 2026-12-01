package com.accessoryTools.teleprompter.ui.editor

import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.accessoryTools.teleprompter.data.Bookmark
import com.accessoryTools.teleprompter.data.CueSummary
import com.accessoryTools.teleprompter.data.Script
import com.accessoryTools.teleprompter.data.formatDuration
import com.accessoryTools.teleprompter.data.parseCues
import com.accessoryTools.teleprompter.data.readingSeconds
import com.accessoryTools.teleprompter.data.sanitizeBookmarkLabel
import com.accessoryTools.teleprompter.data.wordCount
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.ui.ActionDropdownMenu
import com.accessoryTools.teleprompter.ui.CARET_IME_BUFFER_DP
import com.accessoryTools.teleprompter.ui.EditTagsDialog
import com.accessoryTools.teleprompter.ui.MoveToFolderDialog
import com.accessoryTools.teleprompter.ui.SheetAction
import com.accessoryTools.teleprompter.ui.a11yFocusRing
import com.accessoryTools.teleprompter.ui.caretClearanceScrollDelta
import com.accessoryTools.teleprompter.ui.Neo
import com.accessoryTools.teleprompter.ui.NeoPanel
import com.accessoryTools.teleprompter.ui.TrackDialogOpen
import com.accessoryTools.teleprompter.ui.rememberWindowWidthDp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val EditorWideBreakpoint = 900.dp

/** M3 TextButton/Button default to ~40dp; force a full 48dp hit area everywhere. */
private val EditorA11yButton = Modifier.heightIn(min = 48.dp)
private val EditorMaxWidth = 1320.dp
private const val MAX_HISTORY = 100
private const val MAX_HISTORY_BYTES = 2_000_000
private const val MAX_MATCH_COUNT = 999

/** M3 OutlinedTextField places its text origin this far below the field's top border. */
private const val EDITOR_TEXT_ORIGIN_INSET_DP = 16f

/** In-session card expansion, keyed by script so returning to a script restores it. */
private val bookmarksExpandedByScript = mutableMapOf<String, Boolean>()

private fun trimmedHistory(list: List<String>): List<String> {
    var bytes = list.sumOf { it.length }
    var trimmed = list
    while (trimmed.size > MAX_HISTORY || bytes > MAX_HISTORY_BYTES) {
        bytes -= trimmed.first().length
        trimmed = trimmed.drop(1)
    }
    return trimmed
}

private enum class SaveStatus(
    val label: String,
) {
    SAVED("Saved"),
    SAVING("Saving…"),
    ERROR("Save failed"),
}

@Composable
fun EditorScreen(
    script: Script,
    onBack: suspend (title: String, content: String) -> Unit,
    onAutosave: suspend (title: String, content: String) -> Unit,
    onPresent: suspend (title: String, content: String) -> Unit,
    onShare: (title: String, content: String) -> Unit,
    onExport: suspend (title: String, content: String, markdown: Boolean, uri: Uri) -> Unit,
    onExportPdf: suspend (title: String, content: String, uri: Uri) -> Unit = { _, _, _ -> },
    onSharePdf: (title: String, content: String) -> Unit = { _, _ -> },
    folders: List<String> = emptyList(),
    onSetFolder: suspend (String?) -> Unit = {},
    onAddTag: suspend (String) -> Unit = {},
    onRemoveTag: suspend (String) -> Unit = {},
    bookmarks: List<Bookmark> = emptyList(),
    onAddBookmark: suspend (label: String, offset: Int) -> Unit = { _, _ -> },
    onRemoveBookmark: suspend (bookmarkId: String) -> Unit = {},
    onRenameBookmark: suspend (bookmarkId: String, label: String) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var title by remember(script.id) { mutableStateOf(script.title) }
    var content by remember(script.id) { mutableStateOf(script.content) }
    var undoStack by remember(script.id) { mutableStateOf<List<String>>(emptyList()) }
    var redoStack by remember(script.id) { mutableStateOf<List<String>>(emptyList()) }
    var saveStatus by remember(script.id) { mutableStateOf(SaveStatus.SAVED) }
    var initialized by remember(script.id) { mutableStateOf(false) }
    var leaving by remember(script.id) { mutableStateOf(false) }
    var showFind by rememberSaveable(script.id) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showMoveDialog by remember(script.id) { mutableStateOf(false) }
    var showTagsDialog by remember(script.id) { mutableStateOf(false) }
    // The stateful text field exposes the live selection/cursor for bookmarks.
    val scriptField = remember(script.id) { TextFieldState(script.content) }
    val scriptFieldFocus = remember { FocusRequester() }
    var showAddBookmark by remember(script.id) { mutableStateOf(false) }
    var bookmarkLabelInput by remember(script.id) { mutableStateOf("") }
    var renameBookmarkId by remember(script.id) { mutableStateOf<String?>(null) }
    var renameLabelInput by remember(script.id) { mutableStateOf("") }
    // Collapsed by default, remembered separately for each script (also across
    // leaving and re-entering the editor in the same app session).
    var bookmarksExpanded by rememberSaveable(script.id) {
        mutableStateOf(bookmarksExpandedByScript[script.id] == true)
    }
    LaunchedEffect(bookmarksExpanded) { bookmarksExpandedByScript[script.id] = bookmarksExpanded }
    val windowWidth = rememberWindowWidthDp()
    val contentMaxWidth = if (windowWidth >= 1280.dp) 2_240.dp else EditorMaxWidth

    // Dynamic IME-aware caret tracking. The content column scrolls (not the
    // Present bar), the IME drives its bottom padding, and the caret is
    // located from the live TextFieldState selection + text layout.
    val density = LocalDensity.current
    val editorScrollState = rememberScrollState()
    val fieldScrollState = rememberScrollState()
    var textLayout by remember(script.id) { mutableStateOf<TextLayoutResult?>(null) }
    var fieldTopPx by remember(script.id) { mutableStateOf(0f) }
    var contentBottomPx by remember(script.id) { mutableStateOf(0f) }
    var appliedExtraScrollPx by remember(script.id) { mutableStateOf(0) }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val caretOffset = scriptField.selection.start.coerceAtMost(scriptField.text.length)
    val caretBottomPx =
        textLayout?.let { layout ->
            val line = layout.getLineForOffset(caretOffset)
            val textInsetPx = with(density) { EDITOR_TEXT_ORIGIN_INSET_DP.dp.toPx() }
            fieldTopPx + textInsetPx + (layout.getLineBottom(line) - fieldScrollState.value)
        } ?: Float.NaN
    val imeBufferPx = if (imeBottomPx > 0) with(density) { CARET_IME_BUFFER_DP.dp.toPx() } else 0f

    fun export(
        markdown: Boolean,
        uri: Uri,
    ) {
        if (uri == Uri.EMPTY) {
            return
        }
        scope.launch {
            runCatching { onExport(title, content, markdown, uri) }
                .onSuccess { snackbarHostState.showSnackbar("Script exported") }
                .onFailure { snackbarHostState.showSnackbar("Export failed: ${it.message ?: "unknown error"}") }
        }
    }

    val exportMarkdownLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
            uri?.let { export(markdown = true, it) }
        }
    val exportTextLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            uri?.let { export(markdown = false, it) }
        }
    val exportPdfLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            if (uri != null && uri != Uri.EMPTY) {
                scope.launch {
                    runCatching { onExportPdf(title, content, uri) }
                        .onSuccess { snackbarHostState.showSnackbar("PDF exported") }
                        .onFailure {
                            snackbarHostState.showSnackbar("Export failed: ${it.message ?: "unknown error"}")
                        }
                }
            }
        }

    var lastUndoPushMillis by remember { mutableStateOf(0L) }

    fun applyEdit(newContent: String) {
        if (newContent == content) {
            return
        }
        val now = SystemClock.uptimeMillis()
        val endsWord =
            newContent.isNotEmpty() &&
                newContent.last().isWhitespace() &&
                (content.isEmpty() || !content.last().isWhitespace())
        if (endsWord || now - lastUndoPushMillis >= 350L) {
            undoStack = trimmedHistory(undoStack + content)
            lastUndoPushMillis = now
        }
        redoStack = emptyList()
        content = newContent
    }

    fun undo() {
        val previous = undoStack.lastOrNull() ?: return
        redoStack = trimmedHistory(redoStack + content)
        undoStack = undoStack.dropLast(1)
        content = previous
    }

    fun redo() {
        val next = redoStack.lastOrNull() ?: return
        undoStack = trimmedHistory(undoStack + content)
        redoStack = redoStack.dropLast(1)
        content = next
    }

    fun saveAndBack() {
        if (leaving) {
            return
        }
        scope.launch {
            leaving = true
            runCatching { onBack(title, content) }
                .onFailure {
                    leaving = false
                    saveStatus = SaveStatus.ERROR
                    snackbarHostState.showSnackbar("Could not save the script.")
                }
        }
    }

    fun saveAndPresent() {
        if (leaving) {
            return
        }
        scope.launch {
            leaving = true
            runCatching { onPresent(title, content) }
                .onFailure {
                    leaving = false
                    saveStatus = SaveStatus.ERROR
                    snackbarHostState.showSnackbar("Could not prepare the prompter.")
                }
        }
    }

    BackHandler(onBack = ::saveAndBack)

    LaunchedEffect(title, content) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        saveStatus = SaveStatus.SAVING
        delay(600)
        runCatching { onAutosave(title, content) }
            .onSuccess { saveStatus = SaveStatus.SAVED }
            .onFailure { saveStatus = SaveStatus.ERROR }
    }

    // Keep the stateful field and the undo/redo-owned `content` in sync. Edits
    // from typing still go through applyEdit (history + autosave); undo/redo and
    // find/replace write back into the field without creating a second history entry.
    LaunchedEffect(script.id) {
        snapshotFlow { scriptField.text.toString() }
            .distinctUntilChanged()
            .collect { text ->
                if (text != content) {
                    applyEdit(text)
                }
            }
    }
    LaunchedEffect(content) {
        if (scriptField.text.toString() != content) {
            scriptField.edit { replace(0, length, content) }
        }
    }

    LaunchedEffect(imeBufferPx, caretBottomPx, contentBottomPx) {
        if (imeBufferPx <= 0f) {
            // Keyboard hidden: undo only the extra scroll we added, never the
            // user's own scroll position. imePadding() already returns to zero.
            if (appliedExtraScrollPx > 0) {
                editorScrollState.scrollTo((editorScrollState.value - appliedExtraScrollPx).coerceAtLeast(0))
                appliedExtraScrollPx = 0
            }
            return@LaunchedEffect
        }
        val delta = caretClearanceScrollDelta(caretBottomPx, contentBottomPx, imeBufferPx)
        if (delta > 0) {
            editorScrollState.scrollTo((editorScrollState.value + delta).coerceAtMost(editorScrollState.maxValue))
            appliedExtraScrollPx += delta
        }
    }

    val cues = remember(content) { parseCues(content) }
    val cueSummary = remember(cues) { CueSummary.of(cues) }

    fun openAddBookmarkDialog() {
        val selection = scriptField.selection
        val anchor = selection.start.coerceIn(0, content.length)
        bookmarkLabelInput =
            if (selection.collapsed) {
                "Bookmark ${bookmarks.size + 1}"
            } else {
                content.substring(selection.start, selection.end.coerceAtMost(content.length)).trim().take(28)
            }
        showAddBookmark = true
    }

    TrackDialogOpen(showAddBookmark || renameBookmarkId != null)

    val words = remember(content) { wordCount(content) }
    val characters = content.length
    val duration = formatDuration(readingSeconds(words, PrompterSession.speedWpm))

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EditorTopBar(
                saveStatus = saveStatus,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                onBack = ::saveAndBack,
                onUndo = ::undo,
                onRedo = ::redo,
                menuOpen = menuOpen,
                onMenuOpenChange = { menuOpen = it },
                onFind = {
                    menuOpen = false
                    showFind = !showFind
                },
                onShare = {
                    menuOpen = false
                    onShare(title, content)
                },
                onExportMarkdown = {
                    menuOpen = false
                    exportMarkdownLauncher.launch("${safeFileName(title)}.md")
                },
                onExportText = {
                    menuOpen = false
                    exportTextLauncher.launch("${safeFileName(title)}.txt")
                },
                onExportPdf = {
                    menuOpen = false
                    exportPdfLauncher.launch("${safeFileName(title)}.pdf")
                },
                onSharePdf = {
                    menuOpen = false
                    onSharePdf(title, content)
                },
                onMoveToFolder = {
                    menuOpen = false
                    showMoveDialog = true
                },
                onEditTags = {
                    menuOpen = false
                    showTagsDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        bottomBar = {
            EditorBottomBar(
                saveStatus = saveStatus,
                words = words,
                duration = duration,
                leaving = leaving,
                onPresent = ::saveAndPresent,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) { innerPadding ->
        // The Present bar consumes WindowInsets.ime (see EditorBottomBar), so
        // this content area already ends above the visible keyboard; the caret
        // effect only adds the extra scroll needed for the 64dp buffer.
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = contentMaxWidth)
                        .onGloballyPositioned { coordinates ->
                            contentBottomPx = coordinates.positionInWindow().y + coordinates.size.height
                        },
            ) {
                val wide = maxWidth >= EditorWideBreakpoint
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        EditorColumn(
                            title = title,
                            onTitleChange = { title = it },
                            folder = script.folder,
                            tags = script.tags,
                            onEditFolderTags = {
                                showMoveDialog = true
                            },
                            scriptField = scriptField,
                            scriptFieldFocus = scriptFieldFocus,
                            fieldScrollState = fieldScrollState,
                            onTextLayout = { layout -> textLayout = layout },
                            onFieldPositioned = { top -> fieldTopPx = top },
                            fillScriptHeight = true,
                            modifier = Modifier.weight(1.7f).fillMaxSize(),
                        )
                        Column(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            StatsCard(words = words, characters = characters, duration = duration)
                            BookmarkCueCard(
                                bookmarks = bookmarks,
                                cueSummary = cueSummary,
                                expanded = bookmarksExpanded,
                                onExpandedChange = { bookmarksExpanded = it },
                                onAddBookmark = ::openAddBookmarkDialog,
                                onJumpToBookmark = { bookmark ->
                                    val target = bookmark.offset.coerceIn(0, content.length)
                                    scriptField.edit { placeCursorBeforeCharAt(target) }
                                    scriptFieldFocus.requestFocus()
                                },
                                onRenameBookmark = { bookmark ->
                                    renameBookmarkId = bookmark.id
                                    renameLabelInput = bookmark.label
                                },
                                onRemoveBookmark = { bookmark -> scope.launch { onRemoveBookmark(bookmark.id) } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            FindReplaceCard(
                                findText = rememberSaveable(script.id) { mutableStateOf("") },
                                replaceText = rememberSaveable(script.id) { mutableStateOf("") },
                                caseSensitive = rememberSaveable(script.id) { mutableStateOf(false) },
                                content = content,
                                onContentChange = ::applyEdit,
                                focusFind = showFind,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .verticalScroll(editorScrollState),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        EditorColumn(
                            title = title,
                            onTitleChange = { title = it },
                            folder = script.folder,
                            tags = script.tags,
                            onEditFolderTags = {
                                showMoveDialog = true
                            },
                            scriptField = scriptField,
                            scriptFieldFocus = scriptFieldFocus,
                            fieldScrollState = fieldScrollState,
                            onTextLayout = { layout -> textLayout = layout },
                            onFieldPositioned = { top -> fieldTopPx = top },
                            fillScriptHeight = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (showFind) {
                            FindReplaceCard(
                                findText = rememberSaveable(script.id) { mutableStateOf("") },
                                replaceText = rememberSaveable(script.id) { mutableStateOf("") },
                                caseSensitive = rememberSaveable(script.id) { mutableStateOf(false) },
                                content = content,
                                onContentChange = ::applyEdit,
                                focusFind = showFind,
                            )
                        }
                        BookmarkCueCard(
                            bookmarks = bookmarks,
                            cueSummary = cueSummary,
                            expanded = bookmarksExpanded,
                            onExpandedChange = { bookmarksExpanded = it },
                            onAddBookmark = ::openAddBookmarkDialog,
                            onJumpToBookmark = { bookmark ->
                                val target = bookmark.offset.coerceIn(0, content.length)
                                scriptField.edit { placeCursorBeforeCharAt(target) }
                                scriptFieldFocus.requestFocus()
                            },
                            onRenameBookmark = { bookmark ->
                                renameBookmarkId = bookmark.id
                                renameLabelInput = bookmark.label
                            },
                            onRemoveBookmark = { bookmark -> scope.launch { onRemoveBookmark(bookmark.id) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (showMoveDialog) {
                MoveToFolderDialog(
                    script = script,
                    folders = folders,
                    onDismiss = { showMoveDialog = false },
                    onSave = { folder ->
                        showMoveDialog = false
                        scope.launch { onSetFolder(folder) }
                    },
                )
            }
            if (showTagsDialog) {
                EditTagsDialog(
                    script = script,
                    onDismiss = { showTagsDialog = false },
                    onAddTag = { tag -> scope.launch { onAddTag(tag) } },
                    onRemoveTag = { tag -> scope.launch { onRemoveTag(tag) } },
                )
            }
            if (showAddBookmark) {
                AlertDialog(
                    onDismissRequest = { showAddBookmark = false },
                    title = { Text("Add bookmark", modifier = Modifier.semantics { heading() }) },
                    text = {
                        OutlinedTextField(
                            value = bookmarkLabelInput,
                            onValueChange = { bookmarkLabelInput = it },
                            singleLine = true,
                            label = { Text("Label") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val selection = scriptField.selection
                                val anchor = selection.start.coerceIn(0, content.length)
                                val label = sanitizeBookmarkLabel(bookmarkLabelInput)
                                showAddBookmark = false
                                scope.launch { onAddBookmark(label, anchor) }
                            },
                            modifier = EditorA11yButton,
                        ) { Text("Add") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddBookmark = false }, modifier = EditorA11yButton) {
                            Text("Cancel")
                        }
                    },
                )
            }
            val renaming = renameBookmarkId
            if (renaming != null) {
                AlertDialog(
                    onDismissRequest = { renameBookmarkId = null },
                    title = { Text("Rename bookmark", modifier = Modifier.semantics { heading() }) },
                    text = {
                        OutlinedTextField(
                            value = renameLabelInput,
                            onValueChange = { renameLabelInput = it },
                            singleLine = true,
                            label = { Text("Label") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val label = sanitizeBookmarkLabel(renameLabelInput)
                                renameBookmarkId = null
                                scope.launch { onRenameBookmark(renaming, label) }
                            },
                            modifier = EditorA11yButton,
                        ) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { renameBookmarkId = null }, modifier = EditorA11yButton) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun EditorTopBar(
    saveStatus: SaveStatus,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onFind: () -> Unit,
    onShare: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportText: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onMoveToFolder: () -> Unit,
    onEditTags: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = Neo.Paper,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val backInteraction = remember { MutableInteractionSource() }
            val backShape = RoundedCornerShape(10.dp)
            IconButton(
                onClick = onBack,
                interactionSource = backInteraction,
                modifier =
                    Modifier
                        .clip(backShape)
                        .background(Neo.White, backShape)
                        .border(2.dp, Neo.Ink, backShape)
                        .a11yFocusRing(backInteraction),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Neo.Ink)
            }
            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                Text(
                    text = "Edit script",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Neo.Ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = saveStatus.label,
                    style = MaterialTheme.typography.labelSmall,
                    color =
                        if (saveStatus == SaveStatus.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            Neo.Ink.copy(alpha = 0.72f)
                        },
                    modifier =
                        Modifier.semantics(mergeDescendants = true) {
                            contentDescription = "Save status: ${saveStatus.label}"
                            stateDescription = saveStatus.label
                            liveRegion = LiveRegionMode.Polite
                        },
                )
            }
            TextButton(onClick = onUndo, enabled = canUndo, modifier = EditorA11yButton) {
                Text("Undo")
            }
            TextButton(onClick = onRedo, enabled = canRedo, modifier = EditorA11yButton) {
                Text("Redo")
            }
            Box {
                IconButton(onClick = { onMenuOpenChange(true) }, modifier = EditorA11yButton) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "More script actions, including export and share",
                    )
                }
                // Original vertical overflow list, made compact enough for a
                // 360dp phone (capped + scrollable); no bottom-sheet grid.
                // It lives in the anchor Box so it drops under the three dots.
                ActionDropdownMenu(
                    expanded = menuOpen,
                    actions =
                        listOf(
                            SheetAction("Find/replace", Icons.Default.Search, onFind),
                            SheetAction("Share text", Icons.Default.Share, onShare),
                            SheetAction("Share PDF", Icons.Default.Send, onSharePdf),
                            SheetAction("Move to folder", null, onMoveToFolder),
                            SheetAction("Edit tags", null, onEditTags),
                            SheetAction("Export MD", null, onExportMarkdown, dividerBefore = true),
                            SheetAction("Export TXT", null, onExportText),
                            SheetAction("Export PDF", null, onExportPdf),
                        ),
                    onDismiss = { onMenuOpenChange(false) },
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = Neo.SubtleBorder)
        }
    }
}

@Composable
private fun EditorBottomBar(
    saveStatus: SaveStatus,
    words: Int,
    duration: String,
    leaving: Boolean,
    onPresent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier.windowInsetsPadding(
                WindowInsets.ime.union(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                ),
            ),
        color = Neo.White,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = Neo.SubtleBorder)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = saveStatus.label,
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (saveStatus == SaveStatus.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    modifier = Modifier.semantics { contentDescription = "Save status: ${saveStatus.label}" },
                )
                Text(
                    text = "$words words · $duration at ${PrompterSession.speedWpm.toInt()} wpm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onPresent,
                enabled = !leaving,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(2.dp, Neo.Ink),
                modifier = EditorA11yButton,
            ) {
                if (leaving) {
                    CircularProgressIndicator(
                        modifier =
                            Modifier
                                .size(18.dp)
                                .semantics {
                                    contentDescription = "Presenting"
                                    liveRegion = LiveRegionMode.Polite
                                },
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Present")
                }
            }
        }
        }
    }
}

@Composable
private fun EditorColumn(
    title: String,
    onTitleChange: (String) -> Unit,
    folder: String?,
    tags: List<String>,
    onEditFolderTags: () -> Unit,
    scriptField: TextFieldState,
    scriptFieldFocus: FocusRequester,
    fieldScrollState: ScrollState,
    onTextLayout: (TextLayoutResult) -> Unit,
    onFieldPositioned: (Float) -> Unit,
    fillScriptHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val labels =
                buildString {
                    append("Folder: ").append(folder ?: "All")
                    if (tags.isNotEmpty()) {
                        append(" · ")
                        append(tags.take(2).joinToString(", ") { "#$it" })
                    }
                }
            Text(
                text = labels,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEditFolderTags, modifier = EditorA11yButton) {
                Text("Edit folder", maxLines = 1)
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Title") },
            textStyle = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            state = scriptField,
            modifier =
                Modifier
                    .fillMaxWidth()
                    // In a scrollable column weight() would collapse the field;
                    // phones use a bounded natural height instead.
                    .then(if (fillScriptHeight) Modifier.weight(1f) else Modifier.heightIn(min = 240.dp))
                    .focusRequester(scriptFieldFocus)
                    .onGloballyPositioned { coordinates -> onFieldPositioned(coordinates.positionInWindow().y) },
            label = { Text("Script") },
            placeholder = { Text("Write or paste your script here…") },
            textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            lineLimits = TextFieldLineLimits.MultiLine(),
            scrollState = fieldScrollState,
            onTextLayout = { getLayout ->
                getLayout()?.let(onTextLayout)
            },
        )
    }
}

@Composable
private fun BookmarkCueCard(
    bookmarks: List<Bookmark>,
    cueSummary: CueSummary,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAddBookmark: () -> Unit,
    onJumpToBookmark: (Bookmark) -> Unit,
    onRenameBookmark: (Bookmark) -> Unit,
    onRemoveBookmark: (Bookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cueText =
        buildString {
            append("Cues: ").append(cueSummary.total)
            if (cueSummary.pauses > 0) append(" · Pause ").append(cueSummary.pauseSeconds).append('s')
            if (cueSummary.notes > 0) append(" · Note ").append(cueSummary.notes)
            if (cueSummary.headings > 0) append(" · Heading ").append(cueSummary.headings)
            if (cueSummary.bolds > 0) append(" · Bold ").append(cueSummary.bolds)
            if (cueSummary.total == 0) append(" · none detected")
        }
    val summaryText = "${bookmarks.size} saved · $cueText"
    NeoPanel(modifier = modifier, color = Neo.White, contentPadding = 12.dp) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Compact by default: title, count and the expand toggle share one 48dp row.
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BOOKMARKS & CUES",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(
                    onClick = { onExpandedChange(!expanded) },
                    modifier =
                        EditorA11yButton.semantics {
                            contentDescription = if (expanded) "Hide bookmarks" else "Show bookmarks"
                            stateDescription = if (expanded) "Expanded" else "Collapsed"
                        },
                ) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(if (expanded) "Hide" else "Show", maxLines = 1)
                }
            }
            // Summary row: tap anywhere to expand; Add bookmark stays reachable.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onExpandedChange(!expanded) }
                        .semantics {
                            contentDescription = "Bookmarks summary: $summaryText"
                            stateDescription = if (expanded) "Expanded" else "Collapsed"
                        },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onAddBookmark,
                    modifier = EditorA11yButton.semantics { contentDescription = "Add bookmark" },
                ) {
                    Text("Add", maxLines = 1)
                }
            }
            if (expanded) {
                if (bookmarks.isEmpty()) {
                    Text(
                        text = "No bookmarks yet — add one at the text cursor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                } else {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        bookmarks.forEach { bookmark ->
                            Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, Neo.SubtleBorder, RoundedCornerShape(8.dp))) {
                                Text(
                                    text = bookmark.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp)
                                            .padding(top = 4.dp)
                                            .semantics {
                                                contentDescription =
                                                    "Bookmark ${bookmark.label}, character ${bookmark.offset}"
                                            },
                                )
                                Text(
                                    text = "Character ${bookmark.offset}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextButton(
                                        onClick = { onJumpToBookmark(bookmark) },
                                        modifier =
                                            EditorA11yButton.semantics {
                                                contentDescription = "Jump to bookmark ${bookmark.label}"
                                            },
                                    ) { Text("Jump") }
                                    TextButton(
                                        onClick = { onRenameBookmark(bookmark) },
                                        modifier =
                                            EditorA11yButton.semantics {
                                                contentDescription = "Rename bookmark ${bookmark.label}"
                                            },
                                    ) { Text("Rename") }
                                    TextButton(
                                        onClick = { onRemoveBookmark(bookmark) },
                                        modifier =
                                            EditorA11yButton.semantics {
                                                contentDescription = "Remove bookmark ${bookmark.label}"
                                            },
                                    ) { Text("Remove") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsCard(
    words: Int,
    characters: Int,
    duration: String,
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
                text = "SCRIPT STATISTICS",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { heading() },
            )
            StatRow("Words", words.toString())
            StatRow("Characters", characters.toString())
            StatRow("Read time", duration)
            StatRow("Pace", "${PrompterSession.speedWpm.toInt()} wpm")
            HorizontalDivider(color = Neo.SubtleBorder)
            Text(
                text = "Autosave keeps changes on this device. Present saves before opening the prompter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun safeFileName(title: String): String =
    title
        .trim()
        .replace(Regex("[^A-Za-z0-9._ -]"), "_")
        .replace(Regex("\\s+"), " ")
        .take(60)
        .ifBlank { "script" }

@Composable
private fun FindReplaceCard(
    findText: androidx.compose.runtime.MutableState<String>,
    replaceText: androidx.compose.runtime.MutableState<String>,
    caseSensitive: androidx.compose.runtime.MutableState<Boolean>,
    content: String,
    onContentChange: (String) -> Unit,
    focusFind: Boolean = false,
) {
    val findFocus = remember { FocusRequester() }
    LaunchedEffect(focusFind) { if (focusFind) findFocus.requestFocus() }
    val find = findText.value
    val replacement = replaceText.value
    val options =
        if (caseSensitive.value) {
            emptySet()
        } else {
            setOf(RegexOption.IGNORE_CASE)
        }
    val regex =
        remember(find, caseSensitive.value) {
            if (find.isEmpty()) null else Regex(Regex.escape(find), options)
        }
    // Cap counting work so a short pattern on a huge document can't block the UI per keystroke.
    val matchCount = remember(regex, content) { regex?.findAll(content)?.take(MAX_MATCH_COUNT + 1)?.count() ?: 0 }
    val matchLabel = if (matchCount > MAX_MATCH_COUNT) "$MAX_MATCH_COUNT+" else matchCount.toString()

    fun replaceFirst() {
        val match = regex?.find(content) ?: return
        onContentChange(content.replaceRange(match.range, replacement))
    }

    fun replaceAll() {
        val current = regex ?: return
        onContentChange(current.replace(content) { replacement })
    }

    NeoPanel(
        modifier = Modifier.fillMaxWidth(),
        color = Neo.White,
        contentPadding = 18.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "FIND AND REPLACE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "$matchLabel matches",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier.semantics(mergeDescendants = true) {
                            contentDescription = "$matchLabel matches"
                            liveRegion = LiveRegionMode.Polite
                        },
                )
            }
            OutlinedTextField(
                value = find,
                onValueChange = { findText.value = it },
                modifier = Modifier.fillMaxWidth().focusRequester(findFocus),
                singleLine = true,
                label = { Text("Find") },
            )
            OutlinedTextField(
                value = replacement,
                onValueChange = { replaceText.value = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Replace with") },
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Match case"
                            stateDescription = if (caseSensitive.value) "On" else "Off"
                        },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = caseSensitive.value,
                    onCheckedChange = { caseSensitive.value = it },
                )
                Text("Match case", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = ::replaceFirst,
                    enabled = matchCount > 0,
                    modifier = EditorA11yButton,
                ) {
                    Text("Replace")
                }
                OutlinedButton(
                    onClick = ::replaceAll,
                    enabled = matchCount > 0,
                    modifier = EditorA11yButton,
                ) {
                    Text("Replace all")
                }
            }
        }
    }
}
