#!/usr/bin/env sh
# Fails if a built APK asks for a permission the app does not need.
#
# The allowed entries are the signature-level AndroidX receiver permission, the two local
# reminder permissions (notifications and reboot rescheduling), and WorkManager's WAKE_LOCK for
# finishing a background backup. There must be no INTERNET permission: this app's privacy claim
# rests on there being nowhere for a reading to go.
set -eu

APK=${1:?usage: verify-release-permissions.sh <path-to.apk>}
[ -f "$APK" ] || { echo "not an APK: $APK" >&2; exit 2; }

if [ -n "${ANDROID_HOME:-}" ] && [ -x "$ANDROID_HOME/build-tools/36.0.0/aapt2" ]; then
    AAPT2="$ANDROID_HOME/build-tools/36.0.0/aapt2"
elif command -v aapt2 >/dev/null 2>&1; then
    AAPT2=$(command -v aapt2)
else
    echo "aapt2 not found; set ANDROID_HOME or put aapt2 on PATH" >&2
    exit 2
fi

PERMISSIONS=$("$AAPT2" dump permissions "$APK")
printf '%s\n' "$PERMISSIONS"

if printf '%s\n' "$PERMISSIONS" | grep -q 'android.permission.INTERNET'; then
    echo "FAIL: the APK declares the INTERNET permission" >&2
    exit 1
fi

UNEXPECTED=$(
    printf '%s\n' "$PERMISSIONS" \
        | awk -F"'" '/uses-permission/ {print $2}' \
        | grep -v -x 'io.github.volt997.healthcenter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION' \
        | grep -v -x 'android.permission.POST_NOTIFICATIONS' \
        | grep -v -x 'android.permission.RECEIVE_BOOT_COMPLETED' \
        | grep -v -x 'android.permission.WAKE_LOCK' \
        || true
)
if [ -n "$UNEXPECTED" ]; then
    echo "FAIL: unexpected permission(s):" >&2
    printf '%s\n' "$UNEXPECTED" >&2
    exit 1
fi

echo "OK: no network permission; only local reminders and WorkManager wake lock"
