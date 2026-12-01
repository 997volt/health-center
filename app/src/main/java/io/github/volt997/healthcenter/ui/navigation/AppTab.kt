package io.github.volt997.healthcenter.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.ui.components.TestTags

/** The app's five surfaces. Each is a place in the map, not a wizard step. */
enum class AppTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
) {
    TODAY(R.string.tab_today, Icons.Filled.Home, TestTags.TAB_TODAY),
    HISTORY(R.string.tab_history, Icons.Filled.History, TestTags.TAB_HISTORY),
    TRENDS(R.string.tab_trends, Icons.Filled.Insights, TestTags.TAB_TRENDS),
    MEDICATIONS(R.string.tab_medications, Icons.Filled.Medication, TestTags.TAB_MEDICATIONS),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings, TestTags.TAB_SETTINGS),
}

/** The bar: labels and a state per item, because five bare glyphs are not a map. */
@Composable
fun HealthTabBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier.testTag(TestTags.TAB_BAR),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(imageVector = tab.icon, contentDescription = null) },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_WASH),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(tab.testTag),
            )
        }
    }
}

private const val SELECTED_WASH = 0.22f
