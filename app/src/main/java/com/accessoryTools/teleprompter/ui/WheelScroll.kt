package com.accessoryTools.teleprompter.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Mouse-wheel / trackpad scrolling for ordinary `verticalScroll` columns.
 * Lazy grids already scroll with the wheel on their own and are left untouched.
 *
 * The installed Compose version has no `Modifier.onPointerEvent`, so this uses
 * its equivalent `pointerInput` + `awaitPointerEvent` with
 * [PointerEventType.Scroll] and filters to mouse pointers.
 */
fun Modifier.onWheelDelta(onDelta: (Float) -> Unit): Modifier =
    pointerInput(onDelta) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Scroll) {
                    val delta =
                        event.changes
                            .firstOrNull { it.type == PointerType.Mouse }
                            ?.scrollDelta
                            ?.y
                            ?: 0f
                    if (delta != 0f) {
                        onDelta(delta)
                        event.changes.forEach { if (it.type == PointerType.Mouse) it.consume() }
                    }
                }
            }
        }
    }

/** Feeds the wheel delta into a [ScrollState] (positive wheel-down scrolls forward). */
@Composable
fun Modifier.wheelScroll(state: ScrollState): Modifier =
    onWheelDelta { delta -> state.dispatchRawDelta(-delta) }
