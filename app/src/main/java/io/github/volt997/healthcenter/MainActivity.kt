package io.github.volt997.healthcenter

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import android.os.LocaleList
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
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.ui.HealthCenterApp
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    /**
     * The app's language is resolved before any resource is loaded.
     *
     * `SYSTEM` keeps the supported device locale (or falls back to English), and an explicit
     * choice replaces the resource configuration for this Activity. The process-wide default is
     * set too, because date/number formatters use it as well.
     */
    override fun attachBaseContext(newBase: Context) {
        val language = HealthPreferences.readLanguage(newBase)
        val locales = Resources.getSystem().configuration.locales
        val systemLocale = if (locales.isEmpty) Locale.getDefault() else locales[0]
        val locale = language.effectiveLocale(systemLocale)
        Locale.setDefault(locale)
        val configuration = Configuration(newBase.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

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
                    HealthCenterApp(onLanguageChanged = ::recreate)
                }
            }
        }
    }
}
