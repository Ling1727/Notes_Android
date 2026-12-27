package com.ling.notes_android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ling.notes_android.ui.theme.MojiTheme

/**
 * Shared DSH-style dialog shell: 20dp corners, 1dp hairline border, 22dp inner padding and no
 * Material tonal tint. Used by the logout confirmation and the About dialog.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MojiDialogSurface(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MojiTheme.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            // Dialogs live in their own window (and semantics tree), so App.kt's root-level
            // testTagsAsResourceId does not reach them. Enable it here so UiAutomator/Appium can
            // address dialog test tags as resource-ids (about_close_button, logout_confirm_button).
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .semantics { testTagsAsResourceId = true },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = modifier.widthIn(max = 360.dp).fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                contentColor = colors.textPrimary,
                border = BorderStroke(1.dp, colors.border),
                tonalElevation = 0.dp,
                shadowElevation = 14.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * Confirmation dialog with a cancel and a confirm action. [destructive] switches the confirm
 * button and icon to the danger tone (used for logout).
 */
@Composable
fun MojiConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    confirmTestTag: String? = null,
    dismissTestTag: String? = null,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    MojiDialogSurface(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag("moji_confirm_dialog"),
    ) {
        if (icon != null) {
            val iconTint = if (destructive) colors.danger else colors.primary
            val iconBg = if (destructive) colors.danger.copy(alpha = 0.10f) else colors.primarySoft
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
        }
        Text(
            text = title,
            style = typography.sectionTitle.copy(fontSize = 18.sp, lineHeight = 24.sp),
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = typography.bodySmall,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogActionButton(
                text = dismissText,
                onClick = onDismiss,
                primary = false,
                destructive = false,
                modifier = Modifier.weight(1f),
                testTag = dismissTestTag,
            )
            DialogActionButton(
                text = confirmText,
                onClick = onConfirm,
                primary = true,
                destructive = destructive,
                modifier = Modifier.weight(1f),
                testTag = confirmTestTag,
            )
        }
    }
}

@Composable
internal fun DialogActionButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    destructive: Boolean,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val colors = MojiTheme.colors
    val container: Color
    val content: Color
    if (primary) {
        if (destructive) {
            container = colors.danger
            content = if (colors.isDark) Color(0xFF2B0B0D) else Color.White
        } else {
            container = colors.primary
            content = colors.onPrimary
        }
    } else {
        container = colors.surfaceMuted
        content = colors.textPrimary
    }
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp).testTagIf(testTag),
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = content,
        border = if (primary) null else BorderStroke(1.dp, colors.border),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MojiTheme.typography.button.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = content,
                maxLines = 1,
            )
        }
    }
}
