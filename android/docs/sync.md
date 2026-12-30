# The phone and the computer

**This is temporary.** The cloud (`../../cloud/README.md`, `data/Cloud.kt`) does the same without both being at home, and
while someone is signed in this one stays silent. Once the cloud is in use, take out: `data/Sync.kt`, `settings/SyncSheet.kt`
and its use in `SettingsPage`, `core/Merge.kt`, the columns `dirty` and `synced` and the table `removed`, `computer`, `computerKey`,
`lastSync` and `revision` in `Prefs`, `tools/bridge.mjs`, `Sync CubeTracker.cmd`, `res/xml/network.xml` (plain HTTP) and this file.

`Sync CubeTracker.cmd` runs `tools/bridge.mjs`. The library's own server answers only to its own computer; the
bridge listens on the home network (TCP and UDP 4174), checks who asks, and passes changes to that server, so
everything the server validates stays validated. It starts the server if it is not running.

**Linking.** The phone asks the network `CUBETRACKER?` over UDP and the bridge answers. The person types the six
digits shown on the computer; the phone gets a random 256-bit key. The computer keeps only its hash, in
`%LOCALAPPDATA%\CubeTracker\phones.json`. The code changes after every use and after five wrong tries.
Traffic is plain HTTP: use it on a network you trust.

**A sync** (`data/Sync.kt`), when the app opens and five seconds after the last change:

1. `GET /library?known=<revision>`: 304 if nothing changed, otherwise the library, with the type of each category.
   `Merge` keeps the computer's order and contents, except what was changed here and not sent yet.
2. `POST /changes {revision, ops}` with what is unsent: `put`, `remove`, `category`, `algSets`, `blindSchemes`.
   409 means the computer changed meanwhile: back to 1.
3. Repeat until there is nothing to send.

**Who wins.** If the same solve changed on both sides, the phone's change stays. New solves are placed by date.
Fields the phone does not know (recordings, flags) are kept. Deleting a category on the phone only hides it there;
deleting it on the computer removes it from the phone. A category solved on the phone before the first link joins
the one with the same name.

**Virtual solves.** The computer's come to the phone as a library of their own. Penalties, notes and removals travel back;
new solves cannot be added to it here. The phone's own virtual solves are never sent: the web app allows one virtual
library, and it is the computer's. They are in the phone's backup file, marked `"device": "phone"`.

**Cube types** travel as the `puzzle` field, which the web app keeps on any category. Without it, a category is 3x3.

**After an update that reads more of the library**, raise `FORMAT` in `data/Prefs.kt` so the phone asks for it whole once.

**Testing without the real library.** The `bridge` step (build.md) serves a copy on port 4194; link the emulator to
`10.0.2.2:4194`. `stopbridge` ends it.
