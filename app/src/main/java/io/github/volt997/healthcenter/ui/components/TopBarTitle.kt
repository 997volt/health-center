package io.github.volt997.healthcenter.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.volt997.healthcenter.ui.theme.ScreenTitleStyle

/** A screen name as a quiet, tracked eyebrow. The content is the loudest thing on screen. */
@Composable
fun TopBarTitle(
    text: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    Text(
        text = text.uppercase(locale),
        style = ScreenTitleStyle,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .semantics { heading() }
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
    )
}
