Teleprompter v2.0.0 — Overlay & Floating Controller Redesign Changelog
Drop-in Files (app/src/main/java/com/accessoryTools/teleprompter/overlay/)
File in Drive
	Target Path in Project
	OverlayControlBar.kt
	app/src/main/java/com/accessoryTools/teleprompter/overlay/OverlayControlBar.kt
	PrompterOverlayService.kt
	app/src/main/java/com/accessoryTools/teleprompter/overlay/PrompterOverlayService.kt
	PrompterOverlayView.kt
	app/src/main/java/com/accessoryTools/teleprompter/overlay/PrompterOverlayView.kt
	

No changes to MainActivity.kt or AndroidManifest.xml are required.


________________


Root Causes Fixed (Why Collapse & Sticking Felt Janky)
1. Horizontal Teleport Bug (OverlayControlBar.kt): Previously extended LinearLayout(HORIZONTAL), which laid collapsedButton out beside (to the right of) contentLayout during collapse, clipping it off-screen until setCollapsed(true) hid contentLayout and snapped the TP pill back to x = 0. Switched root to FrameLayout so the expanded dock and edge-anchored TP pill share the exact same coordinate space.
2. Per-Frame Surface Reallocation Jank (PrompterOverlayService.kt): Previously called animateControlWindowSize(...) + windowManager.updateViewLayout(...) with changing width/height on every frame (60–120×/s), forcing SurfaceFlinger buffer reallocations and visible stutter. Now keeps the window surface size constant during the entire collapse/expand morph (animating GPU scaleX/scaleY/alpha toward the left or right edge pivot while sliding params.x) and swaps the window size once atomically at the exact pixel where the pill lands—zero jump, zero flicker.
3. Sluggish Edge Sticking (PrompterOverlayService.kt & OverlayControlBar.kt): Removed the 300 ms frozen delay after releasing the dragged TP pill (SQUARE_SNAP_DELAY_MS). Added VelocityTracker flick detection (>= 900 px/s throws cleanly to the opposite edge), tactile grab-scale feedback (1.08× on touch-down), and a springy OvershootInterpolator(0.75f) magnetic dock animation (240–350 ms scaled by distance).


________________


Visual Upgrades
1. OverlayControlBar.kt — Refined Neobrutalist Floating Dock
* Replaced the cramped 2×4 touching-box keypad with a rounded (16 dp) warm-paper dock (2 dp #161616 ink border, 3 dp offset shadow, 8 dp padding, 6 dp spacing between buttons).
* Replaced the dedicated ⋮⋮ button cell with a sleek centered top drag grip (38×4 dp rounded pill) and made the entire dock background draggable.
* Row 1: Bold Yellow (#FFE033) Play / Pause pill, ivory Restart, and crisp white-on-crimson (#D03030) Stop (replacing low-contrast black-on-red).
* Row 2: −, live WPM readout badge, +, Area / Done (turns yellow while active), and Studio.
* Collapsed TP pill: 52×52 dp rounded (15 dp) yellow pill with offset ink shadow and a live green indicator dot while scrolling.
2. PrompterOverlayView.kt — High-Legibility Floating Script
* Added a soft adaptive translucent reading scrim (16 dp rounded dark charcoal 0x6B121418 behind light text, or warm ivory 0x7CFBF9EE behind dark text) so the script stays effortlessly readable over busy wallpapers, widgets, and bright camera previews.
* Added subtle yellow (#FFE033) focus-line edge ticks at focusFraction on the left and right edges.
* Raised the overlay edge-fade legibility floor (>= 0.24f) and widened the full-opacity focus band (0.14f) so upcoming lines never wash out.
* Upgraded Area Adjustment mode from legacy teal (#00C2C8) to Refined Neobrutalist Yellow (#FFE033) rounded frame, rounded corner handles, and pill hint bar.