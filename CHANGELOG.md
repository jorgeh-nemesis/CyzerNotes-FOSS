# Changelog

All notable changes to Cyzer Notes are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed

- Debug builds no longer apply `FLAG_SECURE`, so screenshots and screen recordings work
  while testing; release builds remain protected.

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
