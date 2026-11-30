package com.accessoryTools.teleprompter.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import com.accessoryTools.teleprompter.prompter.PrompterSession
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Refined Neobrutalist floating overlay controller with:
 * - FrameLayout root so expanded dock & collapsed "TP" pill share exact coordinates.
 * - Drag-anywhere interception on the expanded dock (past touchSlop) so moving the
 *   bar never requires hitting a tiny handle.
 * - Screen-space (rawX/rawY) absolute drag tracking + ring-buffer screen-space
 *   velocity estimation (never corrupted by WindowManager movement).
 */
@SuppressLint("ViewConstructor")
class OverlayControlBar(
    context: Context,
    private val onPlayPause: () -> Unit,
    private val onRestart: () -> Unit,
    private val onSlower: () -> Unit,
    private val onFaster: () -> Unit,
    private val onToggleArea: () -> Unit,
    private val onOpenStudio: () -> Unit,
    private val onStop: () -> Unit,
    private val onDrag: (dx: Float, dy: Float) -> Unit,
) : FrameLayout(context) {
    private val compact =
        minOf(
            resources.displayMetrics.widthPixels,
            resources.displayMetrics.heightPixels,
        ) / resources.displayMetrics.density < 430f

    private val dockBackground = NeoDockBackground()
    private val playPauseButton: TextView
    private val speedReadout: TextView
    private val areaButton: TextView
    private val studioButton: TextView
    private val stopButton: TextView
    private val adaptiveLabel: TextView
    private val contentLayout = LinearLayout(context)
    private val collapsedButton: TextView
    private val collapsedDrawable = NeoCollapsedPillDrawable()

    private var collapsed = false
    private var areaAdjusting = false
    private var animating = false
    private var anchorRight = true

    /** Called on any touch, including on the collapsed pill. */
    var onInteraction: (() -> Unit)? = null

    /** Called when the user taps the collapsed pill. */
    var onExpandRequested: (() -> Unit)? = null

    /** Called when a drag starts on either the expanded dock or the collapsed pill. */
    var onDragStart: (() -> Unit)? = null

    /** Called with total offset (totalDx, totalDy) from ACTION_DOWN while dragging the expanded dock. */
    var onDockDragTo: ((totalDx: Float, totalDy: Float) -> Unit)? = null

    /** Called when a drag on the expanded dock ends. */
    var onExpandedDragEnd: (() -> Unit)? = null

    /** Called with total offset (totalDx, totalDy) from ACTION_DOWN while dragging the collapsed pill. */
    var onSquareDragTo: ((totalDx: Float, totalDy: Float) -> Unit)? = null

    /** Called when a touch gesture on the collapsed pill ends, with screen-space horizontal velocity (px/s). */
    var onSquareTouchEnd: ((wasDrag: Boolean, velocityX: Float, velocityY: Float) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // Expanded-dock drag state (intercepted from anywhere on the dock)
    private var dockDownRawX = 0f
    private var dockDownRawY = 0f
    private var dockDragging = false

    // Collapsed-pill drag state + screen-space velocity ring buffer
    private var squareDownRawX = 0f
    private var squareDownRawY = 0f
    private var squareDragging = false
    private val sampleX = FloatArray(VELOCITY_SAMPLES)
    private val sampleY = FloatArray(VELOCITY_SAMPLES)
    private val sampleT = LongArray(VELOCITY_SAMPLES)
    private var sampleCount = 0
    private var sampleHead = 0

    fun setAnimating(value: Boolean) {
        animating = value
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            onInteraction?.invoke()
        }
        return super.dispatchTouchEvent(event)
    }

    /**
     * Allows dragging the expanded dock smoothly from ANYWHERE on the dock once
     * finger movement exceeds [touchSlop], while keeping normal button taps crisp.
     */
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (collapsed || animating) {
            return false
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dockDownRawX = ev.rawX
                dockDownRawY = ev.rawY
                dockDragging = false
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - dockDownRawX
                val dy = ev.rawY - dockDownRawY
                if (!dockDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dockDragging = true
                    onDragStart?.invoke()
                    return true
                }
                return false
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dockDragging = false
                return false
            }

            else -> return false
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (collapsed || animating) {
            return super.onTouchEvent(event)
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dockDownRawX = event.rawX
                dockDownRawY = event.rawY
                dockDragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - dockDownRawX
                val dy = event.rawY - dockDownRawY
                if (!dockDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dockDragging = true
                    onDragStart?.invoke()
                }
                if (dockDragging) {
                    onDockDragTo?.invoke(dx, dy)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasDrag = dockDragging
                dockDragging = false
                if (wasDrag) {
                    onExpandedDragEnd?.invoke()
                }
                return true
            }

            else -> return super.onTouchEvent(event)
        }
    }

    init {
        clipChildren = false
        clipToPadding = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES

        contentLayout.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = dockBackground
            val padH = dp(8)
            val padV = dp(7)
            setPadding(padH, padV, padH + dp(3), padV + dp(3))
            clipChildren = false
            clipToPadding = false
        }

        val gripContainer = buildDragGrip()
        contentLayout.addView(
            gripContainer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        playPauseButton =
            actionButton(
                label = "Play",
                description = "Play or pause",
                fillColor = YELLOW,
                textColor = INK,
                borderDp = 2f,
                textSizeSp = 12.5f,
                bold = true,
            ) {
                onPlayPause()
                refresh()
            }
        installAccessibilityDelegate(
            playPauseButton,
            stateDescription = { if (PrompterSession.isPlaying) "Playing" else "Paused" },
        )

        val restartButton =
            actionButton(
                label = "Restart",
                description = "Restart from beginning",
                fillColor = IVORY,
                textColor = INK,
                borderDp = 1.5f,
                textSizeSp = 11.5f,
            ) {
                onRestart()
                refresh()
            }

        stopButton =
            actionButton(
                label = "Stop",
                description = "Stop teleprompter",
                fillColor = DANGER,
                textColor = Color.WHITE,
                borderDp = 2f,
                textSizeSp = 12f,
                bold = true,
            ) { onStop() }
        installAccessibilityDelegate(
            stopButton,
            stateDescription = { "Stops the teleprompter overlay" },
        )

        val slowerButton =
            actionButton(
                label = "−",
                description = "Decrease speed",
                fillColor = IVORY,
                textColor = INK,
                borderDp = 1.5f,
                textSizeSp = 17f,
                bold = true,
            ) {
                onSlower()
                refresh()
            }

        speedReadout =
            TextView(context).apply {
                text = "${PrompterSession.speedWpm.roundToInt()}"
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                textSize = 11.5f
                setTextColor(INK)
                gravity = Gravity.CENTER
                includeFontPadding = false
                setPadding(dp(6), 0, dp(6), 0)
                background = NeoButtonBackground(SOFT_SURFACE, borderDp = 1.2f, borderColor = SUBTLE_BORDER)
                contentDescription = "Current speed ${PrompterSession.speedWpm.roundToInt()} words per minute"
            }

        val fasterButton =
            actionButton(
                label = "+",
                description = "Increase speed",
                fillColor = IVORY,
                textColor = INK,
                borderDp = 1.5f,
                textSizeSp = 17f,
                bold = true,
            ) {
                onFaster()
                refresh()
            }

        areaButton =
            actionButton(
                label = "Area",
                description = "Adjust the overlay area",
                fillColor = SOFT_SURFACE,
                textColor = INK,
                borderDp = 1.5f,
                textSizeSp = 11.5f,
            ) { onToggleArea() }
        installAccessibilityDelegate(
            areaButton,
            stateDescription = {
                if (areaAdjusting) "Area adjustment active" else "Area adjustment inactive"
            },
        )

        studioButton =
            actionButton(
                label = "Studio",
                description = "Return to Teleprompter",
                fillColor = IVORY,
                textColor = INK,
                borderDp = 1.5f,
                textSizeSp = 11.5f,
            ) { onOpenStudio() }
        installAccessibilityDelegate(
            studioButton,
            stateDescription = { "Returns to Teleprompter" },
        )

        adaptiveLabel =
            TextView(context).apply {
                text = "AUTO"
                typeface = Typeface.DEFAULT_BOLD
                textSize = 9.5f
                setTextColor(INK)
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(2), dp(6), dp(2))
                background = NeoButtonBackground(SOFT_SURFACE, borderDp = 1f, borderColor = SUBTLE_BORDER)
                contentDescription = "Adaptive contrast active"
                visibility = if (PrompterSession.projectionActive && !compact) VISIBLE else GONE
            }

        val btnH = dp(40)
        val gap = dp(6)

        if (compact) {
            val dockWidth =
                run {
                    val density = resources.displayMetrics.density.coerceAtLeast(0.5f)
                    val widthDp = resources.displayMetrics.widthPixels / density
                    dp((widthDp - 32f).toInt().coerceIn(256, 316))
                }
            val row1 =
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
            row1.addView(playPauseButton, weightedParams(1.35f, btnH, endMargin = gap))
            row1.addView(restartButton, weightedParams(1.0f, btnH, endMargin = gap))
            row1.addView(stopButton, weightedParams(0.95f, btnH))

            val row2 =
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
            row2.addView(slowerButton, weightedParams(0.7f, btnH, endMargin = dp(4)))
            row2.addView(speedReadout, weightedParams(0.8f, btnH, endMargin = dp(4)))
            row2.addView(fasterButton, weightedParams(0.7f, btnH, endMargin = gap))
            row2.addView(areaButton, weightedParams(0.95f, btnH, endMargin = gap))
            row2.addView(studioButton, weightedParams(1.0f, btnH))

            contentLayout.addView(row1, LinearLayout.LayoutParams(dockWidth, ViewGroup.LayoutParams.WRAP_CONTENT))
            contentLayout.addView(
                row2,
                LinearLayout.LayoutParams(dockWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = gap
                },
            )
        } else {
            val row =
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
            row.addView(playPauseButton, wrapRowParams(btnH, minW = dp(76), endMargin = gap))
            row.addView(restartButton, wrapRowParams(btnH, minW = dp(68), endMargin = gap))
            row.addView(slowerButton, wrapRowParams(btnH, minW = dp(40), endMargin = dp(4)))
            row.addView(speedReadout, wrapRowParams(btnH, minW = dp(52), endMargin = dp(4)))
            row.addView(fasterButton, wrapRowParams(btnH, minW = dp(40), endMargin = gap))
            row.addView(areaButton, wrapRowParams(btnH, minW = dp(60), endMargin = gap))
            row.addView(studioButton, wrapRowParams(btnH, minW = dp(64), endMargin = gap))
            row.addView(adaptiveLabel, wrapRowParams(dp(28), minW = dp(40), endMargin = gap))
            row.addView(stopButton, wrapRowParams(btnH, minW = dp(62)))
            contentLayout.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        addView(
            contentLayout,
            LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )

        val pillSize = dp(COLLAPSED_PILL_DP)
        collapsedButton =
            TextView(context).apply {
                text = "TP"
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textSize = 16f
                setTextColor(INK)
                gravity = Gravity.CENTER
                includeFontPadding = false
                contentDescription = "Expand teleprompter controls (keyboard: Enter or D-pad centre)"
                makeKeyActivatable(this)
                background = collapsedDrawable
                setPadding(0, 0, dp(3), dp(3))
                setOnClickListener { onExpandRequested?.invoke() }
                setOnTouchListener { view, event -> handleCollapsedTouch(view, event) }
            }
        installAccessibilityDelegate(collapsedButton, stateDescription = { "Collapsed" })
        addView(
            collapsedButton,
            LayoutParams(
                pillSize + dp(3),
                pillSize + dp(3),
                Gravity.END or Gravity.TOP,
            ),
        )
        collapsedButton.visibility = GONE
        refresh()
    }

    fun collapsedPillOuterSizePx(): Int = dp(COLLAPSED_PILL_DP) + dp(3)

    /** Exact (left, top) of the collapsed pill inside this FrameLayout for pixel-exact window handoff. */
    fun collapsedButtonOffset(): Pair<Int, Int> = collapsedButton.left to collapsedButton.top

    private fun buildDragGrip(): View {
        val gripBar =
            View(context).apply {
                background =
                    object : Drawable() {
                        private val paint =
                            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = SUBTLE_BORDER
                                style = Paint.Style.FILL
                            }
                        private val rect = RectF()

                        override fun draw(canvas: Canvas) {
                            rect.set(bounds)
                            val r = rect.height() / 2f
                            canvas.drawRoundRect(rect, r, r, paint)
                        }

                        override fun setAlpha(alpha: Int) {
                            paint.alpha = alpha
                        }

                        override fun setColorFilter(colorFilter: ColorFilter?) {
                            paint.colorFilter = colorFilter
                        }

                        @Deprecated("Deprecated in Java")
                        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
                    }
            }
        return FrameLayout(context).apply {
            setPadding(0, dp(1), 0, dp(7))
            contentDescription = "Drag handle to move controls"
            addView(
                gripBar,
                LayoutParams(dp(38), dp(4), Gravity.CENTER),
            )
            installAccessibilityDelegate(
                this,
                extraActions =
                    listOf(
                        AccessibilityActionCompat(ACTION_MOVE_UP, "Move controls up") { _, _ ->
                            onDrag(0f, -24f)
                            true
                        },
                        AccessibilityActionCompat(ACTION_MOVE_DOWN, "Move controls down") { _, _ ->
                            onDrag(0f, 24f)
                            true
                        },
                        AccessibilityActionCompat(ACTION_MOVE_LEFT, "Move controls left") { _, _ ->
                            onDrag(-24f, 0f)
                            true
                        },
                        AccessibilityActionCompat(ACTION_MOVE_RIGHT, "Move controls right") { _, _ ->
                            onDrag(24f, 0f)
                            true
                        },
                    ),
            )
        }
    }

    private fun recordVelocitySample(
        rawX: Float,
        rawY: Float,
        timeMs: Long,
    ) {
        sampleX[sampleHead] = rawX
        sampleY[sampleHead] = rawY
        sampleT[sampleHead] = timeMs
        sampleHead = (sampleHead + 1) % VELOCITY_SAMPLES
        if (sampleCount < VELOCITY_SAMPLES) {
            sampleCount++
        }
    }

    private fun computeScreenVelocity(): Pair<Float, Float> {
        if (sampleCount < 2) return 0f to 0f
        val oldestIdx = (sampleHead - sampleCount + VELOCITY_SAMPLES) % VELOCITY_SAMPLES
        val newestIdx = (sampleHead - 1 + VELOCITY_SAMPLES) % VELOCITY_SAMPLES
        val dtMs = sampleT[newestIdx] - sampleT[oldestIdx]
        if (dtMs <= 0L) return 0f to 0f
        val vx = (sampleX[newestIdx] - sampleX[oldestIdx]) * 1000f / dtMs.toFloat()
        val vy = (sampleY[newestIdx] - sampleY[oldestIdx]) * 1000f / dtMs.toFloat()
        return vx to vy
    }

    private fun handleCollapsedTouch(
        view: View,
        event: MotionEvent,
    ): Boolean {
        if (animating) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                squareDownRawX = event.rawX
                squareDownRawY = event.rawY
                squareDragging = false
                sampleCount = 0
                sampleHead = 0
                recordVelocitySample(event.rawX, event.rawY, event.eventTime)
                view.animate().scaleX(1.08f).scaleY(1.08f).setDuration(90L).start()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val totalDx = event.rawX - squareDownRawX
                val totalDy = event.rawY - squareDownRawY
                if (!squareDragging && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                    squareDragging = true
                    onDragStart?.invoke()
                }
                if (squareDragging) {
                    recordVelocitySample(event.rawX, event.rawY, event.eventTime)
                    onSquareDragTo?.invoke(totalDx, totalDy)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                recordVelocitySample(event.rawX, event.rawY, event.eventTime)
                val (vx, vy) = computeScreenVelocity()
                view.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
                val wasDrag = squareDragging
                squareDragging = false
                onSquareTouchEnd?.invoke(wasDrag, vx, vy)
                if (!wasDrag) {
                    view.performClick()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
                val wasDrag = squareDragging
                squareDragging = false
                onSquareTouchEnd?.invoke(wasDrag, 0f, 0f)
                return true
            }

            else -> return false
        }
    }

    fun refresh() {
        if (!animating) {
            collapsedButton.visibility = if (collapsed) VISIBLE else GONE
            contentLayout.visibility = if (collapsed) GONE else VISIBLE
            if (collapsed) {
                collapsedButton.alpha = 1f
                collapsedButton.scaleX = 1f
                collapsedButton.scaleY = 1f
                collapsedButton.translationX = 0f
            } else {
                contentLayout.alpha = 1f
                contentLayout.scaleX = 1f
                contentLayout.scaleY = 1f
                contentLayout.translationX = 0f
            }
        }
        val playing = PrompterSession.isPlaying
        playPauseButton.text = if (playing) "Pause" else "Play"
        playPauseButton.contentDescription =
            (if (playing) "Pause teleprompter" else "Play teleprompter") +
                " (keyboard: Enter or D-pad centre)"
        val wpm = PrompterSession.speedWpm.roundToInt()
        speedReadout.text = "$wpm"
        speedReadout.contentDescription = "Current speed $wpm words per minute"
        adaptiveLabel.visibility =
            if (PrompterSession.projectionActive && !compact) VISIBLE else GONE
        areaButton.text = if (areaAdjusting) "Done" else "Area"
        areaButton.contentDescription =
            (if (areaAdjusting) "Finish adjusting the overlay area" else "Adjust the overlay area") +
                " (keyboard: Enter or D-pad centre)"
        areaButton.background =
            NeoButtonBackground(
                fillColor = if (areaAdjusting) YELLOW else SOFT_SURFACE,
                borderDp = if (areaAdjusting) 2f else 1.5f,
            )
        collapsedDrawable.setPlaying(playing)
    }

    fun setAreaAdjusting(adjusting: Boolean) {
        areaAdjusting = adjusting
        refresh()
    }

    fun setCollapseAnchorRight(right: Boolean) {
        anchorRight = right
        val lp = collapsedButton.layoutParams as LayoutParams
        val desiredGravity = (if (right) Gravity.END else Gravity.START) or Gravity.TOP
        if (lp.gravity != desiredGravity) {
            lp.gravity = desiredGravity
            collapsedButton.layoutParams = lp
        }
    }

    fun setCollapsed(value: Boolean) {
        collapsed = value
        contentLayout.visibility = if (value) GONE else VISIBLE
        collapsedButton.visibility = if (value) VISIBLE else GONE
        if (value) {
            collapsedButton.alpha = 1f
            collapsedButton.scaleX = 1f
            collapsedButton.scaleY = 1f
            collapsedButton.translationX = 0f
        } else {
            contentLayout.alpha = 1f
            contentLayout.scaleX = 1f
            contentLayout.scaleY = 1f
            contentLayout.translationX = 0f
        }
        updateA11y(if (value) 1f else 0f)
    }

    fun isCollapsed(): Boolean = collapsed

    fun prepareCollapseVisuals(toRightEdge: Boolean) {
        setCollapseAnchorRight(toRightEdge)
        contentLayout.visibility = VISIBLE
        collapsedButton.visibility = VISIBLE
        applyPivots()
        setCollapseProgress(0f)
    }

    fun prepareExpandVisuals(fromRightEdge: Boolean) {
        setCollapseAnchorRight(fromRightEdge)
        contentLayout.visibility = VISIBLE
        collapsedButton.visibility = VISIBLE
        applyPivots()
        setCollapseProgress(1f)
    }

    private fun applyPivots() {
        val cw = contentLayout.width.takeIf { it > 0 } ?: contentLayout.measuredWidth
        val ch = contentLayout.height.takeIf { it > 0 } ?: contentLayout.measuredHeight
        contentLayout.pivotX = if (anchorRight) cw.toFloat() else 0f
        contentLayout.pivotY = (collapsedPillOuterSizePx() / 2f).coerceAtMost(ch / 2f)
        val pw = collapsedButton.width.takeIf { it > 0 } ?: collapsedPillOuterSizePx()
        val ph = collapsedButton.height.takeIf { it > 0 } ?: collapsedPillOuterSizePx()
        collapsedButton.pivotX = pw / 2f
        collapsedButton.pivotY = ph / 2f
    }

    /**
     * Smooth two-phase GPU morph:
     * - [fraction] = 0 -> fully expanded dock
     * - [fraction] = 1 -> collapsed "TP" pill anchored cleanly at the target edge
     */
    fun setCollapseProgress(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        applyPivots()

        // Dock unfolds/folds smoothly from the edge pivot.
        val dockAlpha = (1f - (f / 0.78f)).coerceIn(0f, 1f)
        contentLayout.alpha = dockAlpha
        contentLayout.scaleX = 1f - 0.72f * f
        contentLayout.scaleY = 1f - 0.44f * f

        // Collapsed pill crossfades & scales cleanly at the exact edge.
        val pillPhase = ((f - 0.28f) / 0.72f).coerceIn(0f, 1f)
        collapsedButton.alpha = pillPhase
        val pillScale = 0.65f + 0.35f * pillPhase
        collapsedButton.scaleX = pillScale
        collapsedButton.scaleY = pillScale

        updateA11y(f)
    }

    private fun updateA11y(fraction: Float) {
        contentLayout.importantForAccessibility =
            if (fraction > 0.5f) {
                IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            } else {
                IMPORTANT_FOR_ACCESSIBILITY_YES
            }
        collapsedButton.importantForAccessibility =
            if (fraction > 0.5f) {
                IMPORTANT_FOR_ACCESSIBILITY_YES
            } else {
                IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
    }

    private fun weightedParams(
        weight: Float,
        heightPx: Int,
        endMargin: Int = 0,
    ): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, heightPx, weight).apply {
            marginEnd = endMargin
        }

    private fun wrapRowParams(
        heightPx: Int,
        minW: Int,
        endMargin: Int = 0,
    ): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, heightPx).apply {
            marginEnd = endMargin
            width = minW
        }

    private fun actionButton(
        label: String,
        description: String,
        fillColor: Int,
        textColor: Int,
        borderDp: Float = 1.5f,
        textSizeSp: Float = 12f,
        bold: Boolean = false,
        onClick: () -> Unit,
    ): TextView =
        TextView(context).apply {
            text = label
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            textSize = textSizeSp
            setTextColor(textColor)
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
            contentDescription = "$description (keyboard: Enter or D-pad centre)"
            makeKeyActivatable(this)
            setPadding(dp(4), 0, dp(4), 0)
            background = NeoButtonBackground(fillColor, borderDp = borderDp)
            setOnClickListener {
                animate()
                    .scaleX(0.94f)
                    .scaleY(0.94f)
                    .setDuration(55L)
                    .withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                    }.start()
                onClick()
            }
        }

    private fun makeKeyActivatable(view: TextView) {
        view.isFocusable = true
        view.isClickable = true
        view.setOnKeyListener { v, keyCode, event ->
            if (event.action == KeyEvent.ACTION_UP &&
                (
                    keyCode == KeyEvent.KEYCODE_ENTER ||
                        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                        keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyCode == KeyEvent.KEYCODE_SPACE
                )
            ) {
                v.performClick()
                true
            } else {
                false
            }
        }
    }

    private fun installAccessibilityDelegate(
        view: View,
        stateDescription: (() -> String)? = null,
        extraActions: List<AccessibilityActionCompat> = emptyList(),
    ) {
        ViewCompat.setAccessibilityDelegate(
            view,
            object : AccessibilityDelegateCompat() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: AccessibilityNodeInfoCompat,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    stateDescription?.let { info.stateDescription = it() }
                    extraActions.forEach { info.addAction(it) }
                }
            },
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun dpF(value: Float): Float = value * resources.displayMetrics.density

    private inner class NeoDockBackground : Drawable() {
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER }
        private val strokePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                style = Paint.Style.STROKE
                strokeWidth = dpF(2f)
            }
        private val rect = RectF()
        private val shadowRect = RectF()

        override fun draw(canvas: Canvas) {
            val offset = dpF(3f)
            val halfStroke = strokePaint.strokeWidth / 2f
            val r = dpF(16f)
            shadowRect.set(
                bounds.left + offset,
                bounds.top + offset,
                bounds.right.toFloat(),
                bounds.bottom.toFloat(),
            )
            canvas.drawRoundRect(shadowRect, r, r, shadowPaint)

            rect.set(
                bounds.left + halfStroke,
                bounds.top + halfStroke,
                bounds.right - offset - halfStroke,
                bounds.bottom - offset - halfStroke,
            )
            canvas.drawRoundRect(rect, r, r, fillPaint)
            canvas.drawRoundRect(rect, r, r, strokePaint)
        }

        override fun setAlpha(alpha: Int) {
            shadowPaint.alpha = alpha
            fillPaint.alpha = alpha
            strokePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private inner class NeoButtonBackground(
        private val fillColor: Int,
        borderDp: Float = 1.5f,
        borderColor: Int = INK,
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        private val strokePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = dpF(borderDp)
            }
        private val rect = RectF()
        private var pressed = false

        override fun isStateful(): Boolean = true

        override fun onStateChange(state: IntArray): Boolean {
            val isPressed = state.contains(android.R.attr.state_pressed)
            if (isPressed != pressed) {
                pressed = isPressed
                invalidateSelf()
                return true
            }
            return false
        }

        override fun draw(canvas: Canvas) {
            val half = strokePaint.strokeWidth / 2f
            val r = dpF(10f)
            rect.set(
                bounds.left + half,
                bounds.top + half,
                bounds.right - half,
                bounds.bottom - half,
            )
            fillPaint.color = if (pressed) darken(fillColor) else fillColor
            canvas.drawRoundRect(rect, r, r, fillPaint)
            canvas.drawRoundRect(rect, r, r, strokePaint)
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            strokePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private inner class NeoCollapsedPillDrawable : Drawable() {
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = YELLOW }
        private val strokePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                style = Paint.Style.STROKE
                strokeWidth = dpF(2f)
            }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LIVE_GREEN }
        private val rect = RectF()
        private val shadowRect = RectF()
        private var playing = false

        fun setPlaying(isPlaying: Boolean) {
            if (playing != isPlaying) {
                playing = isPlaying
                invalidateSelf()
            }
        }

        override fun draw(canvas: Canvas) {
            val offset = dpF(3f)
            val half = strokePaint.strokeWidth / 2f
            val r = dpF(15f)
            shadowRect.set(
                bounds.left + offset,
                bounds.top + offset,
                bounds.right.toFloat(),
                bounds.bottom.toFloat(),
            )
            canvas.drawRoundRect(shadowRect, r, r, shadowPaint)

            rect.set(
                bounds.left + half,
                bounds.top + half,
                bounds.right - offset - half,
                bounds.bottom - offset - half,
            )
            canvas.drawRoundRect(rect, r, r, fillPaint)
            canvas.drawRoundRect(rect, r, r, strokePaint)

            if (playing) {
                val dotR = dpF(3.5f)
                val cx = rect.right - dpF(8f)
                val cy = rect.top + dpF(8f)
                canvas.drawCircle(cx, cy, dotR + dpF(1f), shadowPaint)
                canvas.drawCircle(cx, cy, dotR, dotPaint)
            }
        }

        override fun setAlpha(alpha: Int) {
            shadowPaint.alpha = alpha
            fillPaint.alpha = alpha
            strokePaint.alpha = alpha
            dotPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun darken(color: Int): Int {
        val r = (Color.red(color) * 0.88f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * 0.88f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * 0.88f).roundToInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    companion object {
        const val COLLAPSED_PILL_DP = 52
        private const val VELOCITY_SAMPLES = 5
        private const val ACTION_MOVE_UP = 0x7FFF0001
        private const val ACTION_MOVE_DOWN = 0x7FFF0002
        private const val ACTION_MOVE_LEFT = 0x7FFF0003
        private const val ACTION_MOVE_RIGHT = 0x7FFF0004

        private const val INK = 0xFF161616.toInt()
        private const val PAPER = 0xFFFBF9EE.toInt()
        private const val IVORY = 0xFFFFFDF7.toInt()
        private const val SOFT_SURFACE = 0xFFF0EDDC.toInt()
        private const val SUBTLE_BORDER = 0xFFD6D2BE.toInt()
        private const val YELLOW = 0xFFFFE033.toInt()
        private const val DANGER = 0xFFD03030.toInt()
        private const val LIVE_GREEN = 0xFF22C55E.toInt()
    }
}
