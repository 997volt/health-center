# Health Center

A local-only Android journal for blood pressure, blood sugar, weight, and body fat.

Health Center is built around a simple idea: log a reading in seconds, then look at the
direction rather than a single number. It has no account, no cloud sync, no analytics, and
no network permission. Readings live in app-private storage and can be deleted by the user
at any time.

The visual language follows the same dark, card-based Compose design as
[997volt/workout](https://github.com/997volt/workout): near-black surfaces, soft raised cards,
colour-coded icon tiles, quiet tracked-out screen titles, and a bottom tab bar with a selected
pill.

## Status

Early implementation. See [docs/design.md](docs/design.md) for the product and UI direction.

## Principles

- **Quick to log.** One metric per entry, sensible defaults, validation close to the field.
- **Trends, not verdicts.** The app records values; it does not diagnose or grade them.
- **Private by default.** No account, no network, no backup. The database stays on the device.
- **Built for one hand.** A bottom tab bar, large targets, and no form field without a clear label.

## Planned scope

- Today dashboard with the latest value for each metric
- Blood pressure, blood glucose, weight, and body-fat entry
- Editable and deletable readings
- Filterable history grouped by day
- Trend charts with selectable date ranges
- Glucose and weight unit preferences
- Delete-all in settings

## Medical note

Health Center is a personal record, not a medical device. It does not provide diagnosis,
treatment, or emergency guidance.

## Development

The Android project will use Kotlin, Jetpack Compose, Material 3, and Room, matching the
toolchain already used by `997volt/workout`.

Build instructions are added with the project scaffold.
