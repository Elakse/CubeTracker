# QBo for Android

The web app (`../CT`) as a native Android app: Kotlin, Compose, its own OpenGL cube. It is called QBo; the folders and
scripts keep the project's first name, CubeTracker. It shares the library with the computer over the home network. Everything about the app lives in this folder;
nothing here changes `CT/`, though each build takes the pictures of the ranks from `CT/assets/ranks`.

| To… | Do this |
|---|---|
| Build the installable app | Open `Compilar CubeTracker.cmd` with `-Once`, or see [build](docs/build.md). It lands in `dist/CubeTracker.apk` |
| Link the phone and the computer | Open `Sync CubeTracker.cmd`, then Settings → Sync on the phone |
| Work on it with an agent or by script | [docs/build.md](docs/build.md): one window builds, runs and photographs the app on request |

## Documentation

- [docs/architecture.md](docs/architecture.md) — modules, where each thing lives, how data flows
- [docs/design.md](docs/design.md) — the visual rules every screen follows
- [docs/guides.md](docs/guides.md) — how to add a setting, a screen, a rank, an effect, a cube, an icon
- [docs/sync.md](docs/sync.md) — how the phone and the computer agree over WiFi, until the cloud replaces it
- [../cloud/README.md](../cloud/README.md) — accounts and sync through the cloud: ready, not connected
- [docs/build.md](docs/build.md) — building, testing, screenshots, releases

Keep these files true: a change that makes a sentence here false includes fixing that sentence.

## Decisions worth knowing

- `com.elakse.cube` is the permanent application id. The visible name can change; the id cannot.
- Android 13 is the minimum.
- The ranks are rendered pictures shared with the web app. New ones there reach the phone with the next build.
- The phone has a virtual cube of its own, turned by touch. Its library is built in and stays on the phone: the
  web app's saver accepts a single virtual library. The computer's virtual solves are shown as another one, never mixed.
- Every library is for one kind of cube: 2x2, 3x3 or 4x4 (`Puzzle` in `core/Model.kt`), each with its own ranks. The virtual cube, the Trainer and Blind are a 3x3.
- Videos stay on the device that filmed them, and leave the app only with the time and the logo in the picture (`video/Exporter.kt`).
- The cubes carry no brand logos.
