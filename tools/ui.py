"""Small UiAutomator helper for manually exercising the app on the emulator."""

import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

ADB = os.environ.get(
    "ADB",
    r"C:\Users\Ling\AppData\Local\Android\Sdk\platform-tools\adb.exe",
)
BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def adb(*args, check=True):
    result = subprocess.run([ADB, *args], capture_output=True)
    if check and result.returncode != 0:
        sys.stderr.write(result.stderr.decode("utf-8", "replace"))
    return result


def dump_xml():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    raw = adb("exec-out", "cat", "/sdcard/ui.xml").stdout
    text = raw.decode("utf-8", "replace")
    start = text.find("<?xml")
    return ET.fromstring(text[start:])


def nodes():
    root = dump_xml()
    for node in root.iter("node"):
        rid = node.get("resource-id", "")
        label = node.get("text", "")
        desc = node.get("content-desc", "")
        if rid or label or desc:
            yield {
                "id": rid,
                "text": label,
                "desc": desc,
                "cls": node.get("class", ""),
                "bounds": node.get("bounds", ""),
                "clickable": node.get("clickable") == "true",
                "focused": node.get("focused") == "true",
                "checked": node.get("checked") == "true",
            }


def center(bounds):
    m = BOUNDS_RE.match(bounds or "")
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2


def matches(item, selector):
    for key, value in selector.items():
        if value is None:
            continue
        if key == "id":
            if item["id"] != value:
                return False
        elif key == "id_prefix":
            if not item["id"].startswith(value):
                return False
        elif key == "text":
            if item["text"] != value:
                return False
        elif key == "text_contains":
            if value not in item["text"]:
                return False
        elif key == "desc":
            if item["desc"] != value:
                return False
        elif key == "desc_contains":
            if value not in item["desc"]:
                return False
    return True


def find(selector, index=0):
    found = [item for item in nodes() if matches(item, selector)]
    if not found:
        return None
    return found[min(index, len(found) - 1)]


def tap_item(item):
    if not item:
        return False
    point = center(item["bounds"])
    if not point:
        return False
    adb("shell", "input", "tap", str(point[0]), str(point[1]))
    print("tapped", point, item["id"] or item["text"] or item["desc"])
    return True


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    sub.add_parser("dump")
    tap_p = sub.add_parser("tap")
    for name in ("id", "id_prefix", "text", "text_contains", "desc", "desc_contains"):
        tap_p.add_argument(f"--{name}")
    tap_p.add_argument("--index", type=int, default=0)

    type_p = sub.add_parser("type")
    type_p.add_argument("--id")
    type_p.add_argument("--text")
    type_p.add_argument("--content", required=True)
    type_p.add_argument("--clear", action="store_true")
    type_p.add_argument("--enter", action="store_true")

    shot_p = sub.add_parser("screenshot")
    shot_p.add_argument("path")

    args = parser.parse_args()

    if args.command == "dump":
        for item in nodes():
            print(
                f"id={item['id']!r} text={item['text']!r} desc={item['desc']!r} "
                f"cls={item['cls'].split('.')[-1]} bounds={item['bounds']} "
                f"clickable={item['clickable']} focused={item['focused']} checked={item['checked']}"
            )
        return 0

    if args.command == "tap":
        selector = {
            key: getattr(args, key)
            for key in ("id", "id_prefix", "text", "text_contains", "desc", "desc_contains")
        }
        item = find(selector, args.index)
        if not item:
            sys.stderr.write("No matching node.\n")
            return 2
        return 0 if tap_item(item) else 1

    if args.command == "type":
        item = find({"id": args.id, "text": args.text}) if (args.id or args.text) else None
        if item and not tap_item(item):
            return 1
        if args.clear:
            adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
            adb("shell", "input", "keyevent", "--longpress", "KEYCODE_DEL")
        escaped = args.content.replace(" ", "%s")
        if escaped:
            adb("shell", "input", "text", escaped)
        if args.enter:
            adb("shell", "input", "keyevent", "KEYCODE_ENTER")
        return 0

    if args.command == "screenshot":
        os.makedirs(os.path.dirname(os.path.abspath(args.path)), exist_ok=True)
        adb("shell", "screencap", "-p", "/sdcard/_shot.png")
        adb("pull", "/sdcard/_shot.png", args.path)
        print("saved", args.path)
        return 0

    return 1


if __name__ == "__main__":
    raise SystemExit(main())