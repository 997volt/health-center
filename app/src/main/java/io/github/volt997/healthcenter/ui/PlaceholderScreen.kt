package io.github.volt997.healthcenter.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.volt997.healthcenter.ui.components.CenteredMessage

/** A tab that is being built in the next slice, kept honest rather than filled with fake data. */
@Composable
fun PlaceholderScreen(
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
) {
    CenteredMessage(
        text = title,
        hint = hint,
        modifier = modifier,
    )
}
