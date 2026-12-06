package io.github.volt997.healthcenter

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.crypto.DatabaseState
import io.github.volt997.healthcenter.ui.DatabaseUnavailableScreen
import io.github.volt997.healthcenter.ui.HealthCenterApp
import io.github.volt997.healthcenter.ui.navigation.AppTab
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val openMedsRequest = mutableIntStateOf(0)
    private val openSettingsRequest = mutableIntStateOf(0)

    companion object {
        const val EXTRA_ALLOW_SCREENSHOTS = "allow_screenshots"
        const val EXTRA_OPEN_MEDS = "open_meds"
        const val EXTRA_OPEN_SETTINGS = "open_settings"
    }

    /**
     * The app's language is resolved before any resource is loaded.
     *
     * `SYSTEM` keeps the supported device locale (or falls back to English), and an explicit
     * choice replaces the resource configuration for this Activity. The process-wide default is
     * set too, because date/number formatters use it as well.
     */
    override fun attachBaseContext(newBase: Context) {
        val language = HealthPreferences.readLanguage(newBase)
        // Use the incoming Activity configuration, not Resources.getSystem(): on Android 13+
        // the framework has already applied a per-app language to this context, and the raw
        // system resources would silently overwrite it.
        val locales = newBase.resources.configuration.locales
        val systemLocale = if (locales.isEmpty) Locale.getDefault() else locales[0]
        val locale = language.effectiveLocale(systemLocale)
        Locale.setDefault(locale)
        val configuration = Configuration(newBase.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_MEDS, false)) {
            openMedsRequest.intValue += 1
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
            openSettingsRequest.intValue += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A health journal should not appear in the recents thumbnail or a screen recording.
        // Debug builds may opt out for documentation/tests with
        // `adb shell am start ... --ez allow_screenshots true`; release builds always secure it.
        val allowScreenshots = BuildConfig.DEBUG &&
            intent?.getBooleanExtra(EXTRA_ALLOW_SCREENSHOTS, false) == true
        if (!allowScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )
        val app = application as HealthCenterApplication
        val startOnMeds = intent?.getBooleanExtra(EXTRA_OPEN_MEDS, false) == true
        if (startOnMeds) {
            openMedsRequest.intValue = maxOf(openMedsRequest.intValue, 1)
        }
        val startOnSettings = intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true
        if (startOnSettings) {
            openSettingsRequest.intValue = maxOf(openSettingsRequest.intValue, 1)
        }
        setContent {
            HealthCenterTheme {
                when (val state = app.databaseState()) {
                    is DatabaseState.Ready -> {
                        // Exposes Compose test tags as resource ids so adb can address a control by
                        // identity rather than by a coordinate that moves when a value grows.
                        Box(
                            modifier = Modifier.semantics {
                                testTagsAsResourceId = BuildConfig.DEBUG
                            },
                        ) {
                            HealthCenterApp(
                                onLanguageChanged = ::recreate,
                                initialTab = when {
                                    startOnMeds -> AppTab.MEDICATIONS
                                    startOnSettings -> AppTab.SETTINGS
                                    else -> AppTab.TODAY
                                },
                                openMedsRequest = openMedsRequest.intValue,
                                openSettingsRequest = openSettingsRequest.intValue,
                            )
                        }
                    }

                    is DatabaseState.Failed -> DatabaseUnavailableScreen(
                        issue = state.issue,
                        onRetry = {
                            app.retryDatabase()
                            recreate()
                        },
                        onErase = {
                            app.eraseDatabase()
                            recreate()
                        },
                    )
                }
            }
        }
    }
}
