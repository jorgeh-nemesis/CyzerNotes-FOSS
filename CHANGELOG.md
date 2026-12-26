# Changelog

All notable changes to Cyzer Notes are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.4.0] - 2026-12-26

### Added

- Cyzer Signal visual refresh: brand green `#00CF6A` replaces the old palette, and settings, group
  management, trash, the lock screen card, the editor's reminder sheet and the Find & replace
  panel use the grain-free dark glass surface.
- Dialogs, dropdowns and menus blur the content behind them on Android 12+ and draw over a frosted
  glass panel with a sheen and crisp hairline border. Older devices keep flat, solid surfaces.
- Secondary controls nested in glass, like the reminder sheet row and the Find & replace controls,
  use layered translucent fills and borders.
- Static ambient backdrop: an obsidian canvas with two faint Signal-green blooms behind every
  screen.

### Changed

- Note cards on the dashboard and the plain-note editor toolbar stay flat for readability; only the
  Find & replace panel uses glass.

## [1.3.1] - 2026-12-23

### Changed

- Release builds are now minified and resource-shrunk with R8, roughly halving the APK size.
  Keep rules cover Tink's compile-time annotations and preserve line numbers in crash traces.

## [1.3.0] - 2026-12-22

### Added

- Single-step undo/redo for the plain-note body: a toggle in the editor dock (and in the
  Find & replace row) restores the text and selection from before the last change, then
  becomes Redo to return to the state after it. Formatting tools, Find & replace, paste,
  deleting a selection and IME word commits are each recorded as one change, and
  consecutive single-character typing or backspace within a short idle window coalesce
  into one burst. Cursor moves and Find field edits never overwrite the history.

### Changed

- Typography now follows Cyzer identity v3.0 with bundled fonts instead of system defaults:
  Inter is the primary face (headings, body, buttons, labels) and JetBrains Mono is the
  secondary face (wordmark, progress counters, metadata and Markdown code), in weights
  400–700. Both are SIL OFL 1.1 and ship with their license texts.
- Plain-note formatting tools moved into a bottom dock that stays above the keyboard, with
  Search and More pinned on the right. Find & replace takes the dock's place while open
  instead of stacking above the formatting row.
- Find & replace redesigned: compact focused fields, a `1/7` match counter badge, a
  match-case pill, grouped previous/next arrows, an active-match highlight, and a
  full-width “Substituir tudo” action. Closing the panel returns focus to the note.
- MainActivity now uses `adjustResize` so Compose handles IME insets instead of the system
  panning the window when the keyboard opens.

### Fixed

- “Substituir tudo” no longer wraps onto three lines on narrow screens and is disabled when
  there are no matches.
- The system text-selection popup no longer covers the plain-note formatting toolbar.
- Reminder sheet: the custom reminder button now uses black text on the green background and is labelled “Add custom” / “Adicionar personalizado”.

## [1.2.0] - 2026-12-22

### Added

- Plain-note text tools: Markdown formatting toolbar (bold, italic, strikethrough, heading,
  bullet/numbered/checklist lists, quote, code, link), find & replace with match navigation,
  word/character count and reading time, case/trim/sort/dedupe/blank-line transforms,
  insert date/time, Markdown preview, auto-continuing lists and `.md` export.
- Task reminders: multiple reminders per task, presets (on due date, 1/3/7 days before),
  custom date/time (default 09:00), exact-alarm prompt, notification permission flow,
  local notifications with private lock-screen visibility, tap-to-open-note deep link,
  cancellation on completion/deletion, and rescheduling after reboot, time/timezone changes,
  app updates, restores and backup imports.
- Stable task IDs and a `task_reminders` table (Room migration 4 → 5).

### Changed

- Editor text fields now use `TextFieldValue` so selection and IME composition survive
  paste and external state updates. Pasting text no longer blocks typing after the last
  character.
- CRLF/CR input is normalized to LF; blank lines are preserved by list tools.

## [1.1.0] - 2026-12-18

### Added

- Manual note reordering: a toggle beside Settings enters reorder mode, where notes
  wiggle and can be dragged into a new order. The arrangement is saved as the new
  `SORT: MANUAL` mode, preserving relative positions of filtered-out notes.

### Fixed

- Deleting a folder now moves its notes to Uncategorised in a single Room transaction instead of
  leaving orphaned `groupId` values.
- PIN setup now enforces digits only (4–6 digits), matching the unlock screen and README.
- Lock screen now explains the backup-based recovery path when the PIN is forgotten.
- Backup export/import clean up temporary files, import stages the replacement and atomically
  swaps the database; export now restarts the app like import so screens reconnect to the
  reopened database.
- Migrations only ignore duplicate-column errors; other `ALTER TABLE` failures propagate.
- Removed unused legacy `cyzernotes*` launcher resources, sample backup XML files and
  `DbKeyProvider` migration stubs.
- README now documents the PIN fallback to plain private preferences and the PIN/recovery rules.

## [1.0.0] - 2026-12-15

### Added

- First signed FOSS release of Cyzer Notes.
- SQLCipher-encrypted local database with Keystore-wrapped keys.
- Plain notes, checklists and tasks, with folders, pinning, search, filtering
  and sorting on a masonry dashboard.
- Continuous auto-save, multi-select actions, and a restorable trash.
- Passphrase-encrypted `.enc` backup export and import.
- Optional PIN and biometric lock, `FLAG_SECURE`, and disabled Android
  auto-backup.
- English and Brazilian Portuguese interfaces.
- Cyzer Suite Icons dark launcher icon plus dark and transparent source SVGs
  under `assets/cyzer-suite-icons/`.
- Signed release APK published with `SHA256SUMS.txt`.
