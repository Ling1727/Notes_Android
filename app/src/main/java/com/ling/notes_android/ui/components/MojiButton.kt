package com.ling.notes_android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ling.notes_android.ui.theme.MojiTheme

/**
 * Filled primary action button (52dp tall, 12dp corners).
 *
 * While [loading] is true the button is disabled, keeps its primary fill, and swaps the label
 * for a spinner + [loadingText] so async actions never look unresponsive.
 */
@Composable
fun MojiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    icon: ImageVector? = null,
    testTag: String? = null,
    height: Dp = 52.dp,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val interactive = enabled && !loading
    val container = when {
        loading -> colors.primary.copy(alpha = 0.80f)
        !enabled -> colors.primary.copy(alpha = 0.42f)
        else -> colors.primary
    }
    val content = if (!enabled && !loading) colors.onPrimary.copy(alpha = 0.85f) else colors.onPrimary
    Surface(
        onClick = onClick,
        enabled = interactive,
        modifier = modifier
            .height(height)
            .testTagIf(testTag)
            .semantics { if (loading) stateDescription = "正在处理" },
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = content,
        shadowElevation = if (interactive) 1.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = content,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(9.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = if (loading) (loadingText ?: text) else text,
                style = typography.button,
                color = content,
                maxLines = 1,
            )
        }
    }
}

/**
 * Outlined secondary action button with an optional leading icon. Used for the logout entry and
 * other low-emphasis actions; colors are injectable so it can render in the danger tone.
 */
@Composable
fun MojiOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    icon: ImageVector? = null,
    contentColor: Color = MojiTheme.colors.textPrimary,
    containerColor: Color = MojiTheme.colors.surface,
    borderColor: Color = MojiTheme.colors.border,
    testTag: String? = null,
    height: Dp = 50.dp,
) {
    val typography = MojiTheme.typography
    val interactive = enabled && !loading
    val effectiveContent = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
    val effectiveBorder = if (enabled) borderColor else borderColor.copy(alpha = 0.5f)
    Surface(
        onClick = onClick,
        enabled = interactive,
        modifier = modifier
            .height(height)
            .testTagIf(testTag)
            .semantics { if (loading) stateDescription = "正在处理" },
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = effectiveContent,
        border = BorderStroke(1.dp, effectiveBorder),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(17.dp),
                    color = effectiveContent,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(9.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = effectiveContent,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = if (loading) (loadingText ?: text) else text,
                style = typography.button.copy(fontWeight = FontWeight.SemiBold),
                color = effectiveContent,
                maxLines = 1,
            )
        }
    }
}

/** Compact text-only action (for example the demo-account 「填入」 shortcut). */
@Composable
fun MojiTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MojiTheme.colors.primary,
    testTag: String? = null,
    contentDescription: String? = null,
) {
    val effective = if (enabled) color else color.copy(alpha = 0.42f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 36.dp)
            .testTagIf(testTag)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        contentColor = effective,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MojiTheme.typography.label.copy(fontWeight = FontWeight.SemiBold),
                color = effective,
                maxLines = 1,
            )
        }
    }
}

/**
 * Square-ish icon button with a 42dp visual footprint. Used for the overflow menu trigger and the
 * password visibility toggle; set [containerColor] to Color.Transparent and [borderColor] to null
 * for a ghost variant.
 */
@Composable
fun MojiIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MojiTheme.colors.textSecondary,
    containerColor: Color = MojiTheme.colors.surface,
    borderColor: Color? = MojiTheme.colors.border,
    shape: Shape = RoundedCornerShape(12.dp),
    size: Dp = 42.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size).testTagIf(testTag),
        shape = shape,
        color = containerColor,
        contentColor = tint,
        border = borderColor?.let { BorderStroke(1.dp, it) },
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
