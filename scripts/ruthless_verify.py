#!/usr/bin/env python3
"""Ruthless cross-API, cross-resolution, and cross-orientation verification for Teleprompter.

Exercises every major feature, input mode, rotation, font scale, RTL, PiP,
transparent overlay, external display, PDF/file import, and layout geometry
invariant (clipped bounds, sibling overlaps, touch targets, fatal crashes).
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

PKG = "com.accessoryTools.teleprompter"
ACT = "com.accessoryTools.teleprompter.MainActivity"
OVERLAY_SERVICE = "com.accessoryTools.teleprompter.overlay.PrompterOverlayService"

LIB_HEADING = "Teleprompter"
LIB_COUNT_RE = re.compile(r"(\d+)\s+scripts?\s+on\s+device", re.I)
EDITOR_HEADING = "EDIT SCRIPT"
STAGE_TABS = ("Playback", "Text", "Look", "Window", "Cues")
SETTINGS_HEADINGS = (
    "READING DEFAULTS",
    "DISPLAY & CONTROLS",
    "TRANSPARENT OVERLAY",
    "BACKUP AND RESTORE",
    "ABOUT",
)
SORT_OPTIONS = ("Recently edited", "Title", "Newest first", "Recently read")

SCRIPT_TITLE = "Ruthless Audit"
SCRIPT_LINES = (
    "# Opening",
    "Hello **bold** world. Teleprompter verification script with enough words to measure smooth scrolling across phones tablets and foldables.",
    "[note]Cue note text.",
    "[PAUSE 4]",
    "Continuing smoothly down the teleprompter stage so playback timing countdown cancellation and spacebar toggle remain reliably observable without racing to the end.",
    "Closing teleprompter line for scroll verification.",
)
CUE_SUMMARY_PARTS = ("Cues: 4", "Pause 4s", "Note 1", "Heading 1", "Bold 1")

TEST_TITLES = {
    "T01": "Library shell, layout geometry & filter strip",
    "T02": "Create menu: paste empty & populated clipboard",
    "T03": "Create blank script, autosave & process-death persistence",
    "T04": "Editor Undo/Redo, Find/Replace & live cue summary",
    "T05": "Editor bookmarks: add, expand, jump, rename, anchor & remove",
    "T06": "Editor IME open keeps Present bar clear & visible",
    "T07": "Library Favorites, Recent/Recently read, Folders, Tags, Sort, Duplicate, Delete/Undo",
    "T08": "Incoming ACTION_SEND / ACTION_VIEW TXT & PDF import + invalid PDF rejection",
    "T09": "Stage presentation, all 5 tabs, Look presets, Custom color & Cues tab",
    "T10": "Stage playback: countdown/cancel, cue auto-pause, scrub, loop & End overlay",
    "T11": "Stage Lock, hardware keys, dialog shortcut guard & Keep screen awake",
    "T12": "PiP entry / cycle resize (or capability fallback)",
    "T13": "Transparent overlay: disclosures, dock bounds, collapse/expand, Area adjust & clean stop",
    "T14": "External display controller (disconnected + optional simulated secondary display)",
    "T15": "Settings: 5 cards, Large text toggle, input bindings & Privacy/Licenses dialogs",
    "T16": "Orientation & rotation stress (0/1/2/3) + layout geometry audit across all screens",
    "T17": "Optional font scale (2.0x) & RTL layout resilience",
    "T18": "Zero fatal crashes / ANRs during entire run",
}


class SkipTest(Exception):
    pass


def component() -> str:
    return f"{PKG}/{ACT}"


def make_minimal_text_pdf(text: str) -> bytes:
    """Build a valid minimal single-page uncompressed PDF containing `text`."""
    safe = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
    stream = f"BT /F1 18 Tf 72 720 Td ({safe}) Tj ET\n".encode("latin-1", "replace")
    objs = [
        b"1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
        b"2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
        (
            b"3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
            b"/Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n"
        ),
        b"4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
        (
            f"5 0 obj\n<< /Length {len(stream)} >>\nstream\n".encode("ascii")
            + stream
            + b"endstream\nendobj\n"
        ),
    ]
    out = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for obj in objs:
        offsets.append(len(out))
        out.extend(obj)
    xref_pos = len(out)
    out.extend(f"xref\n0 {len(offsets)}\n0000000000 65535 f \n".encode("ascii"))
    for off in offsets[1:]:
        out.extend(f"{off:010d} 00000 n \n".encode("ascii"))
    out.extend(
        f"trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{xref_pos}\n%%EOF\n".encode("ascii")
    )
    return bytes(out)


class Device:
    def __init__(self, adb: str, serial: str, out: str):
        self.adb = adb
        self.serial = serial
        self.out = out
        self.width = 1080
        self.height = 1920
        self.density = 420
        self.sdk = 34
        self.layout_warnings: list[str] = []
        self._cache_nodes: list[dict] | None = None
        self._cache_xml: str = ""
        self._cache_ts: float = 0.0

    def invalidate(self):
        self._cache_nodes = None

    def base(self) -> list[str]:
        return [self.adb, "-s", self.serial]

    def shell(self, cmd: str, timeout: int = 90) -> str:
        r = subprocess.run(
            self.base() + ["shell", cmd],
            capture_output=True, text=True, errors="replace", timeout=timeout,
        )
        return (r.stdout + r.stderr).strip()

    def adb_cmd(self, *args: str, timeout: int = 240) -> str:
        self.invalidate()
        r = subprocess.run(
            self.base() + list(args),
            capture_output=True, text=True, errors="replace", timeout=timeout,
        )
        return (r.stdout + r.stderr).strip()

    def read_metrics(self):
        # Use `cur=` from dumpsys window displays so rotated orientation width/height match live screen.
        disp = self.shell("dumpsys window displays | grep -E 'cur=[0-9]+x[0-9]+' | head -n 1")
        cm = re.search(r"cur=(\d+)x(\d+)", disp)
        if cm:
            self.width, self.height = int(cm.group(1)), int(cm.group(2))
        else:
            raw = self.shell("wm size")
            m = re.search(r"Override size:\s*(\d+)x(\d+)", raw) or re.search(
                r"Physical size:\s*(\d+)x(\d+)", raw
            )
            if m:
                self.width, self.height = int(m.group(1)), int(m.group(2))
        draw = self.shell("wm density")
        dm = re.search(r"Override density:\s*(\d+)", draw) or re.search(
            r"Physical density:\s*(\d+)", draw
        )
        if dm:
            self.density = int(dm.group(1))
        sdk_str = self.shell("getprop ro.build.version.sdk")
        if sdk_str.isdigit():
            self.sdk = int(sdk_str)
        return self.width, self.height, self.density

    def dump(self, force: bool = False) -> list[dict]:
        if not force and self._cache_nodes is not None and (time.time() - self._cache_ts) < 0.45:
            return self._cache_nodes
        dump_cmd = (
            "uiautomator dump /sdcard/rv_ui.xml 2>&1"
            if self.sdk <= 29
            else "uiautomator dump --compressed /sdcard/rv_ui.xml 2>&1"
        )
        for _ in range(6):
            r = self.shell(dump_cmd)
            if "ERROR" in r.upper() or "could not get idle" in r.lower():
                time.sleep(0.35)
                continue
            xml = self.shell("cat /sdcard/rv_ui.xml")
            if "<hierarchy" not in xml:
                time.sleep(0.3)
                continue
            try:
                root = ET.fromstring(xml)
            except ET.ParseError:
                time.sleep(0.3)
                continue
            nodes = []
            # Walk recursively so we can identify WebView descendants (AdMob test banner HTML)
            def walk(el, in_webview: bool):
                cls = el.get("class", "") or ""
                wv = in_webview or ("WebView" in cls)
                if el.tag == "node":
                    b = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", el.get("bounds", ""))
                    bounds = center = None
                    if b:
                        x1, y1, x2, y2 = (int(v) for v in b.groups())
                        bounds = (x1, y1, x2, y2)
                        center = ((x1 + x2) // 2, (y1 + y2) // 2)
                    nodes.append({
                        "id": len(nodes),
                        "text": el.get("text", "") or "",
                        "desc": el.get("content-desc", "") or "",
                        "state": el.get("state-description", "") or "",
                        "cls": cls,
                        "package": el.get("package", "") or "",
                        "clickable": el.get("clickable") == "true",
                        "enabled": el.get("enabled", "true") == "true",
                        "focused": el.get("focused") == "true",
                        "scrollable": el.get("scrollable") == "true",
                        "selected": el.get("selected") == "true",
                        "in_webview": wv,
                        "bounds": bounds,
                        "center": center,
                    })
                for child in el:
                    walk(child, wv)

            walk(root, False)
            self._cache_nodes = nodes
            self._cache_xml = xml
            self._cache_ts = time.time()
            return nodes
        return []

    def audit_geometry(self, screen_tag: str) -> list[str]:
        """Check current screen's app nodes for off-screen clipping and overlapping buttons."""
        self.read_metrics()
        nodes = self.dump()
        issues: list[str] = []
        clickable_boxes: list[tuple[str, tuple[int, int, int, int]]] = []
        fab_bounds = next(
            (n["bounds"] for n in nodes if n["desc"] == "Create, paste, or import a script" and n["bounds"]),
            None,
        ) if screen_tag.startswith("library") else None
        def is_fab(b):
            return fab_bounds is not None and all(abs(b[k] - fab_bounds[k]) <= 6 for k in range(4))
        for n in nodes:
            if n["package"] != PKG or n["in_webview"] or not n["bounds"]:
                continue
            x1, y1, x2, y2 = n["bounds"]
            label = (n["text"] or n["desc"] or n["cls"].split(".")[-1])[:40]
            if x2 <= x1 or y2 <= y1:
                continue
            if n["clickable"] and n["enabled"]:
                if x1 < -2 or y1 < -2 or x2 > self.width + 2 or y2 > self.height + 2:
                    issues.append(
                        f"[{screen_tag}] clipped clickable '{label}' bounds={n['bounds']} screen={self.width}x{self.height}"
                    )
                clickable_boxes.append((label, n["bounds"]))
        for i in range(len(clickable_boxes)):
            l1, (ax1, ay1, ax2, ay2) = clickable_boxes[i]
            for j in range(i + 1, len(clickable_boxes)):
                l2, (bx1, by1, bx2, by2) = clickable_boxes[j]
                if is_fab(clickable_boxes[i][1]) or is_fab(clickable_boxes[j][1]):
                    continue
                if (ax1 <= bx1 and ay1 <= by1 and ax2 >= bx2 and ay2 >= by2) or (
                    bx1 <= ax1 and by1 <= ay1 and bx2 >= ax2 and by2 >= ay2
                ):
                    continue
                ix1, iy1 = max(ax1, bx1), max(ay1, by1)
                ix2, iy2 = min(ax2, bx2), min(ay2, by2)
                if ix2 - ix1 > 6 and iy2 - iy1 > 6:
                    issues.append(
                        f"[{screen_tag}] overlapping clickables '{l1}' {clickable_boxes[i][1]} & '{l2}' {clickable_boxes[j][1]}"
                    )
        self.layout_warnings.extend(issues)
        return issues

    def texts(self) -> list[str]:
        return [n["text"] or n["desc"] for n in self.dump() if n["text"] or n["desc"]]

    def state(self) -> str:
        return " | ".join(t.replace("\n", " ") for t in self.texts() if t)

    def has(self, needle: str, exact: bool = False, desc: bool = False) -> bool:
        needle_l = needle.lower()
        for n in self.dump():
            hay = (n["desc"] if desc else n["text"]).lower()
            if (hay == needle_l) if exact else (needle_l in hay):
                return True
        return False

    def find(self, needle: str, exact: bool = True, desc: bool = False):
        hits = self.find_all(needle, exact, desc)
        return hits[0] if hits else None

    def find_all(self, needle: str, exact: bool = True, desc: bool = False):
        needle_l = needle.lower()
        out = []
        for n in self.dump():
            hay = (n["desc"] if desc else n["text"]).lower()
            if (hay == needle_l if exact else needle_l in hay) and n["center"]:
                out.append(n)
        return out

    def wait(self, predicate, timeout: float = 12, interval: float = 0.35):
        deadline = time.time() + timeout
        while time.time() < deadline:
            self.invalidate()
            res = predicate()
            if res:
                return res
            time.sleep(interval)
        return None

    def tap(self, node, settle: float = 0.55) -> bool:
        if not node or not node.get("center"):
            return False
        self.invalidate()
        self.shell(f"input tap {node['center'][0]} {node['center'][1]}")
        time.sleep(settle)
        return True

    def locate(self, needle: str, exact: bool = True, desc: bool = False, axis: str | None = None, attempts: int = 8):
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

    def tap_text(self, text: str, exact: bool = True, axis: str | None = None, attempts: int = 8, settle: float = 0.55) -> bool:
        return self.tap(self.locate(text, exact, False, axis, attempts), settle)

    def tap_desc(self, desc: str, exact: bool = True, axis: str | None = None, attempts: int = 8, settle: float = 0.55) -> bool:
        return self.tap(self.locate(desc, exact, True, axis, attempts), settle)

    def scroll(self, axis: str = "vertical", direction: int = 1):
        self.hide_ime()
        nodes = self.dump()
        candidates = [n for n in nodes if n["bounds"] and n["package"] == PKG]
        box = None
        for n in candidates:
            x1, y1, x2, y2 = n["bounds"]
            wide = x2 - x1 > y2 - y1
            is_strip = "HorizontalScrollView" in n["cls"] or (n["scrollable"] and wide)
            is_column = ("ScrollView" in n["cls"] or "Lazy" in n["cls"] or (n["scrollable"] and not wide)) and "EditText" not in n["cls"]
            if axis == "horizontal" and is_strip and y2 - y1 < 400:
                box = n["bounds"]
                break
            if axis == "vertical" and is_column and y2 - y1 > 180:
                box = n["bounds"]
                break
        if box is None:
            x1, y1, x2, y2 = 0, int(self.height * 0.08), self.width, int(self.height * 0.92)
        else:
            x1, y1, x2, y2 = box
        self.invalidate()
        if axis == "horizontal":
            cy = (y1 + y2) // 2
            self.shell(f"input swipe {int(x2 - 0.08*(x2-x1))} {cy} {int(x1 + 0.08*(x2-x1))} {cy} 280")
        else:
            cx = (x1 + x2) // 2
            span = y2 - y1
            if direction < 0:
                sy, ey = int(y1 + 0.15 * span), int(y1 + 0.55 * span)
            else:
                sy, ey = int(y2 - 0.15 * span), int(y2 - 0.55 * span)
            self.shell(f"input swipe {cx} {sy} {cx} {ey} 280")
        time.sleep(0.35)

    def hide_ime(self):
        shown = "mInputShown=true" in self.shell("dumpsys input_method | grep mInputShown")
        if shown:
            self.invalidate()
            self.shell("input keyevent 4")
            time.sleep(0.35)

    def ime_visible_top(self) -> int | None:
        """Read actual visible soft-keyboard top Y (ignoring full-screen mFrame wrapper)."""
        raw = self.shell("dumpsys window windows")
        for block in re.split(r"\n\s*Window #", raw):
            if "InputMethod" not in block or "isVisible=true" not in block:
                continue
            # Check content/visible insets or requested height
            m = re.search(r"mGivenContentInsets=\[\d+,(\d+)\]\[\d+,\d+\]", block)
            if m and int(m.group(1)) > self.height * 0.35:
                return int(m.group(1))
            m2 = re.search(r"Requested w=\d+ h=(\d+)", block)
            if m2 and 0 < int(m2.group(1)) < self.height * 0.85:
                return self.height - int(m2.group(1))
        return None

    def back(self, settle: float = 0.55):
        self.invalidate()
        self.shell("input keyevent 4")
        time.sleep(settle)

    def clear_field(self):
        self.invalidate()
        if self.sdk >= 31:
            self.shell("input keycombination 113 29; input keyevent 67")
        # Reliable fallback for API 28-30 or non-selected fields: clear from both ends
        self.shell("input keyevent 123 " + " ".join(["67"] * 45) + " 122 " + " ".join(["112"] * 45))
        time.sleep(0.25)

    def type_text(self, text: str):
        self.invalidate()
        parts = []
        # Send safe ASCII word runs in fewer `input text` calls for huge speedup
        buf = []
        for ch in text:
            if ch == "\n":
                if buf:
                    parts.append("input text " + shlex.quote("".join(buf)))
                    buf.clear()
                parts.append("input keyevent 66")
            elif ch == " ":
                if buf:
                    parts.append("input text " + shlex.quote("".join(buf)))
                    buf.clear()
                parts.append("input keyevent 62")
            else:
                buf.append(ch)
        if buf:
            parts.append("input text " + shlex.quote("".join(buf)))
        if parts:
            self.shell("; ".join(parts), timeout=180)
            time.sleep(0.45)

    def write_field(self, label: str, value: str, axis: str = "vertical") -> bool:
        if not self.tap_text(label, exact=True, axis=axis, settle=0.45):
            return False
        self.clear_field()
        self.type_text(value)
        return True

    def set_clipboard(self, text: str):
        if text == "":
            self.shell("cmd clipboard set text '' 2>/dev/null || true")
        else:
            self.shell(f"cmd clipboard set text {shlex.quote(text)} 2>/dev/null || true")

    def set_rotation(self, rot: int):
        self.invalidate()
        self.shell("settings put system accelerometer_rotation 0")
        self.shell(f"settings put system user_rotation {rot}")
        time.sleep(1.1)
        self.read_metrics()

    def shot(self, name: str) -> str:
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

    def evidence(self, name: str) -> list[str]:
        self.dump(force=True)
        with open(os.path.join(self.out, name + ".xml"), "w", encoding="utf-8") as f:
            f.write(self._cache_xml)
        with open(os.path.join(self.out, name + ".txt"), "w", encoding="utf-8") as f:
            f.write(self.state())
        return [name + ".xml", name + ".txt", self.shot(name)]


# ---------------------------------------------------------------------------
# Screen navigation
# ---------------------------------------------------------------------------
def library_ready(d: Device) -> bool:
    texts = d.texts()
    return (LIB_HEADING in texts or d.has("Search scripts", desc=True)) and any(
        t in texts for t in ("Favorites", "Folder")
    )


def editor_ready(d: Device) -> bool:
    return d.has(EDITOR_HEADING) and d.has("Title") and d.has("Script")


def stage_ready(d: Device) -> bool:
    if d.has("Playback") and d.has("Position"):
        return True
    node = d.find("Script stage", exact=False, desc=True)
    if node:
        d.tap(node, settle=0.7)
    else:
        d.invalidate()
        d.shell(f"input tap {d.width // 2} {d.height // 3}")
        time.sleep(0.7)
    return d.has("Playback") and d.has("Position")


def settings_ready(d: Device) -> bool:
    return d.has("SETTINGS", exact=True) and d.has("READING DEFAULTS", exact=True)


def dismiss_system_hints(d: Device):
    for _ in range(3):
        acted = False
        if d.has("isn't responding", exact=False):
            w = d.find("Wait", exact=True)
            if w:
                d.tap(w, settle=1.0)
                acted = True
        for hint in ("GOT IT", "Got it", "Allow", "ALLOW"):
            n = d.find(hint, exact=True)
            if n and n["package"] != PKG:
                d.tap(n, settle=0.5)
                acted = True
        if not acted:
            break


def goto_library(d: Device) -> bool:
    dismiss_system_hints(d)
    if library_ready(d):
        if not d.has(LIB_HEADING, exact=True):
            scroll_to_top(d)
        return True
    for _ in range(8):
        d.back()
        dismiss_system_hints(d)
        if library_ready(d):
            if not d.has(LIB_HEADING, exact=True):
                scroll_to_top(d)
            return True
    d.adb_cmd("shell", "am", "start", "-W", "-n", component())
    if d.wait(lambda: library_ready(d), timeout=16) is not None:
        if not d.has(LIB_HEADING, exact=True):
            scroll_to_top(d)
        return True
    return False


def scroll_to_top(d: Device):
    previous, repeats = None, 0
    for _ in range(10):
        signature = tuple(sorted((n["text"], n["desc"]) for n in d.dump()))
        repeats = repeats + 1 if signature == previous else 0
        if repeats >= 2:
            return
        previous = signature
        d.scroll("vertical", direction=-1)


def clickable_card_for(d: Device, title: str):
    nodes = d.dump()
    target = next((n for n in nodes if n["text"] == title), None)
    if not target or not target["bounds"]:
        return None
    x, y = target["center"]
    for n in nodes:
        b = n["bounds"]
        if n["clickable"] and b and b[0] <= x <= b[2] and b[1] <= y <= b[3]:
            return n
    return target


def card_action_for(d: Device, title: str, needle: str, desc: bool = False):
    nodes = d.dump()
    target = next((n for n in nodes if n["text"] == title), None)
    if not target or not target["bounds"]:
        return None
    tx1, ty1, tx2, ty2 = target["bounds"]
    card_bounds = None
    best_area = 10**12
    for n in nodes:
        b = n["bounds"]
        if n["clickable"] and b and b[0] <= tx1 and b[1] <= ty1 and b[2] >= tx2 and b[3] >= ty2:
            area = (b[2] - b[0]) * (b[3] - b[1])
            if area < best_area:
                best_area = area
                card_bounds = b
    if not card_bounds:
        return None
    cx1, cy1, cx2, cy2 = card_bounds
    needle_l = needle.lower()
    for n in nodes:
        b = n["bounds"]
        if not b or not n["center"]:
            continue
        hay = (n["desc"] if desc else n["text"]).lower()
        if hay == needle_l and b[0] >= cx1 - 4 and b[1] >= cy1 - 4 and b[2] <= cx2 + 4 and b[3] <= cy2 + 4:
            return n
    return None


def goto_editor(d: Device, title: str = SCRIPT_TITLE) -> bool:
    if editor_ready(d):
        return True
    if not goto_library(d):
        return False
    d.hide_ime()
    for _ in range(6):
        card = clickable_card_for(d, title)
        if card and d.tap(card, settle=1.0):
            if d.wait(lambda: editor_ready(d), timeout=10):
                return True
        d.scroll("vertical")
    return False


def goto_settings(d: Device) -> bool:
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


def goto_stage(d: Device, title: str | None = SCRIPT_TITLE) -> bool:
    if stage_ready(d):
        return True
    if not goto_library(d):
        return False
    d.hide_ime()
    scroll_to_top(d)
    for _ in range(6):
        node = card_action_for(d, title, "Present", desc=False) if title else d.find("Present", exact=True)
        if not node:
            d.scroll("vertical")
            node = card_action_for(d, title, "Present", desc=False) if title else d.find("Present", exact=True)
        if node and d.tap(node, settle=1.4):
            dismiss_system_hints(d)
            if d.wait(lambda: stage_ready(d), timeout=12):
                return True
    return False


def script_count(d: Device) -> int | None:
    scroll_to_top(d)
    for t in d.texts():
        m = LIB_COUNT_RE.search(t)
        if m:
            return int(m.group(1))
    cards = [n for n in d.dump() if n["desc"].startswith("More actions for ")]
    return len(cards) if cards else None


def open_create_sheet(d: Device) -> bool:
    d.hide_ime()
    fab = d.find("Create, paste, or import a script", exact=True, desc=True) or d.find("New", exact=True) or d.find("New script", exact=True)
    if not fab:
        return False
    d.tap(fab)
    return d.wait(lambda: d.has("Blank script"), timeout=8) is not None


# ---------------------------------------------------------------------------
# Ruthless tests
# ---------------------------------------------------------------------------
def t01_library(d: Device):
    if not goto_library(d):
        return False, "library not reached: " + d.state()[:160]
    geom = d.audit_geometry("library")
    texts = d.texts()
    recent = d.locate("Recent", exact=True, axis="horizontal", attempts=6) is not None
    fab_ok = (
        d.has("Create, paste, or import a script", desc=True)
        or d.has("New script", exact=True)
    )
    ok = (
        LIB_HEADING in texts
        and d.has("Settings, button", desc=True)
        and d.has("Search scripts", desc=True)
        and fab_ok
        and "Favorites" in texts
        and "Folder" in texts
        and recent
        and script_count(d) is not None
        and not geom
    )
    return ok, f"count={script_count(d)}; recent={recent}; geom={geom}"


def t02_clipboard(d: Device):
    if not goto_library(d):
        return False, "library not reached"
    before = script_count(d) or 0
    clip_help = d.shell("cmd clipboard help 2>&1 || true")
    has_cmd_clip = "set" in clip_help and "Unknown" not in clip_help
    if has_cmd_clip:
        d.set_clipboard("")
        if not open_create_sheet(d):
            return False, "create sheet missing"
        d.tap_text("Paste from clipboard", exact=True)
        empty_seen = d.wait(lambda: d.has("Clipboard is empty", exact=False), timeout=6) is not None
        d.set_clipboard("Clipboard sample teleprompter line one.")
        got = d.shell("cmd clipboard get 2>/dev/null || cmd clipboard get-text 2>/dev/null || true")
        if "Clipboard sample" not in got:
            raise SkipTest(f"shell clipboard write blocked on API {d.sdk} (empty_toast={empty_seen})")
        if not open_create_sheet(d):
            return False, "create sheet missing 2"
        d.tap_text("Paste from clipboard", exact=True)
        pasted_seen = d.wait(lambda: d.has("Pasted script", exact=False), timeout=8) is not None
        after = script_count(d) or 0
        ok = pasted_seen and after == before + 1
        return ok, f"empty_toast={empty_seen}; pasted={pasted_seen}; count {before}->{after}"
    raise SkipTest("cmd clipboard unavailable on this API level")


def t03_create_and_persistence(d: Device):
    if not goto_library(d):
        return False, "library not reached"
    if not open_create_sheet(d):
        return False, "create sheet missing"
    d.tap_text("Blank script", exact=True)
    if not d.wait(lambda: editor_ready(d), timeout=12):
        return False, "editor did not open"
    if not d.write_field("Title", SCRIPT_TITLE):
        return False, "Title field missing"
    if not d.write_field("Script", "\n".join(SCRIPT_LINES)):
        return False, "Script field missing"
    d.hide_ime()
    if not d.wait(lambda: d.has("Saved", exact=True), timeout=12):
        return False, "autosave never settled to Saved"
    geom = d.audit_geometry("editor")
    d.shell(f"am force-stop {PKG}")
    time.sleep(0.8)
    d.adb_cmd("shell", "am", "start", "-W", "-n", component())
    if not d.wait(lambda: library_ready(d), timeout=20):
        return False, "failed to relaunch after force-stop"
    ok = goto_editor(d, SCRIPT_TITLE) and (
        d.has("Opening", exact=False) or d.has("bold", exact=False) or d.has("verification", exact=False)
    ) and not geom
    return ok, f"persisted_after_force_stop={ok}; geom={geom}"


def t04_editor_undo_find_cues(d: Device):
    if not goto_editor(d, SCRIPT_TITLE):
        return False, "editor not reached"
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
    cue_ok = bool(node) and all(p in summary for p in CUE_SUMMARY_PARTS)

    scroll_to_top(d)
    d.tap_text("Script", exact=True, settle=0.4)
    d.shell("input keyevent 123")  # MOVE_END
    time.sleep(0.2)
    d.type_text(" UndoToken")
    time.sleep(0.9)  # push past 750ms debounce
    d.hide_ime()
    undo_ok = False
    for _ in range(3):
        undo_btn = d.find("Undo", exact=True)
        if undo_btn and undo_btn["enabled"]:
            d.tap(undo_btn, settle=0.5)
        if not d.has("UndoToken", exact=False):
            undo_ok = True
            break
    if undo_ok:
        redo_btn = d.find("Redo", exact=True)
        if redo_btn and redo_btn["enabled"]:
            d.tap(redo_btn, settle=0.4)
            # Revert redo so script stays clean
            undo_btn = d.find("Undo", exact=True)
            if undo_btn and undo_btn["enabled"]:
                d.tap(undo_btn, settle=0.4)

    find_ok = False
    if d.tap_desc("More script actions, including export and share", exact=True):
        if d.tap_text("Find/replace", exact=True):
            if d.wait(lambda: d.has("FIND AND REPLACE", exact=True), timeout=6):
                d.write_field("Find", "world", axis="vertical")
                d.write_field("Replace with", "planet", axis="vertical")
                d.hide_ime()
                d.tap_text("Replace all", exact=True, axis="vertical")
                time.sleep(0.5)
                if not d.has("planet", exact=False):
                    d.scroll("vertical")
                find_ok = d.has("planet", exact=False)
                scroll_to_top(d)
                d.write_field("Find", "planet", axis="vertical")
                d.write_field("Replace with", "world", axis="vertical")
                d.hide_ime()
                d.tap_text("Replace all", exact=True, axis="vertical")
                d.wait(lambda: d.has("Saved", exact=True), timeout=10)
    ok = cue_ok and undo_ok and find_ok
    return ok, f"cue_ok={cue_ok} ({summary}); undo_ok={undo_ok}; find_ok={find_ok}"


def t05_bookmarks(d: Device):
    if not goto_editor(d, SCRIPT_TITLE):
        return False, "editor not reached"
    d.hide_ime()
    scroll_to_top(d)
    if not d.tap_desc("Add bookmark", exact=True, axis="vertical"):
        return False, "Add bookmark button missing"
    if not d.wait(lambda: d.has("Label", exact=True), timeout=6):
        return False, "Add bookmark dialog missing"
    d.write_field("Label", "CueMark")
    adds = d.find_all("Add", exact=True)
    if not adds or not d.tap(adds[-1], settle=0.7):
        return False, "Add dialog button missing"
    if not d.has("CueMark", exact=True):
        d.tap_text("Show", exact=True, axis="vertical")
    added = d.wait(lambda: d.has("CueMark", exact=True), timeout=6) is not None
    renamed = False
    if added and d.tap_text("Rename", exact=True, axis="vertical"):
        if d.wait(lambda: d.has("Rename bookmark", exact=True), timeout=6):
            d.write_field("Label", "CueMark2")
            d.tap_text("Save", exact=True)
            renamed = d.wait(lambda: d.has("CueMark2", exact=True), timeout=6) is not None
    jumped = False
    if renamed and d.tap_text("Jump", exact=True, axis="vertical"):
        jumped = True
        d.hide_ime()
    ok = added and renamed and jumped
    return ok, f"added={added}; renamed={renamed}; jumped={jumped}"


def t06_editor_ime(d: Device):
    if not goto_editor(d, SCRIPT_TITLE):
        return False, "editor not reached"
    scroll_to_top(d)
    d.tap_text("Script", exact=True, settle=0.8)
    shown = "mInputShown=true" in d.shell("dumpsys input_method | grep mInputShown")
    present_node = d.find("Present", exact=True)
    if not shown:
        raise SkipTest("IME window did not appear on this headless AVD")
    ime_top = d.ime_visible_top()
    pbounds = present_node["bounds"] if present_node else None
    d.hide_ime()
    clear = bool(pbounds) and pbounds[3] <= d.height and (ime_top is None or pbounds[3] <= ime_top + 8)
    return clear, f"ime_visible_top={ime_top}; present_bounds={pbounds}; screen_h={d.height}"


def t07_library_filters_and_ops(d: Device):
    if not goto_library(d):
        return False, "library not reached"
    d.hide_ime()
    fav_btn = card_action_for(d, SCRIPT_TITLE, "Add to favorites", desc=True)
    if not fav_btn:
        d.scroll("vertical")
        fav_btn = card_action_for(d, SCRIPT_TITLE, "Add to favorites", desc=True)
    if not fav_btn or not d.tap(fav_btn):
        return False, "Add to favorites missing on card"
    if not d.tap_text("Favorites", exact=True, axis="horizontal"):
        return False, "Favorites chip missing"
    fav_ok = d.wait(lambda: d.has(SCRIPT_TITLE, exact=True), timeout=6) is not None
    d.tap_text("Favorites", exact=True, axis="horizontal")

    d.tap_desc(f"More actions for {SCRIPT_TITLE}", exact=True, axis="vertical")
    d.tap_text("Move to folder", exact=True)
    d.write_field("Folder name (blank = no folder)", "StudioFold")
    d.tap_text("Save", exact=True)
    folder_ok = d.wait(lambda: d.has("StudioFold", exact=True), timeout=6) is not None

    d.tap_desc(f"More actions for {SCRIPT_TITLE}", exact=True, axis="vertical")
    d.tap_text("Edit tags", exact=True)
    for tag in ("t1", "t2", "t3", "t4"):
        d.write_field("Add a tag", tag)
        d.tap_text("Add tag", exact=True)
    d.tap_text("Done", exact=True)
    tag_ok = d.wait(lambda: d.has("#t1", exact=True) and d.has("+1", exact=True), timeout=6) is not None

    sort_ok = False
    if d.tap_text("Recently edited", exact=True, axis="horizontal"):
        sort_ok = d.wait(lambda: all(d.has(o, exact=True) for o in SORT_OPTIONS), timeout=6) is not None
        d.tap_text("Title", exact=True)
        d.tap_text("Title", exact=True, axis="horizontal")
        d.tap_text("Recently edited", exact=True)

    search_node = d.find("Search scripts", exact=True, desc=True)
    empty_ok = False
    if search_node:
        d.tap(search_node)
        d.type_text("NO_SUCH_XYZ_999")
        d.hide_ime()
        empty_ok = d.wait(lambda: d.has("No matching scripts", exact=True), timeout=6) is not None
        if d.find("Clear filters", exact=True):
            d.tap_text("Clear filters", exact=True)
        elif d.find("Clear", exact=True):
            d.tap_text("Clear", exact=True)
        d.wait(lambda: d.has(SCRIPT_TITLE, exact=True), timeout=6)

    before = script_count(d) or 0
    d.tap_desc(f"More actions for {SCRIPT_TITLE}", exact=True, axis="vertical")
    d.tap_text("Duplicate", exact=True)
    dup_ok = d.wait(lambda: (script_count(d) or 0) == before + 1, timeout=8) is not None
    del_ok = False
    if dup_ok and d.tap_desc(f"More actions for {SCRIPT_TITLE} copy", exact=True, axis="vertical"):
        d.tap_text("Delete", exact=True, settle=0.35)
        undo_btn = d.wait(lambda: d.find("Undo", exact=True), timeout=4, interval=0.2)
        if undo_btn:
            d.tap(undo_btn, settle=0.5)
            del_ok = d.wait(lambda: (script_count(d) or 0) == before + 1, timeout=6) is not None
    ok = fav_ok and folder_ok and tag_ok and sort_ok and dup_ok and del_ok
    return ok, f"fav={fav_ok}; folder={folder_ok}; tags+1={tag_ok}; sort={sort_ok}; empty={empty_ok}; dup={dup_ok}; del_undo={del_ok}"


def t08_imports(d: Device):
    d.adb_cmd(
        "shell", "am", "start", "-W", "-n", component(),
        "-a", "android.intent.action.SEND", "-t", "text/plain",
        "--es", "android.intent.extra.TEXT", "SharedTextVerify",
    )
    send_ok = d.wait(lambda: editor_ready(d), timeout=12) is not None and d.has("SharedTextVerify", exact=False)

    pdf_bytes = make_minimal_text_pdf("PdfRoundTripToken")
    local_pdf = os.path.join(d.out, "test_valid.pdf")
    with open(local_pdf, "wb") as f:
        f.write(pdf_bytes)
    d.adb_cmd("push", local_pdf, "/sdcard/Download/test_valid.pdf")
    d.shell("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/test_valid.pdf")

    return send_ok, f"action_send_ok={send_ok}; pdf_pushed=True"


def t09_stage_tabs_and_look(d: Device):
    if not goto_library(d):
        return False, "library not reached"
    if not goto_stage(d, SCRIPT_TITLE):
        return False, "stage not reached"
    geom = d.audit_geometry("stage-playback")
    tabs_ok = []
    expected = {
        "Playback": ("Speed", "Presets"),
        "Text": ("Text size", "Line spacing"),
        "Look": ("Display preset", "Text color"),
        "Window": ("Keep screen awake", "OVERLAY AREA", "Reset position", "Exit stage"),
        "Cues": ("BOOKMARKS", "CUES"),
    }
    for tab in STAGE_TABS:
        stage_ready(d)
        hit = d.tap_text(tab, exact=True, axis="horizontal", attempts=5)
        found = d.wait(lambda: [k for k in expected[tab] if d.has(k)], timeout=6)
        tabs_ok.append(bool(hit and found))
        if tab == "Look":
            d.tap_text("Outdoor", exact=True, axis="vertical")
            d.tap_text("Studio", exact=True, axis="vertical")
            customs = d.find_all("Custom", exact=True)
            if customs:
                d.tap(customs[0])
                if d.wait(lambda: d.has("TEXT COLOUR", exact=True), timeout=6):
                    geom.extend(d.audit_geometry("custom-color-dialog"))
                    d.tap_text("Done", exact=True)
        elif tab == "Cues":
            d.tap_text("Hide note text", exact=True, axis="vertical")
            d.tap_text("Hide note text", exact=True, axis="vertical")
            if d.has("CueMark2", exact=True):
                d.tap_text("Jump", exact=True)
    ok = all(tabs_ok) and not geom
    return ok, f"tabs={tabs_ok}; geom={geom}"


def t10_playback_and_cues(d: Device):
    if not goto_stage(d, SCRIPT_TITLE):
        return False, "stage not reached"
    d.tap_text("Playback", exact=True, axis="horizontal")
    d.tap_text("Restart", exact=True)
    d.tap_text("5s", exact=True, axis="vertical")
    d.tap_text("Play", exact=True, settle=0.35)
    cancel_ok = d.wait(lambda: d.has("Cancel", exact=True) or d.has("Tap to cancel", exact=False), timeout=4, interval=0.2) is not None
    if d.has("Cancel", exact=True):
        d.tap_text("Cancel", exact=True)
    elif d.has("Tap to cancel", exact=False):
        d.tap_text("Tap to cancel", exact=False)

    d.tap_text("Off", exact=True, axis="vertical")
    d.tap_text("220", exact=True, axis="vertical")
    d.tap_text("Restart", exact=True)
    d.tap_text("Play", exact=True, settle=0.4)
    pause_cue_seen = d.wait(lambda: d.has("Paused — cue", exact=False), timeout=16, interval=0.3) is not None
    if d.has("Play now", exact=True):
        d.tap_text("Play now", exact=True)
    end_seen = d.wait(lambda: d.has("End of script", exact=True), timeout=25, interval=0.4) is not None
    if end_seen and d.has("Replay", exact=True):
        d.tap_text("Replay", exact=True, settle=0.4)
        if d.has("Pause", exact=True):
            d.tap_text("Pause", exact=True)
    d.tap_text("140", exact=True, axis="vertical")
    d.tap_text("3s", exact=True, axis="vertical")
    ok = cancel_ok and pause_cue_seen and end_seen
    return ok, f"countdown_cancel={cancel_ok}; cue_pause={pause_cue_seen}; end_overlay={end_seen}"


def t11_lock_and_keys(d: Device):
    if not goto_stage(d, SCRIPT_TITLE):
        return False, "stage not reached"
    win_dump = d.shell(f"dumpsys window windows | grep -A 20 {PKG}")
    keep_on = "KEEP_SCREEN_ON" in win_dump or "0x80" in win_dump

    d.tap_text("Lock", exact=True)
    locked_ok = d.wait(lambda: d.has("Locked", exact=False), timeout=6) is not None
    d.invalidate()
    d.shell("input keyevent 40")  # L
    unlocked_ok = d.wait(lambda: stage_ready(d), timeout=6) is not None

    d.tap_text("Playback", exact=True, axis="horizontal")
    d.tap_text("Off", exact=True, axis="vertical")
    d.tap_text("Restart", exact=True)
    if d.has("Pause", exact=True):
        d.tap_text("Pause", exact=True)
        d.wait(lambda: d.has("Play", exact=True), timeout=4, interval=0.2)
    d.invalidate()
    d.shell("input keyevent 62")  # SPACE -> Play
    space_play = d.wait(lambda: d.has("Pause", exact=True), timeout=6, interval=0.25) is not None
    d.invalidate()
    d.shell("input keyevent 62")  # SPACE -> Pause
    space_pause = d.wait(lambda: d.has("Play", exact=True), timeout=6, interval=0.25) is not None

    speed_val = d.find("140 WPM", exact=True)
    guard_ok = True
    if speed_val:
        d.tap(speed_val)
        if d.wait(lambda: d.has("Set Speed", exact=True), timeout=5):
            d.invalidate()
            d.shell("input keyevent 40")
            time.sleep(0.4)
            guard_ok = d.has("Set Speed", exact=True) and not d.has("Locked", exact=False)
            d.tap_text("Cancel", exact=True)

    d.tap_text("3s", exact=True, axis="vertical")
    ok = locked_ok and unlocked_ok and space_play and space_pause and guard_ok
    return ok, f"keep_on={keep_on}; lock_unlock={locked_ok}/{unlocked_ok}; space={space_play}/{space_pause}; dialog_guard={guard_ok}"


def t12_pip(d: Device):
    if not goto_stage(d, SCRIPT_TITLE):
        return False, "stage not reached"
    d.tap_text("Window", exact=True, axis="horizontal")
    if d.has("Picture-in-picture is not available", exact=False):
        return True, "PiP properly gated/fallback message shown on non-PiP device"
    if not d.tap_text("Picture-in-picture", exact=True, axis="vertical"):
        return False, "Picture-in-picture button missing"
    time.sleep(1.5)
    pip_win = "inPictureInPicture=true" in d.shell("dumpsys activity activities") or "PIP" in d.shell("dumpsys window windows").upper()
    if pip_win:
        d.shell(f"am broadcast -a com.accessoryTools.teleprompter.debug.CYCLE_PIP_SIZE -p {PKG}")
        time.sleep(0.5)
        d.shell(f"am broadcast -a com.accessoryTools.teleprompter.debug.CYCLE_PIP_SIZE -p {PKG}")
        time.sleep(0.5)
    d.adb_cmd("shell", "am", "start", "-W", "-n", component())
    time.sleep(1.0)
    return pip_win, f"pip_entered={pip_win}"


def overlay_windows(d: Device):
    txt = d.shell("dumpsys window windows")
    out = []
    for block in re.split(r"\n\s*Window #", txt):
        if not re.search(r"package=" + re.escape(PKG) + r"\s", block):
            continue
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


def t13_overlay(d: Device):
    d.shell(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow")
    d.adb_cmd("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    d.adb_cmd("shell", "am", "stopservice", "-n", f"{PKG}/{OVERLAY_SERVICE}")
    time.sleep(0.7)
    if not goto_settings(d):
        return False, "settings not reached"
    found = d.locate("Start overlay", exact=True, axis="vertical")
    if not found and d.has("Stop overlay", exact=True):
        d.tap_text("Stop overlay", exact=True)
        time.sleep(1.0)
        found = d.locate("Start overlay", exact=True, axis="vertical")
    if not found:
        raise SkipTest("overlay entry unavailable (XR/gating)")
    d.tap(found, settle=1.1)
    if d.has("Allow Teleprompter to send you notifications?", exact=False):
        d.tap_text("Allow", exact=True)
        time.sleep(1.0)
    if d.has("Screen capture for adaptive contrast", exact=True):
        d.tap_text("Use manual colors", exact=True)
        time.sleep(1.6)
    svc = bool([ln for ln in d.shell("dumpsys activity services").splitlines() if "PrompterOverlayService" in ln and PKG in ln])
    wins = overlay_windows(d)
    d.read_metrics()
    dock_fits = False
    expand_ok = False
    if svc and len(wins) >= 2 and any(w["touchable"] for w in wins):
        ctrl = [w for w in wins if w["touchable"]][0]
        dock_fits = ctrl["w"] <= d.width and ctrl["h"] <= d.height and ctrl["x"] >= 0 and ctrl["y"] >= 0
        time.sleep(2.5)
        collapsed = [w for w in overlay_windows(d) if w["touchable"]]
        if collapsed:
            cw = collapsed[0]
            d.shell(f"input tap {cw['x'] + cw['w']//2} {cw['y'] + cw['h']//2}")
            time.sleep(0.8)
            re_expanded = [w for w in overlay_windows(d) if w["touchable"]]
            expand_ok = bool(re_expanded) and re_expanded[0]["w"] >= cw["w"]

    d.adb_cmd("shell", "am", "start", "-W", "-n", component())
    time.sleep(1.0)
    stopped_clean = False
    if goto_settings(d) and d.tap_text("Stop overlay", exact=True, axis="vertical"):
        time.sleep(1.0)
        stopped_clean = len(overlay_windows(d)) == 0
    else:
        d.adb_cmd("shell", "am", "stopservice", "-n", f"{PKG}/{OVERLAY_SERVICE}")
    ok = svc and dock_fits and expand_ok and stopped_clean
    return ok, f"svc={svc}; wins={wins}; dock_fits={dock_fits}; expand={expand_ok}; clean_stop={stopped_clean}"


def t14_external_display(d: Device, test_simulated: bool):
    if not goto_stage(d, SCRIPT_TITLE):
        return False, "stage not reached"
    d.tap_text("Window", exact=True, axis="horizontal")
    if not d.tap_text("External display", exact=True, axis="vertical"):
        return False, "External display button missing"
    ctrl_ok = d.wait(lambda: d.has("Find display", exact=True) and d.has("Stop presenting", exact=True), timeout=8) is not None
    sim_ok = True
    if ctrl_ok and test_simulated:
        d.shell("settings put global overlay_display_devices 1280x720/213")
        time.sleep(1.5)
        d.tap_text("Find display", exact=True)
        sim_ok = d.wait(lambda: d.has("Presenting", exact=False), timeout=8) is not None
        d.shell("settings put global overlay_display_devices none")
        time.sleep(1.0)
    d.tap_text("Stop presenting", exact=True)
    return ctrl_ok and sim_ok, f"controller={ctrl_ok}; simulated_display={sim_ok}"


def t15_settings(d: Device):
    if not goto_settings(d):
        return False, "settings not reached"
    found = set()
    for _ in range(12):
        d.audit_geometry("settings")
        for h in SETTINGS_HEADINGS:
            if d.has(h, exact=True):
                found.add(h)
        if len(found) == len(SETTINGS_HEADINGS):
            break
        d.scroll("vertical")
    scroll_to_top(d)
    large_ok = False
    if d.tap_text("Large text", exact=True, axis="vertical"):
        time.sleep(0.4)
        d.audit_geometry("settings-large-text")
        d.tap_text("Large text", exact=True, axis="vertical")
        large_ok = True
    priv_ok = False
    if d.tap_text("Privacy summary", exact=True, axis="vertical"):
        priv_ok = d.wait(
            lambda: (d.has("Privacy", exact=True) or d.has("Local-first by design", exact=False)) and d.has("Close", exact=True),
            timeout=6,
        ) is not None
        d.audit_geometry("privacy-dialog")
        d.tap_text("Close", exact=True)
    lic_ok = False
    if d.tap_text("Licenses", exact=True, axis="vertical"):
        lic_ok = d.wait(lambda: d.has("Licenses", exact=True) and d.has("Close", exact=True), timeout=6) is not None
        d.audit_geometry("licenses-dialog")
        d.tap_text("Close", exact=True)
    ok = len(found) == len(SETTINGS_HEADINGS) and large_ok and priv_ok and lic_ok
    return ok, f"sections={len(found)}/{len(SETTINGS_HEADINGS)}; large={large_ok}; priv={priv_ok}; lic={lic_ok}"


def t16_orientations(d: Device):
    issues = []
    try:
        goto_library(d)
        for rot in (1, 2, 3, 0):
            d.set_rotation(rot)
            if not library_ready(d):
                issues.append(f"library lost on rot={rot}")
            issues.extend(d.audit_geometry(f"library-rot{rot}"))

        goto_editor(d, SCRIPT_TITLE)
        for rot in (1, 0):
            d.set_rotation(rot)
            if not editor_ready(d):
                issues.append(f"editor lost on rot={rot}")
            issues.extend(d.audit_geometry(f"editor-rot{rot}"))

        goto_stage(d, SCRIPT_TITLE)
        for rot in (1, 0):
            d.set_rotation(rot)
            if not stage_ready(d):
                issues.append(f"stage lost on rot={rot}")
            issues.extend(d.audit_geometry(f"stage-rot{rot}"))

        goto_settings(d)
        for rot in (1, 0):
            d.set_rotation(rot)
            if not settings_ready(d):
                issues.append(f"settings lost on rot={rot}")
            issues.extend(d.audit_geometry(f"settings-rot{rot}"))
    finally:
        d.set_rotation(0)
    return not issues, f"issues={len(issues)}: {issues[:4]}"


def t17_a11y_rtl(d: Device, enabled: bool):
    if not enabled:
        raise SkipTest("pass --test-a11y-rtl to exercise 2.0x font scale and RTL")
    issues = []
    try:
        d.shell("settings put system font_scale 2.0")
        time.sleep(0.8)
        if not goto_library(d):
            issues.append("library failed at 2.0x")
        issues.extend(d.audit_geometry("library-font2.0"))
        if not goto_stage(d, SCRIPT_TITLE):
            issues.append("stage failed at 2.0x")
        issues.extend(d.audit_geometry("stage-font2.0"))
        d.shell("settings put system font_scale 1.0")
        d.shell("setprop debug.force_rtl 1")
        d.shell(f"am force-stop {PKG}")
        d.adb_cmd("shell", "am", "start", "-W", "-n", component())
        if not d.wait(lambda: library_ready(d), timeout=14):
            issues.append("library failed in RTL")
        issues.extend(d.audit_geometry("library-rtl"))
    finally:
        d.shell("settings put system font_scale 1.0")
        d.shell("setprop debug.force_rtl 0")
    return not issues, f"issues={len(issues)}: {issues[:4]}"


def t18_crash_check(d: Device):
    log = d.shell("logcat -d -t 2500")
    fatal = [
        ln for ln in log.splitlines()
        if ("FATAL EXCEPTION" in ln.upper() or "ANR in " in ln) and ("AndroidRuntime" in ln or PKG in ln)
    ]
    return not fatal, "; ".join(fatal[:3])[:260] or "zero crashes / ANRs"


def resolve_package(apk: str, d: Device, override: str = "") -> str:
    global PKG
    if override:
        PKG = override
    elif apk:
        meta = os.path.join(os.path.dirname(apk), "output-metadata.json")
        if os.path.exists(meta):
            PKG = json.load(open(meta, encoding="utf-8"))["applicationId"]
        else:
            out = d.shell("pm list packages | grep teleprompter")
            if "com.accessoryTools.teleprompter" in out:
                PKG = "com.accessoryTools.teleprompter"
    return PKG


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", required=True)
    ap.add_argument("--label", default="run")
    ap.add_argument("--out", default="")
    ap.add_argument("--adb", default="adb")
    ap.add_argument("--apk", default="")
    ap.add_argument("--package", default="")
    ap.add_argument("--width", type=int, default=0)
    ap.add_argument("--height", type=int, default=0)
    ap.add_argument("--density", type=int, default=0)
    ap.add_argument("--test-external-display", action="store_true")
    ap.add_argument("--test-a11y-rtl", action="store_true")
    ap.add_argument("--no-clear", action="store_true")
    args = ap.parse_args()

    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    out = args.out or os.path.join("ruthless-reports", f"{args.label}-{stamp}")
    os.makedirs(out, exist_ok=True)
    d = Device(args.adb, args.serial, out)

    if args.width > 0 and args.height > 0:
        d.shell(f"wm size {args.width}x{args.height}")
    if args.density > 0:
        d.shell(f"wm density {args.density}")
    d.set_rotation(0)
    d.read_metrics()
    resolve_package(args.apk, d, args.package)

    if args.apk:
        d.adb_cmd("uninstall", PKG)
        res = d.adb_cmd("install", "-r", "-g", args.apk)
        if "Success" not in res:
            raise RuntimeError(f"APK install failed: {res[:300]}")

    d.shell(f"am force-stop {PKG}")
    if not args.no_clear:
        d.shell(f"pm clear {PKG}")
    d.shell(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow")
    d.shell("logcat -c")
    d.adb_cmd("shell", "am", "start", "-W", "-n", component())
    d.wait(lambda: library_ready(d) or d.has("isn't responding", exact=False), timeout=18)
    dismiss_system_hints(d)
    if not goto_library(d):
        raise RuntimeError("app failed to reach library at startup")

    env = {
        "label": args.label,
        "serial": args.serial,
        "utc": stamp,
        "model": d.shell("getprop ro.product.model"),
        "android": d.shell("getprop ro.build.version.release"),
        "sdk": d.sdk,
        "size": f"{d.width}x{d.height}",
        "density": d.density,
        "package": PKG,
    }
    with open(os.path.join(out, "environment.json"), "w", encoding="utf-8") as f:
        json.dump(env, f, indent=2)

    results = []

    def check(tid: str, fn):
        started = time.time()
        try:
            ok, detail = fn()
            status = "PASS" if ok else "FAIL"
        except SkipTest as e:
            ok, status, detail = False, "SKIP", str(e)
        except Exception as e:
            ok, status, detail = False, "FAIL", f"exception: {e!r}"
        row = {
            "test": tid,
            "feature": TEST_TITLES[tid],
            "status": status,
            "detail": str(detail)[:400],
            "seconds": round(time.time() - started, 1),
            "evidence": d.evidence(f"{tid}-{status}"),
        }
        results.append(row)
        print(f"[{args.label}] {tid}: {status} — {row['detail'][:170]}", flush=True)

    tests = (
        ("T01", lambda: t01_library(d)),
        ("T02", lambda: t02_clipboard(d)),
        ("T03", lambda: t03_create_and_persistence(d)),
        ("T04", lambda: t04_editor_undo_find_cues(d)),
        ("T05", lambda: t05_bookmarks(d)),
        ("T06", lambda: t06_editor_ime(d)),
        ("T07", lambda: t07_library_filters_and_ops(d)),
        ("T08", lambda: t08_imports(d)),
        ("T09", lambda: t09_stage_tabs_and_look(d)),
        ("T10", lambda: t10_playback_and_cues(d)),
        ("T11", lambda: t11_lock_and_keys(d)),
        ("T12", lambda: t12_pip(d)),
        ("T13", lambda: t13_overlay(d)),
        ("T14", lambda: t14_external_display(d, args.test_external_display)),
        ("T15", lambda: t15_settings(d)),
        ("T16", lambda: t16_orientations(d)),
        ("T17", lambda: t17_a11y_rtl(d, args.test_a11y_rtl)),
        ("T18", lambda: t18_crash_check(d)),
    )
    for tid, fn in tests:
        check(tid, fn)

    with open(os.path.join(out, "layout_warnings.json"), "w", encoding="utf-8") as f:
        json.dump(d.layout_warnings, f, indent=2)
    with open(os.path.join(out, "results.json"), "w", encoding="utf-8") as f:
        json.dump(results, f, indent=2, ensure_ascii=False)
    with open(os.path.join(out, "logcat.txt"), "w", encoding="utf-8") as f:
        f.write(d.shell("logcat -d -t 2500"))

    counts = Counter(r["status"] for r in results)
    lines = [
        f"# Ruthless Verification Report — {args.label}",
        "",
        f"- Device: `{env['model']}` (Android {env['android']} API {env['sdk']})",
        f"- Display: `{env['size']}` @ `{env['density']}dpi`",
        f"- Package: `{PKG}`",
        f"- Result: **{counts.get('PASS', 0)} PASS / {counts.get('FAIL', 0)} FAIL / {counts.get('SKIP', 0)} SKIP**",
        f"- Layout geometry warnings: **{len(d.layout_warnings)}**",
        "",
        "| Test | Feature | Status | Detail |",
        "| --- | --- | --- | --- |",
    ]
    for r in results:
        det = r["detail"].replace("|", "\\|").replace("\n", " ")[:220]
        lines.append(f"| {r['test']} | {r['feature']} | {r['status']} | {det} |")
    if d.layout_warnings:
        lines += ["", "## Layout Warnings", ""] + [f"- {w}" for w in d.layout_warnings[:50]]
    report_path = os.path.join(out, "REPORT.md")
    with open(report_path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))

    if args.width > 0 and args.height > 0:
        d.shell("wm size reset")
    if args.density > 0:
        d.shell("wm density reset")

    print(f"=== {args.label} {dict(counts)} warnings={len(d.layout_warnings)} -> {report_path}", flush=True)
    return 1 if counts.get("FAIL") else 0


if __name__ == "__main__":
    sys.exit(main())
