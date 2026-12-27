# -*- coding: utf-8 -*-
import io, sys, shutil
p = 'docs/QA_REPORT.md'
s = io.open(p, encoding='utf-8').read()
def rep(old, new):
    global s
    if old not in s:
        print('MISSING:', old[:80]); sys.exit(1)
    s = s.replace(old, new, 1)

rep('8 个场景脚本、220 项断言：214 通过，**6 项为 QA 脚本自身假设错误（已逐项澄清，非应用缺陷）**，0 项应用行为失败', '9 个场景脚本、242 项断言：236 通过，**6 项为 QA 脚本自身假设错误（已逐项澄清，非应用缺陷）**，0 项应用行为失败')
rep('| 最终 APK 冒烟 | **通过** | 覆盖安装保留数据 → 自动登录 + 3 篇笔记齐全；`pm clear` → 干净登录 → 2 篇种子；收尾停在干净登录页 |', '| 最终 APK 冒烟 | **通过** | 覆盖安装保留数据 → 自动登录 + 3 篇笔记齐全；`pm clear` → 干净登录 → 2 篇种子；s9 删除取消/确认、空状态、删空重启不复活种子全通过；收尾停在干净登录页 |')
rep('场景脚本 `s1`–`s8`', '场景脚本 `s1`–`s9`')
s9row = '| s9 删除/空状态/不复活（最终 APK） | 22/22 | 最终 APK 上登录后 2 篇种子；打开速查点删除：弹窗「删除这篇笔记？」「删除后无法恢复，这篇笔记会从本机移除。」（取消/删除，tag 可定位）；「取消」留在编辑页且文件仍在；再次删除并确认 → 首页 `1 篇`、速查卡片消失、`markdown-cheatsheet.md` 从磁盘移除；删除最后一篇（欢迎）→ 空状态：`notes_empty`、「还没有笔记」「写下第一条 Markdown 笔记」、`empty_add_note` 可见、`0 篇`、顶栏/FAB/两 tab 仍在、`files/notes` 0 个 `.md`、`notes_seeded` 仍在；force-stop 重启 → 自动登录、仍是空状态、0 个 `.md`（种子不复活）；无崩溃；最后 `pm clear` 停在登录页 |'
rep('\n\n**汇总**：220 项脚本断言 = 214 通过 + 6 项 QA 脚本假设错误（0 项应用行为失败）。', '\n' + s9row + '\n\n**汇总**：242 项脚本断言 = 236 通过 + 6 项 QA 脚本假设错误（0 项应用行为失败）。')
rep('| 首页：顶部左品牌右三点、卡片标题+摘要、FAB、底部两 tab、空状态、示例笔记 | **通过** | 静态 + E2E s1/s2/s3/s7/s8；空状态在 s8 之外由 lead 验证 CTA，QA 删除场景见 §9（QA 未点空状态 CTA，FAB 新建已验证） |', '| 首页：顶部左品牌右三点、卡片标题+摘要、FAB、底部两 tab、空状态、示例笔记 | **通过** | 静态 + E2E s1/s2/s3/s7/s8/s9；空状态（`notes_empty`、文案、`empty_add_note` 可见、`0 篇`）由 QA s9 验证；空状态 CTA 未点击，FAB 新建由 s5 验证 |')
rep('| 详情/编辑：全屏预览、编辑/预览切换、保存后重启保留、Markdown 渲染、FAB 新建、未保存返回确认、可删除 | **通过** | EditorVM 34 + E2E s4/s5/s6；删除确认与空状态由 lead 验证并在 QA s7 前后数据中体现（QA 自己未单独执行删除；见 §9） |', '| 详情/编辑：全屏预览、编辑/预览切换、保存后重启保留、Markdown 渲染、FAB 新建、未保存返回确认、可删除 | **通过** | EditorVM 34 + E2E s4/s5/s6/s9（删除取消/确认、空状态、删空重启不复活种子，均在最终 APK） |')
rep('| 文件真实为 `filesDir/notes/*.md`（front matter + 原始 Markdown）；增删改与磁盘一致 | **通过** | Codec 25 + Store 13 + Repo 15 + E2E s1/s5/s6 `run-as` 实读（新建/修改/放弃/重启）；删除未由 QA 实读，见 §9 |', '| 文件真实为 `filesDir/notes/*.md`（front matter + 原始 Markdown）；增删改与磁盘一致 | **通过** | Codec 25 + Store 13 + Repo 15 + E2E s1/s5/s6/s9 `run-as` 实读（新建/修改/放弃/重启/删除：取消保留、确认删除、删空 0 文件、重启不复活） |')
rep('> 说明：**删除确认 / 删空后种子不复活 / 空状态 CTA** 这组行为由 lead 在其 E2E 中覆盖（README §210-221、lead 报告）；QA 的独立 E2E 聚焦登录、种子、预览/编辑/保存/放弃、新建、主题、同步、退出、重启与最终 APK 冒烟。QA 侧验证了“放弃不写盘、保存写盘一致、重启保留”，以及退出登录后笔记保留；未重复执行删除到空流程（时间预算内优先覆盖独立路径）。', '> 说明：删除取消/确认、空状态与删空重启不复活种子已由 QA s9 在最终 APK 上覆盖；旋转保留草稿由 lead 验证（QA 未重复）；空状态 CTA 仅验证可见、未点击（FAB 新建已由 s5 覆盖）。')
rep('4. **删除到空/空状态 CTA/删除后不复活种子**：QA 未单独执行（由 lead E2E 覆盖）；QA 验证了删除周边的数据完整性（放弃/保存/退出保留）与此前 lead 的删除结果。', '4. **空状态 CTA 点击**：s9 验证了 CTA 按钮可见（`empty_add_note`）但未点击；删除取消/确认、删空后 0 文件、重启不复活种子已在最终 APK 上验证；FAB 新建由 s5 覆盖。')
rep('、关于/菜单、最终 APK 升级与干净安装。', '、关于/菜单、最终 APK 升级与干净安装、删除取消/确认+空状态+删空重启不复活种子（最终 APK）。')
rep('(2) 「模拟器端到端验证（Lead + QA 独立执行）」中的「旋转保留草稿」「空状态 CTA」「删除到空不复活」为 lead 验证项，QA 未重复，合并表述本身成立，建议保留“Lead + QA”限定。', '(2) 「模拟器端到端验证（Lead + QA 独立执行）」中的「旋转保留草稿」为 lead 验证项（QA 未重复）；「删除确认/空状态/删空不复活种子」现由 QA s9 在最终 APK 上独立验证；合并表述成立。')
rep('- 删除确认/删空后不复活种子/空状态 CTA：由 lead E2E 覆盖；QA 未单独执行。', '- 空状态「新建笔记」CTA 点击跳转：QA 仅验证按钮可见，未点击（FAB 新建已验证）；删除确认、删空后 0 文件、重启不复活种子已由 QA s9 在最终 APK 验证。')
rep('E2E s1/s5/s6（2 篇种子、新建置顶、更新标题与摘要、`plus saved QA` 出现在卡片摘要）', 'E2E s1/s5/s6/s9（2 篇种子、新建置顶、更新标题与摘要、`plus saved QA` 出现在卡片摘要、删除后计数与空状态）')
rep('静态 + `NoteEditorViewModelTest` 34 + E2E s4（完整预览/滚动到底/编辑原文）s6（改标题+正文/预览草稿/保存/重启保留）', '静态 + `NoteEditorViewModelTest` 34 + E2E s4（完整预览/滚动到底/编辑原文）s6（改标题+正文/预览草稿/保存/重启保留）s9（删除确认/取消、空状态）')
rep('静态 + Codec 25 + Store 13 + Repo 15 + Parser 47 + EditorVM 34 + E2E s4/s5/s6 + `run-as` 实读 `.md`（新建、修改、放弃不改写、重启不变、无 `.tmp` 残留）', '静态 + Codec 25 + Store 13 + Repo 15 + Parser 47 + EditorVM 34 + E2E s4/s5/s6/s9 + `run-as` 实读 `.md`（新建、修改、放弃不改写、删除、重启不变、无 `.tmp` 残留）')
rep('E2E：`.tmp/qa/e2e/{s1_login,s2_auto_theme,s3_sync,s4_preview,s5_new_note,s6_edit_save,s7_logout,s8_final_smoke}-results.json`', 'E2E：`.tmp/qa/e2e/{s1_login,s2_auto_theme,s3_sync,s4_preview,s5_new_note,s6_edit_save,s7_logout,s8_final_smoke,s9_delete_empty}-results.json`')
rep('`s1..s8-*-logcat.txt`', '`s1..s9-*-logcat.txt`')
rep('- `docs/screenshots/qa/*.png`（25 张 QA 实拍截图；原始全尺寸在 `.tmp/qa/e2e/screens/`）。', '- `docs/screenshots/qa/*.png`（30 张 QA 实拍截图；原始全尺寸在 `.tmp/qa/e2e/screens/`）。')
rep('- **模拟器最终状态**：`com.ling.notes_android` 已 `pm clear` 并启动，停在**浅色登录页**；无 token；`files/notes` 中 2 个种子 `.md` 已在首次启动写入、`notes_seeded` 已置位（登录后即显示 2 篇种子）；已安装最终 APK（device `lastUpdateTime=2026-12-27 14:38:10`，约本地 22:38）；竖屏；仅操作本应用，未清除其他应用数据。', '- **模拟器最终状态**：s9 删除到空并重启验证后，QA 再次 `pm clear` 并启动，停在**浅色登录页**；无 token；`files/notes` 中 2 个种子 `.md` 已在首次启动写入、`notes_seeded` 已置位（登录后即显示 2 篇种子）；已安装最终 APK（device `lastUpdateTime=2026-12-27 14:38:10`，约本地 22:38）；竖屏；仅操作本应用，未清除其他应用数据。')
io.open(p, 'w', encoding='utf-8').write(s)
print('report patched, lines:', len(s.splitlines()))
for n in ['51_delete_dialog','52_home_after_delete','53_empty_state','54_empty_after_restart','55_final_state_login']:
    shutil.copy('.tmp/qa/e2e/screens/%s.png' % n, 'docs/screenshots/qa/%s.png' % n)
print('screenshots copied:', len(__import__('os').listdir('docs/screenshots/qa')))
