# Phase 2 — Notes & Knowledge · Completion Report

**Acceptance decision: APPROVED** (CI run 50259085779 green: JVM + emulator; two defects found by CI and fixed).

## Features implemented
- Notes and daily journal (one entry per day), Markdown-subset rich text with edit/preview, formatting toolbar, toggleable checklists in preview.
- Automatic saving: debounced (400 ms) writes plus a flush on `ON_STOP`/screen exit on an app-wide scope; new notes are created only once they have content.
- Folders, free-text categories with suggestions, tags (case-insensitive, many-to-many), FTS4 full-text search with prefix matching (Arabic and English), pin, archive, recycle bin (restore, permanent delete, empty), created/modified timestamps.
- Encrypted attachments: per-file random AES-256 key wrapped by a Keystore key; chunked AES-GCM stream (`ChunkedAead`, shared with backups) detects tampering, truncation and reordering; SHA-256 verified on export; decrypted copies only in a cache folder cleared when the user returns to the app; image thumbnails decoded in memory.
- Generic links between records (`links` table) with a link picker; reusable `AttachmentsSection` / `LinksSection` for other modules.

## Results
| Check | Where | Result |
|-------|-------|--------|
| Domain: ChunkedAeadTest (7: all sizes, bit flips, truncation, reordering, wrong key/AAD), MarkdownTest (4) | local + CI | ✅ |
| AttachmentStoreTest (4: encrypted at rest, tamper/checksum detection, per-file keys, path traversal) | CI | ✅ |
| NotesRepositoryTest (6: AT-003 create/edit/search/delete, Arabic search, pin/archive/folders/tags, journal, cascade of attachments/links, FTS query builder) | CI | ✅ |
| NotesUiTest (3: typing autosaves without a save button, list search & open, move to recycle bin) | CI | ✅ |
| NotesOnDeviceTest (emulator: FTS inside SQLCipher, persistence across reopen, Keystore attachment round-trip) — AT-004, AT-016 | CI | ✅ |

## Issues
| Issue | Status |
|-------|--------|
| Search returned nothing: query builder used FTS5 syntax `"x"*`; FTS4 needs `"x*"`. Found by NotesRepositoryTest on CI. | **Resolved** |
| Autosave UI test timed out: Robolectric's paused main looper never reached the 400 ms debounce. Test harness issue. | **Resolved** (test idles the looper) |
| Rich text is a Markdown subset, not WYSIWYG. | By design (documented in requirements) |
