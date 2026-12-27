package com.ling.notes_android.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ling.notes_android.domain.util.formatFullTime
import com.ling.notes_android.markdown.MarkdownParser
import com.ling.notes_android.ui.markdown.MarkdownContent
import com.ling.notes_android.ui.theme.MojiTheme

/**
 * Full-screen note detail / editor page for 墨记.
 *
 * The screen is stateless with respect to the draft: everything lives in [NoteEditorViewModel]
 * and survives configuration changes (same [entryId]). It only wires user input to the
 * ViewModel and renders the resulting [NoteEditorUiState].
 *
 * Key test tags for UI automation:
 * editor_back, editor_top_title, editor_save, editor_delete, editor_mode_edit,
 * editor_mode_preview, editor_title, editor_content, editor_syntax_hint, editor_loading,
 * editor_not_found, editor_not_found_back, editor_error, editor_retry, editor_preview_title,
 * editor_preview_content, editor_preview_empty, editor_dirty_badge, discard_dialog,
 * discard_dialog_confirm, discard_dialog_cancel, delete_dialog, delete_dialog_confirm,
 * delete_dialog_cancel. All of them are exposed as resource-ids for UiAutomator/Appium
 * (testTagsAsResourceId is enabled on the screen root and on both dialog windows).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteEditorViewModel,
    noteId: String?,
    entryId: Long,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val latestOnClose by rememberUpdatedState(onClose)
    var snackbarKind by remember { mutableStateOf(EditorMessageKind.INFO) }

    // 1) Initialize the session. Idempotent for the same entryId (recomposition / rotation).
    LaunchedEffect(entryId) {
        viewModel.open(noteId, entryId)
    }

    // 2) Turn the terminal "closed" state into exactly one onClose callback for this session.
    //    Checking state.entryId == entryId avoids closing a freshly opened editor when the
    //    previous session's state is still visible during the first frame.
    LaunchedEffect(state.isClosed, entryId, state.entryId) {
        if (state.isClosed && state.entryId == entryId) {
            latestOnClose()
        }
    }

    // 3) Show and consume snackbar messages (validation, save/delete feedback, errors).
    LaunchedEffect(state.message?.id) {
        val message = state.message ?: return@LaunchedEffect
        snackbarKind = message.kind
        snackbarHostState.showSnackbar(message = message.text, duration = SnackbarDuration.Short)
        viewModel.consumeMessage(message.id)
    }

    // 4) System back / gesture back goes through the ViewModel's unsaved-changes logic.
    BackHandler {
        viewModel.requestBack()
    }

    val dismissKeyboard: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    Scaffold(
        // Expose Compose testTags as resource-ids so UiAutomator/Appium can drive the same selectors.
        // (App.kt sets this on the main window root as well; keeping it here makes the screen self-contained.)
        modifier = modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EditorTopBar(
                state = state,
                onBack = {
                    dismissKeyboard()
                    viewModel.requestBack()
                },
                onSave = {
                    dismissKeyboard()
                    viewModel.save()
                },
                onDelete = {
                    dismissKeyboard()
                    viewModel.requestDelete()
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.isReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EditorModeSwitch(
                            mode = state.mode,
                            enabled = !state.isBusy && !state.isClosed,
                            onSelect = { nextMode ->
                                if (nextMode == EditorMode.PREVIEW) dismissKeyboard()
                                viewModel.setMode(nextMode)
                            },
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    when (val loadState = state.loadState) {
                        EditorLoadState.Loading -> EditorLoadingState()

                        EditorLoadState.NotFound -> EditorMissingState(
                            onBack = {
                                dismissKeyboard()
                                viewModel.requestBack()
                            },
                        )

                        is EditorLoadState.Error -> EditorErrorState(
                            message = loadState.message,
                            onRetry = viewModel::retryLoad,
                            onBack = {
                                dismissKeyboard()
                                viewModel.requestBack()
                            },
                        )

                        EditorLoadState.Ready -> {
                            if (state.mode == EditorMode.EDIT) {
                                EditorEditPane(state = state, viewModel = viewModel)
                            } else {
                                EditorPreviewPane(state = state)
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) { data ->
                EditorSnackbar(message = data.visuals.message, kind = snackbarKind)
            }
        }
    }

    if (state.showDiscardDialog) {
        EditorDiscardDialog(
            onDismiss = viewModel::dismissDiscardDialog,
            onConfirm = {
                dismissKeyboard()
                viewModel.confirmDiscard()
            },
        )
    }

    if (state.showDeleteDialog) {
        EditorDeleteDialog(
            onDismiss = viewModel::dismissDeleteDialog,
            onConfirm = viewModel::confirmDelete,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Top bar
// ---------------------------------------------------------------------------------------------

private fun topBarTitle(state: NoteEditorUiState): String = when {
    state.isNew -> "新建笔记"
    state.isReady && state.mode == EditorMode.EDIT -> "编辑笔记"
    else -> "笔记详情"
}

@Composable
private fun EditorTopBar(
    state: NoteEditorUiState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val interactive = !state.isBusy && !state.isClosed
    val canSave = state.isReady && interactive
    val canDelete = state.canDelete && interactive

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                enabled = interactive,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("editor_back"),
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = if (interactive) colors.textPrimary else colors.textTertiary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = topBarTitle(state),
                style = typography.sectionTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_top_title"),
            )
            Spacer(Modifier.width(8.dp))
            SavePillButton(
                isSaving = state.isSaving,
                enabled = canSave,
                onClick = onSave,
            )
            if (state.canDelete) {
                Spacer(Modifier.width(2.dp))
                IconButton(
                    onClick = onDelete,
                    enabled = canDelete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("editor_delete")
                        .semantics {
                            contentDescription = if (state.isDeleting) "正在删除笔记" else "删除笔记"
                        },
                ) {
                    if (state.isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = colors.danger,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            tint = if (canDelete) colors.danger else colors.textTertiary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.divider)
    }
}

@Composable
private fun SavePillButton(
    isSaving: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(10.dp)
    val active = enabled || isSaving
    val container = if (active) colors.primary else colors.surfaceMuted
    val content = if (active) colors.onPrimary else colors.textTertiary
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(shape)
            .background(container)
            .clickable(enabled = enabled && !isSaving, role = Role.Button, onClick = onClick)
            .testTag("editor_save")
            .semantics { contentDescription = if (isSaving) "正在保存笔记" else "保存笔记" }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = content,
                strokeWidth = 2.dp,
            )
        }
        Text(
            text = if (isSaving) "保存中" else "保存",
            style = typography.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = content,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Mode switch
// ---------------------------------------------------------------------------------------------

@Composable
private fun EditorModeSwitch(
    mode: EditorMode,
    enabled: Boolean,
    onSelect: (EditorMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceMuted)
            .border(1.dp, colors.divider, shape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeSegment(
            label = "编辑",
            selected = mode == EditorMode.EDIT,
            enabled = enabled,
            tag = "editor_mode_edit",
            description = "编辑模式",
            onClick = { onSelect(EditorMode.EDIT) },
        )
        ModeSegment(
            label = "预览",
            selected = mode == EditorMode.PREVIEW,
            enabled = enabled,
            tag = "editor_mode_preview",
            description = "预览模式",
            onClick = { onSelect(EditorMode.PREVIEW) },
        )
    }
}

@Composable
private fun ModeSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(8.dp)
    val contentColor = when {
        !enabled -> colors.textTertiary
        selected -> colors.primary
        else -> colors.textSecondary
    }
    Box(
        modifier = Modifier
            .height(32.dp)
            .widthIn(min = 82.dp)
            .clip(shape)
            .background(if (selected) colors.surface else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, colors.border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .testTag(tag)
            .semantics { contentDescription = description }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = typography.label.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Preview pane
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorPreviewPane(
    state: NoteEditorUiState,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val scrollState = rememberScrollState()
    val wordCount = remember(state.content) {
        MarkdownParser.plainText(state.content).count { !it.isWhitespace() }
    }
    val updatedAt = state.updatedAt
    val baseMeta = if (state.isNew || updatedAt == null) "新建草稿" else "更新于 " + formatFullTime(updatedAt)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = state.displayTitle,
            style = typography.body.copy(
                fontSize = 26.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            ),
            color = colors.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_preview_title"),
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = baseMeta,
                style = typography.caption,
                color = colors.textTertiary,
            )
            if (state.isDirty) {
                EditorBadge(text = "未保存的更改", modifier = Modifier.testTag("editor_dirty_badge"))
            }
            if (wordCount > 0) {
                Text(
                    text = "$wordCount 字",
                    style = typography.caption,
                    color = colors.textTertiary,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(thickness = 1.dp, color = colors.divider)
        Spacer(Modifier.height(18.dp))
        if (state.content.isBlank()) {
            EmptyPreviewPlaceholder(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_preview_empty"),
            )
        } else {
            MarkdownContent(
                markdown = state.content,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_preview_content"),
            )
        }
        Spacer(Modifier.height(56.dp))
    }
}

@Composable
private fun EditorBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Text(
        text = text,
        style = typography.caption.copy(
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
        ),
        color = colors.primary,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.primarySoft)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun EmptyPreviewPlaceholder(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "还没有正文内容",
            style = typography.sectionTitle,
            color = colors.textSecondary,
        )
        Text(
            text = "切换到「编辑」，写下第一条 Markdown 笔记吧。",
            style = typography.bodySmall,
            color = colors.textTertiary,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Edit pane
// ---------------------------------------------------------------------------------------------

@Composable
private fun EditorEditPane(
    state: NoteEditorUiState,
    viewModel: NoteEditorViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val focusManager = LocalFocusManager.current
    val enabled = !state.isBusy && !state.isClosed
    var titleFocused by remember { mutableStateOf(false) }
    var contentFocused by remember { mutableStateOf(false) }
    val titleStyle = typography.body.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = colors.textPrimary,
    )
    val bodyStyle = typography.body.copy(
        fontSize = 16.sp,
        lineHeight = 26.sp,
        color = colors.textPrimary,
    )
    val dividerColor = if (titleFocused || contentFocused) {
        colors.primary.copy(alpha = 0.55f)
    } else {
        colors.divider
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = state.title,
            onValueChange = viewModel::onTitleChange,
            enabled = enabled,
            singleLine = true,
            textStyle = titleStyle,
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_title")
                .semantics { contentDescription = "笔记标题" }
                .onFocusChanged { titleFocused = it.isFocused },
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                ) {
                    if (state.title.isEmpty()) {
                        Text(
                            text = "笔记标题",
                            style = titleStyle.copy(color = colors.textTertiary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        HorizontalDivider(thickness = 1.dp, color = dividerColor)
        BasicTextField(
            value = state.content,
            onValueChange = viewModel::onContentChange,
            enabled = enabled,
            textStyle = bodyStyle,
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("editor_content")
                .semantics { contentDescription = "Markdown 正文" }
                .onFocusChanged { contentFocused = it.isFocused },
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(top = 14.dp),
                ) {
                    if (state.content.isEmpty()) {
                        Text(
                            text = "开始用 Markdown 记录…\n\n# 标题\n**加粗** · *斜体* · `代码`\n- 列表项\n> 引用",
                            style = bodyStyle.copy(color = colors.textTertiary.copy(alpha = 0.85f)),
                        )
                    }
                    innerTextField()
                }
            },
        )
        EditorSyntaxHint(
            modifier = Modifier
                .padding(top = 8.dp, bottom = 10.dp)
                .testTag("editor_syntax_hint"),
        )
    }
}

@Composable
private fun EditorSyntaxHint(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val snippets = listOf("# 标题", "**加粗**", "- 列表", "> 引用", "`代码`", "[链接](url)")
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceMuted.copy(alpha = 0.75f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "MARKDOWN",
            style = typography.caption.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.6.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.textTertiary,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(12.dp)
                .background(colors.border),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            snippets.forEachIndexed { index, snippet ->
                if (index > 0) {
                    Text(
                        text = "·",
                        style = typography.caption.copy(fontSize = 11.sp, lineHeight = 16.sp),
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
                Text(
                    text = snippet,
                    style = typography.caption.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    ),
                    color = colors.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Loading / missing / error states
// ---------------------------------------------------------------------------------------------

@Composable
private fun EditorLoadingState(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("editor_loading"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = colors.primary,
            strokeWidth = 2.5.dp,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "正在加载笔记…",
            style = typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun EditorMissingState(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .testTag("editor_not_found"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "笔记不存在",
            style = typography.sectionTitle,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "这篇笔记可能已被删除，或者链接已经失效。",
            style = typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        EditorPrimaryButton(
            text = "返回",
            onClick = onBack,
            modifier = Modifier.testTag("editor_not_found_back"),
        )
    }
}

@Composable
private fun EditorErrorState(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .testTag("editor_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.danger.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = colors.danger,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "加载失败",
            style = typography.sectionTitle,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorGhostButton(
                text = "返回",
                onClick = onBack,
                modifier = Modifier.testTag("editor_error_back"),
            )
            EditorPrimaryButton(
                text = "重试",
                onClick = onRetry,
                modifier = Modifier.testTag("editor_retry"),
            )
        }
    }
}

@Composable
private fun EditorPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(colors.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 26.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = typography.button.copy(fontSize = 14.sp),
            color = colors.onPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun EditorGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = typography.button.copy(fontSize = 14.sp),
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun EditorSnackbar(
    message: String,
    kind: EditorMessageKind,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(12.dp)
    val container = if (colors.isDark) colors.surfaceMuted else colors.textPrimary
    val content = if (colors.isDark) colors.textPrimary else Color.White
    val dotColor = when (kind) {
        EditorMessageKind.SUCCESS -> colors.success
        EditorMessageKind.ERROR -> colors.danger
        EditorMessageKind.INFO -> if (colors.isDark) colors.primary else Color.White.copy(alpha = 0.9f)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .border(1.dp, if (colors.isDark) colors.border else Color.Transparent, shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = message,
            style = typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = content,
            modifier = Modifier.weight(1f),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Dialogs
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun EditorDiscardDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        // Dialogs live in their own window / semantics tree, so the root-level flag in App.kt does
        // not reach them. Enable it here so dialog test tags are visible as resource-ids.
        modifier = Modifier
            .testTag("discard_dialog")
            .semantics { testTagsAsResourceId = true },
        containerColor = colors.surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "放弃未保存的更改？",
                style = typography.sectionTitle,
                color = colors.textPrimary,
            )
        },
        text = {
            Text(
                text = "当前草稿还有尚未保存的修改，放弃后将无法恢复。",
                style = typography.bodySmall,
                color = colors.textSecondary,
            )
        },
        dismissButton = {
            EditorDialogButton(
                text = "继续编辑",
                danger = false,
                onClick = onDismiss,
                modifier = Modifier.testTag("discard_dialog_cancel"),
            )
        },
        confirmButton = {
            EditorDialogButton(
                text = "放弃",
                danger = true,
                onClick = onConfirm,
                modifier = Modifier.testTag("discard_dialog_confirm"),
            )
        },
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun EditorDeleteDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        // See EditorDiscardDialog: dialogs are separate windows, so opt in locally.
        modifier = Modifier
            .testTag("delete_dialog")
            .semantics { testTagsAsResourceId = true },
        containerColor = colors.surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "删除这篇笔记？",
                style = typography.sectionTitle,
                color = colors.textPrimary,
            )
        },
        text = {
            Text(
                text = "删除后无法恢复，这篇笔记会从本机移除。",
                style = typography.bodySmall,
                color = colors.textSecondary,
            )
        },
        dismissButton = {
            EditorDialogButton(
                text = "取消",
                danger = false,
                onClick = onDismiss,
                modifier = Modifier.testTag("delete_dialog_cancel"),
            )
        },
        confirmButton = {
            EditorDialogButton(
                text = "删除",
                danger = true,
                onClick = onConfirm,
                modifier = Modifier.testTag("delete_dialog_confirm"),
            )
        },
    )
}

@Composable
private fun EditorDialogButton(
    text: String,
    danger: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(10.dp)
    val container = if (danger) colors.danger else colors.surfaceMuted
    val content = if (danger) colors.onPrimary else colors.textSecondary
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(container)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = typography.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = content,
            maxLines = 1,
        )
    }
}
