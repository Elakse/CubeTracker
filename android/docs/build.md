# Building

Needs Android Studio's SDK (platform 36) and Java 17 to 24; both are found on their own. Output goes to
`%LOCALAPPDATA%\CubeTracker\build`, so OneDrive never uploads it.

- `Compilar CubeTracker.cmd -Once` makes `dist/CubeTracker.apk` (release, signed with this computer's debug key).
- `Compilar CubeTracker.cmd` stays open and runs what is asked in `.loop/steps.txt`, one step per line. The file is
  removed when taken; `.loop/build.log` ends with `FINISHED`.
- By hand: `gradlew :core:test`, `gradlew :app:assembleDebug`.

The signing key is `%USERPROFILE%\.android\debug.keystore`. An update must carry the same key as the installed app.

| Step | Does |
|---|---|
| `doctor` | Lists the tools found |
| `test` | Tests of `core` |
| `build` / `release` | `dist/CubeTracker-debug.apk` / `dist/CubeTracker.apk` |
| `install` / `installrelease` | Installs in the emulator, starting it if needed |
| `phone` / `phoneinstall` | Finds the paired phone over wireless debugging / installs `dist/CubeTracker.apk` on it, keeping its data |
| `phonedebug` | Installs the debug app on the phone, keeping its data; the first of each day leaves a copy of the library inside the app |
| `phoneui` | Runs `.loop/ui.txt` on the phone. Only with its owner's permission; it stops if another app is in front |
| `phonepair` | Waits for the phone to scan a pairing QR; `.loop/pair.txt` has its name and password |
| `seed` | Copies the web library into the emulator; the next `open` imports it |
| `ui` | Runs `.loop/ui.txt` and prints the app's log |
| `bridge` / `stopbridge` | A phone link over a copy of the library |
| `stopemu` | Closes this app's emulator |

`ui.txt` takes `open <route> [dark|light [tilt]]` (tilt from -1 to 1 holds the pieces turned), `launch` (as from the home screen),
`gravity x:y:z` (the emulator's own tilt; `0:0:9.8` is lying flat), `tap x y`, `hold x y ms`, `swipe x1 y1 x2 y2 ms`, `drag` (the same after holding), `film <name> <seconds>` and `develop` once it is over, `key`, `text`, `wait ms`,
`screen <WxH dpi>` or `screen reset`, and `shot <name>` (to `.loop/shots`). `insight-<topic>` opens a screen of Insights. `timer`, `virtual` and the made-up libraries change the open library: on the real phone, tap instead. Routes are in `ui/Preview.kt`: `timer`,
`stats`, `ranks`, `solves`, `solve`, `train`, `case`, `round`, `blind`, `letters`, `settings`, `appearance`, `haptics`, `video`,
`categories`, `virtual`, `debug`, `solver` (the scan), `check` (a cube already scanned), `intro`, `intro-<milliseconds>` (stands still there),
`reward-<effect>`, `reward-unlock-<level>`, and `stats-<level>`, `stats-<level>-rusty`, `ranks-<level>` (made-up libraries, `-2x2` or `-4x4` at the end for another cube; level 0 is 137 solves). They exist only in debug builds. A Pixel 9 Pro is `screen 1280x2856 495`.

The emulator is a virtual phone of its own, `QBo_Phone`, made the first time in `%LOCALAPPDATA%\CubeTracker\avd` with the settings of the first one on the computer, so other projects can keep theirs open. If it closes at once, a hung copy of it still has it: close that `qemu-system` in the Task Manager.
