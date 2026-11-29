package io.github.volt997.healthcenter.domain

/** The four readings Health Center records. */
enum class MetricType {
    BLOOD_PRESSURE,
    BLOOD_GLUCOSE,
    WEIGHT,
    BODY_FAT,
}

/** Optional context for a glucose reading; it changes how the number is read over time. */
enum class MealContext {
    FASTING,
    BEFORE_MEAL,
    AFTER_MEAL,
    RANDOM,
}
