package com.ling.notes_android.ui.markdown

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ling.notes_android.markdown.MarkdownBlock
import com.ling.notes_android.markdown.MarkdownInline
import com.ling.notes_android.markdown.MarkdownParser
import com.ling.notes_android.markdown.MarkdownTaskState
import com.ling.notes_android.markdown.MarkdownUrls
import com.ling.notes_android.ui.theme.MojiColors
import com.ling.notes_android.ui.theme.MojiTheme
import com.ling.notes_android.ui.theme.MojiTypography

/**
 * Renders Markdown text with the 墨记 (DSH-style) visual language.
 *
 * - Reads every color / text style from [MojiTheme], so light and dark themes adapt instantly.
 * - Does not add its own outer scroll container: callers place it inside a scrollable layout.
 * - Links are only opened for safe http/https/mailto URLs; anything else stays non-clickable.
 * - Images never hit the network; they are rendered as a bordered "图片 · alt" placeholder.
 * - Empty / whitespace-only input shows a soft placeholder.
 */
@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }
    val uriHandler = LocalUriHandler.current
    val openLink: (String) -> Unit = remember(uriHandler) {
        { rawUrl ->
            val safeUrl = MarkdownUrls.sanitize(rawUrl)
            if (safeUrl != null) {
                try {
                    uriHandler.openUri(safeUrl)
                } catch (_: Exception) {
                    // No activity can handle the URI (or the handler is unavailable): ignore quietly.
                }
            }
        }
    }

    if (blocks.isEmpty()) {
        Text(
            text = "这里还没有内容",
            style = typography.body,
            color = colors.textTertiary,
            modifier = modifier.padding(vertical = 6.dp),
        )
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        blocks.forEachIndexed { index, block ->
            MarkdownBlockView(
                block = block,
                colors = colors,
                typography = typography,
                baseTextColor = colors.textPrimary,
                openLink = openLink,
                depth = 0,
                isFirst = index == 0,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Block renderers
// ---------------------------------------------------------------------------------------------

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    colors: MojiColors,
    typography: MojiTypography,
    baseTextColor: Color,
    openLink: (String) -> Unit,
    depth: Int,
    isFirst: Boolean,
    modifier: Modifier = Modifier,
) {
    when (block) {
        is MarkdownBlock.Heading -> MarkdownHeadingView(
            block = block,
            colors = colors,
            typography = typography,
            baseTextColor = baseTextColor,
            openLink = openLink,
            isFirst = isFirst,
            modifier = modifier,
        )

        is MarkdownBlock.Paragraph -> InlineMarkdown(
            inlines = block.inlines,
            style = typography.body,
            color = baseTextColor,
            colors = colors,
            typography = typography,
            openLink = openLink,
            modifier = modifier,
        )

        is MarkdownBlock.ListBlock -> MarkdownListView(
            block = block,
            colors = colors,
            typography = typography,
            baseTextColor = baseTextColor,
            openLink = openLink,
            depth = depth,
            modifier = modifier,
        )

        is MarkdownBlock.BlockQuote -> MarkdownQuoteView(
            block = block,
            colors = colors,
            typography = typography,
            baseTextColor = baseTextColor,
            openLink = openLink,
            depth = depth,
            modifier = modifier,
        )

        is MarkdownBlock.CodeBlock -> MarkdownCodeBlockView(
            block = block,
            colors = colors,
            typography = typography,
            modifier = modifier,
        )

        is MarkdownBlock.ThematicBreak -> HorizontalDivider(
            modifier = modifier.padding(vertical = 4.dp),
            thickness = 1.dp,
            color = colors.divider,
        )
    }
}

private fun headingStyle(level: Int, typography: MojiTypography): TextStyle = when (level.coerceIn(1, 6)) {
    1 -> typography.body.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    )
    2 -> typography.body.copy(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.1).sp,
    )
    3 -> typography.body.copy(
        fontSize = 17.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
    )
    4 -> typography.body.copy(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold,
    )
    5 -> typography.bodySmall.copy(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    )
    else -> typography.caption.copy(
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun MarkdownHeadingView(
    block: MarkdownBlock.Heading,
    colors: MojiColors,
    typography: MojiTypography,
    baseTextColor: Color,
    openLink: (String) -> Unit,
    isFirst: Boolean,
    modifier: Modifier = Modifier,
) {
    val level = block.level.coerceIn(1, 6)
    val style = headingStyle(level, typography)
    val color = if (level >= 5) colors.textSecondary else baseTextColor
    Column(modifier = modifier.padding(top = if (isFirst) 0.dp else 4.dp)) {
        InlineMarkdown(
            inlines = block.inlines,
            style = style,
            color = color,
            colors = colors,
            typography = typography,
            openLink = openLink,
        )
        if (level <= 2) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(thickness = 1.dp, color = colors.divider)
        }
    }
}

@Composable
private fun MarkdownListView(
    block: MarkdownBlock.ListBlock,
    colors: MojiColors,
    typography: MojiTypography,
    baseTextColor: Color,
    openLink: (String) -> Unit,
    depth: Int,
    modifier: Modifier = Modifier,
) {
    val startNumber = block.startNumber.coerceAtLeast(1)
    val maxNumber = startNumber + (block.items.size - 1).coerceAtLeast(0)
    val orderedMarkerWidth: Dp = (16 + 8 * maxNumber.toString().length.coerceAtLeast(1)).dp
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        block.items.forEachIndexed { index, item ->
            MarkdownListItemView(
                item = item,
                ordered = block.ordered,
                number = startNumber + index,
                orderedMarkerWidth = orderedMarkerWidth,
                colors = colors,
                typography = typography,
                baseTextColor = baseTextColor,
                openLink = openLink,
                depth = depth,
            )
        }
    }
}

@Composable
private fun MarkdownListItemView(
    item: com.ling.notes_android.markdown.MarkdownListItem,
    ordered: Boolean,
    number: Int,
    orderedMarkerWidth: Dp,
    colors: MojiColors,
    typography: MojiTypography,
    baseTextColor: Color,
    openLink: (String) -> Unit,
    depth: Int,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        if (item.taskState != null) {
            Box(
                modifier = Modifier.width(24.dp).padding(top = 3.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                TaskCheckbox(checked = item.taskState == MarkdownTaskState.DONE, colors = colors)
            }
            Spacer(Modifier.width(6.dp))
        } else if (ordered) {
            Text(
                text = number.toString() + ".",
                style = typography.body.copy(fontWeight = FontWeight.Medium),
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.End,
                modifier = Modifier.width(orderedMarkerWidth + 8.dp),
            )
            Spacer(Modifier.width(4.dp))
        } else {
            val bullet = if (depth % 2 == 0) "•" else "◦"
            Text(
                text = bullet,
                style = typography.body.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
                color = if (depth == 0) colors.textSecondary else colors.textTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(20.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item.blocks.forEachIndexed { childIndex, child ->
                val childDepth = if (child is MarkdownBlock.ListBlock || child is MarkdownBlock.BlockQuote) depth + 1 else depth
                MarkdownBlockView(
                    block = child,
                    colors = colors,
                    typography = typography,
                    baseTextColor = baseTextColor,
                    openLink = openLink,
                    depth = childDepth,
                    isFirst = childIndex == 0,
                )
            }
        }
    }
}

@Composable
private fun TaskCheckbox(
    checked: Boolean,
    colors: MojiColors,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(shape)
            .background(if (checked) colors.primary else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (checked) colors.primary else colors.textTertiary.copy(alpha = 0.75f),
                shape = shape,
            )
            .semantics { contentDescription = if (checked) "已完成" else "未完成" },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun MarkdownQuoteView(
    block: MarkdownBlock.BlockQuote,
    colors: MojiColors,
    typography: MojiTypography,
    baseTextColor: Color,
    openLink: (String) -> Unit,
    depth: Int,
    modifier: Modifier = Modifier,
) {
    val quoteTextColor = if (baseTextColor == colors.textPrimary) colors.textSecondary else baseTextColor
    val barColor = colors.primary.copy(alpha = if (colors.isDark) 0.9f else 0.8f)
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.primarySoft)
            .drawBehind {
                drawRect(color = barColor, topLeft = Offset.Zero, size = Size(3.dp.toPx(), size.height))
            }
            .padding(start = 15.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        block.blocks.forEachIndexed { index, child ->
            val childDepth = if (child is MarkdownBlock.ListBlock || child is MarkdownBlock.BlockQuote) depth + 1 else depth
            MarkdownBlockView(
                block = child,
                colors = colors,
                typography = typography,
                baseTextColor = quoteTextColor,
                openLink = openLink,
                depth = childDepth,
                isFirst = index == 0,
            )
        }
    }
}

@Composable
private fun MarkdownCodeBlockView(
    block: MarkdownBlock.CodeBlock,
    colors: MojiColors,
    typography: MojiTypography,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val scrollState = rememberScrollState()
    val language = block.language?.trim()?.takeIf { it.isNotEmpty() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.codeBackground)
            .border(1.dp, colors.border, shape),
    ) {
        if (language != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(colors.textTertiary.copy(alpha = 0.7f)),
                )
                Text(
                    text = language,
                    style = typography.caption.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.4.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = if (language != null) 8.dp else 12.dp,
                    bottom = 12.dp,
                ),
        ) {
            Text(
                text = block.code.ifEmpty { " " },
                style = typography.mono.copy(
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                ),
                softWrap = false,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Inline rendering
// ---------------------------------------------------------------------------------------------

private sealed interface InlineGroup {
    data class TextGroup(val inlines: List<MarkdownInline>) : InlineGroup
    data class ImageGroup(val image: MarkdownInline.Image) : InlineGroup
}

private fun groupInlines(inlines: List<MarkdownInline>): List<InlineGroup> {
    val groups = mutableListOf<InlineGroup>()
    val buffer = mutableListOf<MarkdownInline>()
    fun flush() {
        if (buffer.isNotEmpty()) {
            groups += InlineGroup.TextGroup(buffer.toList())
            buffer.clear()
        }
    }
    for (inline in inlines) {
        if (inline is MarkdownInline.Image) {
            flush()
            groups += InlineGroup.ImageGroup(inline)
        } else {
            buffer += inline
        }
    }
    flush()
    return groups
}

/**
 * Renders inline nodes. Pure text (the common case) becomes a single [Text] with an
 * [AnnotatedString]; paragraphs that embed top-level images flow text and bordered image
 * placeholders together with [FlowRow].
 */
@Composable
private fun InlineMarkdown(
    inlines: List<MarkdownInline>,
    style: TextStyle,
    color: Color,
    colors: MojiColors,
    typography: MojiTypography,
    openLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember(inlines) { groupInlines(inlines) }
    if (groups.isEmpty()) return
    if (groups.size == 1 && groups[0] is InlineGroup.TextGroup) {
        val annotated = buildInlineAnnotatedString(
            inlines = (groups[0] as InlineGroup.TextGroup).inlines,
            colors = colors,
            typography = typography,
            openLink = openLink,
        )
        Text(
            text = annotated,
            style = style.copy(color = color),
            modifier = modifier,
        )
    } else {
        InlineFlowRow(
            groups = groups,
            style = style,
            color = color,
            colors = colors,
            typography = typography,
            openLink = openLink,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineFlowRow(
    groups: List<InlineGroup>,
    style: TextStyle,
    color: Color,
    colors: MojiColors,
    typography: MojiTypography,
    openLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (group in groups) {
            when (group) {
                is InlineGroup.TextGroup -> {
                    val annotated = buildInlineAnnotatedString(group.inlines, colors, typography, openLink)
                    if (annotated.isNotEmpty()) {
                        Text(text = annotated, style = style.copy(color = color))
                    }
                }

                is InlineGroup.ImageGroup -> MarkdownImagePlaceholder(group.image, colors, typography)
            }
        }
    }
}

@Composable
private fun MarkdownImagePlaceholder(
    image: MarkdownInline.Image,
    colors: MojiColors,
    typography: MojiTypography,
    modifier: Modifier = Modifier,
) {
    val alt = image.alt.trim().ifBlank { "未命名图片" }
    Row(
        modifier = modifier
            .widthIn(max = 280.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceMuted)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .semantics { contentDescription = "图片占位：$alt" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MarkdownImageGlyph(color = colors.textTertiary, modifier = Modifier.size(18.dp))
        Text(
            text = "图片 · $alt",
            style = typography.caption.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 228.dp),
        )
    }
}

/** Tiny self-drawn picture glyph (material-icons-core has no image icon). */
@Composable
private fun MarkdownImageGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.4.dp.toPx()
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
            size = Size(w - strokeWidth, h - strokeWidth),
            cornerRadius = CornerRadius(2.6.dp.toPx(), 2.6.dp.toPx()),
            style = Stroke(width = strokeWidth),
        )
        drawCircle(color = color, radius = w * 0.075f, center = Offset(w * 0.68f, h * 0.33f))
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.78f)
            lineTo(w * 0.40f, h * 0.50f)
            lineTo(w * 0.56f, h * 0.67f)
            lineTo(w * 0.66f, h * 0.57f)
            lineTo(w * 0.86f, h * 0.78f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun buildInlineAnnotatedString(
    inlines: List<MarkdownInline>,
    colors: MojiColors,
    typography: MojiTypography,
    openLink: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    appendInlineNodes(inlines, colors, typography, openLink, insideLink = false)
}

private fun AnnotatedString.Builder.appendInlineNodes(
    inlines: List<MarkdownInline>,
    colors: MojiColors,
    typography: MojiTypography,
    openLink: (String) -> Unit,
    insideLink: Boolean,
) {
    for (inline in inlines) {
        when (inline) {
            is MarkdownInline.Text -> append(inline.text)
            MarkdownInline.SoftBreak -> append(' ')
            MarkdownInline.HardBreak -> append('\n')

            is MarkdownInline.Code -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = typography.mono.fontSize,
                    background = colors.codeBackground,
                    color = colors.textPrimary,
                ),
            ) {
                append(inline.text)
            }

            is MarkdownInline.Strong -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendInlineNodes(inline.children, colors, typography, openLink, insideLink)
            }

            is MarkdownInline.Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                appendInlineNodes(inline.children, colors, typography, openLink, insideLink)
            }

            is MarkdownInline.Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                appendInlineNodes(inline.children, colors, typography, openLink, insideLink)
            }

            is MarkdownInline.Image -> {
                // Images nested inside emphasis/link labels cannot become chips; degrade to a label.
                val label = "图片 · " + inline.alt.trim().ifBlank { "未命名图片" }
                withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Medium)) { append(label) }
            }

            is MarkdownInline.Link -> {
                val safeUrl = MarkdownUrls.sanitize(inline.url)
                when {
                    safeUrl == null -> {
                        // Unsafe / unsupported scheme: keep the label, drop the clickable link.
                        appendInlineNodes(inline.children, colors, typography, openLink, insideLink = true)
                    }

                    insideLink -> {
                        // Nested link inside a link label: style it but let the outer link handle clicks.
                        val linkStyle = SpanStyle(
                            color = colors.primary,
                            textDecoration = TextDecoration.Underline,
                        )
                        withStyle(linkStyle) {
                            appendInlineNodes(inline.children, colors, typography, openLink, insideLink = true)
                        }
                    }

                    else -> {
                        val link = LinkAnnotation.Url(
                            url = safeUrl,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = colors.primary,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                            linkInteractionListener = LinkInteractionListener { openLink(safeUrl) },
                        )
                        withLink(link) {
                            appendInlineNodes(inline.children, colors, typography, openLink, insideLink = true)
                        }
                    }
                }
            }
        }
    }
}
