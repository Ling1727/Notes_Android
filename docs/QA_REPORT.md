# 墨记（MoJi Notes）— QA 独立验证报告（最终版）

> 审计者：qa-verify（独立 QA，不参与实现）  
> 审计日期：2026-12-27  
> 审计对象：`D:\Projects\flutter\Notes_Android`，包名 `com.ling.notes_android`，versionName 1.0（versionCode 1）  
> 最终 APK：`app/build/outputs/apk/debug/app-debug.apk`（16,106,408 bytes，2026-12-27 22:27:24；SHA256 `81153AF588D3213B40CEE0EB6501FB711BEC54D62C7316F755D6B6198F41D055`，与 `dist/moji-notes-debug.apk` 一致）  
> 状态：**阶段一（静态审计 + 单测复核/补强）与阶段二（模拟器 E2E）均已完成。**

## 1. 最终结论

**总体判定：通过（Pass / Go）。** 未发现 P0（崩溃/数据丢失/阻断）或 P1（主要功能不可用/严重需求偏差）缺陷；两项 P2 均已修复并经 QA 复核；用户 9 条需求与 `docs/ARCHITECTURE.md` §8 验收清单逐项通过（少量设备级项目未由 QA 覆盖，见 §9）。

| 维度 | 结果 | 说明 |
|---|---|---|
| 用户 9 条需求 | **通过（9/9）** | 每条均有代码证据 + 单测 + 模拟器实测，见 §4 |
| ARCHITECTURE §8 验收清单 | **通过**（1 项部分由 lead 验证） | 见 §5；旋转保留草稿由 lead 验证，QA 未重复 |
| 单元测试（最终源码） | **通过：21 suites / 259 tests / 0 failures / 0 errors / 0 skipped** | QA 于 22:37:35 独立执行 `:app:testDebugUnitTest --offline`（含 QA 4 项压测） |
| 模拟器 E2E | **通过** | Android 16（API 36）`emulator-5554`；9 个场景脚本、242 项断言：236 通过，**6 项为 QA 脚本自身假设错误（已逐项澄清，非应用缺陷）**，0 项应用行为失败；logcat 无 FATAL/ANR |
| 最终 APK 冒烟 | **通过** | 覆盖安装保留数据 → 自动登录 + 3 篇笔记齐全；`pm clear` → 干净登录 → 2 篇种子；s9 删除取消/确认、空状态、删空重启不复活种子全通过；收尾停在干净登录页 |
| P0 | **0** | — |
| P1 | **0** | — |
| P2 | **2（均已修复并验证）** | P2-1 列表预览性能；P2-2 备份与「仅保存在此设备」不一致 |
| P3 | **4 项观察/改进建议（非阻断）** | 见 §6.4；其中 P3-4 已由 README 记为已知限制 |

**发布建议**：可交付。已知非阻断项与未覆盖项见 §6.4、§9；建议后续补 Compose instrumentation 测试与 TalkBack 走查。

## 2. 验证对象与环境

- 工作区：`D:\Projects\flutter\Notes_Android`；minSdk 24 / targetSdk 37 / compileSdk 37；Kotlin 2.2.10、Compose BOM 2026.02.01、coroutines 1.9.0、Retrofit 2.9.0、OkHttp 4.10.0、Gson 2.11.0、MMKV 1.3.4（本地 AAR）。
- `aapt dump badging`：`package: name='com.ling.notes_android' versionCode='1' versionName='1.0'`，`sdkVersion:'24'`，`targetSdkVersion:'37'`，`launchable-activity: com.ling.notes_android.MainActivity label='墨记'`；`application-label:'墨记'`（`res/values/strings.xml` 原始字节为合法 UTF-8，应用名正确）。
- 模拟器：`emulator-5554`，Android 16（`ro.build.version.release=16`，`ro.build.version.sdk=36`），1280×2856，Pixel 9 Pro AVD；系统竖屏、动画关闭（lead 交接时状态）。
- 构建/运行：Windows + JDK `D:\software\AndroidStudio\jbr`；Gradle 离线；单测纯 JVM（JUnit4 + coroutines-test），不依赖设备。
- **版本时序（如实说明）**：E2E 场景 s1–s7 运行于 lead 交接时已安装的构建（功能与最终版相同，仅缺最后一次 `NoteFormatting` 下划线/autolink 线性化）；随后 QA 安装最终 APK（SHA256 与 lead 提供一致，保留数据）并完成 s8 冒烟（升级自动登录 + 数据完整 + 干净安装/登录/种子）。最终源码上的单测与压测在 22:37:35 独立重跑；E2E 未在设备上对病态长单行做 ANR 压测（该部分为 JVM 压测 + 最终源码验证）。

## 3. 方法与证据

### 3.1 静态审计

全量阅读 `app/src/main` 下 53 个 Kotlin 文件（约 10,700 行）及 Manifest、Gradle、资源、`app/src/test` 测试源码、`tools/ui.py`；独立核对 `docs/ARCHITECTURE.md` 接口契约与验收清单；复核 lead 的 P2 修复与最终版 `NoteFormatting.kt`（线性扫描实现）。**QA 未修改任何生产代码、Gradle、Manifest、资源或他人测试；未 commit；未用网络/CUA。**

### 3.2 单元测试（独立执行）

- 审计开始时 `app/build/test-results/testDebugUnitTest` 为 20 suites / 255 tests（22:11:05），但 `NoteEditorScreen.kt` 于 22:12:14 又被修改，故该批 XML 不能直接证明当前源码；已备份到 `docs/qa-evidence/xml-baseline/`，随后 QA 独立重跑（22:14:55，255/255 通过），之后每次生产改动均重跑。
- **最终运行**（22:37:35，日志 `docs/qa-evidence/test-run-final.log`）：

  ```powershell
  $env:JAVA_HOME='D:\software\AndroidStudio\jbr'; $env:Path="$env:JAVA_HOME\bin;$env:Path"
  .\gradlew.bat :app:testDebugUnitTest --offline --console=plain
  ```

  `compileDebugUnitTestKotlin` 与 `testDebugUnitTest` 实际执行（非 UP-TO-DATE），`BUILD SUCCESSFUL`；**21 suites / 259 tests / 0 failures / 0 errors / 0 skipped**。
- 用例构成：既有 255 项 + QA 新增 `qa.QaFormattingStressTest` 4 项 = **259**。QA 临时探针 `QaResidualProbeTest` 已按要求合并后删除；未修改任何既有测试。
- 既有 20 个 Suite 用例数：NoteFileCodec 25、MarkdownNoteStore 13、AuthRepositoryImpl 11、NoteRepositoryImpl 15、SettingsRepositoryImpl 7、NoteModel 6、NoteFormatting 30、ExampleUnitTest 1、MarkdownParser 47、MarkdownUrls 3、AuthInterceptor 9、NetworkClientFactory 5、NoteDto 7、SyncApiContract 5、SyncManagerPersistence 2、SyncManager 17、SyncStackIntegration 1、AppViewModel 10、NoteEditorViewModel 34、NotesViewModel 7（合计 255，全部通过）。
- 测试质量评价：数据层/鉴权/设置/Markdown/SyncManager/EditorViewModel 覆盖扎实；`SyncStackIntegrationTest` 用真实 Retrofit + OkHttp + Gson + `AuthInterceptor` 经 terminal interceptor 本地应答，不触网；`AuthRepositoryImplTest` 中 `default theme is light on a fresh store` 是作者的启动契约交叉检查（有注释），非误命名。

### 3.3 QA 压测（`QaFormattingStressTest`，4 用例，最终 0.699s 全绿）

针对首页卡片摘要链路（`Note.excerpt()` / `Note.wordCount()` 在 Compose 组合期主线程执行）与编辑页预览字数（`MarkdownParser.plainText`）的病态输入回归。**最终实测**（JVM，打印行见 `TEST-com.ling.notes_android.qa.QaFormattingStressTest.xml`）：

| 类别（单行输入） | 最长用例 | `Note.plainText` | `Note.excerpt` | `Note.wordCount` | `MarkdownParser.plainText` |
|---|---|---:|---:|---:|---:|
| 未闭合 `[` / `![` / `[a](` / minified JSON | 68,000 字符 | 0–1 ms | 0 ms | 0–1 ms | 5–35 ms |
| 括号陷阱（`"["*20000 + "]y [a](b)"`） | 20,009 | 0 ms | 0 ms | 0 ms | 1 ms |
| 未闭合 HTML/比较文本（`<a`×20k、`x<y`×25k） | 75,000 | 0–1 ms | 0 ms | 0 ms | 2–4 ms |
| 未闭合 autolink（含后文 `>`） | 50,003 | 0 ms | 0 ms | 0 ms | 2 ms |
| 下划线/星号/删除线/行内代码 token 长单行（含 ` _foo`×12k） | 60,200 | 3–17 ms | 0 ms | 4–12 ms | 4–119 ms |
| 普通长中文行（184,000） | 184,000 | — | 0 ms（含 plainText） | — | — |

压测预算：note-preview 每函数 < 2000ms、MarkdownParser < 3000ms（修复后余量 >100×，用于防灾难性回溯而非微基准）。

### 3.4 模拟器 E2E（独立执行）

工具：adb + UiAutomator（QA 自写 `docs/qa-evidence/qa_lib.py` + 场景脚本 `s1`–`s9`，按 `resource-id`（testTag）/文本定位；截图用 `screencap`；磁盘用 `run-as com.ling.notes_android`；色彩用截图像素采样；日志用 `logcat` + crash buffer + `dumpsys activity exit-info`）。每场景结果存 `docs/qa-evidence/e2e/<场景>-results.json`，原始 dump 在 `docs/qa-evidence/e2e/dumps/`，截图在 `docs/qa-evidence/e2e/screens/`（25 张精选已复制到 `docs/screenshots/qa/`），logcat 在 `docs/qa-evidence/e2e/s*-logcat.txt` / `-crash.txt` / `-exitinfo.txt`。

| 场景 | 脚本断言 | 覆盖与关键结果 |
|---|---|---|
| s1 干净安装 → 登录 | 28/28 | `pm clear` 后冷启动停在登录页且背景 `#FAFAFA`；空提交提示「请输入账号和密码」；错误密码提示「账号或密码不正确，请检查后重试」且不进入首页；`ling/123456` 登录成功；首页 2 篇种子卡片（标题+摘要）、`2 篇`、FAB、底部两 tab、品牌+三点菜单；`filesDir/notes/` 下恰好 2 个 `.md`，front matter（`id/title/createdAt/updatedAt`）+ 原始 Markdown（H2、任务列表、引用、```` ```kotlin ````）正确；MMKV 中有 1 个 `moji_`+32hex token 及 `auth_token/auth_username/notes_seeded`；无 `theme_mode`（默认浅色未写） |
| s2 自动登录/菜单/主题 | 26/27（1 项脚本视口误报，见 §6.5） | force-stop 重启自动进首页、仍是同 token/2 篇；菜单含「切换为深色/同步与备份/关于墨记」；关于弹窗（版本 1.0、本地 Markdown、离线优先、同步即将支持）；菜单切深色后首页背景 `#171717` 且 MMKV 含 `DARK`；深色重启仍 `#171717`；「我的」显示 Ling/@ling/本地模式/当前为深色/统计/同步卡；点「浅色」卡后变 `#FAFAFA`、MMKV 含 `LIGHT`；浅色重启仍浅色；无崩溃 |
| s3 同步提示 | 11/11 | 菜单「同步与备份」跳到「我的」并高亮同步卡；卡上「未配置 · 即将支持」「已预留 OkHttp + Retrofit 同步通道，接入后端后即可启用。」「当前为本地模式，不会上传你的笔记」；点「检查同步服务」出现 Snackbar「同步服务尚未配置，笔记已安全保存在本机」，随后自动消失、按钮恢复；logcat 无任何 okhttp / api.moji-notes 请求行；无崩溃 |
| s4 预览/渲染/编辑原文 | 30/30 | 点「Markdown 速查」默认进预览：标题/更新时间、H2/粗体/斜体/删除线/行内代码/嵌套列表/有序列表/任务列表（已完成、未完成复选框语义）/引用/代码块/链接均正确渲染且不显示原始标记；滚动到达全文结尾；切「编辑」后 raw Markdown 完整（`## 标题与强调`、`**粗体**：用两个星号包裹`、```` ```kotlin ````、`- [x] 安装墨记`、`[Markdown 指南](https://www.markdownguide.org/)`），顶栏变「编辑笔记」；返回预览再返回首页无弹窗、未改写任何 `.md`（清单与 mtime 不变）；「欢迎来到墨记」引用/粗体/3 个未完成待办/结尾文案正确；无崩溃 |
| s5 FAB 新建 | 30/30 | FAB 打开「新建笔记」，默认编辑模式、无删除入口、空占位；输入标题 `QA E2E Note` 与正文 `Hello QA note\n**bold** QA\n# Heading QA\n- item QA`（`** # -` 与换行输入正确）；切预览：标题/粗体/列表渲染正确、无原始标记、「新建草稿」「未保存的更改」显示；保存后自动回首页、3 篇、新 UUID 卡片置顶、摘要为纯文本；磁盘新增 1 个 `<uuid>.md`：front matter 正确、`createdAt==updatedAt`、**正文与输入逐字节一致（保留原始 Markdown）**；种子文件与 token 未受影响；无崩溃 |
| s6 编辑/放弃/保存/重启 | 49/49 | 打开 QA 笔记改标题（append ` Edited`）与正文（在末行插入 ` plus saved QA`）；预览显示草稿新标题+新文本+「未保存的更改」；**系统返回键**在脏草稿上弹出「放弃未保存的更改？」（继续编辑/放弃，tag 可定位）；「继续编辑」保留草稿与脏标记；顶栏返回再次弹窗，点「放弃」回首页仍是旧标题，`.md` 与 mtime 均未变；重新打开为旧版本；再编辑为 `QA E2E Note Final` 并插入 ` plus saved QA`，保存后：Snackbar「已保存」、停留当前页并切回预览、脏标记消失、预览显示新文本；磁盘：标题更新、正文与编辑器草稿完全一致（原始 Markdown 保留）、`createdAt` 不变、`updatedAt` 增大、无 `.tmp` 残留；返回首页新标题置顶；force-stop 重启后自动登录、列表/预览/磁盘均为保存后的内容；无崩溃 |
| s7 退出登录/重新登录 | 24/28（4 项原始字节断言方法错误，行为全部通过，见 §6.5） | 「我的」滚动到底显示「数据与存储」/本地 Markdown/3 个文件/`filesDir/notes/`/「退出登录」；退出弹窗文案「退出后需要重新输入账号和密码。你的笔记仍会保留在本机，不会丢失。」；取消 → 留在「我的」且 token 不变；确认 → 回登录页、首页消失；重启仍停登录页（不自动登录）；3 个 `.md` 与内容均保留、`notes_seeded` 仍在；重新登录成功、3 篇笔记（含 `QA E2E Note Final`）仍在、发放新 token（`moji_8afd…`）；无崩溃 |
| s8 最终 APK 冒烟 | 16/17（1 项脚本假设错误，见 §6.5） | **安装最终 APK（`adb install -r`，SHA256 与 lead 一致，保留数据）**：冷启动自动登录、3 篇笔记齐全、`QA E2E Note Final` 打开内容正确（新 token 生效）；`pm clear` 后：登录页浅色、无 token、`ling/123456` 登录成功、恰好 2 篇种子、2 个 `.md`、1 个新 token；logcat 无崩溃、crash buffer 空、exit-info 无 FATAL/ANR；最后再次 `pm clear` → 停在干净登录页（种子文件已在首次启动写入、无 token） |
| s9 删除/空状态/不复活（最终 APK） | 22/22 | 最终 APK 上登录后 2 篇种子；打开速查点删除：弹窗「删除这篇笔记？」「删除后无法恢复，这篇笔记会从本机移除。」（取消/删除，tag 可定位）；「取消」留在编辑页且文件仍在；再次删除并确认 → 首页 `1 篇`、速查卡片消失、`markdown-cheatsheet.md` 从磁盘移除；删除最后一篇（欢迎）→ 空状态：`notes_empty`、「还没有笔记」「写下第一条 Markdown 笔记」、`empty_add_note` 可见、`0 篇`、顶栏/FAB/两 tab 仍在、`files/notes` 0 个 `.md`、`notes_seeded` 仍在；force-stop 重启 → 自动登录、仍是空状态、0 个 `.md`（种子不复活）；无崩溃；最后 `pm clear` 停在登录页 |

**汇总**：242 项脚本断言 = 236 通过 + 6 项 QA 脚本假设错误（0 项应用行为失败）。

**Logcat**：s1–s8 各阶段 `logcat` 中 `com.ling.notes_android` 无 `FATAL EXCEPTION` / `AndroidRuntime` 崩溃 / `ANR in`；crash buffer 始终为空；`dumpsys activity exit-info` 无 FATAL/ANR 记录。

## 4. 用户 9 条需求逐项核对（最终结论）

| # | 需求 | 实现证据（文件:行） | 验证证据 | 结论 |
|---|---|---|---|---|
| 1 | 顶部导航栏左名字、右三点设置图标 | `HomeComponents.kt:66-134`（左「墨记」+Logo，右 `MoreVert`，desc「更多选项」，tag `more_menu`）；下拉菜单 `177-255`（切换深浅/同步与备份/关于墨记） | 静态 + E2E s1/s2（截图 `04_home_light`、`06_menu`、`07_about`；dump 中品牌与更多按钮左右分列） | **通过** |
| 2 | 正文列表显示每条笔记标题与部分正文 | `NotesTab.kt:154-155, 159-233`（标题最多 2 行 + `excerpt()` 最多 3 行 + 相对时间/字数/Markdown 标签）；`NoteFormatting.kt` 去 Markdown/截断；空正文提示 | 静态 + `NoteFormattingTest` 30 + QA 压测 4 + E2E s1/s5/s6/s9（2 篇种子、新建置顶、更新标题与摘要、`plus saved QA` 出现在卡片摘要、删除后计数与空状态） | **通过**（P2-1 已修复） |
| 3 | 点击笔记跳转新页面显示完整内容、可修改 | `NotesTab.kt:90-95` → `App.kt:55-62` → `AppViewModel.openEditor`（`152-156`）→ `NoteEditorScreen`；已有笔记默认预览（`NoteEditorViewModel.kt:139-146`）；预览渲染 `MarkdownContent`（`NoteEditorScreen.kt:560-565`）；编辑双 `BasicTextField`（`660-725`） | 静态 + `NoteEditorViewModelTest` 34 + E2E s4（完整预览/滚动到底/编辑原文）s6（改标题+正文/预览草稿/保存/重启保留）s9（删除确认/取消、空状态） | **通过** |
| 4 | 主页面右下角悬浮按钮跳转添加笔记 | `HomeScreen.kt:127-134`（仅笔记 tab）；`HomeComponents.kt:336-363`（58dp 圆形 FAB，tag `fab_add_note`，desc「新建笔记」）；`App.kt:72` → `openEditor(null)` → 新建默认编辑（`NoteEditorViewModel.kt:128-137`） | 静态 + `NoteEditorViewModelTest` + E2E s5（FAB→新建编辑→保存回列表并置顶） | **通过** |
| 5 | 保存为 Markdown；查看与修改页支持编辑与预览模式 | `NoteFileCodec.kt:46-57/64-112`（front matter + 原文）；`MarkdownNoteStore.kt:78-101`（临时文件+rename）、`AppContainer.kt:43-46`（`filesDir/notes`）；模式切换 `NoteEditorScreen.kt:193-201, 411-445`；保存 `NoteEditorViewModel.kt:244-317`（保留原文、trim 标题、空标题回退、新笔记关闭/已有笔记停留预览、createdAt 保留）；`MarkdownParser`/`MarkdownContent` | 静态 + Codec 25 + Store 13 + Repo 15 + Parser 47 + EditorVM 34 + E2E s4/s5/s6/s9 + `run-as` 实读 `.md`（新建、修改、放弃不改写、删除、重启不变、无 `.tmp` 残留） | **通过** |
| 6 | UI 类 DSH、可切深浅色、默认浅色 | token 与 ARCHITECTURE §3 一致（`Color.kt:34-70`）；`Theme.kt:47-76`（含系统栏图标适配）；默认 LIGHT（`SettingsRepositoryImpl.kt:30-33`）；`theme_mode` 持久化（`:21-24`）；入口：右上菜单（`HomeComponents.kt:177-200`）与「我的」主题卡（`ProfileTab.kt:387-414`）；`App.kt:35-37` 即时生效 | 静态 + Settings 7 + AppVM 10 + E2E s1/s2/s8（登录页/首页/我的像素采样 `#FAFAFA`↔`#171717`；菜单切深、我的切浅；两次重启持久化；`theme_option_dark`/`tab_*` 的 selected 语义在 dump 中为 true） | **通过** |
| 7 | 底部导航暂分笔记与我的 | `HomeComponents.kt:265-330`（自绘栏、`Role.Tab`、tag `tab_notes`/`tab_profile`、选中主色+primarySoft）；`HomeScreen.kt:118-126, 140-159`；「我的」系统返回回笔记 `90-92` | 静态 + E2E s1/s2/s3/s7（两 tab 切换、选中态 selected=true、我的内容与返回） | **通过**（系统返回回笔记未单独断言，静态核对） |
| 8 | 暂不支持后端但预留同步，用 okhttp3+retrofit+协程构建网络基础 | 真实栈：`NetworkClientFactory.kt:21-72`（OkHttp 超时/日志/`AuthInterceptor` + Retrofit `GsonConverterFactory` + baseUrl 规整）、`SyncApi.kt:17-33`（suspend GET/PUT/DELETE）、`AuthInterceptor.kt:14-25`、`NoteDto.kt`；`SyncManager.kt:48-63`（未配置直接 `NotConfigured` 不触网）、`65-109`（真实两向 LWW 合并）；`AppContainer.kt:59-67`（`configured=false` + 接线说明）；`BuildConfig.SYNC_BASE_URL=https://api.moji-notes.example/`；UI `ProfileTab.kt:505-614` + `NotesViewModel.kt:65-102` + `HomeScreen.kt:70-78` | 静态 + SyncManager 17 + Persistence 2 + StackIntegration 1（真实 Retrofit/OkHttp/Gson 本地应答）+ Contract 5 + Interceptor 9 + Factory 5 + DTO 7 + E2E s3（文案/按钮/Snackbar/自动消失/logcat 无网络请求行） | **通过** |
| 9 | 登录系统、token 用 MMKV 持久化、写死账号 ling / 123456 | 写死账号 `AuthRepository.kt:27-30`；`AuthRepositoryImpl.kt:30-54`（`username.trim()=="ling"`、`password=="123456"`；失败不覆盖 session/存储；成功生成 `moji_`+UUID 随机 token 写 `auth_token/auth_username`；`logout` 删除两键并置空；构造从 MMKV 恢复）；`NotesApplication.kt:14-18` 先 `MMKV.initialize`；`AppContainer.kt:33-41`；`LoginScreen.kt`（表单/错误/演示账号/密码显隐/IME Done/加载禁用）；`AppViewModel.kt:74-140` | 静态 + Auth 11 + AppVM 10 + E2E s1（空/错/对、MMKV token、种子）、s2（重启自动登录）、s7（退出→登录页、重启仍登录页、笔记保留、重登新 token）、s8（最终 APK 升级后自动登录）；真实 MMKV 文件 `files/mmkv/mmkv.default` 实测 | **通过** |

## 5. ARCHITECTURE §8 验收清单

| 验收项 | 结论 | 证据 |
|---|---|---|
| 登录：错误提示、`ling`/`123456` 成功、token 存 MMKV、重启自动登录、退出后需重新登录 | **通过** | Auth 11 + AppVM 10；E2E s1/s2/s7/s8；MMKV 真实文件含 token（s1） |
| 首页：顶部左品牌右三点、卡片标题+摘要、FAB、底部两 tab、空状态、示例笔记 | **通过** | 静态 + E2E s1/s2/s3/s7/s8/s9；空状态（`notes_empty`、文案、`empty_add_note` 可见、`0 篇`）由 QA s9 验证；空状态 CTA 未点击，FAB 新建由 s5 验证 |
| 详情/编辑：全屏预览、编辑/预览切换、保存后重启保留、Markdown 渲染、FAB 新建、未保存返回确认、可删除 | **通过** | EditorVM 34 + E2E s4/s5/s6/s9（删除取消/确认、空状态、删空重启不复活种子，均在最终 APK） |
| 主题：默认浅色、菜单与「我的」均可切换、即时生效并持久化 | **通过** | Settings 7 + E2E s1/s2/s8（像素 + MMKV + 重启） |
| 同步：真实网络模块、UI 可触发、明确提示未配置、不崩溃不假装成功 | **通过** | 静态 + Sync 系列测试 + E2E s3（Snackbar + 无网络行） |
| 文件真实为 `filesDir/notes/*.md`（front matter + 原始 Markdown）；增删改与磁盘一致 | **通过** | Codec 25 + Store 13 + Repo 15 + E2E s1/s5/s6/s9 `run-as` 实读（新建/修改/放弃/重启/删除：取消保留、确认删除、删空 0 文件、重启不复活） |
| 单元测试与构建通过；模拟器端到端 | **通过** | 259/259（QA 独立执行）；最终 APK 存在且 badging/哈希正常；E2E s1–s8 |

> 说明：删除取消/确认、空状态与删空重启不复活种子已由 QA s9 在最终 APK 上覆盖；旋转保留草稿由 lead 验证（QA 未重复）；空状态 CTA 仅验证可见、未点击（FAB 新建已由 s5 覆盖）。

## 6. 缺陷与风险清单

### 6.1 P0（崩溃/数据丢失/阻断）

**无。** E2E 全程 logcat 无 FATAL/ANR，crash buffer 为空；数据未出现丢失/损坏（放弃不写盘、保存与草稿一致、重启保留、APK 覆盖安装数据保留）。

### 6.2 P1（主要功能不可用/严重偏差）

**无。**

### 6.3 P2（已修复并验证）

#### P2-1 列表摘要/字数管线 O(n²) 主线程阻塞（性能/ANR 风险）— **已修复，已验证**

- **初始问题**：`NoteFormatting.kt` 的 `IMAGE`/`LINK` 等正则在无闭合 `](` 的长单行上回溯；`stripInline` 在 `NotesTab.kt:154-155`（卡片组合期主线程）与 `ProfileTab.kt:276` 被 `excerpt()`/`wordCount()` 调用。QA 实测 20KB `[`：plainText 1320ms、excerpt 1349ms、wordCount 1327ms；68KB minified JSON 每函数约 700ms；卡片两连 ≈2.6s，进「我的」再 ≈1.3s。普通长文本 184KB 仅 48ms；`MarkdownParser` 同输入 5–33ms。
- **第一轮修复**：`excerpt` 加 2000 字符扫描上限（`maxLength` 大时按 12×+512 放宽）；`[`/`!` 等加预判；`NotesTab` 的 remember 键改为 `(title, content)`，`ProfileTab` 同步卡换行。QA 复核：excerpt 0–4ms；但发现残留：`"["*20000+"]y [a](b)"` 1.67s、`<a`×20k 1.77s、`x<y`×25k 4.2s、`<https://a`×5k+` >` 1.7s（`wordCount` 仍全文、AUTOLINK/HTML 预判不足）。
- **第二轮修复**：LINK/IMAGE 手写线性扫描；HTML 剥离线性；AUTOLINK 加 `>` 预判。QA 复核原病例归零；又发现 `EMPHASIS_UNDERSCORE`（`" _foo"×12k`：plainText 6266ms / wordCount 6090ms）与 `AUTOLINK`（`"<https://a"×5k+" >"`：1715/1780ms）残留。
- **最终修复（生产代码冻结版）**：`replaceImageMarkdown` / `replaceLinkMarkdown`（next-`]`/next-`)` 表）、`stripHtmlTags`、`replaceAutolinks`（next-stop 表）、`replaceUnderscoreEmphasis`（nextClose 表）全部线性化；`wordCount` 保留全文统计。
- **最终复核（`QaFormattingStressTest` 4 用例合并后，22:37:35，0.699s 全绿）**：原病例 + 全部残留病例 + 星号/删除线/行内代码/混合标记共 23 类输入：`Note.plainText`/`excerpt`/`wordCount` **0–17ms**；`MarkdownParser.plainText` 1–119ms；184k 普通长行 excerpt 0ms。最终 APK SHA256 与 lead 一致，冒烟通过。**结论：已修复、已验证。**
- **备注**：`autolink-space-gt`/`autolink-unclosed-then-gt` 的 `wordCount=0` 与旧实现一致（整段随后被 HTML 标签剥离），非回归；excerpt 因 2000 字符上限保留 111 字符。

#### P2-2 备份配置与「数据仅保存在此设备」文案不一致（隐私/合规）— **已修复，已验证**

- **原问题**：`AndroidManifest.xml` `allowBackup="true"` + 空的 `backup_rules.xml`/`data_extraction_rules.xml`（默认全量云备份），与「本地模式 · 数据仅保存在此设备」「不会上传你的笔记」等文案不一致；`.md` 与 MMKV token 可能被系统备份上传。
- **修复**：`allowBackup="false"`，移除 `dataExtractionRules`/`fullBackupContent` 属性，删除两个空模板 XML；README 功能表/演示账号与数据/已知限制同步说明。
- **验证**：最终 `AndroidManifest.xml`（`allowBackup="false"`，无备份属性；仅 `INTERNET` 权限、`usesCleartextTraffic=false`）；`app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml` 与 `merged_manifest/.../AndroidManifest.xml` 均为 `android:allowBackup="false"` 且无 `dataExtractionRules`/`fullBackupContent`；`app/src/main/res/xml/` 已无备份规则文件；最终 APK 冒烟（安装/登录/重启）未受影响。实际云备份在模拟器无账号、不触发的场景，未做运行时上传验证（以配置审计为准）。**结论：已修复、已验证（配置级）。**

### 6.4 P3（观察项/改进建议，非阻断）

| 编号 | 观察 | 证据 | 建议 | 状态 |
|---|---|---|---|---|
| P3-1 | 打开另一篇笔记的首帧理论上可能闪现上一篇内容 | `NoteEditorViewModel` 为 Activity 级；新路由首帧 `state.entryId` 仍为上一次会话，`NoteEditorScreen.kt:120-132` 在 `LaunchedEffect` 后才 `open()` 重置；`loadState=Ready` 的旧内容会先渲染一帧 | 可按 `entryId` 重置 VM 状态，或首帧显示 loading | 代码观察；本次 E2E 未复现可感知的闪现，未作为缺陷 |
| P3-2 | 登录页输入框缺程序化标签 | s1 dump：`login_username` / `login_password` 的 EditText 节点 `text='' desc=''`；「账号」「密码」为独立 Text，占位符在 decorationBox 内（`MojiTextField.kt:140-148`） | 给输入框加语义标签/`contentDescription`，提升 TalkBack 体验 | 已由 UI dump 确认；未做 TalkBack 实测 |
| P3-3 | 编辑页自绘 Snackbar 未声明 liveRegion | `NoteEditorScreen.kt:998-1036`（`EditorSnackbar` 无 `liveRegion`）；首页 `MojiSnackbar.kt:42-43` 有 `liveRegion = Polite` | 给编辑页 Snackbar 加 `liveRegion = Polite`，让「已保存」等被 TalkBack 播报 | 静态观察；未做 TalkBack 实测 |
| P3-4 | 未保存草稿不跨进程死亡保留 | `AppViewModel.editorRoute` 未用 `SavedStateHandle`；进程被系统回收后草稿丢失（旋转由 ViewModel 保留） | 如需更强保障可保存草稿；当前需求未要求 | 已写入 README「已知限制」；QA 未做进程死亡测试 |

**正面确认**：`MoreVert`（更多选项）、FAB（新建笔记）、返回（返回）、保存（保存笔记）、删除（删除笔记）、模式切换（编辑模式/预览模式）、密码显隐等图标/控件均有 `contentDescription`；主导航 tab 与主题卡以 `Role.Tab`/`RadioButton` + `selected` 暴露（dump 中 `theme_option_dark`、`tab_profile`、`tab_notes` 为 `selected="true"`）；弹窗 `testTagsAsResourceId` 生效（`discard_dialog_*`、`delete_dialog_*`、`logout_*`、`about_*`、`moji_confirm_dialog` 可定位）；核心交互均有 tag，UiAutomator 全流程可驱动。

### 6.5 验证过程中的误报与澄清（非缺陷，记录以免误读）

1. **s2 的 1 项失败**：「退出登录」在「我的」首屏视口之外（用户卡片+统计+外观+同步卡+数据与存储已占满首屏），脚本在未滚动时断言其存在 → 误报。s7 滚动后可见并完成退出/取消/确认；主屏统计（笔记 2 / 总字数 621 / 本地文件 2）、外观、同步卡均可见。**不是缺陷。**
2. **s7 的 4 项失败（MMKV 原始字节）**：退出后 `grep` MMKV 原始文件仍能匹配到旧 token 字节；重新登录后原始文件中同时存在旧、新两个 `moji_` 串。原因是 MMKV 删除键后不会清零磁盘上的旧值字节（空间回收前残留），原始字节扫描不能判定“活跃键”。证据链表明删除生效：退出后立即回登录页；force-stop 重启仍停登录页（若 token+username 仍活跃会自动登录）；源码 `AuthRepositoryImpl.logout()` 同时 `remove(AUTH_TOKEN)` 与 `remove(AUTH_USERNAME)`；单测 `logout clears the session and persisted credentials` 通过；重新登录产出新 token `moji_8afd…`，随后 **最终 APK** 冷启动自动登录成功（活跃 token 为新值）、旧数据完整。**不是缺陷；token 清除的行为、代码、单测均通过。**
3. **s8 的 1 项失败（`pm clear` 后登录页却已有种子文件）**：`NotesViewModel` 在 Activity 创建时即 `refresh()`，`NoteRepositoryImpl.refresh()` 在首次启动、无笔记、无 `notes_seeded` 时写入 2 篇种子（登录前后台），因此 `pm clear` 后启动到登录页时 `files/notes` 已有 2 个 `.md`、`notes_seeded` 已置位。符合「首次启动播种」契约（非首次登录），登录后即看到 2 篇；`pm clear` 后无 token（断言通过）。**不是缺陷；作为行为观察记录。**

## 7. 测试覆盖评估与缺口

**已覆盖（良好）**：
- 数据层：Codec 25（特殊/多行标题、正文 `---`/空正文/BOM/CRLF/大正文/随机垃圾）；Store 13（临时文件忽略、损坏跳过、路径安全、外部删除、覆盖写）；Repo 15（排序、种子只播一次、删空不复活、并发保存、getById 读盘）。
- 鉴权/设置：Auth 11（固定账号、trim 仅用户名、失败不覆盖 session/token、恢复、退出清除、token 前缀/随机/持久化）；Settings 7（默认浅色、未知值回退、持久化、toggle）。
- Markdown：Parser 47（含病态/深层/未闭合/超长输入、链接预算）；Urls 3（scheme 白名单）；QA 压测 4（摘要/字数线性）。
- 网络：SyncManager 17（NotConfigured 不触网、双向合并、同时间戳、重复/非法远端 id、HTTP/IO/本地异常映射、取消）；真实 Retrofit/OkHttp/Gson 经 terminal interceptor 集成 1；API 注解/suspend 契约 5；Interceptor 9；Factory 5；DTO 7；持久化同步 2。
- ViewModel：Editor 34（加载/幂等/切 entryId/编辑/预览/保存校验/空标题/保留 createdAt/新笔记关闭/已有笔记停留预览/脏检查/返回确认/放弃/删除/防重/失败重试/旧结果忽略/关闭只一次）；App 10；Notes 7。
- E2E：登录校验、自动登录、种子、列表、预览渲染、滚动全文、编辑原文、新建、未保存确认（系统返回+顶栏返回/继续编辑/放弃）、保存+Snackbar+落盘、重启持久化、主题双向+持久化、同步提示+无网络、退出取消/确认+token 清除行为+重启+重登新 token、关于/菜单、最终 APK 升级与干净安装、删除取消/确认+空状态+删空重启不复活种子（最终 APK）。

**缺口（如实记录）**：
1. **无 Compose UI / instrumentation 自动化测试**：`app/src/androidTest` 仅模板 `ExampleInstrumentedTest`；界面行为靠 QA/lead 的 adb+UiAutomator 脚本与手工 E2E。建议后续补 `createAndroidComposeRule` 回归（依赖已在 `androidTestImplementation`）。
2. **真实 MMKV 未在 JVM 单测覆盖**：单测使用 `InMemoryKeyValueStore`；MMKV 初始化/持久化/清除由 E2E + `run-as` + 重启行为验证。
3. **旋转/进程死亡/多窗口/无障碍实际播报**：QA 未验证旋转（README 记为 lead 已验证）；进程死亡草稿丢失为已知限制；TalkBack 未实测。
4. **空状态 CTA 点击**：s9 验证了 CTA 按钮可见（`empty_add_note`）但未点击；删除取消/确认、删空后 0 文件、重启不复活种子已在最终 APK 上验证；FAB 新建由 s5 覆盖。
5. **备份/安全配置无静态守护测试**：P2-2 由人工静态审计发现；建议 CI 检查 `allowBackup=false`。
6. **性能预算宽松**：`QaFormattingStressTest` 用 2s/3s 预算防灾难性回溯（修复后实测 ≤119ms），非严格微基准。

## 8. README / 文档核对（lead 要求）

- 已审阅 `README.md`（20KB）并核对关键声明：
  - 「21 个测试类 / 259 项用例全部通过」——与 QA 22:37:35 独立运行一致（21 suites / 259 tests / 0 fail）。
  - 「`android:allowBackup="false"`」——与最终 Manifest/合并 Manifest 一致。
  - 「dist/moji-notes-debug.apk」与构建 APK SHA256 均为 `81153AF5…8F41D055`，一致。
  - 8 张截图（`01`–`08`）均存在且 README 引用路径有效；`docs/screenshots/qa/` 为 QA 证据截图（30 张），不影响 README 引用。
  - 已知限制包含：单账号/演示凭据、无真实后端与删除不传播、图片占位/不支持表格/HTML/代码高亮、无搜索/回收站/导入导出、仅手机布局、**进程死亡不恢复草稿**、**系统备份禁用+卸载/清数据丢失**、Debug 未开 R8——与 QA 观察一致。
- **未发现 README 事实性错误**。两处小提示（不阻断）：(1) 截图编号跳过 `08`（01–07、09），仅命名观感；(2) 「模拟器端到端验证（Lead + QA 独立执行）」中的「旋转保留草稿」为 lead 验证项（QA 未重复）；「删除确认/空状态/删空不复活种子」现由 QA s9 在最终 APK 上独立验证；合并表述成立。

## 9. 未验证 / 限制项

- 旋转保留草稿：README 称 lead 已验证；QA 未重复（不改变结论，标注证据归属）。
- 空状态「新建笔记」CTA 点击跳转：QA 仅验证按钮可见，未点击（FAB 新建已验证）；删除确认、删空后 0 文件、重启不复活种子已由 QA s9 在最终 APK 验证。
- 进程死亡后草稿恢复：设计上不支持（README 已知限制）。
- TalkBack 实际播报、字体缩放、横屏/平板/折叠屏布局：未验证。
- 真实后端同步与真实云备份上传：按设计不会发生/已禁用；仅静态与配置审计 + logcat 无请求。
- 真实物理设备：仅在 Android 16（API 36）模拟器验证；未在低版本 API 24–35 或真机验证。
- 性能修复的最终线性化部分（下划线/autolink）在 JVM 最终源码上验证，未在设备上做病态长单行压测；最终 APK 与验证源码同源（SHA 已核对）并已冒烟。

## 10. 最终状态、清理与交付物

- **模拟器最终状态**：s9 删除到空并重启验证后，QA 再次 `pm clear` 并启动，停在**浅色登录页**；无 token；`files/notes` 中 2 个种子 `.md` 已在首次启动写入、`notes_seeded` 已置位（登录后即显示 2 篇种子）；已安装最终 APK（device `lastUpdateTime=2026-12-27 14:38:10`，约本地 22:38）；竖屏；仅操作本应用，未清除其他应用数据。
- **QA 测试数据**：`QA E2E Note`（UUID `c2263c4b-…`）及其编辑版本、`pm clear` 等均已随收尾清除；未留下额外笔记。
- **QA 新增/修改的文件**：
  - `app/src/test/java/com/ling/notes_android/qa/QaFormattingStressTest.kt`（4 用例；最终 259 项之一）；临时 `QaResidualProbeTest.kt` 已删除。
  - `docs/QA_REPORT.md`（本报告）。
  - `docs/screenshots/qa/*.png`（30 张 QA 实拍截图；原始全尺寸在 `docs/qa-evidence/e2e/screens/`）。
  - `docs/qa-evidence/**`（E2E 脚本、结果 JSON、dumps、logcat、取证 `.md`、基线 XML；临时证据）。
- **未修改**：`app/src/main`、Gradle、Manifest、资源、他人测试；未 commit。
- **最终交付物**：最终 APK（`app/build/outputs/apk/debug/app-debug.apk` / `dist/moji-notes-debug.apk`，SHA256 `81153AF588D3213B40CEE0EB6501FB711BEC54D62C7316F755D6B6198F41D055`）、README、ARCHITECTURE、QA_REPORT、QA 截图、测试套件（259）。

## 11. 附录

### A. 复跑命令

```powershell
# 全量单测（离线；最终 21 suites / 259 tests）
$env:JAVA_HOME='D:\software\AndroidStudio\jbr'; $env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat :app:testDebugUnitTest --offline --console=plain

# 仅 QA 压测（4 项，约 0.7s）
.\gradlew.bat :app:testDebugUnitTest --offline --console=plain --tests "com.ling.notes_android.qa.QaFormattingStressTest"

# 最终 APK 校验与安装（保留数据）
Get-FileHash app\build\outputs\apk\debug\app-debug.apk -Algorithm SHA256
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### B. 证据索引

- 单测：`app/build/test-results/testDebugUnitTest/*.xml`（最新 22:37:35，21 suites/259）；`docs/qa-evidence/test-run-final.log`；基线 `docs/qa-evidence/xml-baseline/`（20 suites/255）；压测计时在 `TEST-com.ling.notes_android.qa.QaFormattingStressTest.xml`。
- E2E：`docs/qa-evidence/e2e/{s1_login,s2_auto_theme,s3_sync,s4_preview,s5_new_note,s6_edit_save,s7_logout,s8_final_smoke,s9_delete_empty}-results.json`；`dumps/`、`screens/`、`files/`（`welcome-to-moji.md`、`markdown-cheatsheet.md`、`new-note.md`、`edited-note.md`）、`s1..s9-*-logcat.txt` / `-crash.txt` / `-exitinfo.txt`。
- 截图精选：`docs/screenshots/qa/`（25 张：登录/错误提示/浅色首页/菜单/关于/深色首页/我的深色与浅色/同步 Snackbar/速查预览与底部/编辑原文/新建与预览/首页 3 篇/未保存预览/放弃弹窗/已保存 Snackbar/保存后首页/重启预览/退出弹窗/退出后登录/最终 APK 升级首页/干净首页/最终登录页）。
- lead 的 README 截图：`docs/screenshots/01`–`08`（8 张）。

### C. 审计边界声明

- 独立 QA：未参与实现；静态阅读 + 独立重跑单测 + 自写压测与 E2E 脚本；对 lead 的每一项 P2 修复都重新读代码并复跑回归。
- 未修改生产代码、Gradle、Manifest、资源、他人测试；未 commit；未使用网络/CUA；模拟器操作仅限 `com.ling.notes_android` 与本应用测试数据。
- E2E 脚本中的 6 项失败均已在 §6.5 澄清为脚本假设问题，并给出交叉证据；原始 `s2/s7/s8` 结果 JSON 保留原样，未篡改。
