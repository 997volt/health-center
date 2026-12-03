# Planned: encrypted storage and one-file backup — 0.5.0

**Status:** implemented and released as **0.5.0** on 2026-12-03. Baseline was the released
**0.4.0** (`7bfdd27`, Room schema v3, 141 unit tests).

This document plans two linked changes as one release:

1. **Encrypt the database at rest** — the deferred security milestone ([REVIEW.md](REVIEW.md),
   R31).
2. **One whole-data backup/import** — a single encrypted file containing every reading, every
   medication (active and archived) and every recorded dose.

It also makes the **only** import/export path whole-data: the four Settings actions for
readings/medications are removed, and the 0.4.0 split CSVs are no longer accepted. There is no
plaintext export path.

---

## Why these belong together

- Encryption changes where the data lives and how the app opens it; a backup that copied the
  encrypted database file would be unreadable on a new device, because the database key is bound
  to this device's Android Keystore. The backup must therefore be a **logical** export, encrypted
  with a **portable passphrase**, not a file copy.
- One container gives one format version, one compatibility story and one confirmation flow.
  Keeping the old split actions would preserve a plaintext path that bypasses the encryption
  promise.
- Both touch the same release surface: Settings, the database open path, the error/recovery
  screen, privacy text and the upgrade test from 0.4.0.

## Current state

- The database is plaintext (`health-center.db`); `allowBackup="false"` and the extraction rules
  already keep it out of cloud backup and device transfer. `PRIVACY.md` says the database is not
  additionally encrypted.
- Settings exposes **four** actions: Export/Import readings and Export/Import medications, each
  with its own SAF launcher, dialogs, strings and tests (`SETTINGS_EXPORT`, `SETTINGS_IMPORT`,
  `SETTINGS_EXPORT_MEDICATIONS`, `SETTINGS_IMPORT_MEDICATIONS`).
- `ReadingCsv` and `MedicationCsv` are mature codecs with row limits (20,000 and 100,000).
  Medication import already merges by name and validates doses against the schedule; reading
  import appends and warns that importing twice creates duplicates.
- `HealthDatabase.create(context)` builds Room with migrations 1→2 and 2→3; the app opens it
  lazily from `HealthCenterApplication.database`.

## Decisions (recommended defaults)

| Topic | Decision |
|---|---|
| Library | **SQLCipher for Android** `net.zetetic:sqlcipher-android:4.21.0`, Room `openHelperFactory` |
| Database key | 32 random bytes, generated on first encrypted open; wrapped with an AES-256-GCM **Android Keystore** key; never leaves the app |
| Keystore failure | **Fail closed**: no silent plaintext fallback; blocking recovery screen with retry/export/erase |
| Plaintext upgrade | Upgrade the plaintext DB to v3 with Room, then export it to a temp encrypted DB, verify, atomic swap, open encrypted, delete the plaintext copy |
| Backup file | **`.hcb`** — magic/versioned header + AES-256-GCM ciphertext of a ZIP containing `manifest.json`, `readings.csv`, `medications.csv` |
| Backup key | **Optional user passphrase**, on by default. Protected backups use PBKDF2-HMAC-SHA256 (600,000 iterations, 16-byte salt) + AES-256-GCM (12-byte IV, 128-bit tag); an unprotected export is a plaintext `.hcb` after an explicit warning |
| Import semantics | **Merge only** — add missing data, never delete or overwrite what is on the device; a fresh install is a full restore |
| Reading duplicates | Skip a reading whose `(recorded_at, metric)` already exists |
| Medication conflicts | Match by exact name; keep the existing medication (schedule/archive state) and add only missing doses by `(dueDate, slotIndex)` |
| Plaintext backup | **Allowed when the user turns protection off**, with a confirmation that anyone with the file can read it |
| Old 0.4.0 CSVs | **Rejected** with a clear message; no split import remains |
| App settings | **Not included** in the backup (language/units remain device choices) |
| UI | One **Export data** and one **Import data** action; passphrase dialogs; one confirmation |
| Version | 0.5.0, `versionCode` 5; Room schema stays **v3** (encryption is a file-layer change) |

---

## 1. Encryption at rest

### Key management

- On first encrypted open, generate a 32-byte database key with `SecureRandom`.
- Generate (or load) an Android Keystore AES-256-GCM key with alias
  `health-center-db-key-v1`, `setUserAuthenticationRequired(false)`, randomized encryption
  required. The key is non-exportable.
- Wrap the database key with AES/GCM using a fixed associated-data string
  (`health-center-db-key-v1`) and a random 12-byte IV. Store `iv || ciphertext` in
  `noBackupFilesDir/health-center.key` (app-private, excluded from backup).
- On every start, unwrap into a `ByteArray`, open Room, then zero the array. Never convert the key
  to a `String`, never log it, never put it in saved state.
- If the wrapped key is missing/corrupt while a database exists, do **not** generate a new key
  and open an empty database. Show the recovery screen (below).
- Keystore keys are not backed up. The app's restore path is the `.hcb` backup, not Android
  backup/device transfer; `allowBackup=false` and the extraction rules stay as they are.

### Opening the database

- `HealthDatabase.create(context, keyProvider)` adds
  `openHelperFactory(SupportOpenHelperFactory(passphrase))`.
- A new `DatabaseBootstrap.open(context)` runs before the lazy `HealthDatabase` is created:
  1. Load/create the wrapped key.
  2. Detect the state of `health-center.db`, `health-center.db-wal`, `-shm`, the temp encrypted
     file and the `.plaintext` backup.
  3. Create an empty encrypted DB, open an existing encrypted DB, or migrate a plaintext one.
- SQLCipher's passphrase API is used with the random 32-byte key (raw key if the library
  version supports it; otherwise a random 32-byte passphrase is equally strong).
- The database name, schema and Room version do not change.

### Plaintext → encrypted migration (the risky part)

Run once, before any Room access, on the 0.4.0 → 0.5.0 upgrade:

1. **Settle the plaintext database.** Open it with the current Room builder so migrations
   1→2→3 run; close it; checkpoint WAL (`PRAGMA wal_checkpoint(TRUNCATE)`) and remove `-wal`/`-shm`.
   If this fails, leave everything untouched and show the recovery screen.
2. **Export.** Open the plaintext DB with SQLCipher, `ATTACH` a new encrypted temp file with the
   random key, run `SELECT sqlcipher_export('encrypted')`, copy `user_version`, detach and close.
3. **Verify before touching the main file.** Open the temp file with the key; check
   `PRAGMA integrity_check`, `PRAGMA user_version = 3`, the Room identity hash in
   `room_master_table`, and row counts for `readings`, `medications` and `medication_intakes`
   against the plaintext DB.
4. **Swap.** Rename `health-center.db` → `health-center.db.plaintext`; rename the temp file to
   `health-center.db`; remove old WAL/SHM.
5. **Prove it.** Open the encrypted DB through Room and read one row. Only then delete
   `health-center.db.plaintext`. If the open fails, restore the plaintext file and stop.
6. **Crash recovery** (idempotent on next launch):
   - plaintext main + temp exists → delete temp, retry.
   - `.plaintext` backup + encrypted main exists → verify the encrypted DB; if valid, delete the
     backup and continue; if not, restore the backup and retry.
   - encrypted main + wrapped key → normal open.
   - DB exists + key missing/corrupt → recovery screen; never auto-erase.

**No data-loss rule:** the plaintext file is deleted only after the encrypted DB has been opened
and read successfully. Any failure leaves the original readable.

### Recovery screen

`DatabaseUnavailableScreen` replaces the normal UI when the encrypted DB cannot be opened, with
the reason (key unavailable / database corrupt / encryption setup failed):

- **Retry** — re-run the bootstrap.
- **Restore from backup** — file picker + passphrase; confirms replacing the unreadable database
  with a freshly created encrypted one, then imports the backup. Only available when the user
  explicitly chooses it.
- **Export data** — if the plaintext DB is still readable and migration failed, allow a normal
  `.hcb` export so the data is not trapped; it is still encrypted with a passphrase.
- **Erase app data** — destructive confirmation, then delete DB/key and create a new encrypted
  DB.

There is no silent fallback to plaintext.

### Threat model and performance

- Protects the database file if it is copied off the device, obtained from a backup, or read
  while the app is not running. It does not protect against a rooted/unlocked device or malware
  running as the app; document this.
- SQLCipher adds native libraries. Measure the release APK size and cold-start time in the
  Phase 0 spike. If the universal APK grows beyond an agreed threshold (start with 10 MB),
  evaluate ABI splits for the GitHub APK; the AAB handles splits for stores.
- Add the SQLCipher/OpenSSL licences to `THIRD_PARTY_NOTICES.md`.

---

## 2. Whole-data backup (`.hcb`)

### File layout

```
magic          4 bytes   "HCB1"
formatVersion  1 byte    1
flags          1 byte    bit 0 = payload is encrypted; all other bits 0
kdf            1 byte    0 = none, 1 = PBKDF2-HMAC-SHA256, 600,000 iterations, 32-byte key
cipher         1 byte    0 = none, 1 = AES-256-GCM, 12-byte IV, 128-bit tag
reserved       1 byte    0
salt          16 bytes  zero when unencrypted
iv            12 bytes  zero when unencrypted
payload        …         ZIP payload (AES-GCM ciphertext + tag when encrypted)
```

- For an encrypted backup the first 38 header bytes are the GCM **AAD**, so version/flags/KDF/
  cipher/salt/IV cannot be changed without failing authentication. An unencrypted payload is the
  ZIP itself, validated by its own ZIP structure and the manifest.
- Flags/KDF/cipher must agree: `flags=1` requires KDF 1 and cipher 1; `flags=0` requires both 0.
  Any other combination is rejected.
- KDF parameters are fixed for format 1. This avoids a malicious file choosing an expensive KDF
  (denial of service) and keeps the format simple. A future format version may add a parameter
  block.
- Payload is a ZIP with exactly three entries:
  - `manifest.json` — `format: 1`, `appVersion`, `databaseVersion: 3`, `createdAt`, `counts`
    (`readings`, `medications`, `doses`, `archivedMedications`).
  - `readings.csv` — the existing `ReadingCsv` header and rows.
  - `medications.csv` — the existing `MedicationCsv` header and rows (includes archived state,
    schedules, due dates, slot indices and instants).
- No absolute paths, no extra entries, no directories. Reject path separators, duplicate names,
  more than three entries, and decompressed data above the cap (64 MB) or row counts above the
  existing CSV limits.

### Passphrase (optional)

- Backup protection is a **switch, on by default**. Turning it off exports an unencrypted file
  only after an explicit confirmation: “Anyone who gets this file can read your readings and
  medications.”
- When protection is on: minimum 10 characters, entered twice with show/hide. When off: no
  passphrase is requested on export or import.
- A passphrase is never stored or logged; clear the field state after use.
- Copy for the protected mode: “This passphrase cannot be recovered. Without it this backup
  cannot be imported.”
- Wrong passphrase, tampered header/ciphertext and truncation produce one non-oracle message for
  encrypted files: “The passphrase is wrong or the file is damaged.” A damaged unencrypted file
  fails manifest/ZIP validation with “This is not a valid Health Center backup.”

### Export flow

1. Settings → **Export data** (disabled with “Nothing to export yet” when both datasets are
   empty).
2. Protection dialog: the passphrase switch is on by default; protected exports take a passphrase
   + confirmation, unprotected exports take the explicit warning.
3. Read a consistent snapshot: `ReadingDao.all()` (new suspend query) and
   `MedicationRepository.exportSnapshot()`.
4. Build the ZIP **streaming** into the SAF output; when protected, write the header and stream
   through `CipherOutputStream` (no plaintext temp file); when unprotected, write the header and
   the ZIP directly. Show a progress state.
5. Delete nothing and change nothing in the database. Success shows the file name, counts and
   whether it is protected.

### Import flow

1. Settings → **Import data** → SAF picker (`.hcb`, `application/octet-stream`; accept `*/*` so a
   file manager cannot hide it).
2. Read the header; reject unknown magic/version/KDF/cipher/flag combinations. If the payload is
   encrypted, prompt for the passphrase and decrypt **streaming** `CipherInputStream` →
   `ZipInputStream`; if it is unencrypted, read the ZIP directly and say so in the confirmation.
   Keep entry bytes in memory only (bounded) and never write plaintext to disk.
3. Verify the GCM tag when encrypted, the manifest, entry names and CSV headers. Reject a newer
   `format`; reject an old split CSV with a specific message pointing at the 0.5.0 backup.
4. Show a confirmation with the counts: “This backup contains N readings, M medications and K
   doses. Importing adds missing data; nothing on this device is deleted.” For an unencrypted
   backup, add: “This file is not protected by a passphrase.”
6. Import in one `database.withTransaction { ... }`:
   - Insert missing readings (dedupe by `(recordedAt, metric)`).
   - Reuse `MedicationRepository.import(decoded)` for medications/doses; wrap it in the same
     transaction. It matches by name, skips invalid doses and relies on the unique
     `(medicationId, dueDate, slotIndex)` index.
7. Success: “Imported N readings, M medications, K doses; skipped S rows.” Failure: no change
   (transaction rolled back).

### Merge rules in detail

| Data | Existing match | Result |
|---|---|---|
| Reading | same `recordedAt` + `metric` | keep existing, count skipped |
| Medication | same exact name | keep existing schedule/archive state, do not modify |
| Dose | same medication + `dueDate` + `slotIndex` | keep existing time, count skipped |
| Archived medication | same name | keep the device's current archived/active state |
| Invalid dose (day/slot not in schedule) | — | skipped, counted |

- Importing the same file twice adds nothing.
- On a fresh install the merge is a complete restore of health data; local IDs are regenerated
  and are not user-visible.
- App preferences (language, units) and the database key are deliberately not in the backup.

### Limits and compatibility

- Format 1 is append-only: future versions may add entries but must keep these three and bump
  `formatVersion`; older app versions reject a newer format rather than guessing.
- The container deliberately does **not** copy the SQLCipher database file: that would be
  unreadable on another device and would not support merge.
- 0.4.0 split CSVs are rejected. The changelog and import error name the 0.5.0 whole-data backup
  as the replacement. There are no released users whose old files must keep importing, matching
  the 0.3.0→0.4.0 precedent.

---

## 3. UI and code touchpoints

### Settings

- Replace the two sections' four rows with one **Backup** section:
  - **Export data** — “One file with every reading and medication; protect it with a passphrase.”
  - **Import data** — “Merge a backup into this device. Nothing is deleted.”
- Export dialog: protection on by default; if turned off, an explicit warning and confirm before
  the file is written. Import detects the header and only asks for a passphrase when needed.
- Remove `onExportMedications`, `onImportMedications`, `medicationCount`, the four launchers, the
  two existing confirmation dialogs and the four test tags. Repurpose/add
  `SETTINGS_EXPORT_DATA` and `SETTINGS_IMPORT_DATA`.
- Remove the old strings (`settings_import_confirm_*`, `settings_export_medications*`,
  `settings_import_medications*`, the readings export/import copy) in both locales; add the new
  passphrase/backup strings and plurals.
- Keep **Delete all readings** and the archive rules unchanged. A whole backup is additive, so
  it does not create a second deletion path.

### ViewModel/service

- Replace `exportCsv`/`importCsv`/`exportMedicationsCsv`/`importMedicationsCsv` with
  `exportBackup(uri, passphrase)` and `importBackup(uri, passphrase)`.
- New `BackupService` (or `BackupRepository`) owns the container, crypto and merge; it depends on
  both repositories and the database for a single transaction.
- `ReadingDao` gains `suspend fun all(): List<ReadingEntity>` (or reuses `observeAll().first()`
  under a transaction).
- UI state: preparing/exporting/importing/decrypting/error; keep rotation-safe progress in the
  ViewModel, like save/delete.

### Error screen

- New `DatabaseIssue` state in the application/ViewModel; `HealthCenterApp` renders
  `DatabaseUnavailableScreen` instead of the tabs when the DB cannot open.
- Reuse the backup import service for “Restore from backup” and the export service for “Export
  data” from the plaintext fallback.

---

## 4. Privacy, docs and release

- `PRIVACY.md` and `docs/privacy.html`: the database **is** encrypted with SQLCipher; the key is
  protected by Android Keystore; backups are **encrypted only when the user sets a passphrase**
  (the default), and an unprotected backup is readable by anyone with the file; auto-backup is
  still disabled; a set passphrase is unrecoverable; no network.
- `README.md`: one data/backup path; no split actions; mention `allowBackup=false` and `.hcb`.
- `docs/design.md`: encryption, backup format, merge rules, recovery screen.
- `play/data-safety.md` and `play/health-declaration.md`: update the deletion/transfer answers;
  the app is still not submitted to Play.
- `CHANGELOG.md`: 0.5.0 section.
- `docs/RELEASING.md`: upgrade test from 0.4.0; APK size check.
- `THIRD_PARTY_NOTICES.md`: SQLCipher/OpenSSL.
- Version bump to 0.5.0 / code 5; Room schema remains 3.

---

## 5. Testing and acceptance criteria

### Unit (JVM/Robolectric where possible)

- Header parse/serialize; wrong magic/version/KDF/cipher; truncation; tampered header/ciphertext;
  wrong passphrase; oversized and zip-slip entries; newer format.
- Passphrase length/confirmation; file-name generation.
- Merge key logic for readings and doses; counts; duplicate import.
- Manifest/CSV round-trip using the existing codecs; old CSV rejection.
- DB-key wrapping round-trip (may be instrumentation if Robolectric Keystore is insufficient).

### Instrumentation (emulator, where SQLCipher and Keystore run)

- Fresh install: the DB file is SQLCipher-encrypted; the app opens it across restarts.
- Plaintext v3 file → migration: every reading/medication/dose/archive state preserved; the
  plaintext file is gone; Room opens.
- v2 fixture → Room 1→2→3 on plaintext, then encryption; readings and marks preserved.
- Interrupted migration at each stage (temp exists, `.plaintext` exists, swap half-done) →
  automatic/idempotent recovery, no data loss.
- Missing/corrupt key with a DB → recovery screen, no empty DB created.
- Export `.hcb` from encrypted DB → uninstall/clear → import: counts and archive state equal;
  DB encrypted; no plaintext CSV left.
- Wrong passphrase/tampered file → import fails and leaves the DB unchanged.
- Re-import the same file → idempotent; import into a non-empty DB adds only missing data.
- Old readings/medications CSVs → rejected with the right message.
- Release upgrade test: install 0.4.0, seed readings/meds/doses, install 0.5.0, verify.
- Manifest stays `allowBackup=false`, no new permissions, network-free.

### Acceptance criteria

1. On a fresh install and after the upgrade, the database file does not begin with the plaintext
   SQLite header; no plaintext database/copy remains after a successful open.
2. An upgrade from 0.4.0 preserves every reading, medication, dose and archive state, or leaves
   the plaintext DB untouched with an actionable error.
3. Settings has exactly one **Export data** and one **Import data** action; no split
   readings/medications actions, tags or strings remain.
4. Export produces one `.hcb` containing all readings, active/archived medications and doses;
   the manifest counts match. With protection on it requires a confirmed passphrase; with
   protection off it warns explicitly and produces an unencrypted file.
5. Import with the correct passphrase restores everything on a fresh install; wrong passphrase,
   corruption or a newer format leaves the DB unchanged. An unencrypted backup imports without a
   passphrase and is labelled as unprotected in the confirmation.
6. Import is additive, idempotent and never deletes existing data; one transaction.
7. The app opens after a reboot with the Keystore-wrapped key; losing the key shows recovery, not
   an empty journal.
8. No new permissions; `allowBackup=false`; no network; FLAG_SECURE unchanged.
9. Privacy/README/design/Play/CHANGELOG/notices updated; `TranslationCompletenessTest` green.
10. `testDebugUnitTest`, `lintDebug`, `assembleRelease`, the instrumentation suite and the
    upgrade/restore scenarios all pass; the release APK's size and cold start are recorded.

---

## 6. Implementation phases

| Phase | Work | Gate |
|---|---|---|
| 0. Spike | Add SQLCipher 4.21.0 to a branch; open an encrypted Room DB on the emulator; measure APK size/startup; confirm Keystore AES/GCM; verify licence/notices | Compiles, opens, sizes recorded |
| 1. Encryption core | Key manager/wrapping; encrypted DB factory; plaintext migration + crash recovery; `DatabaseUnavailableScreen`; instrumentation fixtures | Fresh + upgrade + interrupted-migration tests pass |
| 2. Backup core | `.hcb` header/AES-GCM/PBKDF2; streaming ZIP export; streaming decrypt + validation; merge service in one transaction; encryption/passphrase tests | Round-trip, tamper, idempotence, old-CSV rejection |
| 3. UI | Settings unification; passphrase dialogs; confirmations; progress/error states; remove four actions and strings; test tags | Compose tests, en/pl parity |
| 4. Integration and release | End-to-end encrypted export → fresh import; release upgrade test; privacy/docs; 0.5.0 release | Full gate + device pass |

Phases 1 and 2 can proceed in parallel after Phase 0; Phase 3 waits for both APIs. Rough effort:
Phase 0 ≈ 1 day, Phase 1 ≈ 4–6 days, Phase 2 ≈ 4–5 days, Phase 3 ≈ 2 days, Phase 4 ≈ 2–3 days
(one developer, including tests/docs).

## 7. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Migration loses data | Never delete the plaintext file until the encrypted DB opens and reads; verify integrity/counts; crash-point tests; real 0.4.0 upgrade test |
| SQLCipher/Keystore unavailable on a device | Fail closed with recovery; verify on API 26 and current; no plaintext fallback |
| APK size/startup regression | Spike measures; ABI splits only if the agreed threshold is crossed |
| Robolectric cannot exercise SQLCipher/Keystore | Put those paths in instrumentation tests; keep unit tests on plaintext in-memory DB |
| Lost backup passphrase | Explicit warning; live data remains; no recovery claim |
| Unencrypted backup leaks health data | Protection is on by default; turning it off needs an explicit warning; docs/privacy say the file is only as safe as the user makes it |
| Users expect a destructive “restore” | Copy says merge/nothing deleted; a fresh install is a full restore; replace is out of scope |
| Old split CSVs disappear | Clear rejection message, changelog, README; pre-1.0 compatibility precedent |
| KDF cost on old phones | Fixed 600k, progress state; measure on API 26 and lower if needed before shipping |
| Backup file tampering/zip bombs | Authenticated header/ciphertext, fixed KDF, entry whitelist, size/row caps |

## 8. Open decisions

These need an explicit yes/no before implementation; the recommended default is in bold.

All decisions below are accepted; the first is the only change from the original draft.

1. **Backup protection is optional** — on by default, and an explicit warning permits an
   unencrypted backup.
2. **Merge-only import**, no destructive replace — **yes**.
3. **Reject 0.4.0 split CSVs** rather than support a one-time converter — **yes**.
4. **Exclude app preferences** from the backup — **yes**.
5. **SQLCipher 4.21.0**, universal APK first; ABI splits only if > 10 MB — **yes**.
6. **Fixed KDF** 600k / AES-256-GCM / 10-character minimum when protection is used, `.hcb`
   extension — **yes**.
7. **Keystore failure fails closed** with retry/restore/export/erase — **yes**.
8. **Import does not modify existing records** on a name/timestamp/slot conflict — **yes**.

## 9. Out of scope

- Dose reminders, Play submission, app lock, widgets.
- A destructive “replace all data from backup” mode (future; would need a mandatory safety
  export and an explicit confirmation).
- Encrypting individual exported CSVs (there are none after this release).
- Forcing every backup to be encrypted: the live database is always encrypted, but the user may
  choose an unprotected backup file after an explicit warning.
- Backing up app preferences, the database key, or the Keystore.
- Changing the Room schema or the reading/medication CSV headers.
