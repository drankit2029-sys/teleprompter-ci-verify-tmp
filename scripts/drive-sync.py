#!/usr/bin/env python3
"""Watch the Teleprompter Drive folder and sync source + instruction docs.

Runs from a once-a-minute automation. No JVM involved.
"""
from __future__ import annotations
import glob, json, os, re, shutil, subprocess, sys, time

REPO = "/mnt/Storage/Projects/Teleprompter"
FOLDER = "169FhS-NKU6hjR9vBFBFIZ8B1seJOFUT9"
GW = os.path.expanduser("~/.local/bin/gwscli")
STATE = "/tmp/opencode/drive-sync-state.json"
ZIP_ID = "1G4JYO0eYXbQcjDoiLWZB-vv5GJX6BM0i"  # Teleprompter-2.0.0-source.zip
WORK = "/tmp/opencode/drive-sync"
QUEUE = os.path.join(REPO, "docs", "DRIVE_SYNC_QUEUE.md")
INCOMING = os.path.join(REPO, "docs", "incoming")
NOTIFY = "/tmp/opencode/drive-sync-notify.txt"

os.makedirs(WORK, exist_ok=True)
os.makedirs(INCOMING, exist_ok=True)

def gws(*args, timeout=120):
    r = subprocess.run([GW] + list(args), capture_output=True, text=True, timeout=timeout, errors="replace")
    out = r.stdout or ""
    i, j = out.find("{"), out.rfind("}")
    if i < 0 or j <= i:
        return {}
    try:
        return json.loads(out[i:j+1])
    except Exception:
        return {}

def safe_name(s):
    return re.sub(r"[^A-Za-z0-9._-]+", "_", s).strip("_") or "doc.txt"

def log(msg):
    print(time.strftime("%FT%TZ", time.gmtime()), msg, flush=True)

def notify(msg):
    """Leave a durable marker for the reporting/build-install automation."""
    line = f"{time.strftime('%FT%TZ', time.gmtime())} {msg}"
    log("NOTIFY " + msg)
    with open(NOTIFY, "a", encoding="utf-8") as fh:
        fh.write(line + "\n")

# 1. list folder — Drive returns only 5 results per page by default, so paginate.
def list_folder():
    found, token, seen = [], None, set()
    while True:
        args = ["drive", "search_files", "--query", f"parentId = '{FOLDER}'", "--pageSize", "100"]
        if token:
            args += ["--pageToken", token]
        data = gws(*args)
        batch = data.get("files", []) if isinstance(data, dict) else []
        for f in batch:
            if f.get("id") not in seen:
                seen.add(f.get("id"))
                found.append(f)
        token = data.get("nextPageToken")
        if not token:
            break
    return found

files = list_folder()
if not files:
    log("folder listing empty or unreadable; nothing to do")
    sys.exit(0)
log(f"folder listing: {len(files)} files")

old = {}
if os.path.exists(STATE):
    try:
        old = json.load(open(STATE))
    except Exception:
        old = {}

new_state = {"zip": None, "docs": {}, "code": {}}
changes = []

# 2. source archive
zipmeta = gws("drive", "get_file_metadata", "--fileId", ZIP_ID)
z = zipmeta if zipmeta.get("mimeType") == "application/zip" else None
if z:
    sig = f"{z.get('modifiedTime')}|{z.get('fileSize')}|{z.get('id')}"
    new_state["zip"] = sig
    if old.get("zip") and old["zip"] != sig:
        dst = os.path.join(WORK, "source.zip")
        gws("drive", "download_file_content", "--fileId", z["id"], "--destinationPath", dst)
        if os.path.exists(dst) and os.path.getsize(dst) > 10000:
            with open(dst, "rb") as fh:
                if fh.read(2) != b"PK":
                    log("downloaded archive is not a zip; skipping")
                else:
                    before = subprocess.run(["git", "-C", REPO, "status", "--porcelain"],
                                            capture_output=True, text=True).stdout
                    r = subprocess.run(["unzip", "-o", "-q", dst,
                                        "-x", "keystore/*", "release/*", "*.jks", "keystore.properties",
                                        "-d", REPO], capture_output=True, text=True)
                    if r.returncode == 0:
                        names = subprocess.run(["unzip", "-Z1", dst], capture_output=True, text=True).stdout.splitlines()
                        tracked = [n for n in names if n.endswith((".kt", ".kts", ".md", ".txt", ".xml", ".pro", ".properties", ".toml"))
                                   and not n.startswith(("keystore/", "release/", "build/", ".gradle/"))]
                        if tracked:
                            subprocess.run(["git", "-C", REPO, "add", "--"] + tracked, capture_output=True)
                        diff = subprocess.run(["git", "-C", REPO, "diff", "--cached", "--quiet"])
                        if diff.returncode != 0:
                            subprocess.run(["git", "-C", REPO, "commit", "-m",
                                            "chore: sync source from Drive folder"], capture_output=True)
                            notify("source archive updated and committed")
                            changes.append("source archive updated and committed")
                        else:
                            changes.append("source archive refreshed (no tracked changes)")
                    else:
                        log("unzip failed: " + r.stderr[:200])
    elif not old.get("zip"):
        log("baseline source archive recorded: " + sig)

# 2b. new or changed Kotlin drop-ins (e.g. OverlayControlBar_v2.kt)
for f in files:
    title = f.get("title", "")
    mt = f.get("mimeType", "")
    if not title.lower().endswith((".kt", ".kts")):
        continue
    fid = f.get("id")
    sig = f"{f.get('modifiedTime')}|{f.get('fileSize')}"
    new_state["code"][fid] = sig
    if not old.get("code"):
        continue  # first run is a baseline
    if fid in old["code"] and old["code"][fid] == sig:
        continue
    base = re.sub(r"_v\d+$", "", os.path.splitext(title)[0]) + ".kt"
    matches = glob.glob(os.path.join(REPO, "app", "src", "main", "java", "**", base), recursive=True)
    if len(matches) != 1:
        log(f"skip {title}: expected one target named {base}, found {len(matches)}")
        continue
    dst = os.path.join(WORK, safe_name(title))
    gws("drive", "download_file_content", "--fileId", fid, "--destinationPath", dst)
    if os.path.exists(dst) and os.path.getsize(dst) > 100:
        shutil.copyfile(dst, matches[0])
        subprocess.run(["git", "-C", REPO, "add", "--", matches[0]], capture_output=True)
        diff = subprocess.run(["git", "-C", REPO, "diff", "--cached", "--quiet"])
        if diff.returncode != 0:
            subprocess.run(["git", "-C", REPO, "commit", "-m",
                            f"chore: apply Drive drop-in {title}"], capture_output=True)
        msg = f"applied Kotlin drop-in: {title} -> {os.path.relpath(matches[0], REPO)}"
        changes.append(msg)
        notify(msg)

# 3. new text docs
for f in files:
    title = f.get("title", "")
    mt = f.get("mimeType", "")
    if "google-apps.document" not in mt and not mt.startswith("text/"):
        continue
    if not re.search(r"\.(md|txt)(\b|$)", title, re.I) and "google-apps.document" not in mt:
        continue
    fid = f.get("id")
    sig = f"{f.get('modifiedTime')}|{f.get('fileSize')}"
    new_state["docs"][fid] = sig
    if old.get("docs") and fid not in old["docs"]:
        # New document: queue it for the applying agent.
        name = safe_name(title)
        if not name.lower().endswith((".md", ".txt")):
            name += ".txt"
        dst = os.path.join(INCOMING, name)
        gws("drive", "download_file_content", "--fileId", fid,
            "--exportMimeType", "text/plain", "--destinationPath", dst)
        content = ""
        if os.path.exists(dst):
            try:
                content = open(dst, encoding="utf-8", errors="replace").read()
            except Exception:
                content = ""
        with open(QUEUE, "a", encoding="utf-8") as q:
            q.write("\n\n--- DRIVE-DOC ---\n")
            q.write(f"TITLE: {title}\nID: {fid}\nMODIFIED: {f.get('modifiedTime')}\n\n")
            q.write(content[:20000])
            q.write("\n--- END-DOC ---\n")
        msg = f"new instruction doc queued: {title}"
        changes.append(msg)
        notify(msg)

json.dump(new_state, open(STATE, "w"), indent=2)
log("; ".join(changes) if changes else "no changes")
