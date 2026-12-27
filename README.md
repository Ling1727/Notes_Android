# 墨记 · MoJi Notes

> 一款本地优先的 Markdown 笔记 Android 应用：Kotlin + Jetpack Compose + MVVM，DSH 风格界面，默认浅色 / 可切换深色，离线可用。

[功能一览](#功能一览) · [界面预览](#界面预览) · [架构设计](#架构设计) · [构建与运行](#构建与运行) · [测试与验证](#测试与验证) · [云端同步预留](#云端同步预留) · [已知限制](#已知限制)

---

## 功能一览

| # | 需求 | 实现 |
|---|---|---|
| 1 | 顶部导航栏：左侧名字、右侧三点设置图标 | 首页顶栏左侧为品牌「墨记 / MOJI NOTES」+ 自绘 logo；右侧为描边圆角三点按钮，展开 DSH 风格菜单：切换深浅色、同步与备份、关于墨记 |
| 2 | 列表展示每条笔记的标题与部分正文 | 笔记卡片展示标题（最多 2 行）、纯文本摘要（最多 3 行，自动去除 Markdown 标记并与标题重复的前导 H1 去重）、相对时间、字数与 `Markdown` 标签；卡片按最近更新时间倒序排列 |
| 3 | 点击笔记进入新页面查看完整内容并可修改 | 点击卡片进入全屏笔记详情页：默认「预览」模式完整渲染 Markdown；可切到「编辑」修改标题与原始 Markdown；保存、删除、未保存返回确认完整可用 |
| 4 | 主页右下角悬浮按钮跳转添加笔记 | 笔记 Tab 右下角 58dp 主色圆形 FAB（加号）；点击进入空白的新建笔记编辑器（默认编辑模式）；空状态另有「新建笔记」按钮 |
| 5 | 笔记保存为 Markdown；查看/修改页面支持编辑与预览 | 每篇笔记保存为 `filesDir/notes/{id}.md`：front matter 元数据 + 原始 Markdown 正文；查看/编辑页共用详情页，顶部提供「编辑 / 预览」分段切换，预览始终渲染当前草稿 |
| 6 | UI 类似 DSH；可切换深浅色，默认浅色 | 中性灰底 + 白色细边框卡片 + 蓝色强调（浅色 `#4176E6` / 深色 `#7AAAFF`）+ 系统字体 + 克制留白；顶栏菜单与「我的」页均可切换浅/深色，偏好用 MMKV 持久化，首次启动默认浅色 |
| 7 | 底部导航暂时分「笔记」与「我的」 | 自绘底部导航栏：「笔记」显示列表与 FAB；「我的」显示用户卡片、笔记/字数/文件统计、外观切换、云端同步入口、本地存储说明、退出登录；「我的」页按系统返回回到笔记 Tab |
| 8 | 暂不支持后端，但预留同步；OkHttp3 + Retrofit + 协程网络基础 | 真实接入 OkHttp 4.10.0 + Retrofit 2.9.0 + Gson + 协程 `SyncApi` / `AuthInterceptor` / `NetworkClientFactory` / `SyncManager`（LWW 合并）；当前 `configured=false`，点击「检查同步服务」只返回 `NotConfigured` 并提示「同步服务尚未配置，笔记已安全保存在本机」，不会发起网络请求 |
| 9 | 登录系统；token 用 MMKV 持久化；写死账号 `ling` / 密码 `123456` | 固定演示账号登录，输入校验与错误提示；登录成功生成 `moji_` 前缀随机 token，与用户名一起写入 MMKV；冷启动自动恢复登录；退出登录清除 token；笔记与主题偏好也本地持久化 |

其他细节：

- 首次启动自动写入 2 篇示例笔记（「欢迎来到墨记」「Markdown 速查」），删除全部笔记后不会再次自动生成（`notes_seeded` 标记）。
- 新建笔记支持只写标题或只写正文；标题为空时保存为「无标题笔记」；正文按原样保存，不破坏 Markdown 格式与换行。
- 编辑页支持横竖屏旋转保留草稿（同一 `entryId` 幂等）、IME 适配、未保存/删除确认、保存与删除防重复点击、异常提示与重试。
- 笔记与设置完全本地存储；`android:allowBackup="false"`，避免系统云备份上传笔记与 token，与「数据仅保存在此设备」的文案一致。

## 界面预览

| 登录（浅色） | 笔记列表（浅色） | 笔记详情 · 预览（浅色） | 笔记详情 · 编辑（浅色） |
|---|---|---|---|
| ![登录](docs/screenshots/01-login-light.png) | ![笔记列表-浅色](docs/screenshots/02-notes-light.png) | ![预览-浅色](docs/screenshots/03-note-preview-light.png) | ![编辑-浅色](docs/screenshots/04-note-edit-light.png) |
| **笔记列表（深色）** | **笔记详情 · 预览（深色）** | **我的（深色）** | **我的 · 同步提示（浅色）** |
| ![笔记列表-深色](docs/screenshots/05-notes-dark.png) | ![预览-深色](docs/screenshots/06-note-preview-dark.png) | ![我的-深色](docs/screenshots/07-profile-dark.png) | ![同步提示](docs/screenshots/08-sync-notice.png) |

> 截图来自 Pixel 9 Pro 模拟器（Android 16 / API 36）上的 Debug 构建。截图中第三篇笔记「周末的山间清单」是为展示完整 Markdown 渲染而加入的演示数据；全新安装首次启动只自带两篇示例笔记。「我的」页在 411dp 宽度下可继续下滑查看数据存储与退出登录。

## 架构设计

### MVVM 分层

```text
Compose UI (ui/**)
   │  只读 StateFlow 状态 + 回调事件；无业务逻辑
   ▼
ViewModels (ui/AppViewModel, ui/home/NotesViewModel, ui/editor/NoteEditorViewModel)
   │  viewModelScope + 协程；会话/主题/路由/加载/保存/同步提示状态机
   ▼
Domain (domain/model, domain/repository, domain/util)
   │  Note / AuthSession / ThemeMode / SyncResult；仓库接口；纯函数格式化工具
   ▼
Data & Network (data/**, network/**, di/AppContainer)
   ├─ MarkdownNoteStore + NoteFileCodec  → filesDir/notes/{id}.md（原子写）
   ├─ MmkvKeyValueStore                  → auth_token / auth_username / theme_mode / notes_seeded
   └─ SyncManager → Retrofit SyncApi → OkHttp + AuthInterceptor（预留，当前未启用）
```

- **ViewModel**：`AppViewModel`（登录会话、主题、轻量路由 Home ↔ Editor）；`NotesViewModel`（笔记列表、刷新、同步检查与提示）；`NoteEditorViewModel`（加载、草稿、编辑/预览、保存、放弃、删除）。均通过 `StateFlow` 暴露不可变 UI 状态，`viewModelScope` 管理协程。
- **UI**：全部 Jetpack Compose + Material3 基础组件；主题由自研 `MojiTheme`（`MojiColors` / `MojiTypography` token + Material3 桥接）驱动；自绘 29 个线性 `ImageVector` 图标与品牌 logo；无 XML 布局。
- **依赖注入**：手写 `AppContainer`（`Application` 初始化 MMKV 后创建），`AppViewModelFactory` 负责创建三个 Activity 级 ViewModel；不引入 Hilt，保持构建轻量、完全离线可构建。
- **导航**：仅 Home / Editor 两个目的地，使用 `AppViewModel` 中带 `entryId` 的轻量路由 + `BackHandler`，不依赖 Navigation 库；配置变更由 ViewModel 保留状态，旋转不丢草稿。
- **线程与持久化**：文件读写、网络与同步在 `Dispatchers.IO`；列表摘要有输入上限、去 Markdown 标记全部线性扫描，避免极端长单行输入阻塞主线程；保存采用临时文件 + rename 原子替换；损坏的 `.md` 文件会被跳过而不影响其它笔记。
- **MVVM 数据流**：UI 事件 → ViewModel → Repository → 磁盘/MMKV → `StateFlow` → Compose 重组；首页列表与「我的」统计随仓库流自动更新。

### 目录结构

```text
app/src/main/java/com/ling/notes_android/
├── NotesApplication.kt / MainActivity.kt
├── di/AppContainer.kt
├── domain/
│   ├── model/        Note, AuthSession, LoginResult, SyncResult, ThemeMode
│   ├── repository/   NoteRepository, AuthRepository, SettingsRepository, NoteSyncManager
│   └── util/         NoteFormatting（纯文本摘要、字数、相对/完整时间）
├── data/
│   ├── note/         NoteFileCodec（front matter）、MarkdownNoteStore（.md 文件读写）
│   ├── repository/   NoteRepositoryImpl, AuthRepositoryImpl, SettingsRepositoryImpl
│   ├── store/        KeyValueStore, MmkvKeyValueStore, StorageKeys
│   └── seed/         SeedNotes（两篇首次启动示例）
├── network/          SyncApi, NoteDto, AuthInterceptor, TokenProvider, NetworkClientFactory, SyncManager
├── markdown/         纯 Kotlin Markdown 解析器（块级 + 行内 AST、URL 安全校验）
└── ui/
    ├── App.kt, AppViewModel.kt, AppViewModelFactory.kt
    ├── theme/         MojiTheme, MojiColors, MojiTypography
    ├── icons/         AppIcons（自绘线性图标）
    ├── components/    按钮、输入框、对话框、Snackbar、品牌标识等
    ├── login/         LoginScreen
    ├── home/          HomeScreen, NotesViewModel, NotesTab, ProfileTab, HomeComponents
    ├── markdown/      MarkdownContent
    └── editor/        NoteEditorScreen, NoteEditorViewModel
```

更详细的模块边界、接口契约与设计 token 见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

## 构建与运行

### 环境

- Android Studio（AGP 9.3.3、Gradle 9.5.0、Kotlin 2.2.10、Compose BOM 2026.02.01；JDK 25，Android Studio 自带 JBR 即可）
- Android SDK：`compileSdk 37`、`targetSdk 37`、`minSdk 24`
- 本机工作区：`D:\Projects\flutter\Notes_Android`；SDK 路径见 `local.properties`

### 运行（Android Studio）

1. 用 Android Studio 打开项目根目录，等待 Gradle Sync。
2. 选择模拟器或真机（API 24+），运行 `app` 配置。
3. 使用演示账号登录：账号 `ling`，密码 `123456`（登录页提供「填入」一键填充）。

### 命令行（Windows PowerShell）

```powershell
$env:JAVA_HOME = "D:\software\AndroidStudio\jbr"   # 任意 JDK 21/25 均可，按本机安装调整
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

.\gradlew.bat :app:assembleDebug --offline --console=plain
.\gradlew.bat :app:testDebugUnitTest --offline --console=plain

# 安装到已连接的模拟器 / 真机
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

- 已构建的 Debug APK：[app/build/outputs/apk/debug/app-debug.apk](app/build/outputs/apk/debug/app-debug.apk)，另存一份于 [dist/moji-notes-debug.apk](dist/moji-notes-debug.apk)（16,106,408 字节；SHA-256 `81153AF588D3213B40CEE0EB6501FB711BEC54D62C7316F755D6B6198F41D055`）。
- **离线依赖说明**：当前工作环境无外网，依赖来自本机 Gradle 缓存。`MMKV 1.3.4` 与 `material-icons-core 1.4.0` 以本地 AAR 形式放在 `app/libs/` 并直接引用；`app/build.gradle.kts` 的 `resolutionStrategy.force` 将 `kotlin-stdlib-common` 固定为缓存中可用的 `2.2.10`、`error_prone_annotations` 固定为 `2.30.0`。在联网环境下可改回标准 Maven 坐标；联网构建无需额外配置。
- **不开网络也能运行**：应用运行时不依赖任何远程服务；`INTERNET` 权限仅为预留的同步模块声明。

### 演示账号与数据

| 项目 | 说明 |
|---|---|
| 账号 / 密码 | `ling` / `123456`（`AuthRepositoryImpl` 中写死，无远程认证） |
| token | 登录时生成 `moji_` + 32 位随机 hex；与用户名一起存入 MMKV（`auth_token` / `auth_username`），冷启动自动恢复；退出登录时清除 |
| 主题偏好 | MMKV key `theme_mode`：`LIGHT`（默认）/ `DARK` |
| 首次播种标记 | MMKV key `notes_seeded` |
| 笔记文件 | `filesDir/notes/{id}.md`，应用内部存储，默认不可被其他应用读取 |
| 系统备份 | `android:allowBackup="false"`，不上传系统云备份，与本地优先定位一致 |

## Markdown 笔记存储

每篇笔记是一个自包含的 Markdown 文件：YAML 风格 front matter（`id`、`title`、`createdAt`、`updatedAt`，字符串使用 JSON 转义）+ 原始正文。正文逐字符保留（包括首尾空白、`---` 行、空正文），不加额外改写。

```markdown
---
id: "weekend-mountain-list"
title: "周末的山间清单"
createdAt: 1798381097171
updatedAt: 1798381097171
---
> 把手机调成静音，把时间还给自己。

## 出发前

- [x] 带上水和一点零食
- [ ] 把这本书读完一半

**慢一点，也是在向前走。**
```

- 文件名 `{id}.md` 中的 id 仅允许 `[A-Za-z0-9_-]+`；写文件前校验，防止路径穿越。
- 写入使用同目录 `{id}.md.tmp` + 重命名原子替换；损坏或不合法的文件在读取时跳过，不会拖垮整个列表。
- 排序：`updatedAt` 降序 → `createdAt` 降序 → `id` 升序。

### 支持的 Markdown 语法

| 类别 | 支持内容 |
|---|---|
| 块级 | ATX 标题 `#`–`######`、段落、软/硬换行、无序列表（`-` `*` `+`，嵌套/多行）、有序列表、任务列表 `- [ ]` / `- [x]`、引用（可嵌套/含列表/代码）、围栏代码块（```` ``` ```` / `~~~`，语言标签）、分隔线 `---` `***` `___` |
| 行内 | 粗体 `**` / `__`、斜体 `*` / `_`、删除线 `~~`、行内代码、链接 `[text](url)`、图片占位 `![alt](url)`、反斜杠转义、软/硬换行 |
| 渲染 | 分级标题、引用淡底 + 左竖线、代码块圆角淡底 + 等宽字体 + 横向滚动 + 语言标签、任务复选框（只读展示）、链接主色下划线（仅允许 `http/https/mailto`，点击由系统打开；失败静默忽略）、图片以「图片 · alt」占位展示（不联网加载）、分隔线 |

暂不支持：表格、脚注、HTML 内联渲染、setext 标题、缩进代码块、引用式链接、裸 URL 自动链接、代码语法高亮；任务复选框在预览中只读（不会写回正文）；图片不加载远程内容。

## 云端同步预留

当前版本**不接后端**：`AppContainer` 以真实配置构建 OkHttp / Retrofit / `SyncApi`，但 `SyncManager(configured = false)`，`syncNow()` 直接返回 `SyncResult.NotConfigured`，不发请求、不改本地数据；UI 明确显示「未配置 · 即将支持」并提示「同步服务尚未配置，笔记已安全保存在本机」。

已落地的网络基础：

- **OkHttp 4.10.0**：连接 15s、读取 30s、写入 30s 超时、失败重试；Debug 下仅 `BASIC` 日志（不打印笔记正文与 token）；`AuthInterceptor` 在存在 token 时附加 `Authorization: Bearer <token>`，每次请求懒读取当前会话。
- **Retrofit 2.9.0 + converter-gson**：`SyncApi` 全部为 `suspend` 函数，协程调用。
- **SyncManager**：`configured=true` 时在 `Dispatchers.IO` 执行双向合并：先按 id 拉取远端列表并校验 id，再以 `updatedAt` 做 LWW——本地较新/缺失/同时间不同内容则 `PUT` 上传；远端严格更新则保存本地；`CancellationException` 重新抛出，HTTP/IO/本地读写异常映射为 `SyncResult.Failure`。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `api/v1/notes` | 返回 `NoteDto[]` |
| GET | `api/v1/notes/{id}` | 返回单个 `NoteDto`（已声明，当前合并未用） |
| PUT | `api/v1/notes/{id}` | 请求体为 `NoteDto`，2xx 即视为成功 |
| DELETE | `api/v1/notes/{id}` | 已声明；当前合并未使用（见下） |

启用真实后端只需两步：

1. 修改 `app/build.gradle.kts` 的 `SYNC_BASE_URL`（当前为占位域名 `https://api.moji-notes.example/`，需 HTTPS 且以 `/` 结尾，缺失会自动补全）。
2. 在 `di/AppContainer.kt` 中把 `SyncManager` 的 `configured = false` 改为 `true`。

后端需按上表实现接口并校验 Bearer token（当前登录为本地写死账号，token 为本地随机串；接真实后端时建议同时升级认证）。另请注意：当前合并**不传播删除**（没有 tombstone/待删除队列），多端同时使用时，一端删除的笔记可能被另一端旧副本重新带回；正式上线前需要后端 tombstone 或本地删除队列。

## 测试与验证

### 单元测试

```powershell
.\gradlew.bat :app:testDebugUnitTest --offline --console=plain
```

- 当前共 **21 个测试类 / 259 项用例全部通过**（最后一次运行：全量 `BUILD SUCCESSFUL`，0 failures / 0 errors / 0 skipped）。
- 覆盖：`.md` 编解码与原子存储（含特殊标题、正文含 `---`、空正文、损坏文件、并发写）、笔记仓库（排序、种子只播一次、增删改、重启加载）、登录与 MMKV token 持久化/失败不覆盖会话/退出清除、主题默认与持久化、笔记摘要/字数/时间工具（含标题 H1 去重与线性性能压测）、Markdown 解析器（47 项：块级/行内/嵌套/转义/畸形与超长输入）、编辑器 ViewModel（34 项：加载、幂等、草稿保真、保存/校验、放弃/删除、防止重复点击）、OkHttp 拦截器、Retrofit 契约、SyncManager 合并/失败/取消与真实网络栈集成、AppViewModel 与 NotesViewModel、QA 格式化压力测试。
- 独立 QA 复核与模拟器端到端结果见 [docs/QA_REPORT.md](docs/QA_REPORT.md)：QA 独立执行 9 个模拟器场景（242 项断言，236 项通过；6 项为 QA 脚本自身假设偏差，0 项应用行为失败），并确认 P0=0、P1=0、P2 全部修复、9/9 需求通过。

### 模拟器端到端验证（Lead + QA 独立执行）

在 Pixel 9 Pro AVD（Android 16 / API 36）上通过 adb + UiAutomator 验证了：

- 登录：空提交/错误密码提示、演示账号登录、失败不进入首页、重启自动登录、退出登录后重启回到登录页、MMKV 文件存在；
- 列表：两篇种子笔记、标题/摘要/字数/时间、新建后置顶、空状态与空状态 CTA、删除到空后不复活种子；
- 详情/编辑：完整预览（标题、引用、任务、列表、粗体、分隔线、代码块、链接）、编辑/预览实时切换、修改标题并保存（Snackbar「已保存」、列表更新、磁盘 `.md` 更新）、新建 Markdown 笔记保存并落盘、未保存返回确认（继续编辑 / 放弃）、删除确认、旋转保留草稿；
- 主题：默认浅色、顶栏菜单与「我的」切换、深/浅色重启持久化；
- 同步：点击检查同步服务后正确展示「同步服务尚未配置，笔记已安全保存在本机」，无崩溃；
- 关于、溢出菜单、退出确认等弹窗；`logcat` 无应用崩溃。

所有截图与流程均由当前 Debug 构建实拍；应用包名 `com.ling.notes_android`，应用名「墨记」。

> 说明：当前没有 Compose instrumentation 自动化测试套件；界面交互由 adb + UiAutomator 脚本化验证与独立 QA 手工 E2E 覆盖，JVM 单测覆盖业务逻辑与状态机；真实 MMKV、文件落盘、Snackbar 等设备行为由模拟器 E2E 与 `run-as` 检查验证。

## 已知限制

- 单账号、固定演示凭据（`ling` / `123456`），无注册、找回密码、修改密码、多用户隔离；token 为本地随机串，不是服务端签发。
- 无真实后端同步；`configured=false`；启用后删除不传播（需补充 tombstone/删除队列）。
- 图片只展示占位、不加载远程图片；不支持表格、脚注、HTML 渲染、代码高亮等（见 Markdown 支持范围）。
- 任务复选框在预览中只读；不提供搜索、标签、归档、置顶、导出/导入、分享、回收站（删除不可撤销，有确认弹窗）。
- 仅针对手机竖屏与常规横屏做了适配，未做平板双栏 / 折叠屏专门布局；界面文案为简体中文。
- 未保存草稿在旋转等配置变更时由 ViewModel 保留，但若进程被系统回收则不会恢复（当前仅持久化已保存笔记，未做 `SavedStateHandle` 草稿恢复）。
- 系统备份被禁用（`allowBackup=false`），卸载或清除数据将丢失本地笔记；未提供导入/导出（后续可在 `.md` 文件基础上扩展）。
- Debug 构建未开启 R8 优化；发布前需配置签名与 release 构建。

## 文档与工具

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)：模块契约、视觉 token、数据/网络/界面/编辑器接口约定与验收清单。
- [docs/QA_REPORT.md](docs/QA_REPORT.md)：独立 QA 的需求追踪、问题清单、修复回归与端到端证据。
- [docs/qa-evidence/](docs/qa-evidence/)：QA 原始 E2E 脚本、结果 JSON、UI dump、logcat 与取证记录（39 MB；由 `.tmp/qa` 归档）。
- [docs/screenshots/](docs/screenshots/)：README 所用 8 张截图（1280×2856 原图等比缩至 480×1071）；[docs/screenshots/qa/](docs/screenshots/qa/) 另有 30 张 QA 过程实拍。
- [tools/generate_icons.py](tools/generate_icons.py)：旧版桌面图标生成脚本（自适应图标为手写 vector XML）。
- [tools/ui.py](tools/ui.py)：调试用 UiAutomator 小工具（通过 `testTag` 作为 resource-id 定位与截图）。

---

墨记 · MOJI NOTES — 把想法写下来，让笔记安静地留在设备上。
