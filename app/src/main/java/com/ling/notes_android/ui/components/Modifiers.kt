package com.ling.notes_android.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/** Applies [testTag] only when a non-blank tag is supplied, keeping call sites tidy. */
internal fun Modifier.testTagIf(tag: String?): Modifier =
    if (tag.isNullOrBlank()) this else this.testTag(tag)
