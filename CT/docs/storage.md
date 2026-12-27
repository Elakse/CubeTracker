# Storage

How solves reach the disk, where they live, and what happens when something goes wrong.

| Part | Where | Job |
| --- | --- | --- |
| Store | `data-store.mjs` | Snapshot, journal, CSVs, data folder. No HTTP. |
| Server | `server.mjs` | Checks what arrives, then calls the store. |
| Page | `persist()`, `loadLibrary()` in `app.js` | Decides what to send and when to retry. |
| Move tool | `Move data folder.cmd` → `tools/move-data.mjs` | Copies the data elsewhere and points the app at it. |

## Saving

- `.cubetracker.json` is the whole library. `.cubetracker.journal` holds one short line per change since then.
- Recording a solve sends `PATCH /api/library` with that one solve and appends one line. The journal is folded into the library and the CSVs two minutes after the last change (ten at most), at startup, and when the launcher stops the server (`POST /api/flush`). **CSVs can therefore be a few minutes behind while the app is open.**
- Reading always replays the journal, so a crash loses nothing that was confirmed. A half-written last line is ignored.
- Anything without a named change (categories, imports, renames) sends the whole library with `PUT`. So does the save after a failed one.
- A save based on an old revision gets a 409: two windows never overwrite each other.

To save a new kind of change on its own: add the operation to `applyOps()` in `data-store.mjs`, check it in `checkOps()` in `server.mjs`, and pass it as the third argument of `persist()`.

## Starting

Over the local server the page never falls back to an empty library. It keeps asking and says so. Only a 404 (a static host without the saver) means browser storage. Solves found only in this browser's old copy are offered back through the recovery banner.

`GET /api/status` is the launcher's handshake: version and `capabilities`, a few bytes. When the page starts needing something new from the server, raise a number in `capabilities` **and** in `start.ps1`; the launcher then replaces an old process.

## The data folder

By default the data sits beside the app. `data-location.json` (`{ "path": "..." }`, ignored by git) or `CT_DATA` moves solves, CSVs, backups and videos elsewhere. A folder that is missing stops the server with a message rather than starting empty.

`Move data folder.cmd` stops the app, copies everything to `CubeTracker data` in the user folder, checks sizes and hashes, and only then switches. It never deletes the originals. It can be run again after an interruption.

## Tests

`tests/data-store.test.mjs` (journal, crash, undo order, moving) and the PATCH part of `tests/server.test.mjs`.
