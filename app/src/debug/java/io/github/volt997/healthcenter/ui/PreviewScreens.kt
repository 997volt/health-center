package io.github.volt997.healthcenter.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MealContext
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.editor.ReadingEditorScreen
import io.github.volt997.healthcenter.ui.settings.SettingsScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import io.github.volt997.healthcenter.ui.today.TodayScreen
import java.time.Instant

private val previewReadings = listOf(
    HealthReading(
        id = 1,
        metric = MetricType.BLOOD_PRESSURE,
        recordedAt = Instant.parse("2026-05-24T06:10:00Z"),
        systolic = 118,
        diastolic = 76,
        pulse = 72,
        note = "after a short walk",
    ),
    HealthReading(
        id = 2,
        metric = MetricType.BLOOD_GLUCOSE,
        recordedAt = Instant.parse("2026-05-24T05:40:00Z"),
        glucoseMgDl = 96.0,
        mealContext = MealContext.FASTING,
    ),
    HealthReading(
        id = 3,
        metric = MetricType.WEIGHT,
        recordedAt = Instant.parse("2026-05-23T06:15:00Z"),
        weightKg = 72.4,
    ),
    HealthReading(
        id = 4,
        metric = MetricType.BODY_FAT,
        recordedAt = Instant.parse("2026-05-23T06:15:00Z"),
        bodyFatPercent = 21.8,
    ),
)

private val previewState = HealthUiState(isLoading = false, readings = previewReadings)

@Preview(showBackground = true, widthDp = 380, heightDp = 820)
@Composable
private fun TodayPreview() {
    HealthCenterTheme {
        TodayScreen(
            state = previewState,
            onLog = {},
            onOpenTrend = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 380, heightDp = 820)
@Composable
private fun EditorPreview() {
    HealthCenterTheme {
        ReadingEditorScreen(
            initial = previewReadings.first(),
            initialMetric = MetricType.BLOOD_PRESSURE,
            units = HealthUnits(),
            isSaving = false,
            saveError = null,
            onBack = {},
            onSave = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 380, heightDp = 820)
@Composable
private fun SettingsPreview() {
    HealthCenterTheme {
        SettingsScreen(
            state = previewState,
            onLanguage = {},
            onGlucoseUnit = {},
            onWeightUnit = {},
            onExportBackup = { _, _ -> },
            onImportBackup = { _, _ -> },
            automaticBackup = AutomaticBackupUiState(),
            onAutomaticBackupFolder = { _, _ -> },
            onAutomaticBackupPassphrase = { _ -> true },
            onAutomaticBackupEnabled = {},
            onAutomaticBackupNow = {},
            onDeleteAll = {},
            medicationCount = 2,
        )
    }
}
