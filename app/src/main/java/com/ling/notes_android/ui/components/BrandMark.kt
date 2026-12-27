package com.ling.notes_android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ling.notes_android.ui.theme.MojiTheme

/**
 * The Moji brand mark: a primary-colored rounded square carrying the 「墨」 glyph.
 *
 * Drawn with plain Compose primitives so it stays crisp at any size and follows the current
 * theme (primary / onPrimary tokens). The glyph is sized in dp-space so it never overflows the
 * square at large system font scales.
 */
@Composable
fun MojiLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    containerColor: Color = MojiTheme.colors.primary,
    contentColor: Color = MojiTheme.colors.onPrimary,
    glyph: String = "墨",
) {
    val glyphSize = with(LocalDensity.current) { (size * 0.46f).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.29f))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = glyphSize,
                lineHeight = glyphSize,
                letterSpacing = 0.sp,
            ),
        )
    }
}

/**
 * Horizontal brand lockup: mark + 「墨记」 wordmark + optional MOJI NOTES subtitle.
 */
@Composable
fun MojiBrandLockup(
    modifier: Modifier = Modifier,
    markSize: Dp = 44.dp,
    subtitle: String = "MOJI NOTES",
    showSubtitle: Boolean = true,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        MojiLogoMark(size = markSize)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "墨记",
                style = typography.brand,
                color = colors.textPrimary,
                maxLines = 1,
            )
            if (showSubtitle) {
                Text(
                    text = subtitle,
                    style = typography.caption.copy(
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.textTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}
