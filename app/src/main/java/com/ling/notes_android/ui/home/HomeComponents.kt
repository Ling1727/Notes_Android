package com.ling.notes_android.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.ui.components.MojiDialogSurface
import com.ling.notes_android.ui.components.MojiIconButton
import com.ling.notes_android.ui.components.MojiLogoMark
import com.ling.notes_android.ui.components.MojiPrimaryButton
import com.ling.notes_android.ui.icons.AppIcons
import com.ling.notes_android.ui.theme.MojiTheme

/** The two destinations of the custom bottom navigation bar. */
enum class HomeTab(val label: String, val icon: ImageVector) {
    Notes("笔记", AppIcons.Note),
    Profile("我的", AppIcons.Person),
}

/**
 * Home top bar: brand lockup on the left, bordered overflow button on the right. Handles the
 * status-bar inset itself because the app draws edge-to-edge.
 */
@Composable
fun HomeTopBar(
    themeMode: ThemeMode,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .testTag("home_top_bar"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MojiLogoMark(size = 30.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "墨记",
                    style = typography.brand.copy(fontSize = 21.sp, lineHeight = 25.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "MOJI NOTES",
                    style = typography.caption.copy(
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.textTertiary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            Box {
                MojiIconButton(
                    icon = AppIcons.MoreVert,
                    contentDescription = "更多选项",
                    onClick = { onMenuExpandedChange(true) },
                    tint = colors.textPrimary,
                    containerColor = colors.surface,
                    borderColor = colors.border,
                    shape = RoundedCornerShape(12.dp),
                    size = 42.dp,
                    iconSize = 22.dp,
                    testTag = "more_menu",
                )
                HomeOverflowMenu(
                    expanded = menuExpanded,
                    themeMode = themeMode,
                    onDismiss = { onMenuExpandedChange(false) },
                    onToggleTheme = onToggleTheme,
                    onOpenSync = onOpenSync,
                    onOpenAbout = onOpenAbout,
                )
            }
        }
    }
}

/**
 * DSH-style overflow menu: surface background, 1dp border, 14dp corners, soft shadow, line icons.
 * "同步与备份" jumps to the Profile tab and spotlights the sync card.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HomeOverflowMenu(
    expanded: Boolean,
    themeMode: ThemeMode,
    onDismiss: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val isDark = themeMode == ThemeMode.DARK
    val itemColors = MenuDefaults.itemColors(
        textColor = colors.textPrimary,
        leadingIconColor = colors.textSecondary,
        trailingIconColor = colors.textSecondary,
        disabledTextColor = colors.textTertiary,
        disabledLeadingIconColor = colors.textTertiary,
        disabledTrailingIconColor = colors.textTertiary,
    )
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        // The menu is a Popup with its own semantics tree, so expose test tags as resource-ids
        // here too (App.kt enables this for the main window only).
        modifier = Modifier
            .width(214.dp)
            .testTag("home_overflow_menu")
            .semantics { testTagsAsResourceId = true },
        offset = DpOffset(x = 0.dp, y = 6.dp),
        shape = RoundedCornerShape(14.dp),
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, colors.border),
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = if (isDark) "切换为浅色" else "切换为深色",
                    style = typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                )
            },
            onClick = {
                onDismiss()
                onToggleTheme()
            },
            modifier = Modifier.height(48.dp).testTag("menu_toggle_theme"),
            leadingIcon = {
                Icon(
                    imageVector = if (isDark) AppIcons.Sun else AppIcons.Moon,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            },
            colors = itemColors,
            contentPadding = PaddingValues(horizontal = 14.dp),
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 2.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider),
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = "同步与备份",
                    style = typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                )
            },
            onClick = {
                onDismiss()
                onOpenSync()
            },
            modifier = Modifier.height(48.dp).testTag("menu_sync"),
            leadingIcon = {
                Icon(
                    imageVector = AppIcons.Cloud,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            },
            colors = itemColors,
            contentPadding = PaddingValues(horizontal = 14.dp),
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = "关于墨记",
                    style = typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                )
            },
            onClick = {
                onDismiss()
                onOpenAbout()
            },
            modifier = Modifier.height(48.dp).testTag("menu_about"),
            leadingIcon = {
                Icon(
                    imageVector = AppIcons.Info,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            },
            colors = itemColors,
            contentPadding = PaddingValues(horizontal = 14.dp),
        )
    }
}

/**
 * Custom bottom navigation bar (no Material NavigationBar, so no default purple): surface strip
 * with a 1dp top divider, two selectable pills, primary-soft highlight for the active tab and
 * navigation-bar inset handling.
 */
@Composable
fun MojiBottomBar(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .testTag("bottom_bar"),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HomeTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) colors.primary else colors.textSecondary,
                    label = "tabContentColor",
                )
                val containerColor by animateColorAsState(
                    targetValue = if (isSelected) colors.primarySoft else Color.Transparent,
                    label = "tabContainerColor",
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(containerColor)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        )
                        .testTag(if (tab == HomeTab.Notes) "tab_notes" else "tab_profile"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = tab.label,
                        style = typography.label.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Circular primary FAB (58dp) with a soft elevation shadow and a plus icon. Tagged
 * `fab_add_note` and labelled 「新建笔记」 for accessibility and automation.
 */
@Composable
fun MojiFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(58.dp)
            .testTag("fab_add_note")
            .semantics { contentDescription = "新建笔记" },
        shape = CircleShape,
        color = colors.primary,
        contentColor = colors.onPrimary,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = AppIcons.Add,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** "关于墨记" dialog: version, local Markdown storage notes and offline-first positioning. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    MojiDialogSurface(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("about_dialog"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "关于墨记",
                style = typography.sectionTitle.copy(fontSize = 18.sp, lineHeight = 24.sp),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceMuted)
                    .border(1.dp, colors.divider, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "版本 1.0",
                    style = typography.caption.copy(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MojiLogoMark(size = 42.dp)
            Spacer(Modifier.width(11.dp))
            Column {
                Text(
                    text = "墨记",
                    style = typography.brand.copy(fontSize = 20.sp, lineHeight = 26.sp),
                    color = colors.textPrimary,
                )
                Text(
                    text = "MOJI NOTES",
                    style = typography.caption.copy(
                        fontSize = 9.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 1.8.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.textTertiary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "一款本地优先的 Markdown 笔记应用。把想法安静地写下来，离线也能随时翻阅。",
            style = typography.bodySmall,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(16.dp))
        AboutFeatureRow(
            icon = AppIcons.Note,
            title = "本地 Markdown 存储",
            description = "每篇笔记保存为一个 .md 文件，位于应用内部存储的 notes/ 目录。",
        )
        Spacer(Modifier.height(12.dp))
        AboutFeatureRow(
            icon = AppIcons.Shield,
            title = "离线优先",
            description = "无需网络即可记录与阅读，数据仅保存在此设备。",
        )
        Spacer(Modifier.height(12.dp))
        AboutFeatureRow(
            icon = AppIcons.Cloud,
            title = "云端同步即将支持",
            description = "已预留 OkHttp + Retrofit 同步通道，接入后端后即可启用。",
        )
        Spacer(Modifier.height(20.dp))
        MojiPrimaryButton(
            text = "知道了",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            testTag = "about_close_button",
            height = 46.dp,
        )
    }
}

@Composable
private fun AboutFeatureRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.label.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = typography.caption,
                color = colors.textSecondary,
            )
        }
    }
}
