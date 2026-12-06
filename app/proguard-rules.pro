# Keep this file as the place for release-only shrinking rules.

# R8 optimization produced a startup VerifyError in Compose/WorkManager on release builds.
# Keep shrinking but disable optimisation until the toolchain combination is upgraded.
-dontoptimize
