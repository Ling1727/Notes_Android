"""QA E2E helpers for MoJi Notes (independent verification on emulator-5554)."""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

ADB = os.environ.get("ADB", r"C:\Users\Ling\AppData\Local\Android\Sdk\platform-tools\adb.exe")
PKG = "com.ling.notes_android"
ACTIVITY = "com.ling.notes_android/.MainActivity"
ROOT = os.getcwd()
E2E_DIR = os.path.join(ROOT, ".tmp", "qa", "e2e")
SHOT_DIR = os.path.join(E2E_DIR, "screens")
DUMP_DIR = os.path.join(E2E_DIR, "dumps")
for _d in (E2E_DIR, SHOT_DIR, DUMP_DIR):
    os.makedirs(_d, exist_ok=True)

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")


def adb(*args, binary=False, timeout=60):
    r = subprocess.run([ADB, *args], capture_output=True, timeout=timeout)
    out = r.stdout if binary else r.stdout.decode("utf-8", "replace")
    err = r.stderr.decode("utf-8", "replace")
    return out, err, r.returncode


def sh(cmd, timeout=60):
    out, err, rc = adb("shell", cmd, timeout=timeout)
    return out.strip(), err.strip(), rc


BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def parse_bounds(b):
    m = BOUNDS_RE.match(b or "")
    return tuple(map(int, m.groups())) if m else None


def center(node):
    b = node["bounds"]
    return ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)


def dump(retries=6, tag=None):
    last = ""
    for _ in range(retries):
        adb("shell", "rm", "-f", "/sdcard/qa_ui.xml")
        out, err, rc = adb("shell", "uiautomator", "dump", "/sdcard/qa_ui.xml", timeout=40)
        raw, _, _ = adb("exec-out", "cat", "/sdcard/qa_ui.xml", binary=True)
        text = raw.decode("utf-8", "replace")
        start = text.find("<?xml")
        if start >= 0:
            try:
                root = ET.fromstring(text[start:])
                nodes = []
                for n in root.iter("node"):
                    nodes.append({
                        "id": n.get("resource-id", ""),
                        "text": n.get("text", ""),
                        "desc": n.get("content-desc", ""),
                        "cls": n.get("class", "").split(".")[-1],
                        "bounds": parse_bounds(n.get("bounds")),
                        "clickable": n.get("clickable") == "true",
                        "enabled": n.get("enabled", "true") == "true",
                        "selected": n.get("selected") == "true",
                        "checked": n.get("checked") == "true",
                        "focused": n.get("focused") == "true",
                        "scrollable": n.get("scrollable") == "true",
                    })
                if tag:
                    with open(os.path.join(DUMP_DIR, tag + ".xml"), "w", encoding="utf-8") as f:
                        f.write(text[start:])
                return nodes
            except ET.ParseError as e:
                last = "parse error: %s" % e
        else:
            last = "no xml rc=%s out=%s err=%s" % (rc, out.strip()[:100], err.strip()[:100])
        time.sleep(0.7)
    raise RuntimeError("uiautomator dump failed: " + last)


def match(n, id=None, id_contains=None, text=None, text_contains=None, desc=None, desc_contains=None):
    if id is not None and n["id"] != id: return False
    if id_contains is not None and id_contains not in n["id"]: return False
    if text is not None and n["text"] != text: return False
    if text_contains is not None and text_contains not in n["text"]: return False
    if desc is not None and n["desc"] != desc: return False
    if desc_contains is not None and desc_contains not in n["desc"]: return False
    return True


def find_all(nodes=None, **sel):
    nodes = dump() if nodes is None else nodes
    return [n for n in nodes if match(n, **sel)]


def wait_for(timeout=15, poll=0.45, nodes=None, **sel):
    deadline = time.time() + timeout
    if nodes is not None:
        for n in nodes:
            if match(n, **sel):
                return n
        return None
    while True:
        current = dump()
        hits = [n for n in current if match(n, **sel)]
        if hits:
            return hits[0]
        if time.time() >= deadline:
            return None
        time.sleep(poll)


def tap_node(n, settle=0.45):
    x, y = center(n)
    out, err, rc = sh("input tap %d %d" % (x, y))
    time.sleep(settle)
    return (x, y)


def tap(timeout=15, settle=0.45, **sel):
    n = wait_for(timeout=timeout, **sel)
    if not n:
        raise RuntimeError("tap target not found: %r" % (sel,))
    pt = tap_node(n, settle=settle)
    return n, pt


def tap_xy(x, y, settle=0.45):
    sh("input tap %d %d" % (x, y))
    time.sleep(settle)


def input_text(text):
    payload = text.replace(" ", "%s")
    out, err, rc = adb("shell", "input text '" + payload + "'", timeout=90)
    time.sleep(0.35)
    if rc != 0:
        print("  [warn] input text rc=%d err=%s" % (rc, err.strip()[:120]))


def press(*codes, settle=0.25):
    adb("shell", "input keyevent " + " ".join(codes))
    time.sleep(settle)


def type_into(field, text, append=False, clear=False, enter=False, settle=0.55):
    n = wait_for(id=field)
    if not n:
        raise RuntimeError("field not found: " + field)
    tap_node(n)
    time.sleep(settle)
    if clear:
        press("KEYCODE_MOVE_END")
        press(*(["KEYCODE_DEL"] * 40))
    if append:
        press("KEYCODE_MOVE_END")
    chunks = text.split("\n")
    for i, chunk in enumerate(chunks):
        if i > 0:
            press("KEYCODE_ENTER")
        if chunk:
            input_text(chunk)
    if enter:
        press("KEYCODE_ENTER")
    time.sleep(0.4)


def swipe(x, y1, y2, ms=350, settle=0.6):
    sh("input swipe %d %d %d %d %d" % (x, y1, x, y2, ms))
    time.sleep(settle)


def swipe_up(x=640, y1=1900, y2=900, ms=350):
    swipe(x, y1, y2, ms)


def swipe_down(x=640, y1=900, y2=1900, ms=350):
    swipe(x, y1, y2, ms)


def screenshot(name):
    raw, err, rc = adb("exec-out", "screencap", "-p", binary=True, timeout=60)
    path = os.path.join(SHOT_DIR, name + ".png")
    with open(path, "wb") as f:
        f.write(raw)
    if len(raw) < 1000:
        raise RuntimeError("screenshot too small: %d bytes %s" % (len(raw), err[:100]))
    return path


def launch(wait=1.2):
    out, err, rc = adb("shell", "am start -W -n " + ACTIVITY, timeout=60)
    time.sleep(wait)
    return out.strip()


def stop():
    adb("shell", "am force-stop " + PKG)
    time.sleep(0.7)


def clear_app():
    out, err, rc = adb("shell", "pm clear " + PKG)
    time.sleep(0.9)
    return out.strip()


def foreground():
    out, _, _ = sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'")
    return out.strip()


def run_as(*args, binary=False, timeout=60):
    out, err, rc = adb("exec-out", "run-as", PKG, *args, binary=binary, timeout=120)
    return out if binary else out


def ls_notes():
    return run_as("ls", "-la", "files/notes")


def read_note_file(name):
    return run_as("cat", "files/notes/" + name)


def ls_mmkv():
    return run_as("ls", "-la", "files/mmkv")


def mmkv_token():
    """Return moji_ tokens visible in the default MMKV file, or []."""
    try:
        raw = run_as("cat", "files/mmkv/mmkv.default", binary=True)
    except Exception:
        return []
    return sorted(set(m.group(0).decode() for m in re.finditer(rb"moji_[0-9a-f]{16,}", raw)))


def logcat_clear():
    adb("logcat", "-c")
    adb("logcat", "-b", "crash", "-c")


def logcat_dump(tag):
    full, _, _ = adb("logcat", "-d", "-v", "threadtime", timeout=90)
    crash, _, _ = adb("logcat", "-d", "-b", "crash", "-v", "time", timeout=90)
    exitinfo, _, _ = sh("dumpsys activity exit-info " + PKG, timeout=60)
    with open(os.path.join(E2E_DIR, tag + "-logcat.txt"), "w", encoding="utf-8") as f:
        f.write(full)
    with open(os.path.join(E2E_DIR, tag + "-crash.txt"), "w", encoding="utf-8") as f:
        f.write(crash)
    with open(os.path.join(E2E_DIR, tag + "-exitinfo.txt"), "w", encoding="utf-8") as f:
        f.write(exitinfo)
    bad_full = []
    for line in full.splitlines():
        if PKG in line and re.search(r"FATAL EXCEPTION|AndroidRuntime|ANR in|Process: ", line):
            bad_full.append(line)
    bad_crash = [l for l in crash.splitlines() if l.strip()]
    return {"bad_full": bad_full, "crash_lines": bad_crash, "crash_count": len(bad_crash), "exitinfo": exitinfo.strip()}


def extract_texts(nodes=None):
    nodes = dump() if nodes is None else nodes
    out = []
    for n in nodes:
        if n["text"]:
            out.append(n["text"])
        if n["desc"]:
            out.append(n["desc"])
    return out


def show(nodes, only_tagged=False):
    for n in nodes:
        if not (n["id"] or n["text"] or n["desc"]):
            continue
        if only_tagged and not n["id"]:
            continue
        flags = []
        if n["clickable"]: flags.append("click")
        if n["enabled"] is False: flags.append("disabled")
        if n["selected"]: flags.append("selected")
        if n["checked"]: flags.append("checked")
        if n["focused"]: flags.append("focused")
        print("id=%r text=%r desc=%r cls=%s bounds=%s %s" % (n["id"], n["text"][:160], n["desc"][:60], n["cls"], n["bounds"], " ".join(flags)))


def pixel(path, points):
    from PIL import Image
    im = Image.open(path).convert("RGB")
    return {str(p): "#%02X%02X%02X" % im.getpixel(p) for p in points}

RESULTS = []


def check(name, cond, detail=""):
    ok = bool(cond)
    RESULTS.append({"name": name, "ok": ok, "detail": str(detail)})
    print(("[PASS] " if ok else "[FAIL] ") + name + ((" — " + str(detail)) if detail != "" else ""))
    return ok


def finish(scenario):
    import json
    failed = [r for r in RESULTS if not r["ok"]]
    print("SUMMARY %s: %d passed, %d failed" % (scenario, len(RESULTS) - len(failed), len(failed)))
    with open(os.path.join(E2E_DIR, scenario + "-results.json"), "w", encoding="utf-8") as f:
        json.dump(RESULTS, f, ensure_ascii=False, indent=1)
    return 0 if not failed else 1


def save_state(**kw):
    import json
    path = os.path.join(E2E_DIR, "state.json")
    state = {}
    if os.path.exists(path):
        try:
            with open(path, "r", encoding="utf-8") as f:
                state = json.load(f)
        except Exception:
            state = {}
    state.update(kw)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(state, f, ensure_ascii=False, indent=1)
    return state


def load_state():
    import json
    path = os.path.join(E2E_DIR, "state.json")
    if not os.path.exists(path):
        return {}
    try:
        with open(path, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return {}


def all_text(nodes):
    return "\n".join([n["text"] for n in nodes if n["text"]] + [n["desc"] for n in nodes if n["desc"]])


def md_files(ls_output=None):
    out = ls_notes() if ls_output is None else ls_output
    return sorted(set(re.findall(r"([A-Za-z0-9_-]+\.md)\b", out)))


def mmkv_has(needle):
    try:
        raw = run_as("cat", "files/mmkv/mmkv.default", binary=True)
    except Exception:
        return False
    return needle.encode() in raw
