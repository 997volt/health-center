package io.github.volt997.healthcenter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.ui.theme.TileAccent
import io.github.volt997.healthcenter.ui.theme.color
import io.github.volt997.healthcenter.ui.theme.onColor

/**
 * The coloured square that leads a row.
 *
 * The glyph has no description: its row's headline already names the metric, and describing
 * it here would make TalkBack repeat the category.
 */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: TileAccent = TileAccent.Indigo,
    size: Dp = 48.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(accent.color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent.onColor,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}
