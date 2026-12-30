# The library, everywhere

The computer, the phone and the cloud keep the library in SQLite, and describe a change in the same way.

## Records: what travels

One record is one category, one solve or one document. The latest `updated` wins, whole; removing something is also a change.

```json
{ "type": "category", "id": "…", "updated": 1798640000000, "data": { "name": "3x3", "pos": 0, "kind": "physical", "puzzle": "3x3", "archived": false } }
{ "type": "solve", "id": "…", "category": "…", "updated": 1798640000000, "data": { "seq": 1798639999000, "rawMs": 9410, "penalty": "", "scramble": "…", "date": "2026-12-30T12:00:00.000Z", "note": "" } }
{ "type": "doc", "id": "algSets", "updated": 1798640000000, "data": [ … ] }
{ "type": "solve", "id": "…", "category": "…", "updated": 1798640000001, "removed": true }
```

- `kind` is `physical` or `virtual`. A virtual library made on the phone also says `"device": "phone"`; the computer keeps
  it out of sight, because it shows one virtual library.
- `seq` orders the solves of a category: their date in ms, or right behind the one before when that is not possible. Two
  devices that were apart agree on the order without talking.
- `updated` only grows for each record, whatever the clock of a device says.
- A device keeps the fields it does not know and sends them back.
- Documents are `algSets` and `blindSchemes`.

Written by `data-store.mjs` (`pending`, `mergeRecords`) and `android/core/.../Records.kt` with `Database.records` and `merge`.

## On the computer: `library.db`

| Table | Holds |
| --- | --- |
| `categories` | `id, name, pos, kind, puzzle, file, archived, device, updated, rev` |
| `solves` | `id, category, seq, rawMs, penalty, scramble, date, note, video, extra, updated, rev`. `extra` is JSON with any other field |
| `moves` | The turns of a virtual solve, apart because they are most of the size |
| `docs`, `removed`, `meta` | Documents; what was removed and when; the revision and the state of the sync |

`rev` above 0 is what the cloud has not seen. `PRAGMA user_version` is the schema's version: raise it with each change and
migrate in `openDatabase`.

## On the phone

`data/Database.kt`, version 3: the same columns, with `unsent` in place of `rev`, `place` in place of `seq` (its own `seq`
is a plain count for the screens), `replay` for the turns and `gone` for `removed`. `dirty` and `synced` belong to the sync over WiFi and leave with it.
