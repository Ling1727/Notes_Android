"""Scenario 4: read-only preview of seed notes (full content, scrolling, Markdown rendering) + edit raw view + clean back."""
import os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import qa_lib as q

home = q.wait_for(id="home_screen", timeout=15)
if home is None:
    q.launch(); home = q.wait_for(id="home_screen", timeout=20)
q.check("home screen available", home is not None)
ls_before = q.ls_notes()

print("== open Markdown 速查 (preview) ==")
q.tap(id="note_card_markdown-cheatsheet")
pt = q.wait_for(id="editor_preview_title", timeout=12)
q.check("tapping a card opens editor preview", pt is not None, repr((pt or {}).get("text", "")))
time.sleep(0.5)
nodes = q.dump(tag="15_cheatsheet_preview")
txt = q.all_text(nodes)
q.check("top bar shows 笔记详情 and delete action", "笔记详情" in txt and any(n["id"] == "editor_delete" for n in nodes))
q.check("preview shows full title + meta", any(n["id"] == "editor_preview_title" and n["text"] == "Markdown 速查" for n in nodes) and "更新于" in txt)
q.check("preview renders headings/bold/italic/strike/code without raw markers", "标题与强调" in txt and "粗体" in txt and "斜体" in txt and "删除线" in txt and "行内代码" in txt and "**粗体**" not in txt and "`行内代码`" not in txt)
q.check("preview renders inline code text for heading markers", "表示不同级别的标题" in txt)
q.screenshot("15_cheatsheet_preview")

print("== scroll through full notes ==")
seen = set(n["text"] for n in nodes if n["text"])
seen_desc = set(n["desc"] for n in nodes if n["desc"])
found_end = False
for i in range(9):
    q.swipe_up()
    nodes = q.dump(tag="16_cheatsheet_scroll_%d" % i)
    seen |= set(n["text"] for n in nodes if n["text"])
    seen_desc |= set(n["desc"] for n in nodes if n["desc"])
    if i == 2:
        q.screenshot("16_cheatsheet_scrolled")
    if "现在，试着用这些语法写一篇属于你的笔记吧。" in seen:
        found_end = True
        q.screenshot("16_cheatsheet_bottom")
        break
joined = "\n".join(sorted(seen))
print("seen desc:", sorted(d for d in seen_desc if d in ("已完成", "未完成")))
q.check("scrolling reaches the end of the full content", found_end)
q.check("nested list rendered (小香蕉（嵌套一层）)", "小香蕉（嵌套一层）" in joined)
q.check("ordered list rendered (先写下想法)", "先写下想法" in joined)
q.check("task list rendered with checkbox state", "安装墨记" in joined and "写下第一篇笔记" in joined and ("已完成" in seen_desc) and ("未完成" in seen_desc))
q.check("quote rendered", "好的笔记不是一次写完的，而是慢慢长出来的。" in joined)
q.check("fenced code block rendered with language content", "在三个反引号后面写上语言名称" in joined and "fun greet(name: String): String {" in joined and "```kotlin" not in joined)
q.check("link rendered as text", "Markdown 指南" in joined)

print("== switch to edit mode: raw Markdown is shown in the field ==")
q.tap(id="editor_mode_edit")
et = q.wait_for(id="editor_title", timeout=10)
q.check("编辑 mode shows title + content fields", et is not None)
nodes = q.dump(tag="17_cheatsheet_edit")
txt = q.all_text(nodes)
q.check("top bar switches to 编辑笔记", "编辑笔记" in txt)
content_nodes = [n for n in nodes if n["id"] == "editor_content"]
raw = content_nodes[0]["text"] if content_nodes else ""
print("editor_content chars:", len(raw))
q.check("raw markdown intact in edit field", "## 标题与强调" in raw and "**粗体**：用两个星号包裹" in raw and "```kotlin" in raw and "- [x] 安装墨记" in raw and "[Markdown 指南](https://www.markdownguide.org/)" in raw)
q.check("title field holds Markdown 速查", any(n["id"] == "editor_title" and n["text"] == "Markdown 速查" for n in nodes))
q.screenshot("17_cheatsheet_edit")
q.tap(id="editor_mode_preview"); time.sleep(0.6)
nodes = q.dump(tag="17b_back_to_preview")
q.check("switching back to preview hides edit fields", not any(n["id"] == "editor_title" for n in nodes) and any(n["id"] == "editor_preview_title" for n in nodes))

print("== clean back closes without dialog and does not write ==")
q.tap(id="editor_back")
home = q.wait_for(id="home_screen", timeout=12)
q.check("back from clean preview returns to home without dialog", home is not None)
ls_after_cheat = q.ls_notes()
q.check("opening/closing cheatsheet did not rewrite any note file", ls_after_cheat == ls_before, "before=%r after=%r" % (ls_before[:80], ls_after_cheat[:80]))

print("== open 欢迎来到墨记 ==")
q.tap(id="note_card_welcome-to-moji")
wt = q.wait_for(id="editor_preview_title", timeout=12)
q.check("welcome note opens in preview", wt is not None and wt["text"] == "欢迎来到墨记", repr((wt or {}).get("text", "")))
time.sleep(0.5)
nodes = q.dump(tag="18_welcome_preview")
seen = set(n["text"] for n in nodes if n["text"])
seen_desc = set(n["desc"] for n in nodes if n["desc"])
q.check("welcome renders H2 sections and bold task items", "三步开始" in seen and "小提示" in seen and any("点击右下角的 + 按钮" in t for t in seen) and any("打开右上角的" in t for t in seen), str([t for t in seen if "右下角" in t or "右上角" in t]))
q.check("welcome task checkboxes are unchecked (未完成)", "未完成" in seen_desc and "已完成" not in seen_desc, str(sorted(seen_desc)))
q.check("welcome body has no raw ** markers", not any("**" in t for t in seen), str([t for t in seen if "**" in t][:2]))
q.screenshot("18_welcome_preview")
end_seen = False
for i in range(4):
    q.swipe_up()
    nodes = q.dump(tag="18_welcome_scroll_%d" % i)
    if i == 0: q.screenshot("18b_welcome_scrolled")
    seen |= set(n["text"] for n in nodes if n["text"])
    if any("准备好了吗？点击" in t for t in seen):
        end_seen = True; break
q.check("welcome full content reachable (开场 + 结尾)", "把想法写下来，让笔记安静地留在你的设备上。" in seen and end_seen, str([t for t in seen if "准备好了吗" in t][:1]))
q.check("welcome mentions sync reserved + local only", any("云端同步通道已经预留" in t for t in seen))

q.tap(id="editor_back")
home = q.wait_for(id="home_screen", timeout=12)
q.check("back from welcome preview returns to home", home is not None)
ls_after_welcome = q.ls_notes()
q.check("opening/closing welcome did not rewrite any note file", ls_after_welcome == ls_before)

lc = q.logcat_dump("s4")
q.check("no crash/ANR lines for app in logcat", not lc["bad_full"], str(lc["bad_full"][:3]))
q.check("crash buffer empty", lc["crash_count"] == 0, str(lc["crash_lines"][:3]))
sys.exit(q.finish("s4_preview"))
