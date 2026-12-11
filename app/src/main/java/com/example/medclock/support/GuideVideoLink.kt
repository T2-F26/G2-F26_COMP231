package com.example.medclock.support

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import com.example.medclock.support.SupportConfig

/**
 * Displays the configured guide video link on the User Guide screen.
 * Opening the link (and the failure message) is a separate task; pass [modifier] with
 * a clickable to wire that in.
 */
@Composable
fun GuideVideoLink(
    modifier: Modifier = Modifier,
    title: String = SupportConfig.GUIDE_TITLE,
    url: String = SupportConfig.GUIDE_VIDEO_URL
) {
    Column(modifier = modifier) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = url,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline
        )
    }
}
