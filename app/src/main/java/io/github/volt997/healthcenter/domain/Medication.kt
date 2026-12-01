package io.github.volt997.healthcenter.domain

import java.time.Instant

/**
 * One medication the user takes, plus the frequency label shown beside its daily check.
 *
 * Daily intake is tracked separately as one mark per local calendar day; the frequency is a
 * label, not a scheduler. The app does not decide which days a medication is "due", because the
 * user may take it on a schedule the app cannot infer from free text.
 */
data class Medication(
    val id: Long = 0L,
    val name: String,
    val dosage: String? = null,
    val frequency: String,
    val notes: String? = null,
    val createdAt: Instant,
)
