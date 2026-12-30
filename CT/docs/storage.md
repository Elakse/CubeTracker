# Storage

How solves reach the disk, where they live, and what happens when something goes wrong.

| Part | Where | Job |
| --- | --- | --- |
| Store | `data-store.mjs` | The database, CSVs, backups, where everything is. No HTTP. Tables in [library-schema.md](library-schema.md) |
| Old files | `legacy-store.mjs` | Reads the library as it was before SQLite, once |
| Server | `server.mjs` | Checks what arrives, then calls the store |
| Changes | `assets/library-ops.js` | What a change does; the page and the server run the same code |
| Page | `persist()`, `loadLibrary()`, `rebase()` in `app.js` | Decides what to send and when to retry |
| Backup file | `assets/backup.js` | Writes, reads, adds and replaces |
| Move tool | `Move data folder.cmd` → `tools/move-data.mjs` | Copies the data elsewhere and points the app at it |

## Saving

- `library.db` is the library. Recording a solve sends `PATCH /api/library` with that solve and writes its row in one transaction.
- Categories, imports and restores send the whole library with `PUT`; the store writes only the rows that differ.
- The CSVs are copies to read. They follow a few minutes behind single solves, and at once after a `PUT`.
- A save based on an old revision gets a 409. For a few named changes the page takes the new library, puts them on top and
  tries again; for a whole library it stops and says so.

To save a new kind of change on its own: add the operation to `applyOps()`, check it in `checkOps()`, write its row in
`append`, and pass it as the third argument of `persist()`. A new field of a solve needs nothing: it goes to `extra`.

## Where it is

CSVs, backups and videos sit beside the app, or where `data-location.json` (`path`) or `CT_DATA` says. The database is in the
same folder unless a sync program such as OneDrive copies it: then it goes to `%LOCALAPPDATA%\QBo\library.db` and
`data-location.json` (`database`) remembers it. A copied half-written database would be damaged; the daily backup, which stays
in the synced folder, is safe to copy. A folder or database that is missing stops the server with a message rather than
starting empty. Storage, in Settings, shows where it is.

The first start with SQLite copies `.cubetracker.json` and its journal in, reads everything back and compares it before using
it. The old files are not touched or read again. They can be deleted once the app has been used for a while.

It needs Node 22.5 or later (22.13 without a flag), which `start.ps1` checks.

## Backups

- **Each day** the app is used, `backups/library-<date>.qbo` keeps the whole library. The last seven stay, and one for each of the last twelve months.
- **Storage → Back up** saves the same file, with the settings, wherever the person wants. The phone's "Everything" is the same format, and each reads the other's.
- **Storage → Restore** adds what is missing, or replaces everything. A copy of the present library goes to `backups/before-restore-….qbo` first; those are never deleted.
- Recordings are files in `videos/` and are not inside. Copy that folder to keep them.
- A `.qbo` file is JSON compressed with gzip.

A CSV has no notes and no real time for a DNF: it is for spreadsheets and other apps, not a backup.

## Starting

Over the local server the page never falls back to an empty library. It keeps asking and says so. Only a 404 (a static host
without the saver) means browser storage. Solves found only in this browser's old copy are offered back through the recovery banner.

`GET /api/status` is the launcher's handshake: version and `capabilities`, a few bytes. When the page starts needing something
new from the server, raise a number in `capabilities` **and** in `start.ps1`; the launcher then replaces an old process.

## Tests

`tests/data-store.test.mjs`, `tests/backup.test.cjs`, `tests/cloud-sync.test.mjs` and `tests/server.test.mjs`.
