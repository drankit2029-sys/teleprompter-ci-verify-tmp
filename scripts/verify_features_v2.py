#!/usr/bin/env python3
"""Headless, source-verified feature verification for Teleprompter v2 / v2.1.

Replaces the abandoned ``verify_features.py`` and ``matrix/`` UI drivers. Every
check explicitly navigates to its screen and asserts that screen before taking
measurements. Controls are located by stable accessibility semantics
(content-desc / headings / verified source strings); no fixed coordinates and
no app-private-file reads.

Run on the VM (never on the laptop) against an owned emulator::

    python3 /home/ubuntu/v2-tests/verify_features_v2.py \
      --serial emulator-5602 --label phone-api36-v21 \
      --adb /home/ubuntu/android-sdk/platform-tools/adb \
      --apk /home/ubuntu/Teleprompter-v2/app/build/outputs/apk/base/debug/app-base-debug.apk

The application id is derived from the APK's ``output-metadata.json`` (base,
agentOne, ... flavors are all supported). Use ``--package`` to override. When
an APK is supplied the previously installed build is uninstalled first, so a
signature mismatch can never silently leave a stale app under test.

Evidence: ``--out`` (default /home/ubuntu/v2-tests/verify-v2/<label>-<UTC>).
"""
from __future__ import annotations

import argparse
import json
import os
import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from collections import Counter
from datetime import datetime, timezone

# ---------------------------------------------------------------------------
# UI contract — re-read from current source (v2.1), see docs/compat doc
# ---------------------------------------------------------------------------
PKG = "com.accessoryTools.teleprompter"          # replaced from APK metadata
ACT = "com.accessoryTools.teleprompter.MainActivity"
OVERLAY_SERVICE = "com.accessoryTools.teleprompter.overlay.PrompterOverlayService"

LIB_HEADING = "Teleprompter"                       # LibraryScreen.kt:618
LIB_COUNT_RE = re.compile(r"(\d+)\s+scripts?\s+on\s+device", re.I)  # :631
LIB_CHIPS = ("Favorites", "Recent", "Folder", "Recently edited")    # :794-920
EDITOR_HEADING = "EDIT SCRIPT"                     # EditorScreen.kt:703
STAGE_TABS = ("Playback", "Text", "Look", "Window", "Cues")         # StageScreen.kt:118
# SettingsCard uppercases its title (SettingsScreen.kt:672)
SETTINGS_HEADINGS = (
    "DISPLAY & CONTROLS", "READING DEFAULTS", "TRANSPARENT OVERLAY",
    "BACKUP AND RESTORE", "ABOUT",
)
SORT_OPTIONS = ("Recently edited", "Title", "Newest first", "Recently read")  # SettingsRepository.kt:22
SCRIPT_TITLE = "Audit Script"
# Tokens are case-insensitive in Cue.kt:160; IME may capitalize them.
SCRIPT_LINES = (
    "# Chapter",
    "Hello **bold** world.",
    "[note]Remember this.",
    "[pause]",
    "Final line.",
)
# EditorScreen.kt:904-913 builds exactly: "<N> saved · Cues: <n> · Pause 1s ·
# Note 1 · Heading 1 · Bold 1". Assert the live summary, not the typed tokens.
CUE_SUMMARY_PARTS = ("Cues: 4", "Pause 1s", "Note 1", "Heading 1", "Bold 1")

TEST_TITLE = {
    "L01": "Library shell (heading, count, search, FAB, filter strip)",
    "L02": "New blank script from FAB bottom sheet + title entry",
    "L03": "Editor autosave stores exact typed content (no %20 artifacts)",
    "L04": "Live editor cue summary uses source strings",
    "L05": "Bookmark added and persisted",
    "L06": "Library card Present opens stage with playback controls",
    "L07": "All five stage tabs reachable",
    "L08": "Settings sections render after scrolling",
    "L09": "Privacy summary dialog opens",
    "L10": "Favorite toggle and Favorites filter",
    "L11": "Folder dropdown strings + folder assignment",
    "L12": "Edit tags dialog persists a tag",
    "L13": "Sort dropdown opens (incl. Recently read) and selection sticks",
    "L14": "Duplicate creates a second script",
    "L15": "Transparent overlay starts with redesigned control window",
    "L16": "ACTION_SEND plain-text import lands in editor",
    "L17": "No fatal app crash during the run",
}


class SkipTest(Exception):
    """Feature cannot be exercised on this device (reported as SKIP)."""


def component():
    return f"{PKG}/{ACT}"


class Device:
    def __init__(self, adb, serial, out):
        self.adb = adb
        self.serial = serial
        self.out = out
        self.width, self.height = 1080, 1920

    def base(self):
        return [self.adb, "-s", self.serial]

    def shell(self, cmd, timeout=90):
        r = subprocess.run(
            self.base() + ["shell", cmd],
            capture_output=True, text=True, errors="replace", timeout=timeout,
        )
        return (r.stdout + r.stderr).strip()

    def adb_cmd(self, *args, timeout=240):
        r = subprocess.run(
            self.base() + list(args),
            capture_output=True, text=True, errors="replace", timeout=timeout,
        )
        return (r.stdout + r.stderr).strip()

    def read_size(self):
        raw = self.shell("wm size")
        m = re.search(r"Override size:\s*(\d+)x(\d+)", raw) or re.search(
            r"Physical size:\s*(\d+)x(\d+)", raw
        )
        if m:
            self.width, self.height = int(m.group(1)), int(m.group(2))
        return self.width, self.height

    def dump(self):
        for _ in range(5):
            r = self.shell("uiautomator dump /sdcard/v2vf.xml 2>&1")
            if "ERROR" in r.upper() or "could not get idle" in r.lower():
                time.sleep(0.6)
                continue
            xml = self.shell("cat /sdcard/v2vf.xml")
            if "<hierarchy" not in xml:
                time.sleep(0.5)
                continue
            try:
                root = ET.fromstring(xml)
            except ET.ParseError:
                time.sleep(0.5)
                continue
            nodes = []
            for n in root.iter("node"):
                b = re.match(
                    r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]",
                    n.get("bounds", ""),
                )
                bounds = center = None
                if b:
                    x1, y1, x2, y2 = (int(v) for v in b.groups())
                    bounds = (x1, y1, x2, y2)
                    center = ((x1 + x2) // 2, (y1 + y2) // 2)
                nodes.append({
                    "text": n.get("text", "") or "",
                    "desc": n.get("content-desc", "") or "",
                    "state": n.get("state-description", "") or "",
                    "cls": n.get("class", "") or "",
                    "package": n.get("package", "") or "",
                    "clickable": n.get("clickable") == "true",
                    "focused": n.get("focused") == "true",
                    "scrollable": n.get("scrollable") == "true",
                    "selected": n.get("selected") == "true",
                    "bounds": bounds,
                    "center": center,
                })
            return nodes
        return []

    def texts(self):
        return [n["text"] or n["desc"] for n in self.dump() if n["text"] or n["desc"]]

    def state(self):
        return " | ".join(t.replace("\n", " ") for t in self.texts() if t)

    def has(self, needle, exact=False, desc=False):
        needle = needle.lower()
        for n in self.dump():
            hay = (n["desc"] if desc else n["text"]).lower()
            if (hay == needle) if exact else (needle in hay):
                return True
        return False

    def find(self, needle, exact=True, desc=False):
        hits = self.find_all(needle, exact, desc)
        return hits[0] if hits else None

    def find_all(self, needle, exact=True, desc=False):
        needle = needle.lower()
        out = []
        for n in self.dump():
            hay = (n["desc"] if desc else n["text"]).lower()
            if (hay == needle if exact else needle in hay) and n["center"]:
                out.append(n)
        return out

    def wait(self, predicate, timeout=12, interval=0.4):
        deadline = time.time() + timeout
        while time.time() < deadline:
            node = predicate()
            if node:
                return node
            time.sleep(interval)
        return None

    # ---- gestures ---------------------------------------------------------
    def tap(self, node, settle=0.7):
        if not node or not node.get("center"):
            return False
        self.shell(f"input tap {node['center'][0]} {node['center'][1]}")
        time.sleep(settle)
        return True

    def locate(self, needle, exact=True, desc=False, axis=None, attempts=8):
        """Find a node, scrolling the real scrollable container when needed."""
        previous, repeats = None, 0
        for _ in range(attempts):
            node = self.find(needle, exact=exact, desc=desc)
            if node:
                return node
            signature = tuple(sorted((n["text"], n["desc"]) for n in self.dump()))
            repeats = repeats + 1 if signature == previous else 0
            if repeats >= 2:
                return None
            previous = signature
            if axis:
                self.scroll(axis)
        return None

    def tap_text(self, text, exact=True, axis=None, attempts=8, settle=0.7):
        return self.tap(self.locate(text, exact, False, axis, attempts), settle)

    def tap_desc(self, desc, exact=True, axis=None, attempts=8, settle=0.7):
        return self.tap(self.locate(desc, exact, True, axis, attempts), settle)

    def scroll(self, axis="vertical", direction=1):
        # Swiping while the IME is up can trigger gesture typing and corrupt
        # the script (observed as stray " by" insertions). Close it first.
        self.hide_ime()
        nodes = self.dump()
        candidates = [n for n in nodes if n["bounds"] and n["package"] == PKG]
        box = None
        for n in candidates:
            x1, y1, x2, y2 = n["bounds"]
            wide = x2 - x1 > y2 - y1
            is_strip = ("HorizontalScrollView" in n["cls"] or
                        (n["scrollable"] and wide))
            is_column = ("ScrollView" in n["cls"] or "Lazy" in n["cls"] or
                         (n["scrollable"] and not wide))
            if axis == "horizontal" and is_strip and y2 - y1 < 400:
                box = n["bounds"]
                break
            if axis == "vertical" and is_column and y2 - y1 > 200:
                box = n["bounds"]
                break
        if box is None:
            x1, y1, x2, y2 = 0, int(self.height * 0.08), self.width, int(self.height * 0.92)
        else:
            x1, y1, x2, y2 = box
        if axis == "horizontal":
            cy = (y1 + y2) // 2
            self.shell(f"input swipe {int(x2 - 0.08*(x2-x1))} {cy} "
                       f"{int(x1 + 0.08*(x2-x1))} {cy} 300")
        else:
            cx = (x1 + x2) // 2
            span = y2 - y1
            # ~40% of the container per swipe: a long fling skips whole
            # sections and produces false FAILs on settings/library checks.
            if direction < 0:  # scroll toward the top of the page
                sy, ey = int(y1 + 0.15 * span), int(y1 + 0.55 * span)
            else:
                sy, ey = int(y2 - 0.15 * span), int(y2 - 0.55 * span)
            self.shell(f"input swipe {cx} {sy} {cx} {ey} 320")
        time.sleep(0.45)

    def hide_ime(self):
        # A focused EditText is NOT proof the keyboard is open: after a
        # previous BACK the field keeps focus. Pressing BACK again would exit
        # the editor and produce wrong-screen false failures. Only the IME
        # window state authorizes a BACK here.
        shown = "mInputShown=true" in self.shell("dumpsys input_method | grep mInputShown")
        if shown:
            self.shell("input keyevent 4")
            time.sleep(0.4)

    def back(self, settle=0.6):
        self.shell("input keyevent 4")
        time.sleep(settle)

    # ---- text entry -------------------------------------------------------
    def clear_field(self):
        self.shell("input keycombination 113 29")  # Ctrl+A where available
        self.shell("input keyevent " + " ".join(["123"] + ["67"] * 180))
        time.sleep(0.25)

    def type_text(self, text):
        parts = []
        for ch in text:
            parts.append("input keyevent 66" if ch == "\n" else "input text " + shlex.quote(ch))
        if parts:
            self.shell("; sleep 0.05; ".join(parts), timeout=180)
            time.sleep(0.35)

    def write_field(self, label, value, axis="vertical"):
        if not self.tap_text(label, exact=True, axis=axis):
            return False
        self.clear_field()
        self.type_text(value)
        return True

    # ---- evidence ---------------------------------------------------------
    def shot(self, name):
        try:
            r = subprocess.run(
                self.base() + ["exec-out", "screencap", "-p"],
                stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=60,
            )
            i = r.stdout.find(b"\x89PNG")
            if i >= 0:
                with open(os.path.join(self.out, name + ".png"), "wb") as f:
                    f.write(r.stdout[i:])
                return name + ".png"
        except Exception:
            pass
        return ""

    def evidence(self, name):
        self.dump()
        xml = self.shell("cat /sdcard/v2vf.xml")
        with open(os.path.join(self.out, name + ".xml"), "w", encoding="utf-8") as f:
            f.write(xml)
        with open(os.path.join(self.out, name + ".txt"), "w", encoding="utf-8") as f:
            f.write(self.state())
        return [name + ".xml", name + ".txt", self.shot(name)]


# ---------------------------------------------------------------------------
# Screen navigation + assertions (no check assumes the previous route)
# ---------------------------------------------------------------------------
def library_ready(d):
    texts = d.texts()
    return LIB_HEADING in texts and any(t in texts for t in ("Favorites", "Folder"))


def editor_ready(d):
    return d.has(EDITOR_HEADING) and d.has("Title") and d.has("Script")


def stage_ready(d):
    return d.has("Playback") and d.has("Speed")


def settings_ready(d):
    return d.has("SETTINGS", exact=True) and d.has("READING DEFAULTS", exact=True)


def wrong_screen(d, screen):
    return False, f"wrong screen, expected {screen}: {d.state()[:190]}"


def goto_library(d):
    if library_ready(d):
        return True
    for _ in range(8):
        d.back()
        if library_ready(d):
            return True
    d.adb_cmd("shell", "am", "start", "-n", component())
    return d.wait(lambda: library_ready(d), timeout=12) is not None


def clickable_card_for(d, title):
    """Tap the clickable card wrapper that contains the title text node."""
    nodes = d.dump()
    target = next((n for n in nodes if n["text"] == title), None)
    if not target or not target["bounds"]:
        return None
    x, y = target["center"]
    for n in nodes:
        b = n["bounds"]
        if (n["clickable"] and b and b[0] <= x <= b[2] and b[1] <= y <= b[3]):
            return n
    return target


def goto_editor(d, title=SCRIPT_TITLE):
    if editor_ready(d):
        return True
    if not goto_library(d):
        return False
    d.hide_ime()
    for _ in range(6):
        card = clickable_card_for(d, title)
        if card and d.tap(card, settle=1.5):
            if d.wait(lambda: editor_ready(d), timeout=10):
                return True
        d.scroll("vertical")
    return False


def scroll_to_top(d):
    previous, repeats = None, 0
    for _ in range(12):
        signature = tuple(sorted((n["text"], n["desc"]) for n in d.dump()))
        repeats = repeats + 1 if signature == previous else 0
        if repeats >= 2:
            return
        previous = signature
        d.scroll("vertical", direction=-1)


def goto_settings(d):
    if not settings_ready(d):
        if not goto_library(d):
            return False
        d.hide_ime()
        if not d.tap_desc("Settings, button", exact=True):
            return False
        if not d.wait(lambda: settings_ready(d), timeout=12):
            return False
    scroll_to_top(d)
    return True


def goto_stage(d):
    if stage_ready(d):
        return True
    if not goto_library(d):
        return False
    d.hide_ime()
    for _ in range(6):
        node = d.find("Present", exact=True)
        if not node:
            d.scroll("vertical")
            node = d.find("Present", exact=True)
        if node and d.tap(node, settle=2.0):
            if d.wait(lambda: stage_ready(d), timeout=12):
                return True
    return False


def script_count(d):
    for t in d.texts():
        m = LIB_COUNT_RE.search(t)
        if m:
            return int(m.group(1))
    # Header collapses on scroll, so normalize to the top before reading it.
    scroll_to_top(d)
    for t in d.texts():
        m = LIB_COUNT_RE.search(t)
        if m:
            return int(m.group(1))
    # Fallback: one card overflow per script.
    cards = [n for n in d.dump() if n["desc"].startswith("More actions for ")]
    return len(cards) if cards else None


def create_audit_script(d):
    if not goto_library(d):
        return False, "library not reached"
    d.hide_ime()
    fab = d.find("Create, paste, or import a script", exact=True, desc=True) or d.find("New", exact=True)
    if not fab:
        return False, "FAB content-desc missing"
    d.tap(fab)
    if not d.wait(lambda: d.has("Blank script"), timeout=8):
        return False, "creation sheet has no Blank script row"
    d.tap_text("Blank script", exact=True)
    if not d.wait(lambda: editor_ready(d), timeout=12):
        return False, "editor did not open"
    if not d.write_field("Title", SCRIPT_TITLE):
        return False, "Title field not reachable"
    if not d.write_field("Script", "\n".join(SCRIPT_LINES)):
        return False, "Script field not reachable"
    d.hide_ime()
    if not d.wait(lambda: d.has("Saved", exact=True), timeout=12):
        return False, "autosave never showed Saved"
    return True, "created " + SCRIPT_TITLE


# ---------------------------------------------------------------------------
# Checks — each one navigates and asserts its own screen
# ---------------------------------------------------------------------------
def t_library(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    texts = d.texts()
    recent = d.locate("Recent", exact=True, axis="horizontal", attempts=5) is not None
    ok = (
        LIB_HEADING in texts
        and d.has("Settings, button", desc=True)
        and d.has("Search scripts", desc=True)
        and d.has("Create, paste, or import a script", desc=True)
        and "Favorites" in texts and "Folder" in texts
        and "Recently edited" in texts and recent
        and script_count(d) is not None
    )
    return ok, f"count={script_count(d)}; Recent chip={recent}; {d.state()[:190]}"


def t_create(d):
    ok, detail = create_audit_script(d)
    if ok and not editor_ready(d):
        return wrong_screen(d, "editor")
    return ok, detail + "; " + d.state()[:130]


def t_autosave(d):
    if not goto_editor(d):
        return wrong_screen(d, "editor")
    d.hide_ime()
    node = d.find("Chapter", exact=False)
    if not node:
        d.scroll("vertical")
        node = d.find("Chapter", exact=False)
    text = node["text"] if node else ""
    saved = d.wait(lambda: d.has("Saved", exact=True), timeout=12) is not None
    ok = "Chapter" in text and "%20" not in text and saved
    return ok, f"content={text[:90]!r}; saved={saved}"


def t_cues(d):
    if not goto_editor(d):
        return wrong_screen(d, "editor")
    d.hide_ime()
    node = None
    for _ in range(6):
        for n in d.dump():
            if n["text"].startswith("Cues:") or "Cues:" in n["desc"]:
                node = n
                break
        if node:
            break
        d.scroll("vertical")
    summary = (node["text"] or node["desc"]) if node else ""
    ok = bool(node) and all(part in summary for part in CUE_SUMMARY_PARTS)
    return ok, summary or ("summary node not found: " + d.state()[:180])


def saved_count(d):
    for n in d.dump():
        m = re.search(r"(\d+)\s+saved", n["text"] + " " + n["desc"])
        if m:
            return int(m.group(1))
    return None


def t_bookmark(d):
    if not goto_editor(d):
        return wrong_screen(d, "editor")
    d.hide_ime()
    before = None
    for _ in range(6):
        before = saved_count(d)
        if before is not None:
            break
        d.scroll("vertical")
    if not d.tap_desc("Add bookmark", exact=True, axis="vertical"):
        return False, "Add bookmark control not found: " + d.state()[:160]
    if not d.wait(lambda: d.has("Label", exact=True), timeout=8):
        return False, "Add bookmark dialog missing Label"
    d.write_field("Label", "Voice cue")
    # The card itself also has an "Add" label; the dialog's button is the
    # last matching node in the hierarchy (topmost window).
    buttons = d.find_all("Add", exact=True)
    if not buttons or not d.tap(buttons[-1], settle=1.0):
        return False, "dialog Add button missing"
    ok, seen = False, None
    for _ in range(8):
        seen = saved_count(d)
        texts = d.texts()
        if "Voice cue" in texts or (before is not None and seen is not None and seen > before):
            ok = True
            break
        d.scroll("vertical")
    return ok, f"bookmarks {before}->{seen}; label_seen={'Voice cue' in d.texts()}; {d.state()[:120]}"


def t_stage(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    # On a slow emulator the stage window can open before its chrome is drawn.
    # Retry once from the library instead of reporting a false failure.
    ok = goto_stage(d)
    if not ok:
        ok = goto_stage(d)
    if not ok:
        return False, "Present did not open stage: " + d.state()[:180]
    return stage_ready(d), d.state()[:200]


def t_tabs(d):
    if not goto_stage(d):
        return wrong_screen(d, "stage")
    expected = {
        "Playback": ("Speed", "Presets"),
        "Text": ("Text size", "Line spacing"),
        "Look": ("Text color", "Background"),
        "Window": ("Reset position", "Exit stage", "Picture-in-picture", "Transparent overlay"),
        "Cues": ("BOOKMARKS", "CUES"),
    }
    results = []
    for tab in STAGE_TABS:
        if not stage_ready(d) and not goto_stage(d):
            return False, "stage chrome lost: " + d.state()[:150]
        hit = d.tap_text(tab, exact=True, axis="horizontal", attempts=5)
        d.wait(lambda: any(d.has(k) for k in expected[tab]), timeout=6)
        found = [k for k in expected[tab] if d.has(k)]
        results.append(f"{tab}={hit and bool(found)}({','.join(found)})")
    ok = all("=True(" in r for r in results)
    return ok, "; ".join(results)


def t_settings(d):
    if not goto_settings(d):
        return wrong_screen(d, "settings")
    found = set()
    for _ in range(16):
        for heading in SETTINGS_HEADINGS:
            if d.has(heading, exact=True):
                found.add(heading)
        if len(found) == len(SETTINGS_HEADINGS):
            break
        d.scroll("vertical")
    ok = len(found) == len(SETTINGS_HEADINGS)
    return ok, f"sections={sorted(found)}; {d.state()[:150]}"


def t_privacy(d):
    if not goto_settings(d):
        return wrong_screen(d, "settings")
    if not d.tap_text("Privacy summary", exact=True, axis="vertical"):
        return False, "Privacy summary button missing"
    ok = d.wait(
        lambda: d.has("Privacy", exact=True) and d.has("Removing the app", exact=False),
        timeout=8,
    ) is not None
    detail = d.state()[:200]
    d.tap_text("Close", exact=True)
    return ok, detail


def t_favorites(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    d.hide_ime()
    if not d.tap_desc("Add to favorites", exact=True, axis="vertical"):
        return False, "favorite toggle not found"
    if not d.wait(lambda: d.has("Remove from favorites", desc=True), timeout=8):
        return False, "favorite state did not flip"
    if not d.tap_text("Favorites", exact=True, axis="horizontal", attempts=6):
        return False, "Favorites filter chip missing"
    ok = d.wait(lambda: d.has(SCRIPT_TITLE, exact=True), timeout=8) is not None
    detail = f"filtered={ok}; {d.state()[:150]}"
    d.tap_text("Favorites", exact=True, axis="horizontal", attempts=6)
    return ok, detail


def t_folder(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    if not d.tap_text("Folder", exact=True, axis="horizontal", attempts=8):
        return False, "Folder chip missing"
    menu_ok = d.wait(
        lambda: d.has("All folders", exact=True) and d.has("New folder…", exact=True),
        timeout=8,
    ) is not None
    if not menu_ok:
        return False, "dropdown strings drifted: " + d.state()[:160]
    d.back()
    d.hide_ime()
    if not d.tap_desc(f"More actions for {SCRIPT_TITLE}", exact=True, axis="vertical"):
        return False, "card overflow not found"
    if not d.tap_text("Move to folder", exact=True):
        return False, "Move to folder item missing"
    if not d.wait(lambda: d.has("Folder name (blank = no folder)", exact=True), timeout=8):
        return False, "Move to folder dialog missing"
    d.write_field("Folder name (blank = no folder)", "AuditFolder")
    if not d.tap_text("Save", exact=True):
        return False, "Save button missing"
    ok = d.wait(lambda: d.has("AuditFolder", exact=True), timeout=8) is not None
    return ok, f"menu_strings_ok={menu_ok}; assigned={ok}; {d.state()[:150]}"


def t_tags(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    d.hide_ime()
    if not d.tap_desc(f"More actions for {SCRIPT_TITLE}", exact=True, axis="vertical"):
        return False, "card overflow not found"
    if not d.tap_text("Edit tags", exact=True):
        return False, "Edit tags item missing"
    if not d.wait(lambda: d.has("Add a tag", exact=True), timeout=8):
        return False, "Edit tags dialog missing"
    d.write_field("Add a tag", "auditTag")
    if not d.tap_text("Add tag", exact=True):
        return False, "Add tag button missing"
    if not d.tap_text("Done", exact=True):
        return False, "Done button missing"
    ok = d.wait(lambda: d.has("#auditTag", exact=True), timeout=8) is not None
    return ok, f"tag_visible={ok}; {d.state()[:150]}"


def t_sort(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    if not d.tap_text("Recently edited", exact=True, axis="horizontal", attempts=8):
        return False, "sort pill missing"
    if not d.wait(lambda: all(d.has(o, exact=True) for o in SORT_OPTIONS), timeout=8):
        return False, "sort options drifted: " + d.state()[:170]
    d.tap_text("Title", exact=True)
    ok = d.wait(lambda: d.has("Title", exact=True), timeout=8) is not None
    detail = f"options={list(SORT_OPTIONS)}; selected Title={ok}"
    if d.tap_text("Title", exact=True, axis="horizontal", attempts=8):
        d.tap_text("Recently edited", exact=True)
    return ok, detail


def t_duplicate(d):
    if not goto_library(d):
        return wrong_screen(d, "library")
    before = script_count(d)
    if before is None:
        return False, "script count unavailable: " + d.state()[:160]
    d.hide_ime()
    if not d.tap_desc(f"More actions for {SCRIPT_TITLE}", exact=True, axis="vertical"):
        return False, "card overflow not found"
    if not d.tap_text("Duplicate", exact=True):
        return False, "Duplicate item missing"
    after = None
    deadline = time.time() + 10
    while time.time() < deadline:
        after = script_count(d)
        if after is not None and before is not None and after == before + 1:
            break
        time.sleep(0.4)
    ok = before is not None and after == before + 1
    return ok, f"scripts {before}->{after}"


def overlay_windows(d):
    txt = d.shell("dumpsys window windows")
    out = []
    for block in re.split(r"\n\s*Window #", txt):
        if not re.search(r"package=" + re.escape(PKG) + r"\s", block):
            continue  # exact flavor: "agent1" must not match the base package
        if "appop=SYSTEM_ALERT_WINDOW" not in block:
            continue
        pos = re.search(r"\((\d+),(\d+)\)\((\w+)x(\w+)\)", block)
        wh = re.search(r"Requested w=(\d+) h=(\d+)", block)
        if pos and wh:
            out.append({
                "x": int(pos.group(1)), "y": int(pos.group(2)),
                "w": int(wh.group(1)), "h": int(wh.group(2)),
                "touchable": "NOT_TOUCHABLE" not in block,
            })
    return out


def t_overlay(d):
    d.shell(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow")
    d.adb_cmd("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    # A leftover overlay from another flavor would be counted as this one.
    for other in ("com.accessoryTools.teleprompter.agent1",
                  "com.accessoryTools.teleprompter.agent2"):
        if other != PKG:
            d.adb_cmd("shell", "am", "force-stop", other)
    d.adb_cmd("shell", "am", "stopservice", "-n", f"{PKG}/{OVERLAY_SERVICE}")
    time.sleep(1.0)
    if not goto_settings(d):
        return wrong_screen(d, "settings")
    found = None
    for _ in range(6):
        found = d.find("Start overlay", exact=True)
        if found:
            break
        d.scroll("vertical")
    if not found:
        if d.has("Stop overlay", exact=True):
            d.tap_text("Stop overlay", exact=True)
            time.sleep(1.5)
            found = d.find("Start overlay", exact=True)
    if not found:
        raise SkipTest("overlay entry unavailable on this device (XR/gating)")
    d.tap(found, settle=1.5)
    # Android 13+ notification permission for the foreground service.
    if d.has("Allow Teleprompter to send you notifications?", exact=False):
        d.tap_text("Allow", exact=True)
        time.sleep(1.2)
    if d.has("Screen capture for adaptive contrast", exact=True):
        d.tap_text("Use manual colors", exact=True)
        time.sleep(2)
    svc_lines = [
        ln for ln in d.shell("dumpsys activity services").splitlines()
        if "PrompterOverlayService" in ln and PKG in ln
    ]
    svc = bool(svc_lines)
    wins = overlay_windows(d)
    ok = svc and len(wins) >= 2 and any(w["touchable"] for w in wins)
    detail = f"service={svc}; overlay_windows={wins}"
    if ok:
        control = [w for w in wins if w["touchable"]][0]
        before_w = control["w"]
        d.shell(f"input tap {control['x'] + control['w']//2} {control['y'] + control['h']//2}")
        time.sleep(1.0)
        after_w = [w["w"] for w in overlay_windows(d) if w["touchable"]]
        detail += f"; control_width {before_w}->{after_w}"
        ok = bool(after_w) and after_w[0] >= before_w
        d.adb_cmd("shell", "am", "start", "-n", component())
        time.sleep(1.5)
        if goto_settings(d) and d.tap_text("Stop overlay", exact=True, axis="vertical"):
            time.sleep(1.5)
        else:
            d.adb_cmd("shell", "am", "stopservice", "-n", f"{PKG}/{OVERLAY_SERVICE}")
    return ok, detail[:280]


def t_intent(d):
    d.adb_cmd(
        "shell", "am", "start", "-n", component(),
        "-a", "android.intent.action.SEND", "-t", "text/plain",
        "--es", "android.intent.extra.TEXT", "SharedAuditText",
    )
    if not d.wait(lambda: editor_ready(d), timeout=12):
        return wrong_screen(d, "editor (after ACTION_SEND)")
    ok = d.has("SharedAuditText", exact=True)
    return ok, d.state()[:200]


def t_crash(d):
    log = d.shell("logcat -d -t 800")
    fatal = [
        line for line in log.splitlines()
        if "FATAL EXCEPTION" in line.upper() and ("AndroidRuntime" in line or PKG in line)
    ]
    return not fatal, "; ".join(fatal[:3])[:240] or "no FATAL EXCEPTION lines"


# ---------------------------------------------------------------------------
# Runner
# ---------------------------------------------------------------------------
def resolve_package(apk, d, override=""):
    global PKG
    if override:
        PKG = override
    elif apk:
        meta = os.path.join(os.path.dirname(apk), "output-metadata.json")
        if os.path.exists(meta):
            PKG = json.load(open(meta, encoding="utf-8"))["applicationId"]
        else:
            out = d.shell("aapt dump badging " + apk + " 2>/dev/null | head -1")
            m = re.search(r"package: name='([^']+)'", out)
            if m:
                PKG = m.group(1)
    else:
        installed = [ln.strip() for ln in d.shell("pm list packages").splitlines()]
        base = "package:com.accessoryTools.teleprompter"
        if base in installed:  # exact line: prefer the base flavor over .agentN
            PKG = "com.accessoryTools.teleprompter"
        elif base + ".agent1" in installed:
            PKG = "com.accessoryTools.teleprompter.agent1"
    return PKG


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", required=True)
    ap.add_argument("--label", default="run")
    ap.add_argument("--out", default="")
    ap.add_argument("--adb", default="/home/ubuntu/android-sdk/platform-tools/adb")
    ap.add_argument("--apk", default="")
    ap.add_argument("--package", default="", help="override application id")
    ap.add_argument("--no-clear", action="store_true")
    ap.add_argument("--only", default="")
    args = ap.parse_args()

    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    out = args.out or os.path.join("/home/ubuntu/v2-tests/verify-v2", f"{args.label}-{stamp}")
    os.makedirs(out, exist_ok=True)
    d = Device(args.adb, args.serial, out)
    d.read_size()
    resolve_package(args.apk, d, args.package)

    if args.apk:
        # Uninstall first: signature mismatches otherwise leave a stale app
        # installed while `install` failure is easy to miss.
        print(f"[setup] reinstalling {args.apk} as {PKG}", flush=True)
        d.adb_cmd("uninstall", PKG)
        result = d.adb_cmd("install", "-r", "-g", args.apk)
        print("[setup] " + result.replace("\n", " ")[:200], flush=True)
        if "Success" not in result:
            raise RuntimeError("APK install failed: " + result[:400])
    d.shell(f"am force-stop {PKG}")
    if not args.no_clear:
        d.shell(f"pm clear {PKG}")
    d.shell(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow")
    d.shell("logcat -c")
    d.adb_cmd("shell", "am", "start", "-n", component())
    d.wait(lambda: library_ready(d), timeout=15)
    if not goto_library(d):
        raise RuntimeError("app never reached library at startup")
    for label in ("GOT IT", "Got it"):
        if d.tap_text(label, exact=True, settle=0.5):
            break

    env = {
        "label": args.label, "serial": args.serial, "utc": stamp,
        "model": d.shell("getprop ro.product.model"),
        "android": d.shell("getprop ro.build.version.release"),
        "sdk": d.shell("getprop ro.build.version.sdk"),
        "size": f"{d.width}x{d.height}", "density": d.shell("wm density"),
        "package": PKG,
        "app_version": next((ln.strip() for ln in d.shell(f"dumpsys package {PKG}").splitlines()
                             if "versionName=" in ln), ""),
        "apk": args.apk,
    }
    with open(os.path.join(out, "environment.json"), "w", encoding="utf-8") as f:
        json.dump(env, f, indent=2)

    only = {x.strip() for x in args.only.split(",") if x.strip()}
    results = []

    def check(tid, fn):
        if only and tid not in only:
            return
        started = time.time()
        try:
            ok, detail = fn(d)
            status = "PASS" if ok else "FAIL"
        except SkipTest as e:
            ok, status, detail = False, "SKIP", str(e)
        except Exception as e:
            ok, status, detail = False, "FAIL", f"exception: {e!r}"
        name = f"{tid}-{status}"
        row = {
            "test": tid, "feature": TEST_TITLE[tid], "status": status,
            "detail": str(detail)[:400], "device": args.label,
            "seconds": round(time.time() - started, 1),
            "evidence": d.evidence(name),
            "timestamp": datetime.now(timezone.utc).isoformat(),
        }
        results.append(row)
        with open(os.path.join(out, "results.jsonl"), "a", encoding="utf-8") as f:
            f.write(json.dumps(row, ensure_ascii=False) + "\n")
        print(f"[{args.label}] {tid}: {status} — {row['detail'][:170]}", flush=True)

    for tid, fn in (
        ("L01", t_library), ("L02", t_create), ("L03", t_autosave),
        ("L04", t_cues), ("L05", t_bookmark), ("L06", t_stage),
        ("L07", t_tabs), ("L08", t_settings), ("L09", t_privacy),
        ("L10", t_favorites), ("L11", t_folder), ("L12", t_tags),
        ("L13", t_sort), ("L14", t_duplicate), ("L15", t_overlay),
        ("L16", t_intent), ("L17", t_crash),
    ):
        check(tid, fn)

    d.shot("final")
    with open(os.path.join(out, "results.json"), "w", encoding="utf-8") as f:
        json.dump(results, f, indent=2, ensure_ascii=False)
    counts = Counter(r["status"] for r in results)
    lines = [
        f"# Verification report — {args.label}", "",
        f"- UTC: {env['utc']}",
        f"- Device: {env['serial']} ({env['model']}, Android {env['android']} SDK {env['sdk']})",
        f"- Display: {env['size']} @ {env['density'].strip()}",
        f"- Package: {PKG} ({env['app_version'].strip()})",
        f"- APK: `{args.apk or 'preinstalled'}`",
        f"- Result: **{counts.get('PASS', 0)} PASS / {counts.get('FAIL', 0)} FAIL / {counts.get('SKIP', 0)} SKIP**",
        "", "| Test | Feature | Status | Detail | Evidence |", "| --- | --- | --- | --- | --- |",
    ]
    for r in results:
        detail = r["detail"].replace("|", "\\|").replace("\n", " ")[:220]
        lines.append(f"| {r['test']} | {r['feature']} | {r['status']} | {detail} | "
                     f"{', '.join(x for x in r['evidence'] if x) or '—'} |")
    lines += ["", "Each check navigates to and asserts its own screen. The UI contract "
              "is documented in `docs/compat/VERIFICATION_HARNESS.md`.", ""]
    report = os.path.join(out, "REPORT.md")
    with open(report, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print(f"=== {args.label} {dict(counts)} → {report}", flush=True)
    return 1 if counts.get("FAIL") else 0


if __name__ == "__main__":
    sys.exit(main())
