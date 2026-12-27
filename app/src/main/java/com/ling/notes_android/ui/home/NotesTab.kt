package com.ling.notes_android.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.util.excerpt
import com.ling.notes_android.domain.util.formatRelativeTime
import com.ling.notes_android.domain.util.wordCount
import com.ling.notes_android.ui.components.MojiPrimaryButton
import com.ling.notes_android.ui.icons.AppIcons
import com.ling.notes_android.ui.theme.MojiTheme

/**
 * Notes tab: overview header, note cards (or skeleton / empty state), and a local-save footer.
 * The list is purely presentational; tapping a card reports the note id through [onOpenNote].
 */
@Composable
fun NotesTab(
    notes: List<Note>,
    isLoading: Boolean,
    onOpenNote: (String) -> Unit,
    onAddNote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        isLoading -> NotesLoadingState(modifier = modifier)
        notes.isEmpty() -> NotesEmptyState(onAddNote = onAddNote, modifier = modifier)
        else -> NotesList(notes = notes, onOpenNote = onOpenNote, modifier = modifier)
    }
}

@Composable
private fun NotesList(
    notes: List<Note>,
    onOpenNote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("notes_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "overview") {
            NotesOverview(count = notes.size)
        }
        items(items = notes, key = { note -> note.id }) { note ->
            NoteCard(
                note = note,
                onClick = { onOpenNote(note.id) },
                modifier = Modifier.animateItem(),
            )
        }
        item(key = "list_footer") {
            NotesListFooter(count = notes.size)
        }
    }
}

@Composable
private fun NotesOverview(count: Int, modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "全部笔记",
                style = typography.sectionTitle,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "把灵感安静地留在这里",
                style = typography.caption,
                color = colors.textTertiary,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceMuted)
                .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("notes_count"),
        ) {
            Text(
                text = "$count 篇",
                style = typography.label.copy(fontWeight = FontWeight.Medium),
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Note card: white surface, 1dp border, 16dp corners, two-line title, up to three lines of plain
 * text excerpt and a meta row (relative time · character count · Markdown tag).
 */
@Composable
private fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val excerptText = remember(note.title, note.content) { note.excerpt() }
    val count = remember(note.title, note.content) { note.wordCount() }
    val relativeTime = remember(note.updatedAt) { formatRelativeTime(note.updatedAt) }
    val hasExcerpt = excerptText.isNotBlank()

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().testTag("note_card_${note.id}"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = note.displayTitle,
                    style = typography.cardTitle,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = AppIcons.Note,
                    contentDescription = null,
                    tint = colors.textTertiary.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 3.dp).size(16.dp),
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = if (hasExcerpt) excerptText else "还没有正文，点开继续写…",
                style = typography.bodySmall,
                color = if (hasExcerpt) colors.textSecondary else colors.textTertiary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(13.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
            Spacer(Modifier.height(11.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Keep the time + word count grouped on the left and the Markdown tag pinned to
                // the right edge. (Two sibling weight(1f) children would split the leftover width
                // equally and leave the tag floating in the middle of the card.)
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = relativeTime,
                        style = typography.caption,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = " · ",
                        style = typography.caption,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = "$count 字",
                        style = typography.caption,
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                MarkdownTag()
            }
        }
    }
}

@Composable
private fun MarkdownTag(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(colors.primarySoft)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = "Markdown",
            style = MojiTheme.typography.caption.copy(
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            color = colors.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun NotesListFooter(count: Int, modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.Shield,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "共 $count 篇 · 已以 Markdown 保存在本机",
            style = typography.caption,
            color = colors.textTertiary,
            textAlign = TextAlign.Center,
        )
    }
}

// -------------------------------------------------------------------------------------------------
// Empty state
// -------------------------------------------------------------------------------------------------

@Composable
private fun NotesEmptyState(
    onAddNote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("notes_empty"),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        item(key = "overview") {
            NotesOverview(count = 0)
        }
        item(key = "empty_state") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillParentMaxHeight(0.80f)
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                EmptyNotesIllustration()
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "还没有笔记",
                    style = typography.screenTitle.copy(fontSize = 20.sp, lineHeight = 28.sp),
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "写下第一条 Markdown 笔记",
                    style = typography.bodySmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "把此刻的想法留在这里，离线也能随时翻阅。",
                    style = typography.caption,
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))
                Box(modifier = Modifier.width(176.dp)) {
                    MojiPrimaryButton(
                        text = "新建笔记",
                        onClick = onAddNote,
                        modifier = Modifier.fillMaxWidth(),
                        icon = AppIcons.Add,
                        testTag = "empty_add_note",
                        height = 48.dp,
                    )
                }
            }
        }
    }
}

/**
 * Hand-built empty-state illustration: three layered note sheets with a pen badge. Uses only
 * theme tokens so it adapts to light and dark mode without any bitmap assets.
 */
@Composable
private fun EmptyNotesIllustration(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    Box(
        modifier = modifier.size(width = 196.dp, height = 168.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Soft primary halo.
        Box(
            modifier = Modifier
                .size(142.dp)
                .clip(CircleShape)
                .background(colors.primarySoft.copy(alpha = 0.8f)),
        )
        // Tilted sheets behind the main page.
        Surface(
            modifier = Modifier
                .size(width = 104.dp, height = 126.dp)
                .offset(x = (-24).dp, y = 6.dp)
                .rotate(-9f),
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceMuted,
            border = BorderStroke(1.dp, colors.border),
        ) {}
        Surface(
            modifier = Modifier
                .size(width = 104.dp, height = 126.dp)
                .offset(x = 24.dp, y = 6.dp)
                .rotate(9f),
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
        ) {}
        // Main page with placeholder text lines.
        Surface(
            modifier = Modifier
                .size(width = 110.dp, height = 134.dp)
                .offset(y = (-4).dp),
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            shadowElevation = 3.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.primary),
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.textPrimary.copy(alpha = 0.72f)),
                    )
                }
                Spacer(Modifier.height(13.dp))
                SkeletonLine(widthFraction = 1f, color = colors.border)
                Spacer(Modifier.height(7.dp))
                SkeletonLine(widthFraction = 0.86f, color = colors.border)
                Spacer(Modifier.height(7.dp))
                SkeletonLine(widthFraction = 0.6f, color = colors.border)
                Spacer(Modifier.height(13.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(1.2.dp, colors.primary.copy(alpha = 0.75f), RoundedCornerShape(3.dp)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.primary.copy(alpha = 0.38f)),
                    )
                }
            }
        }
        // Pen badge.
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-6).dp, y = (-4).dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.primary)
                .border(3.dp, colors.background, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Pen,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SkeletonLine(widthFraction: Float, color: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color),
    )
}

// -------------------------------------------------------------------------------------------------
// Loading skeleton
// -------------------------------------------------------------------------------------------------

@Composable
private fun NotesLoadingState(modifier: Modifier = Modifier) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val transition = rememberInfiniteTransition(label = "notesSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "notesSkeletonPulse",
    )
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("notes_loading")
            .semantics { contentDescription = "正在加载笔记" },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        item(key = "skeleton_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .width(86.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .alpha(pulse)
                            .background(colors.surfaceMuted),
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .height(11.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .alpha(pulse)
                            .background(colors.surfaceMuted),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .alpha(pulse)
                        .background(colors.surfaceMuted),
                )
            }
        }
        items(count = 3, key = { index -> "skeleton_card_$index" }) { index ->
            SkeletonNoteCard(alpha = pulse, lineCount = if (index == 1) 2 else 3)
        }
        item(key = "skeleton_hint") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    color = colors.primary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在整理你的笔记…",
                    style = typography.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun SkeletonNoteCard(
    alpha: Float,
    modifier: Modifier = Modifier,
    lineCount: Int = 3,
) {
    val colors = MojiTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(17.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .alpha(alpha)
                    .background(colors.surfaceMuted),
            )
            Spacer(Modifier.height(13.dp))
            repeat(lineCount) { index ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (index == lineCount - 1) 0.62f else 1f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .alpha(alpha)
                        .background(colors.surfaceMuted),
                )
                if (index < lineCount - 1) Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
            Spacer(Modifier.height(11.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(76.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .alpha(alpha)
                        .background(colors.surfaceMuted),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .width(58.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .alpha(alpha)
                        .background(colors.surfaceMuted),
                )
            }
        }
    }
}
