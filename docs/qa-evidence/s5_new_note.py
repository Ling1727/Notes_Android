"""Scenario 5: FAB new note -> type title/body -> preview -> save -> closes to home -> verify new .md on disk."""
import os, re, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import qa_lib as q

home = q.wait_for(id="home_screen", timeout=15)
if home is None:
    q.launch(); home = q.wait_for(id="home_screen", timeout=20)
q.check("home screen available", home is not None)
ls_before = q.ls_notes()
token_before = q.mmkv_token()

print("== FAB -> new note in edit mode ==")
q.tap(id="fab_add_note")
et = q.wait_for(id="editor_title", timeout=10)
q.check("FAB opens new note editor", et is not None)
nodes = q.dump(tag="19_new_edit")
ids = {n["id"] for n in nodes if n["id"]}
txt = q.all_text(nodes)
q.check("top bar shows 新建笔记", "新建笔记" in txt)
q.check("new note defaults to edit mode (title/content fields, no preview title)", "editor_title" in ids and "editor_content" in ids and "editor_preview_title" not in ids)
q.check("new note has no delete entry", "editor_delete" not in ids)
q.check("empty edit fields show placeholders", "开始用 Markdown 记录…" in txt and any(n["id"] == "editor_title" and n["text"] == "" for n in nodes) and any(n["id"] == "editor_content" and n["text"] == "" for n in nodes))
q.screenshot("19_new_edit")

print("== type title + markdown body ==")
q.type_into("editor_title", "QA E2E Note")
body = "Hello QA note\n**bold** QA\n# Heading QA\n- item QA"
q.type_into("editor_content", body)
time.sleep(0.5)
nodes = q.dump(tag="20_new_typed")
print("  title text:", repr([n["text"] for n in nodes if n["id"] == "editor_title"]))
print("  content text:", repr([n["text"] for n in nodes if n["id"] == "editor_content"]))
actual_title = next((n["text"] for n in nodes if n["id"] == "editor_title"), "")
actual_body = next((n["text"] for n in nodes if n["id"] == "editor_content"), "")
q.check("title typed correctly", actual_title == "QA E2E Note", repr(actual_title))
q.check("markdown characters typed correctly (** # - and newlines)", "**bold** QA" in actual_body and "# Heading QA" in actual_body and "- item QA" in actual_body and actual_body.count("\n") >= 3, repr(actual_body[:120]))
q.screenshot("20_new_typed")

print("== preview shows the live draft rendered ==")
q.tap(id="editor_mode_preview")
pt = q.wait_for(id="editor_preview_title", timeout=10)
q.check("preview shows draft title QA E2E Note", pt is not None and pt["text"] == "QA E2E Note", repr((pt or {}).get("text", "")))
time.sleep(0.5)
nodes = q.dump(tag="21_new_preview")
txt = q.all_text(nodes)
q.check("draft markdown rendered: heading without #, bold without **, list without -", "Heading QA" in txt and "bold QA" in txt and "item QA" in txt and "# Heading QA" not in txt and "**bold** QA" not in txt and "- item QA" not in txt, txt[:200].replace("\n", " | "))
q.check("new draft meta shows 新建草稿", "新建草稿" in txt)
q.check("not saved yet: dirty badge visible in preview", "未保存的更改" in txt)
q.screenshot("21_new_preview")

print("== save new note -> closes to home ==")
q.tap(id="editor_save")
home = q.wait_for(id="home_screen", timeout=12)
q.check("saving a new note closes the editor", home is not None)
time.sleep(1.0)
nodes = q.dump(tag="22_home_new_note")
txt = q.all_text(nodes)
ids = {n["id"] for n in nodes if n["id"]}
q.check("home count becomes 3 篇", "3 篇" in txt)
q.check("new card titled QA E2E Note appears in list", "QA E2E Note" in txt)
new_card = next((n["id"] for n in nodes if n["id"].startswith("note_card_") and n["id"] not in ("note_card_welcome-to-moji", "note_card_markdown-cheatsheet")), None)
q.check("new card has a UUID-based tag", new_card is not None and re.match(r"^note_card_[0-9a-f-]{36}$", new_card or "") is not None, str(new_card))
welcome_bounds = next((n["bounds"] for n in nodes if n["id"] == "note_card_welcome-to-moji"), None)
new_bounds = next((n["bounds"] for n in nodes if n["id"] == new_card), None)
q.check("new note sorts to the top of the list", new_bounds is not None and welcome_bounds is not None and new_bounds[1] < welcome_bounds[1], "new=%s welcome=%s" % (new_bounds, welcome_bounds))
q.check("card excerpt shows the body plain text", "Hello QA note" in txt and "bold QA" in txt)
q.screenshot("22_home_new_note")

print("== disk verification for the new note ==")
ls = q.ls_notes()
files = q.md_files(ls)
q.check("three .md files on disk", len(files) == 3, str(files))
new_files = [f for f in files if f not in ("welcome-to-moji.md", "markdown-cheatsheet.md")]
q.check("exactly one new .md file", len(new_files) == 1, str(new_files))
new_file = new_files[0] if new_files else ""
content = q.read_note_file(new_file) if new_file else ""
os.makedirs(os.path.join(q.E2E_DIR, "files"), exist_ok=True)
if content:
    open(os.path.join(q.E2E_DIR, "files", "new-note.md"), "w", encoding="utf-8").write(content)
print("new file:", new_file)
print("new file content:\n" + content)
m = re.match(r'^---\nid: "([^"]+)"\ntitle: "((?:[^"\\]|\\.)*)"\ncreatedAt: (\d+)\nupdatedAt: (\d+)\n---\n(.*)$', content, re.S)
q.check("new file has well-formed front matter + body", m is not None, repr(content[:80]))
if m:
    nid, title_json, created, updated, file_body = m.group(1), m.group(2), int(m.group(3)), int(m.group(4)), m.group(5)
    q.check("file id matches file name and is UUID-like", new_file == nid + ".md" and re.match(r"^[0-9a-f-]{36}$", nid) is not None, "%s vs %s" % (new_file, nid))
    q.check("file title is QA E2E Note", title_json == "QA E2E Note", repr(title_json))
    q.check("timestamps are sane epoch millis (created == updated, within 1s)", created == updated and created > 1_700_000_000_000, "created=%d updated=%d" % (created, updated))
    q.check("file body preserves raw Markdown exactly as typed", file_body == body, repr(file_body))
    q.check("new card tag matches note id", new_card == "note_card_" + nid, "%s vs %s" % (new_card, nid))
    q.save_state(note_id=nid, note_file=new_file, note_card=new_card, note_created=created, note_updated=updated, note_body=body)
q.check("existing notes untouched (seed files still present)", "welcome-to-moji.md" in files and "markdown-cheatsheet.md" in files)
q.check("token unchanged by note save", q.mmkv_token() == token_before, str(q.mmkv_token()))

lc = q.logcat_dump("s5")
q.check("no crash/ANR lines for app in logcat", not lc["bad_full"], str(lc["bad_full"][:3]))
q.check("crash buffer empty", lc["crash_count"] == 0, str(lc["crash_lines"][:3]))
sys.exit(q.finish("s5_new_note"))
