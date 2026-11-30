package com.accessoryTools.teleprompter.presentation

import android.app.Presentation
import android.content.Context
import android.view.Display
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.accessoryTools.teleprompter.prompter.PrompterSession
import com.accessoryTools.teleprompter.prompter.PrompterStage

/**
 * Renders the shared [PrompterSession] stage on a secondary display.
 *
 * There are no controls here on purpose: the phone stays the controller and
 * drives play/pause/restart through the same in-process session.
 */
class PrompterPresentation(
    hostContext: Context,
    display: Display,
    private val maxTextWidthDp: Int,
    private val readableAtDistance: Boolean,
    private val onDismissed: (PrompterPresentation) -> Unit = {},
) : Presentation(hostContext, display) {

    init {
        window?.let { window ->
            if (PrompterSession.keepAwakeEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            runCatching {
                WindowCompat.getInsetsController(window, window.decorView)
                    .hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        setContentView(
            ComposeView(context).apply {
                // A Presentation is not itself an Activity, so a ComposeView
                // hosted in it has no ViewTree owners. Borrow the hosting
                // Activity's owners or setContent crashes with
                // "ViewTreeLifecycleOwner not found".
                if (hostContext is LifecycleOwner) setViewTreeLifecycleOwner(hostContext)
                if (hostContext is ViewModelStoreOwner) setViewTreeViewModelStoreOwner(hostContext)
                if (hostContext is SavedStateRegistryOwner) setViewTreeSavedStateRegistryOwner(hostContext)
                // Disposal is tied to the window being detached because the
                // Presentation outlives no Activity on the secondary display.
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    PrompterStage(
                        modifier = Modifier.fillMaxSize(),
                        maxTextWidthDp = maxTextWidthDp,
                        readableAtDistance = readableAtDistance,
                    )
                }
            },
        )
        setOnDismissListener { onDismissed(this) }
    }

    override fun onDisplayRemoved() {
        super.onDisplayRemoved()
        dismissSafely()
    }

    override fun onDisplayChanged() {
        super.onDisplayChanged()
        if (!display.isValid) dismissSafely()
    }

    fun dismissSafely() {
        if (isShowing) {
            runCatching { dismiss() }
        }
    }
}
