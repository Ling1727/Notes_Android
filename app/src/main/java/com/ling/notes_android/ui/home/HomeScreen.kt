package com.ling.notes_android.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.ui.components.MojiConfirmDialog
import com.ling.notes_android.ui.components.MojiSnackbarHost
import com.ling.notes_android.ui.icons.AppIcons
import com.ling.notes_android.ui.theme.MojiTheme
import kotlinx.coroutines.delay

/**
 * Home shell: top bar with brand + overflow menu, Notes / Profile tabs in a custom bottom bar,
 * FAB for new notes, and a single Scaffold-owned snackbar for sync notices.
 *
 * Local UI state (selected tab, overflow menu, About dialog, logout confirmation and the sync
 * card spotlight) lives here and survives configuration changes via [rememberSaveable]. All
 * business state and side effects are delegated to the callbacks supplied by the caller.
 */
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
) {
    val colors = MojiTheme.colors

    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Notes) }
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var syncHighlighted by rememberSaveable { mutableStateOf(false) }
    var syncFocusTick by rememberSaveable { mutableStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    // ---- Sync notice -> snackbar --------------------------------------------------------------
    // IMPORTANT: consume the notice only AFTER showSnackbar returns. onSyncNoticeShown() clears
    // syncNotice, which is this effect's key; calling it first would restart the effect and cancel
    // the still-suspended showSnackbar, so the snackbar would never appear. A newer notice
    // replaces this effect's key and cancels the old snackbar cleanly; the new effect then shows
    // the newer notice and consumes it when done.
    LaunchedEffect(syncNotice) {
        val notice = syncNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = notice,
            withDismissAction = false,
            duration = SnackbarDuration.Short,
        )
        onSyncNoticeShown()
    }

    // Spotlight the sync card for a couple of seconds after "同步与备份" was chosen in the menu.
    LaunchedEffect(syncFocusTick) {
        if (syncFocusTick > 0) {
            syncHighlighted = true
            delay(2_600)
            syncHighlighted = false
        }
    }

    // Hardware back on the Profile tab returns to Notes instead of leaving the app.
    BackHandler(enabled = selectedTab == HomeTab.Profile && !menuExpanded) {
        selectedTab = HomeTab.Notes
    }

    fun openSyncFromMenu() {
        // Jump to Profile and spotlight the reserved cloud-sync card.
        selectedTab = HomeTab.Profile
        syncHighlighted = true
        syncFocusTick += 1
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("home_screen"),
        containerColor = colors.background,
        contentColor = colors.textPrimary,
        // Bars below handle system insets themselves (edge-to-edge), so the Scaffold content
        // padding is just the measured top/bottom bar heights.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            HomeTopBar(
                themeMode = themeMode,
                menuExpanded = menuExpanded,
                onMenuExpandedChange = { menuExpanded = it },
                onToggleTheme = onToggleTheme,
                onOpenSync = { openSyncFromMenu() },
                onOpenAbout = { showAbout = true },
            )
        },
        bottomBar = {
            MojiBottomBar(
                selected = selectedTab,
                onSelect = { tab ->
                    menuExpanded = false
                    selectedTab = tab
                },
            )
        },
        floatingActionButton = {
            if (selectedTab == HomeTab.Notes) {
                MojiFab(
                    onClick = onAddNote,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        },
        snackbarHost = {
            MojiSnackbarHost(hostState = snackbarHostState)
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                HomeTab.Notes -> NotesTab(
                    notes = notes,
                    isLoading = isLoading,
                    onOpenNote = onOpenNote,
                    onAddNote = onAddNote,
                )

                HomeTab.Profile -> ProfileTab(
                    username = username,
                    notes = notes,
                    themeMode = themeMode,
                    isSyncing = isSyncing,
                    syncHighlighted = syncHighlighted,
                    syncFocusTick = syncFocusTick,
                    onSetThemeMode = onSetThemeMode,
                    onSyncNow = onSyncNow,
                    onRequestLogout = { showLogoutConfirm = true },
                )
            }
        }
    }

    // ---- Dialogs ------------------------------------------------------------------------------
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    if (showLogoutConfirm) {
        MojiConfirmDialog(
            title = "退出登录？",
            message = "退出后需要重新输入账号和密码。你的笔记仍会保留在本机，不会丢失。",
            // Different from the page's "退出登录" button so the two text nodes never collide.
            confirmText = "确认退出",
            dismissText = "取消",
            onConfirm = {
                showLogoutConfirm = false
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false },
            icon = AppIcons.Logout,
            destructive = true,
            confirmTestTag = "logout_confirm_button",
            dismissTestTag = "logout_cancel_button",
        )
    }
}
