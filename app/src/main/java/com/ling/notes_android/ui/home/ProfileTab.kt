package com.ling.notes_android.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.domain.util.wordCount
import com.ling.notes_android.ui.components.MojiLogoMark
import com.ling.notes_android.ui.components.MojiOutlinedButton
import com.ling.notes_android.ui.components.MojiPrimaryButton
import com.ling.notes_android.ui.icons.AppIcons
import com.ling.notes_android.ui.theme.MojiTheme
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Profile tab: user card, note statistics, appearance selector (light / dark), reserved cloud-sync
 * card, local storage notes and the logout entry.
 *
 * [syncHighlighted] softly tints and thickens the sync card's border when the user picks
 * 「同步与备份」 from the overflow menu; [syncFocusTick] re-triggers scrolling to that card even if
 * it was already highlighted.
 *
 * Logout is not confirmed here: the button calls [onRequestLogout] and HomeScreen owns the
 * confirmation dialog, keeping the destructive flow in one place.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileTab(
    username: String,
    notes: List<Note>,
    themeMode: ThemeMode,
    isSyncing: Boolean,
    syncHighlighted: Boolean,
    syncFocusTick: Int,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSyncNow: () -> Unit,
    onRequestLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val isDark = themeMode == ThemeMode.DARK
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    // When the overflow menu sends the user here, scroll the sync card into view.
    LaunchedEffect(syncFocusTick, syncHighlighted) {
        if (syncFocusTick > 0 && syncHighlighted) {
            delay(200)
            try {
                bringIntoViewRequester.bringIntoView()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The card may have left composition while scrolling; nothing to do.
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("profile_tab"),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            // No separate "我的" page title: the bottom bar already labels this tab and a second
            // "我的" text node would be ambiguous for screen readers and UI automation.
            Spacer(Modifier.height(18.dp))

            ProfileUserCard(username = username)
            Spacer(Modifier.height(12.dp))
            ProfileStats(notes = notes)

            Spacer(Modifier.height(24.dp))
            SectionHeader(
                icon = AppIcons.Palette,
                title = "外观",
                trailing = if (isDark) "当前为深色" else "当前为浅色",
            )
            Spacer(Modifier.height(10.dp))
            ThemeSelector(themeMode = themeMode, onSetThemeMode = onSetThemeMode)

            Spacer(Modifier.height(24.dp))
            // The sync card carries its own icon, title and status badge; a separate section header
            // would duplicate the "云端同步" text node.
            SyncCard(
                isSyncing = isSyncing,
                highlighted = syncHighlighted,
                onSyncNow = onSyncNow,
                modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester),
            )

            Spacer(Modifier.height(24.dp))
            SectionHeader(
                icon = AppIcons.Storage,
                title = "数据与存储",
                trailing = "已登录 · 本地模式",
            )
            Spacer(Modifier.height(10.dp))
            StorageCard(noteCount = notes.size)

            Spacer(Modifier.height(24.dp))
            MojiOutlinedButton(
                text = "退出登录",
                onClick = onRequestLogout,
                modifier = Modifier.fillMaxWidth(),
                icon = AppIcons.Logout,
                contentColor = colors.danger,
                containerColor = colors.surface,
                borderColor = colors.danger.copy(alpha = 0.38f),
                testTag = "logout_button",
                height = 50.dp,
            )

            Spacer(Modifier.height(22.dp))
            ProfileFooter()
            Spacer(Modifier.height(30.dp))
        }
    }
}

// -------------------------------------------------------------------------------------------------
// User card & statistics
// -------------------------------------------------------------------------------------------------

@Composable
private fun ProfileUserCard(username: String, modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val safeName = username.trim().ifBlank { "Ling" }
    val displayName = safeName.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
    }
    val handle = "@$safeName"
    val initial = displayName.take(1).uppercase(Locale.getDefault())

    Surface(
        modifier = modifier.fillMaxWidth().testTag("profile_user_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = typography.brand.copy(fontSize = 23.sp, lineHeight = 28.sp),
                        color = colors.onPrimary,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayName,
                            style = typography.screenTitle.copy(fontSize = 19.sp, lineHeight = 26.sp),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        LocalModeBadge()
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = handle,
                        style = typography.mono.copy(fontSize = 12.sp, lineHeight = 18.sp),
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Shield,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "本地模式 · 数据仅保存在此设备",
                    style = typography.caption,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun LocalModeBadge(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.primarySoft)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(colors.primary))
        Spacer(Modifier.width(5.dp))
        Text(
            text = "本地模式",
            style = typography.caption.copy(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
            color = colors.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProfileStats(notes: List<Note>, modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val noteCount = notes.size
    val totalWords = remember(notes) { notes.sumOf { it.wordCount() } }
    Surface(
        modifier = modifier.fillMaxWidth().testTag("profile_stats"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatCell(
                value = noteCount.toString(),
                label = "笔记",
                modifier = Modifier.weight(1f).testTag("stat_notes"),
            )
            StatDivider()
            StatCell(
                value = totalWords.toString(),
                label = "总字数",
                modifier = Modifier.weight(1f).testTag("stat_words"),
            )
            StatDivider()
            StatCell(
                value = noteCount.toString(),
                label = "本地文件",
                modifier = Modifier.weight(1f).testTag("stat_files"),
            )
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = typography.screenTitle.copy(
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = typography.caption,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.width(1.dp).height(28.dp).background(MojiTheme.colors.divider))
}

// -------------------------------------------------------------------------------------------------
// Section scaffolding
// -------------------------------------------------------------------------------------------------

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = title,
            style = typography.sectionTitle,
            color = colors.textPrimary,
        )
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(
                text = trailing,
                style = typography.caption,
                color = colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Appearance
// -------------------------------------------------------------------------------------------------

@Composable
private fun ThemeSelector(
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeOptionCard(
            title = "浅色",
            description = "明亮清爽",
            icon = AppIcons.Sun,
            selected = themeMode == ThemeMode.LIGHT,
            onClick = { onSetThemeMode(ThemeMode.LIGHT) },
            modifier = Modifier.weight(1f).testTag("theme_option_light"),
        )
        ThemeOptionCard(
            title = "深色",
            description = "沉静专注",
            icon = AppIcons.Moon,
            selected = themeMode == ThemeMode.DARK,
            onClick = { onSetThemeMode(ThemeMode.DARK) },
            modifier = Modifier.weight(1f).testTag("theme_option_dark"),
        )
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.border,
        label = "themeOptionBorder",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) lerp(colors.surface, colors.primarySoft, 0.6f) else colors.surface,
        label = "themeOptionContainer",
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.textPrimary,
        label = "themeOptionTitle",
    )
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(width = if (selected) 1.5.dp else 1.dp, color = borderColor, shape = shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.primary else colors.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) colors.onPrimary else colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier.size(20.dp).clip(CircleShape).background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            } else {
                Box(Modifier.size(20.dp).clip(CircleShape).border(1.2.dp, colors.border, CircleShape))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = typography.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = titleColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = description,
            style = typography.caption.copy(fontSize = 11.sp, lineHeight = 16.sp),
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

// -------------------------------------------------------------------------------------------------
// Cloud sync (reserved)
// -------------------------------------------------------------------------------------------------

@Composable
private fun SyncCard(
    isSyncing: Boolean,
    highlighted: Boolean,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val shape = RoundedCornerShape(16.dp)
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) colors.primary else colors.border,
        label = "syncCardBorder",
    )
    val containerColor by animateColorAsState(
        targetValue = lerp(colors.surface, colors.primarySoft, if (highlighted) 0.42f else 0f),
        label = "syncCardContainer",
    )
    Surface(
        modifier = modifier.fillMaxWidth().testTag("sync_card"),
        shape = shape,
        color = containerColor,
        contentColor = colors.textPrimary,
        border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = if (highlighted) 2.dp else 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Cloud,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "云端同步",
                        style = typography.sectionTitle.copy(fontSize = 15.sp, lineHeight = 21.sp),
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "未配置 · 即将支持",
                        style = typography.caption,
                        color = colors.textTertiary,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.primarySoft)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "即将支持",
                        style = typography.caption.copy(
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.primary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "已预留 OkHttp + Retrofit 同步通道，\n接入后端后即可启用。",
                style = typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            MojiPrimaryButton(
                text = "检查同步服务",
                onClick = onSyncNow,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSyncing,
                loading = isSyncing,
                loadingText = "正在检查同步服务…",
                icon = AppIcons.Sync,
                testTag = "sync_button",
                height = 48.dp,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Lock,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "当前为本地模式，不会上传你的笔记",
                    style = typography.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Local storage
// -------------------------------------------------------------------------------------------------

@Composable
private fun StorageCard(noteCount: Int, modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth().testTag("storage_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            StorageRow(
                icon = AppIcons.Note,
                title = "本地 Markdown",
                description = "每篇笔记保存为一个独立的 .md 文件，正文保持原始 Markdown。",
                trailing = "$noteCount 个文件",
            )
            Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(colors.divider))
            StorageRow(
                icon = AppIcons.Storage,
                title = "存储位置",
                description = "应用内部存储 · filesDir/notes/",
                trailing = null,
            )
            Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(colors.divider))
            StorageRow(
                icon = AppIcons.Shield,
                title = "数据归属",
                description = "仅保存在此设备，不依赖云端后端，离线也能随时翻阅。",
                trailing = null,
            )
        }
    }
}

@Composable
private fun StorageRow(
    icon: ImageVector,
    title: String,
    description: String,
    trailing: String?,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = typography.label.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = trailing,
                        style = typography.caption.copy(fontSize = 11.sp, lineHeight = 16.sp),
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                style = typography.caption,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ProfileFooter(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MojiLogoMark(size = 20.dp)
            Spacer(Modifier.width(7.dp))
            Text(
                text = "墨记 · MOJI NOTES",
                style = typography.label.copy(fontWeight = FontWeight.Medium),
                color = colors.textTertiary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "本地优先 · 离线可用 · 版本 1.0",
            style = typography.caption,
            color = colors.textTertiary,
        )
    }
}
