package com.accessoryTools.teleprompter.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Tracks dialogs/text-input surfaces so the Activity can avoid consuming
 * Space/Enter/typing/media keys as prompter shortcuts while the user is
 * interacting with one. Nested dialogs are counted instead of toggled.
 */
class DialogFocusTracker(
    private val onChanged: (Boolean) -> Unit,
) {
    private var openCount = 0

    fun setOpen(open: Boolean) {
        val previous = openCount
        openCount = (openCount + if (open) 1 else -1).coerceAtLeast(0)
        if ((previous > 0) != (openCount > 0)) {
            onChanged(openCount > 0)
        }
    }
}

val LocalDialogFocusTracker = staticCompositionLocalOf<DialogFocusTracker?> { null }

/** Call from any composable that currently shows a dialog with a text field or controls. */
@Composable
fun TrackDialogOpen(open: Boolean) {
    val tracker = LocalDialogFocusTracker.current
    DisposableEffect(tracker, open) {
        tracker?.setOpen(open)
        onDispose { tracker?.setOpen(false) }
    }
}
