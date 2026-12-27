"""Ad-hoc CLI for QA E2E steps (uses qa_lib)."""
import argparse, json, os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import qa_lib as q

def main():
    p = argparse.ArgumentParser()
    sub = p.add_subparsers(dest="cmd", required=True)
    d = sub.add_parser("dump"); d.add_argument("tag", nargs="?")
    t = sub.add_parser("tap")
    for k in ("id", "text", "text-contains", "desc", "desc-contains", "id-contains"):
        t.add_argument("--" + k)
    t.add_argument("--index", type=int, default=0)
    ty = sub.add_parser("type"); ty.add_argument("--id", required=True); ty.add_argument("--text", required=True); ty.add_argument("--append", action="store_true"); ty.add_argument("--clear", action="store_true"); ty.add_argument("--enter", action="store_true")
    k = sub.add_parser("key"); k.add_argument("codes", nargs="+")
    s = sub.add_parser("shot"); s.add_argument("name")
    w = sub.add_parser("wait"); w.add_argument("--id"); w.add_argument("--text-contains"); w.add_argument("--desc"); w.add_argument("--timeout", type=float, default=15)
    sw = sub.add_parser("swipe"); sw.add_argument("direction", choices=["up", "down"])
    sub.add_parser("state"); sub.add_parser("files"); sub.add_parser("mmkv"); sub.add_parser("stop"); sub.add_parser("clearapp"); sub.add_parser("launch")
    lc = sub.add_parser("logcat"); lc.add_argument("--clear", action="store_true")
    a = p.parse_args()
    if a.cmd == "dump":
        q.show(q.dump(tag=a.tag))
    elif a.cmd == "tap":
        sel = {}
        if a.id: sel["id"] = a.id
        if a.id_contains: sel["id_contains"] = a.id_contains
        if a.text: sel["text"] = a.text
        if a.text_contains: sel["text_contains"] = a.text_contains
        if a.desc: sel["desc"] = a.desc
        if a.desc_contains: sel["desc_contains"] = a.desc_contains
        hits = q.find_all(**sel)
        if not hits:
            print("NOT FOUND", sel); sys.exit(2)
        n = hits[min(a.index, len(hits) - 1)]
        pt = q.tap_node(n)
        print("tapped", pt, n["id"] or n["text"] or n["desc"])
    elif a.cmd == "type":
        q.type_into(a.id, a.text, append=a.append, clear=a.clear, enter=a.enter)
        print("typed into", a.id)
    elif a.cmd == "key":
        q.press(*a.codes); print("keys", a.codes)
    elif a.cmd == "shot":
        print(q.screenshot(a.name))
    elif a.cmd == "wait":
        sel = {}
        if a.id: sel["id"] = a.id
        if a.text_contains: sel["text_contains"] = a.text_contains
        if a.desc: sel["desc"] = a.desc
        n = q.wait_for(timeout=a.timeout, **sel)
        print("FOUND" if n else "TIMEOUT", (n or {}).get("id"), (n or {}).get("text", "")[:80], (n or {}).get("desc", "")[:40])
        sys.exit(0 if n else 1)
    elif a.cmd == "swipe":
        (q.swipe_up if a.direction == "up" else q.swipe_down)()
    elif a.cmd == "state":
        print("foreground:", q.foreground())
        print("notes ls:\n" + q.ls_notes())
        print("mmkv ls:\n" + q.ls_mmkv())
        print("tokens:", q.mmkv_token())
    elif a.cmd == "files":
        print(q.ls_notes())
        for n in q.ls_notes().splitlines():
            if n.endswith(".md") and ("welcome" in n or "cheatsheet" in n or "qa" in n.lower()):
                pass
    elif a.cmd == "mmkv":
        print(q.ls_mmkv()); print("tokens:", q.mmkv_token())
    elif a.cmd == "stop":
        q.stop(); print("stopped")
    elif a.cmd == "clearapp":
        print("pm clear:", q.clear_app())
    elif a.cmd == "launch":
        print(q.launch())
    elif a.cmd == "logcat":
        if a.clear:
            q.logcat_clear(); print("logcat cleared")
        else:
            print(json.dumps(q.logcat_dump("cli"), ensure_ascii=False, indent=1)[:3000])

if __name__ == "__main__":
    main()
