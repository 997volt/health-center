package io.github.volt997.healthcenter.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A raised block on the page. Cards group; the gap between them is what separates. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardModifier = if (onClick == null) {
        modifier
    } else {
        modifier.semantics {
            if (onClickLabel != null) this.onClick(label = onClickLabel) { onClick(); true }
        }
    }
    val contentBlock: @Composable ColumnScope.() -> Unit = {
        Column(modifier = Modifier.padding(CARD_PADDING), content = content)
    }
    // The actionable overload exists so the card is one target to a screen reader rather than
    // a visually clickable surface with no role. The plain overload keeps display-only cards
    // out of the focus order.
    if (onClick == null) {
        Surface(
            modifier = cardModifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            content = contentBlock,
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = cardModifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            content = contentBlock,
        )
    }
}

private val CARD_PADDING = 16.dp
