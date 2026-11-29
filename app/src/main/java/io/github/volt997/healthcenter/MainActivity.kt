package io.github.volt997.healthcenter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import io.github.volt997.healthcenter.ui.HealthCenterApp
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )
        setContent {
            HealthCenterTheme {
                // Exposes Compose test tags as resource ids so adb can address a control by
                // identity rather than by a coordinate that moves when a value grows.
                Box(modifier = Modifier.semantics { testTagsAsResourceId = true }) {
                    HealthCenterApp()
                }
            }
        }
    }
}
