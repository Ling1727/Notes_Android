# 墨记（MoJi Notes）— 架构与协作契约

> 本文件是本次并行开发的唯一接口契约。实现时不要随意改动公开类名、包名、方法签名和文件归属；如确需变更，先通知 lead。

## 1. 产品目标

一款本地优先的 Android Markdown 笔记应用，Kotlin + Jetpack Compose + MVVM。

- 品牌名：**墨记**（英文副标 `MOJI NOTES`）。
- 固定演示账号：`ling` / `123456`（写死在 AuthRepository，不接后端）。
- 登录 token、主题偏好使用 MMKV 持久化；笔记以 `.md` 文件保存到应用内部存储。
- 默认浅色主题，可切换深色；风格对齐 DSH：中性灰底、白色细边框卡片、蓝色强调、克制留白、系统字体。
- 云端同步暂不提供真实后端，但网络基础模块（OkHttp3 + Retrofit + 协程）与同步编排必须真实实现并接入，UI 明确展示“未配置/即将支持”。
- 不引入新依赖、不修改 Gradle / Manifest / 资源文件（lead 负责）。不要使用导航库或 `lifecycle-viewmodel-compose`（离线缓存没有）。

## 2. 构建环境

- 工作区：`D:\Projects\flutter\Notes_Android`，包名 `com.ling.notes_android`，minSdk 24 / targetSdk 37。
- JDK：`D:\software\AndroidStudio\jbr`（Java 25）。
- 离线构建命令：
  ```powershell
  $env:JAVA_HOME='D:\software\AndroidStudio\jbr'; $env:Path="$env:JAVA_HOME\bin;$env:Path"
  .\gradlew.bat :app:compileDebugKotlin --offline --console=plain
  ```
- 网络不可用，只使用已缓存依赖；MMKV 1.3.4 与 material-icons-core 1.4.0 已作为 `app/libs/*.aar` 本地引入。
- Gradle 需要访问用户目录缓存，运行构建时可能需要申请完整访问权限（这是已知的沙箱限制）。不要运行 `clean`，不要修改 Gradle 配置。
- 请避免同时运行多个 Gradle 构建；写完代码后编译一次检查自己的文件即可，跨文件问题报告给 lead。

## 3. 视觉规范（浅色 / 深色）

| Token | Light | Dark |
|---|---|---|
| background | `#FAFAFA` | `#171717` |
| surface | `#FFFFFF` | `#232324` |
| surfaceMuted | `#F4F4F5` | `#2B2B2D` |
| primary | `#4176E6` | `#7AAAFF` |
| onPrimary | `#FFFFFF` | `#0B1220` |
| primarySoft | `#EDF3FF` | `#1E2A42` |
| textPrimary | `#0F1115` | `#F3F4F6` |
| textSecondary | `#68707C` | `#ADB2B8` |
| textTertiary | `#9AA0A8` | `#7E838A` |
| border | `#E6E7EA` | `#343437` |
| divider | `#EFEFF1` | `#2D2D30` |
| success | `#1F9D6B` | `#5BCB9A` |
| danger | `#E5484D` | `#FF6B6E` |
| codeBackground | `#F3F4F6` | `#2B2B2E` |
| scrim | `#66000000` | `#99000000` |

- 圆角：卡片 16dp、输入框/按钮 12dp、标签/分段控件 10dp、对话框 20dp、FAB 圆形（18dp 或 CircleShape）。
- 屏幕左右边距 20dp；卡片内边距 16–18dp；模块间距 12–16dp；细分割线 1dp（border 或 divider）。
- 字体：系统 sans-serif；代码/数字/小标签可用 `FontFamily.Monospace`。标题字重 SemiBold（600），正文 400–500。
- 动效克制：颜色/透明度过渡、列表 `animateItem` 可选；不要花哨渐变、厚重阴影；允许极轻的 1dp 边框和低透明度蓝色光晕。
- 图标：线性、圆角端点，尺寸 20–24dp；用 Material 核心图标或自绘 `ImageVector`（`AppIcons`），不要引入图标库。

### 3.1 主题契约（ui-shell 实现，包 `com.ling.notes_android.ui.theme`）

必须导出以下公开 API，供 editor-markdown 与 lead 使用：

```kotlin
@Immutable
data class MojiColors(
    val background: Color, val surface: Color, val surfaceMuted: Color,
    val primary: Color, val onPrimary: Color, val primarySoft: Color,
    val textPrimary: Color, val textSecondary: Color, val textTertiary: Color,
    val border: Color, val divider: Color, val success: Color, val danger: Color,
    val codeBackground: Color, val scrim: Color, val isDark: Boolean,
)
val LightMojiColors: MojiColors
val DarkMojiColors: MojiColors
val LocalMojiColors = staticCompositionLocalOf { LightMojiColors }

@Immutable
data class MojiTypography(
    val brand: TextStyle, val screenTitle: TextStyle, val sectionTitle: TextStyle,
    val cardTitle: TextStyle, val body: TextStyle, val bodySmall: TextStyle,
    val caption: TextStyle, val label: TextStyle, val mono: TextStyle, val button: TextStyle,
)
val MojiTypographyDefaults: MojiTypography // 名称可自定，但通过下方属性可访问

object MojiTheme {
    val colors: MojiColors @Composable @ReadOnlyComposable get() = LocalMojiColors.current
    val typography: MojiTypography @Composable @ReadOnlyComposable get() = LocalMojiTypography.current
    val isDark: Boolean @Composable @ReadOnlyComposable get() = LocalMojiColors.current.isDark
}

@Composable
fun MojiTheme(darkTheme: Boolean, content: @Composable () -> Unit)
```
- 函数 `MojiTheme(...)` 与对象 `MojiTheme` 同名是 Compose 常见写法（同 MaterialTheme），两者都必须存在。
- `brand` ≈ 26sp SemiBold，`screenTitle` ≈ 22sp SemiBold，`sectionTitle` ≈ 16sp SemiBold，`cardTitle` ≈ 17sp SemiBold/24sp 行高，`body` ≈ 15sp/24sp，`bodySmall` ≈ 14sp/22sp，`caption` ≈ 12sp/18sp，`label` ≈ 13sp Medium，`mono` ≈ 13sp Monospace/20sp，`button` ≈ 15sp SemiBold。
- 同时配置 Material3 `MaterialTheme`（colorScheme、typography、shapes），让 AlertDialog、Snackbar、TextField 等原生组件自动跟随。
- 背景/状态栏：App 根层已用 `enableEdgeToEdge`；各屏幕需自行处理安全区。

## 4. 领域与数据层契约（core-data 实现）

### 4.1 包 `com.ling.notes_android.domain.model`

```kotlin
data class Note(
    val id: String,
    val title: String,
    val content: String,   // 原始 Markdown 正文（不含 front matter）
    val createdAt: Long,
    val updatedAt: Long,
) {
    val displayTitle: String get() = title.ifBlank { UNTITLED }
    companion object { const val UNTITLED = "无标题笔记" }
}

enum class ThemeMode { LIGHT, DARK }
data class AuthSession(val username: String, val token: String)

sealed interface LoginResult {
    data class Success(val session: AuthSession) : LoginResult
    data class InvalidCredentials(val message: String = "账号或密码不正确，请检查后重试") : LoginResult
}

sealed interface SyncResult {
    data class Success(val uploaded: Int, val downloaded: Int, val syncedAt: Long) : SyncResult
    data class Failure(val message: String) : SyncResult
    data object NotConfigured : SyncResult
}
```

### 4.2 包 `com.ling.notes_android.domain.repository`

```kotlin
interface NoteRepository {
    val notes: StateFlow<List<Note>>
    suspend fun refresh()
    suspend fun getById(id: String): Note?
    suspend fun save(note: Note): Note
    suspend fun delete(id: String)
}

interface AuthRepository {
    val session: StateFlow<AuthSession?>
    suspend fun login(username: String, password: String): LoginResult
    fun logout()
    companion object {
        const val DEMO_USERNAME = "ling"
        const val DEMO_PASSWORD = "123456"
    }
}

interface SettingsRepository {
    val themeMode: StateFlow<ThemeMode>
    fun setThemeMode(mode: ThemeMode)
    fun toggleTheme()
}

interface NoteSyncManager { suspend fun syncNow(): SyncResult }
```
- `noteRepository.notes` 始终按 `updatedAt` 降序（同时间按 `createdAt`/`id` 稳定排序）。初始为空，`refresh()` 后加载。
- `save(note)` 写入后立即更新 StateFlow，返回实际持久化的 Note；`delete(id)` 删除后更新 StateFlow，不存在时安全忽略。
- `getById` 应优先读取存储，保证能拿到完整正文。
- `AuthRepository.login`：`username.trim() == "ling"` 且 `password == "123456"` 才成功；成功后生成 `moji_` 前缀的随机 token，把 token 与 username 写入 MMKV 并发布 session。失败返回 `InvalidCredentials`，不改变已有 session。`logout()` 清除 MMKV 中的 token 与 username，session 置空。新实例启动时能从 MMKV 恢复 session（token 持久化）。
- `SettingsRepositoryImpl`：MMKV key `theme_mode` 保存 `LIGHT`/`DARK`，缺省 `LIGHT`；`setThemeMode` 持久化并更新 StateFlow；`toggleTheme` 在两者间切换。
- `NoteSyncManager.syncNow()` 在未配置后端时返回 `SyncResult.NotConfigured`（无网络请求、不抛异常）。

### 4.3 领域工具，包 `com.ling.notes_android.domain.util`（core-data 提供，ui-shell 使用）

```kotlin
fun Note.plainText(): String                 // 去掉 Markdown 标记并把换行折叠为空格
fun Note.excerpt(maxLength: Int = 110): String // 基于 plainText；为空返回 ""；超长截断并加 "…"
fun Note.wordCount(): Int                    // plainText 中非空白字符数
fun formatRelativeTime(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String
// 规则：<1 分钟「刚刚」；同日「今天 HH:mm」；昨日「昨天 HH:mm」；同年「M月d日」；更早「yyyy年M月d日」
fun formatFullTime(epochMillis: Long): String // yyyy年M月d日 HH:mm
```
- 中文 Locale；不依赖 `java.time`（minSdk 24），用 `Calendar`/`SimpleDateFormat`。

### 4.4 Markdown 文件存储（core-data）
- 目录：`context.filesDir/notes/`；每篇笔记一个 `{id}.md`；id 只允许 `[A-Za-z0-9_-]+`。
- 文件为自包含 Markdown：YAML 风格 front matter（`id`、`title`、`createdAt`、`updatedAt`，字符串用 JSON 转义）+ 原始正文。写入必须保留正文原始内容，解析必须能处理正文里出现 `---`、空正文、特殊标题、含空白的正文。
- 写入用临时文件 + 重命名，保证基本原子性；读取损坏文件时跳过而不是崩溃。
- 首次启动播种示例笔记（2 篇，见下），用 MMKV/KeyValueStore 标记 `notes_seeded`，保证用户删除完所有笔记后不会再次自动生成。
- 示例笔记（SeedNotes，文案可润色但需保留 Markdown 元素；正文不重复笔记标题作为 H1，因为详情页会单独显示标题；`excerpt()` 也会跳过与标题相同的前导 H1）：
  1. 标题「欢迎来到墨记」，正文包含引用、粗体、待办列表与 H2 小标题，引导用户使用 + 按钮与右上角菜单。
  2. 标题「Markdown 速查」，正文演示 H2 标题、粗体/斜体/删除线/行内代码、无序/有序/嵌套列表、待办、引用、带语言标注的代码块、链接。

### 4.5 网络模块（core-data）
包 `com.ling.notes_android.network`，必须真实包含：
- `SyncApi`：Retrofit 接口，`@GET("api/v1/notes")`、`@PUT("api/v1/notes/{id}")` 等 `suspend` 方法；DTO 与 Note 映射（`NoteDto` 等）。
- `AuthInterceptor`：实现 OkHttp `Interceptor`，通过 `TokenProvider` 在存在 token 时加 `Authorization: Bearer <token>`。
- `NetworkClientFactory.createSyncApi(baseUrl, tokenProvider, enableLogging)`：OkHttpClient（连接/读写超时、可选 `HttpLoggingInterceptor`、AuthInterceptor）+ Retrofit（`GsonConverterFactory`、`baseUrl` 以 `/` 结尾）。
- `SyncManager(api, noteRepository, configured, clock, ioDispatcher)` 实现 `NoteSyncManager`：`configured=false` 直接返回 `NotConfigured`；`configured=true` 时用协程 + `withContext(ioDispatcher)` 执行拉取/推送/合并，`CancellationException` 重新抛出，其他异常映射 `Failure`，成功返回 `SyncResult.Success`。
- base URL 从 `BuildConfig.SYNC_BASE_URL`（已在 app/build.gradle.kts 定义，占位域名 `https://api.moji-notes.example/`）获取；AppContainer 中 `configured=false`，并在注释说明接入真实后端后改为 true。

### 4.6 DI（core-data 提供）
包 `com.ling.notes_android.di`：
```kotlin
class AppContainer(context: Context) {
    val noteRepository: NoteRepository
    val authRepository: AuthRepository
    val settingsRepository: SettingsRepository
    val syncManager: NoteSyncManager
}
```
- `NotesApplication` 会先调用 `MMKV.initialize(this)`，再构造 `AppContainer(this)`；`AppContainer` 使用 `MMKV.defaultMMKV()` 封装 `KeyValueStore`。
- 笔记目录 `File(context.filesDir, "notes")`。
- 不要创建 `NotesApplication.kt` / `MainActivity.kt` / `App.kt` / 任何 ViewModel（lead 负责）。

## 5. 界面契约（ui-shell 实现）

ui-shell 负责：`ui/theme/**`、`ui/icons/AppIcons.kt`、`ui/components/**`、`ui/login/LoginScreen.kt`、`ui/home/HomeScreen.kt`（可拆 `NotesTab.kt`、`ProfileTab.kt` 等）。**不要创建或修改 ViewModel、App.kt、MainActivity.kt、domain/data 文件。**

### 5.1 LoginScreen
```kotlin
@Composable
fun LoginScreen(
    isLoggingIn: Boolean,
    errorMessage: String?,
    onLogin: (username: String, password: String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
)
```
- 全屏 DSH 风格登录页：品牌标识/名称「墨记」+ 一句 tagline；标题「登录到墨记」或类似；账号、密码输入框（线性图标、圆角 12dp、细边框、聚焦主色）；密码显隐切换；主按钮「登录」（加载时显示进度并禁用）；错误信息展示在表单内（`errorMessage` 非空时）；输入变化时调用 `onClearError()`。
- 底部/表单下方展示演示账号提示：`ling` / `123456`。
- 键盘：`imePadding()` + 可滚动，IME 动作 Next/Done，Done 触发登录（若不在加载中）。
- 不需要“记住我”勾选（token 自动持久化）。
- 使用 `rememberSaveable` 保存表单，不在 composable 里直接做业务校验以外的副作用。

### 5.2 HomeScreen
```kotlin
@Composable
fun HomeScreen(
    notes: List<Note>,
    isLoading: Boolean,
    isSyncing: Boolean,
    syncNotice: String?,
    username: String,
    themeMode: ThemeMode,
    onAddNote: () -> Unit,
    onOpenNote: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSyncNow: () -> Unit,
    onSyncNoticeShown: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
)
```
- 内部状态（可 `rememberSaveable`）：当前底部 tab（`Notes` / `Profile`，默认 Notes）；顶部溢出菜单展开状态；关于/同步/退出登录确认弹窗。
- **顶部导航栏**：左侧品牌名「墨记」（可带小 logo 标记/副标），右侧三个点图标按钮（`MoreVert`/自绘），点击展开 DSH 风格下拉菜单：
  - 外观切换项（根据当前主题显示「切换为深色」或「切换为浅色」），点击 `onToggleTheme()`；
  - 「同步与备份」：切到「我的」tab（或打开说明，二选一，优先切到我的并高亮同步卡片）；
  - 「关于墨记」：打开 About 弹窗（版本 1.0、本地 Markdown 存储说明、离线优先）。
  - 菜单需带边框/圆角/轻阴影，颜色贴合主题。
- **笔记 tab**：
  - 列表区域：`LazyColumn`，卡片显示标题（`displayTitle`，最多 2 行）、正文摘要（`excerpt()`，最多 2–3 行）、更新时间（`formatRelativeTime(updatedAt)`）、可选字数/“Markdown”小标签。卡片白色 surface、1dp 边框、16dp 圆角，点击 `onOpenNote(note.id)`，使用 `key = note.id` + `animateItem()`（可用则用）。
  - 列表顶部有一小段概览：如「全部笔记」+ 数量 `N 篇`、短副标；克制、不抢戏。可为笔记按“置顶”? 不需要。按传入顺序展示。
  - 空列表（非 loading）：精美空状态（笔记/书写的线性图形或自绘插图 +「还没有笔记」+「写下第一条 Markdown 笔记」+ 可点击的「新建笔记」按钮 → onAddNote）。
  - loading：显示简洁的骨架/进度状态（不能空白闪烁太久）。
  - 右下角 FAB：主色圆形 56–60dp，加号图标，带轻微阴影/光晕；位于底部导航栏上方（`Scaffold` floatingActionButton + padding），点击 `onAddNote()`。仅笔记 tab 显示。
- **我的 tab（Profile）**：
  - 用户卡片：圆形/圆角头像（字母 L 或品牌图形）、显示名（`ling` 可首字母大写为 `Ling`）、`@ling`、状态文案「本地模式 · 数据仅保存在此设备」；点缀品牌蓝。
  - 统计条：笔记数量、总字数（`notes.sumOf { it.wordCount() }`）、本地 `.md` 文件数（同笔记数）；简洁三列。
  - 「外观」区：浅色 / 深色 两个可选项（分段控件或两张选择卡），当前模式高亮；点击 `onSetThemeMode(ThemeMode.LIGHT/DARK)`；显示当前为浅色/深色。
  - 「云端同步」区：显示预留状态徽标「即将支持」/「未配置」；说明「已预留 OkHttp + Retrofit 同步通道，接入后端后即可启用」；主按钮「检查同步服务」或「立即同步」，加载时禁用并显示进度，点击 `onSyncNow()`。`syncNotice` 非空时用 Snackbar 展示并调用 `onSyncNoticeShown()`（在 HomeScreen 的 Scaffold 统一处理）。
  - 「数据与存储」区：本地 Markdown、每篇 `.md` 文件、无后端；可选显示「已登录 · 本地模式」等。
  - 「退出登录」按钮（危险色文字/边框），点击弹确认框「退出登录？」说明笔记仍保留在本机，确认后 `onLogout()`。
  - 内容可滚动（`verticalScroll` + 底部 padding，避免被 BottomBar 遮挡）；底部导航栏下方处理 navigationBars inset。
- **底部导航栏**：自绘 DSH 风格栏（surface 背景 + 顶部 1dp divider 或细边框、两项「笔记」「我的」，每项线性图标 + 文字，选中主色并有柔和主色底/指示条；未选中 textSecondary）。点击切换 tab。不使用默认紫色 Material 高亮。
- 整体结构建议 `Scaffold(topBar=..., bottomBar=..., floatingActionButton=..., snackbarHost=...)`，正确处理系统栏与 IME（本页一般无输入）。
- 所有可交互控件提供清晰的 `contentDescription` / 语义文本（图标按钮至少 contentDescription），方便无障碍与自动化验证。主要按钮可加 `testTag`（如 `login_button`、`fab_add_note`、`note_card_<id>` 可选）。

## 6. 编辑器与 Markdown 契约（editor-markdown 实现）

editor-markdown 负责：`markdown/**`（纯 Kotlin 解析器）、`ui/markdown/**`（Compose 渲染）、`ui/editor/**`（ViewModel + Screen + 组件）、对应测试。**不要修改其他包。**

### 6.1 Markdown 解析器（包 `com.ling.notes_android.markdown`）
- 纯 Kotlin，无 Android 依赖，便于 JUnit 测试。
- 至少支持：ATX 标题 `#`–`######`；段落与软/硬换行；无序列表（`-`、`*`、`+`，支持嵌套与多行）；有序列表（`1.`）；任务列表 `- [ ]` / `- [x]`；引用 `>`；围栏代码块（```` ``` ````，可带语言）；分隔线（`---`/`***`）；行内粗体 `**`/`__`、斜体 `*`/`_`、删除线 `~~`、行内代码、链接 `[text](url)`、图片 `![alt](url)`（可降级为占位展示）；转义字符。
- 解析器需健壮：空字符串、未闭合标记、嵌套强调、超长行不崩溃；对恶意/畸形输入有合理降级。

### 6.2 Markdown 渲染（包 `com.ling.notes_android.ui.markdown`）
```kotlin
@Composable
fun MarkdownContent(markdown: String, modifier: Modifier = Modifier)
```
- 读取 `MojiTheme.colors` 与 `MojiTheme.typography`（契约见 §3.1），支持浅/深色。
- 视觉：H1 ≈ 24sp Bold、H2 ≈ 20sp Bold、H3 ≈ 17sp SemiBold，H4–H6 逐级递减；正文 `body`；代码块圆角 12dp + `codeBackground` + 1dp 边框 + 等宽字体，可横向滚动；引用左侧 3dp 主色竖线 + 次要文字/淡底；列表缩进与悬挂对齐；任务列表复选框（选中用主色）；链接主色下划线，点击用 `LocalUriHandler.openUri(url)`（异常安全，仅 http/https/mailto）；分隔线 1dp；图片无法联网加载时显示带边框的占位（`图片 · alt`），不要崩溃。
- 不自己加外层滚动；由 EditorScreen 放入可滚动容器。
- 支持空内容：显示由调用方处理或提供柔和占位。

### 6.3 NoteEditorViewModel（包 `com.ling.notes_android.ui.editor`）
```kotlin
class NoteEditorViewModel(
    private val noteRepository: NoteRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    // 供 Screen 调用；内部可自由设计 state/event，但必须满足：
    fun open(noteId: String?, entryId: Long)
}
```
- 必须由 `AppViewModelFactory` 以 `NoteEditorViewModel(container.noteRepository)` 构造（后两个参数有默认值）。
- 行为：
  - `open(null, entryId)`：新建草稿，默认「编辑」模式，标题/正文为空，`isNew=true`。
  - `open(noteId, entryId)`：从仓库加载，默认「预览」模式；加载中显示 loading；不存在时展示「笔记不存在」状态并可返回。
  - 同一 `entryId` 重复调用 `open`（重组/旋转）必须幂等，不能覆盖用户未保存的编辑，也不能重复加载。新 `entryId` 重新初始化。
  - 编辑标题与 Markdown 正文；在「编辑」「预览」之间切换；预览始终渲染当前草稿（含未保存修改）。
  - 保存：标题与正文不能同时为空（否则提示，如 Snackbar「写点什么再保存吧」）；标题空白时保存为「无标题笔记」；正文按原始输入保存（不破坏 Markdown 格式）；更新时间取 `clock()`；保留原 `createdAt`；新笔记 id 用 `UUID` 生成。新笔记保存成功后关闭页面；已有笔记保存后停留在当前页、回到预览模式并提示「已保存」。
  - 返回：有未保存修改时弹确认框（继续编辑 / 放弃）；无修改直接关闭。新建且未输入内容时返回不弹框。
  - 删除：仅已有笔记；弹确认框；确认后删除并关闭；新笔记不显示删除入口。
  - 保存/删除防重复点击；协程使用 `viewModelScope` + `ioDispatcher`；捕获异常并给出错误提示（不要崩溃）。
  - 关闭页面通过 `onClose` 回调触发，保证只触发一次。

### 6.4 NoteEditorScreen
```kotlin
@Composable
fun NoteEditorScreen(
    viewModel: NoteEditorViewModel,
    noteId: String?,
    entryId: Long,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
)
```
- 进入时 `LaunchedEffect(entryId) { viewModel.open(noteId, entryId) }`；用 `BackHandler` 接管系统返回并调用 ViewModel 的返回逻辑。
- 布局（DSH 风格，浅/深色自适应，`Scaffold` + `imePadding`/`navigationBarsPadding`）：
  - 顶部栏：返回箭头（contentDescription 如「返回」）、标题（新建时「新建笔记」，已有「笔记详情」/「编辑笔记」）、右侧「保存」按钮（主色胶囊或文字按钮，保存中禁用/加载）以及已有笔记的删除图标（contentDescription「删除笔记」）。
  - 模式切换：「编辑 | 预览」分段控件（选中主色/柔和主色底）；新建默认编辑，已有默认预览。切到预览时隐藏键盘并清除焦点。
  - 状态提示：元信息（更新时间 `formatFullTime` / 「未保存的更改」等）与顶部/底部保存反馈；Snackbar 用于「已保存」、校验/错误提示。
  - 预览模式：大标题（`displayTitle`，可读性好的 24–26sp SemiBold）+ 元信息 + 细分割线 + `MarkdownContent(content)`；内容为空温和提示；整页垂直滚动。
  - 编辑模式：标题输入框（单行、无边框/极简 DSH 风格，大字号，placeholder「笔记标题」）、Markdown 正文输入框（多行、等宽或系统字体、支持最小高度撑满、placeholder 示例）；至少输入区域可滚动；可加一行轻量的 Markdown 语法提示（如 `# 标题  **加粗**  - 列表  > 引用`）或小工具条但不得阻塞核心流程。推荐清晰的 TextField 边框/聚焦主色，保持与登录页一致的输入风格。
  - 弹窗：未保存确认、删除确认；DSH 风格圆角；按钮文案明确。
  - 加载/笔记不存在/保存中状态均需有 UI 呈现。
- 必须支持硬件返回、旋转（同 entryId 保留草稿）、长文滚动、键盘不遮挡输入（`imePadding`）。

## 7. Lead 负责的 ViewModel / 导航契约

- `ui/AppViewModel.kt`：`AppUiState(isLoggedIn, username, themeMode, isLoggingIn, loginError, editorRoute)`、`login`、`clearLoginError`、`logout`、`setThemeMode`、`toggleTheme`、`openEditor(noteId?)`、`closeEditor`。
- `ui/home/NotesViewModel.kt`：`HomeUiState(notes, isLoading, isSyncing, syncNotice)`、`syncNow()`、`consumeSyncNotice()`；调用 `NoteRepository.refresh()`、`NoteSyncManager.syncNow()`。
- `ui/AppViewModelFactory.kt`：构造 `AppViewModel`、`NotesViewModel`、`NoteEditorViewModel(container.noteRepository)`。
- `ui/App.kt`：`MojiTheme` + 登录 / Home / Editor 路由；`MainActivity` 创建三个 Activity 级 ViewModel 并设置 Compose 内容。
- 登录成功自动进入首页；退出登录回到登录页并关闭编辑器；编辑新笔记保存后/删除后回首页。
- Lead 还会修改 Manifest、主题、应用名、启动图标与 README；不修改上述各 owner 的文件，除非集成修复（会尽量知会）。

## 8. 验收清单

- [ ] 登录：错误账号/密码有错误提示；`ling`/`123456` 成功；token 存 MMKV；重启 App 自动登录；退出登录后需重新登录。
- [ ] 首页：顶部左品牌名、右三点菜单；笔记卡片显示标题+摘要；右下 FAB；底部「笔记」「我的」切换；空状态；示例笔记。
- [ ] 详情/编辑：点击笔记进入全屏预览（完整内容）；编辑/预览可切换；修改后可保存并在重启后保留；Markdown 渲染正确；FAB 新建可保存；未保存返回有确认；可删除。
- [ ] 主题：默认浅色；顶部菜单与「我的」均可切换深浅；切换后全应用立即生效并持久化。
- [ ] 同步：网络模块真实存在（OkHttp3+Retrofit+协程+拦截器）；UI 可触发同步检查并明确提示「未配置/本地保存」，不崩溃、不假装成功。
- [ ] 笔记文件真实为 `filesDir/notes/*.md`，含 front matter + 原始 Markdown；删除/新增/更新与磁盘一致。
- [ ] 单元测试：数据层、网络辅助、Markdown 解析、编辑器 ViewModel 关键逻辑；构建通过；模拟器端到端验证。

## 9. 协作约定

- 共享任务见 team task board；开始前先 `team_task_get` + claim（填写当前 revision），完成后 `team_task_update` complete。
- 完成后向 lead 发消息，列出：改动文件、已验证内容、已知问题、需要 lead 接入/关注的点。
- 不要编辑其他 owner 的文件；发现契约缺口或接口不一致，立即给 lead 发消息。不要 commit（没有 git 需求）；不要删除他人文件。
- 用户使用中文，所有用户可见文案为简体中文；代码标识符/注释英文。
