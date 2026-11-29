package io.github.volt997.healthcenter.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.navigation.AppTab
import io.github.volt997.healthcenter.ui.navigation.HealthTabBar
import io.github.volt997.healthcenter.ui.today.TodayScreen

/**
 * The single activity's content: one scaffold, four tab roots, and the services that every
 * tab shares. There is no navigation graph yet because there is exactly one level of
 * navigation; pushing a detail route should be a deliberate decision, not a default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthCenterApp(
    viewModel: HealthViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTabName by rememberSaveable { mutableStateOf(AppTab.TODAY.name) }
    val selectedTab = AppTab.valueOf(selectedTabName)
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    TopBarTitle(text = stringResource(selectedTab.titleRes))
                },
            )
        },
        bottomBar = {
            HealthTabBar(
                selected = selectedTab,
                onSelect = { selectedTabName = it.name },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                AppTab.TODAY -> TodayScreen(state = state)
                AppTab.HISTORY -> PlaceholderScreen(
                    title = stringResource(R.string.placeholder_history_title),
                    hint = stringResource(R.string.placeholder_history_hint),
                )
                AppTab.TRENDS -> PlaceholderScreen(
                    title = stringResource(R.string.placeholder_trends_title),
                    hint = stringResource(R.string.placeholder_trends_hint),
                )
                AppTab.SETTINGS -> PlaceholderScreen(
                    title = stringResource(R.string.placeholder_settings_title),
                    hint = stringResource(R.string.placeholder_settings_hint),
                )
            }
        }
    }
}
