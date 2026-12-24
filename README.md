# Cyzer Notes FOSS

An offline-first Android notes app built with Kotlin and Jetpack Compose — part of the **Cyzer** suite alongside Cyzer Pass, Cyzer Gen and Cyzer Calendar.

Cyzer Notes stores plain notes, checklists and task lists in a local encrypted database. There is no account, no sync, no cloud and no telemetry.

Current version: **1.3.1** (versionCode 5) · Android 8.0+ (`minSdk 26`) · `targetSdk 37`.

## Screenshots

| Notes dashboard with folders, pinned notes and checklists, behind a PIN or fingerprint gate | Checklists and task lists with due dates, reminders and priorities |
| --- | --- |
| ![Cyzer Notes dashboard with folder filter, pinned notes, checklists and plain notes, next to the PIN and fingerprint unlock screen](assets/screenshots/cyzer-notes-dashboard-unlock.png) | ![Cyzer Notes checklist editor next to a task list with due dates, reminders and priority labels](assets/screenshots/cyzer-notes-checklist-tasks.png) |

## Key Security Properties

* **No network access:** `android.permission.INTERNET` is never declared. The manifest uses only
  `USE_BIOMETRIC`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM` and `RECEIVE_BOOT_COMPLETED`;
  reminders are scheduled locally and nothing is sent off the device.
* **Encryption at rest:** the whole database is SQLCipher-encrypted in SQLCipher 3 compatibility
  mode. Room never sees plaintext on disk.
* **Key wrapping:** the database is encrypted with a random 32-byte base key generated with
  `SecureRandom`. That key is wrapped with an Android Keystore AES-256-GCM key and the wrapped
  blob is kept in `EncryptedSharedPreferences` (AES256-SIV keys, AES256-GCM values).
* **PIN as an access gate:** setting a PIN stores a salted PBKDF2-HMAC-SHA256 verifier
  (120,000 iterations, 256-bit output). The PIN gates the UI and is **not** the database key.
  It is 4 to 6 digits (digits only), and the typed `CharArray` is zeroed after use. There is no
  in-app PIN reset: forgetting the PIN requires restoring a previously exported `.enc` backup
  (clear the app's data or reinstall, then import the backup in Settings); notes that were never
  exported cannot be recovered. The lock screen explains this recovery path.
* **PIN storage fallback:** if `EncryptedSharedPreferences` cannot be opened, the lock, language
  and sort preferences fall back to private local `SharedPreferences` files. For the lock this
  stores the PBKDF2 verifier and the Keystore-wrapped key blob without the extra AES layer; the
  PIN itself is never stored, and the database remains SQLCipher-encrypted.
* **Biometrics:** fingerprint unlock uses `BIOMETRIC_STRONG` and is a convenience gate over the
  PIN only. It is available only while a PIN is configured, and the PIN is always the fallback.
* **Screen capture blocked:** release builds apply `FLAG_SECURE` to every activity, preventing
  screenshots and task-switcher previews of note content. Debug builds skip `FLAG_SECURE` so
  screenshots and screen recordings work while testing.
* **Backup exclusion:** Android auto-backup is disabled (`allowBackup=false`). The only backups are
  explicit, passphrase-encrypted archives created by the user.
* **No destructive migrations:** the Room database has no destructive fallback. Schema changes are
  handled by explicit migrations.

## Backups

Settings → **Cryptographic Backup Archive** creates a portable `.enc` file:

* The live SQLCipher database is exported to a temporary SQLCipher database with
  `sqlcipher_export`, so the archive is a complete, consistent snapshot.
* A fresh 16-byte salt and 120,000 PBKDF2-HMAC-SHA256 iterations derive the archive key.
* The exported database is encrypted with AES-256-GCM using a fresh 12-byte IV and a 128-bit tag.
* The file starts with the `CNB1` magic, a version byte, the salt, the IV and the ciphertext.
* Import validates the magic and version, decrypts with the supplied passphrase, re-exports the
  snapshot under the device's base key, stages the new database next to the live file, fsyncs it,
  and replaces the database atomically; temporary files are removed on every path. After a
  successful export or import the app restarts so every screen reconnects to the fresh database.
* A wrong passphrase or corrupted archive is reported with a clear message and leaves the current
  data untouched.

The backup is only as safe as its passphrase: it is not tied to the device Keystore and can be
restored on another install.

## Features

* **Dashboard grid:** a masonry-style note wall with pinned notes, folder filters, type filters
  (All / Notes / Checklists / Tasks), live search and sort by updated, created, title or manual
  order.
* **Manual reordering:** the toggle to the left of Settings switches to reorder mode, making
  every note wiggle so it is clear they can be dragged. Dropping notes saves the new arrangement
  as `SORT: MANUAL`, including when a search, folder or type filter hides some notes.
* **Folders:** create, rename and delete folders, and move notes between them from the dashboard or
  the editor. Deleting a folder moves its notes to Uncategorised instead of leaving them orphaned.
* **Three note types:**
  * **Plain notes** with free-form Markdown: formatting toolbar in a bottom dock above the
    keyboard, find & replace, single-step undo/redo, word/character count and reading time,
    text transformations, date insertion, preview, auto-continuing lists and `.md` export.
  * **Checklists** with checkable items and progress (`done / total`).
  * **Tasks** with a title, description, due date, Low / Medium / High priority and multiple
    local reminders (on the due date, 1/3/7 days before, or a custom date/time).
* **Continuous auto-save:** edits are debounced by 500 ms, persisted automatically and surfaced
  through an idle / saving / saved / failed indicator. Leaving the screen flushes any pending save.
* **Share and pin:** share a note as plain text through the system share sheet, and pin notes to
  keep them at the top.
* **Multi-select:** long-press to select several notes, then move them to a folder or delete them,
  with an undo snackbar.
* **Trash:** deleted notes go to Trash first, where they can be restored, permanently deleted or
  wiped in one confirmed action.
* **Empty states:** the dashboard distinguishes "no notes yet" from "no matches" so a filter or
  search never looks like data loss.
* **Security settings:** set or update a 4–6 digit access PIN, enable biometrics, export and import
  encrypted backups.
* **Localized UI:** complete English and Brazilian Portuguese strings, switchable at runtime.
* Shared Cyzer design language: dark obsidian surfaces, neon-green accent `#2EFC54`, rounded
  sheets, motion and a monospace wordmark.
* **Activity Result file pickers** are stable on current AndroidX: Fragment is pinned to 1.8.9 so
  the higher request codes generated by `androidx.activity` are accepted when opening or saving
  backups.

## Project structure

```
app/src/main/java/com/cyzer/cyzernotes/
  MainActivity.kt                  Compose host, lock gate, navigation transitions
  CyzerNotesApp.kt                 SQLCipher load, base-key loader, release FLAG_SECURE hook
  data/
    db/                            Room entities, DAOs, migrations, SQLCipher factory, key provider
    model/                         Note types, priorities, sort modes, timestamp formatting
    security/                      Base-key wrapping, PBKDF2 verifier, lock manager, biometrics
  ui/
    dashboard/                     Masonry grid, search/filter/sort, manual reorder, multi-select
    editor/                        Plain / checklist / task editor with auto-save, Markdown tools,
                                   bottom dock with single-step undo/redo and reminder UI
    groups/                        Folder management
    trash/                         Trash, restore and permanent delete
    lock/                          PIN and biometric unlock screen
    settings/                      PIN, biometrics and encrypted backup dialogs
    components/                    Wordmark, filter tags, locale and PIN icons, CyzerTextField
    reminder/                      AlarmManager scheduler, notification and reschedule receivers
    theme/                         Cyzer palette, shapes, typography and bundled brand fonts
  util/
    AppStrings.kt                  English and pt-BR string tables
    BackupHelper.kt                CNB1 export/import (PBKDF2 + AES-GCM + SQLCipher)
    SettingsManager.kt             Persisted sort preference
    PlainTextTools.kt              Markdown helpers, find/replace and text transformations
    MarkdownRenderer.kt            Dependency-free preview renderer
    ReminderTimes.kt               Reminder date/time presets and recomputation
    LanguageManager.kt             Runtime locale selection
    MarkdownPreview.kt             Plain-text preview stripping
    AppRestart.kt                  Restart after a successful restore
  viewmodel/                       Dashboard, editor, folders, trash and settings state holders
app/src/test/java/com/cyzer/cyzernotes/
  ui/dashboard/SelectionStateTest.kt   Multi-select behaviour and pruning
  ui/dashboard/ReorderStateTest.kt     Swap semantics and filtered manual ordering
  data/security/KeyDerivationTest.kt   PBKDF2 determinism, key length and zeroing
```

## Requirements

* JDK 17 or newer (verified with JDK 21)
* Android SDK with `compileSdk 37` and platform 37 installed
* `minSdk 26` · `targetSdk 37`
* The bundled Gradle wrapper (Gradle 9.4.1)

## Building

```bash
cd CyzerNotes
./gradlew assembleDebug      # debug build
./gradlew assembleRelease    # release build
```

Release builds are signed with the Cyzer suite key. See
[`RELEASE.md`](RELEASE.md) for the maintainer procedure.
Release builds are minified and resource-shrunk with R8 (`proguard-rules.pro`; Room and SQLCipher
ship their own keep rules).

Import and export use the Android system document picker, so no storage permission is required.

## Testing

```bash
./gradlew test
```

Host-side tests cover dashboard selection state (toggle, pruning stale ids and clearing), manual
reorder helpers (swap semantics and keeping hidden notes in their slots), and PBKDF2 key
derivation (determinism, salt and secret separation, salt lengths and zeroing).
Unit tests also cover plain-text tools, plain-note undo/redo history and input classification,
and reminder date/time math. A Compose instrumentation
test for appending text after a paste lives in `app/src/androidTest`. Drag-and-drop reordering,
backup export/import, the wrong-passphrase path and the file-picker flow were verified on-device
in earlier releases.

## Icons

The **Cyzer Suite Icons** source SVGs for this app live in
[`assets/cyzer-suite-icons/`](assets/cyzer-suite-icons/):

* `cyzer-notes-dark.svg` — dark variant used by the launcher icons
* `cyzer-notes-transparent.svg` — transparent-background variant

## Typography

The app bundles the Cyzer identity v3.0 typefaces in `app/src/main/res/font/`
instead of relying on system fonts:

* **Inter** — primary face for titles, body copy, captions and buttons
* **JetBrains Mono** — secondary face for the wordmark, counters, versions, metadata and
  Markdown code

Weights 400, 500, 600 and 700 of both families are bundled. `ui/theme/Fonts.kt` declares the
Compose families and `ui/theme/Theme.kt` maps every Material 3 text style. Both fonts are
licensed under the SIL Open Font License 1.1; the license texts ship in
`app/src/main/assets/fonts/`.

## Download

The latest signed APK is published on GitHub Releases:

* [Latest Cyzer Notes release](https://github.com/jorgeh-nemesis/CyzerNotes-FOSS/releases/latest)

Cyzer Notes requires Android 8.0 or newer (`minSdk 26`). If you previously
installed a debug build, uninstall it before installing the release APK;
debug and release builds use different signing keys.

## Verifying the APK

Each release includes `SHA256SUMS.txt` and is signed with the Cyzer suite
release key. Its certificate fingerprint is:

`57:AD:4C:6E:22:75:2E:D4:99:CF:37:D5:AD:FF:8F:06:6F:90:08:68:AE:EE:FF:94:3B:A2:34:87:5F:B2:0A:5C`

Verify a download:

```bash
sha256sum -c SHA256SUMS.txt
apksigner verify --print-certs CyzerNotes-v1.3.1.apk
```

The certificate digest printed by `apksigner` must match the fingerprint above.

## Maintainer

Developed and maintained by **Cyzer**.

* Website: [cyzer.com.br](https://cyzer.com.br)
* Source / Issues: [GitHub Repository](https://github.com/jorgeh-nemesis/CyzerNotes-FOSS)

## License

Mozilla Public License 2.0 (MPL-2.0), see `LICENSE` for details.
