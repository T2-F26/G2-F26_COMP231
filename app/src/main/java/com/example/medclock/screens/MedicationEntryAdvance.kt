package com.example.medclock.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.launch

/** Advance only after an explicit user action, never while a value is being typed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberEntryAdvance(): (BringIntoViewRequester) -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    return { target ->
        focusManager.clearFocus()
        keyboard?.hide()
        scope.launch {
            withFrameNanos { }
            target.bringIntoView()
        }
    }
}

/** The caller invokes this after the dialog/menu has left composition. */
internal suspend fun focusNextEntry(requester: FocusRequester) {
    withFrameNanos { }
    requester.requestFocus()
}
