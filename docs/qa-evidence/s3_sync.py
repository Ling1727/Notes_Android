"""Scenario 3: menu 同步与备份 -> Profile sync card; trigger sync; NotConfigured snackbar; no network."""
import os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import qa_lib as q

home = q.wait_for(id="home_screen", timeout=15)
if home is None:
    q.launch(); home = q.wait_for(id="home_screen", timeout=20)
q.check("home screen available", home is not None)
q.tap(id="tab_notes"); time.sleep(0.5)

print("== menu 同步与备份 ==")
q.tap(id="more_menu")
q.wait_for(id="menu_sync", timeout=8)
q.tap(id="menu_sync")
prof = q.wait_for(id="profile_tab", timeout=10)
q.check("同步与备份 jumps to Profile tab", prof is not None)
time.sleep(1.4)
nodes = q.dump(tag="13_sync_focus")
ids = {n["id"] for n in nodes if n["id"]}
txt = q.all_text(nodes)
q.check("sync card visible after jump", "sync_card" in ids and "sync_button" in ids, str(sorted(i for i in ids if "sync" in i)))
q.check("sync card states 未配置 · 即将支持 + reserved stack", "云端同步" in txt and "未配置 · 即将支持" in txt and "已预留 OkHttp + Retrofit 同步通道，" in txt and "接入后端后即可启用。" in txt)
q.check("sync card states local mode, nothing uploaded", "当前为本地模式，不会上传你的笔记" in txt)
q.screenshot("13_sync_focus")

print("== trigger sync check ==")
caught = None
for attempt in range(3):
    q.tap(id="sync_button")
    time.sleep(0.15)
    shot = q.screenshot("14_sync_snackbar" if attempt == 0 else "14_sync_snackbar_retry%d" % attempt)
    nodes = q.dump(tag="14_sync_snackbar" if attempt == 0 else "14_sync_snackbar_retry%d" % attempt)
    hits = [n for n in nodes if "同步服务尚未配置" in n["text"]]
    if hits:
        caught = hits[0]
        break
    time.sleep(0.35)
q.check("sync tap shows snackbar 同步服务尚未配置，笔记已安全保存在本机", caught is not None, repr(caught["text"] if caught else ""))
print("snackbar text:", repr(caught["text"]) if caught else None)

print("== snackbar consumed, button back to idle ==")
time.sleep(4.6)
nodes = q.dump(tag="14b_sync_after_snackbar")
txt = q.all_text(nodes)
q.check("snackbar auto-dismissed and consumed", "同步服务尚未配置" not in txt)
q.check("sync button back to 检查同步服务", "检查同步服务" in txt and "正在检查同步服务" not in txt)

lc = q.logcat_dump("s3")
full = open(os.path.join(q.E2E_DIR, "s3-logcat.txt"), encoding="utf-8", errors="replace").read()
netlines = [l for l in full.splitlines() if ("okhttp" in l.lower() or "moji-notes.example" in l or "api.moji-notes" in l) and q.PKG in l]
q.check("no app network call logged (no okhttp / api.moji-notes lines)", not netlines, str(netlines[:3]))
q.check("no crash/ANR lines for app in logcat", not lc["bad_full"], str(lc["bad_full"][:3]))
q.check("crash buffer empty", lc["crash_count"] == 0, str(lc["crash_lines"][:3]))
q.tap(id="tab_notes"); time.sleep(0.5)
sys.exit(q.finish("s3_sync"))
