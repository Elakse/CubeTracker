# CubeTracker: production review and decision log

Reviewed October 31, 2026. This is a working backlog for Alejo and future agents. It records findings and possible work; it does not approve implementation.

The app has a solid personal-use foundation, but the current folder is not a clean public release. The main blockers are separating personal content from distribution, making storage and recovery reliable at the current library size, defining one settings system, and deciding which platforms the release actually supports. Accounts are a product choice, not a prerequisite for releasing a useful timer.

## How to use this document

Pick an issue by ID, discuss its decision, then update that issue before implementing it. Example: “Let's work through CT-13. Discuss the options first; don't implement yet.”

Every issue starts **Open / not approved**; the table shows what the December 2026 pass changed. Recommendations are proposals. The only product requirements already fixed here are those Alejo explicitly requested: preserve the local branded cubes, use his current selected preferences as the baseline for defaults, provide one settings export/import file across the app, support restoring defaults, and make help useful without a wall of text.

For an issue we discuss, append:

```text
Decision:
Approved scope:
Out of scope:
Dependencies:
Implementation status: Not started / In progress / Implemented / Verified / Deferred
Verification evidence:
Remaining work:
Decision date:
```

Use **Verified** only when the completion criteria have actually been checked. Preserve rejected options and the reason when that context will prevent a future agent from reopening the same debate. Add new issues with new IDs; don't renumber existing ones.

## Scope and evidence

- Reviewed the current working tree, including existing uncommitted changes. Git HEAD was `2b0cd22956a90f602486c8b676a0bc1c1ef60b6d` (`Virtual cubing`); this is not a review of only that commit.
- Inspected the app shell, application controller, cube engine, virtual timing, Trainer data, library, Insights, renderer, environments, shared controls, local server, launchers, documentation and test setup. Vendored libraries were inventoried; they were not independently audited line by line.
- Read the saved preferences from the existing Edge tab at `http://127.0.0.1:4173/#timer` without changing them. The sanitized snapshot appears below.
- Ran the six test files in the current `npm test` script plus `tests/library.test.cjs` and `tests/insights.test.cjs`: **83 passed, 0 failed, 0 skipped**. The server tests used a separate temporary workspace. No personal solves were created, changed or deleted by this review.
- Ran small in-memory probes for CSV metadata loss, HTTP suffix-range handling and flagged-scramble record eligibility. All three findings were reproduced.
- Did not run the screenshot-writing browser suites, a fresh-install walkthrough, a mobile/device performance matrix, a penetration test, a deployed cloud service, or a repository-history/remote-publication audit. No deployment or account changes were made.
- Only this review document was added. Existing application changes and data remain outside this review's edits.

Source references below use repository-relative paths and current line numbers. Those numbers will move as work proceeds; the function names are the more durable references.

## What is already worth keeping

- `assets/core.js` and `assets/virtual.js` share important logic between browser and server. Avoid creating competing implementations.
- Library and Insights expose component interfaces with injected context and cleanup. This is a useful pattern for extracting more of `app.js`.
- The server binds to loopback, checks Host and mutation origins, restricts served assets, validates many inputs, serializes library writes, and rejects stale revisions.
- Individual files are saved through temporary-file replacement. Category CSVs keep the previous version, and failed writes can retain browser recovery data.
- The random-state generator runs in a worker and verifies its result. Fallback practice scrambles are visibly flagged.
- Virtual timing follows accepted input rather than waiting for animation. Reconstruction validation and archive compatibility already have coverage.
- The renderer already has reuse, disposal, quality levels, fallback paths and pixel budgets. Performance work should build on those, not assume none exist.
- Runtime scripts, fonts and dependencies are local. There is no implemented account system or cloud sync in the reviewed application.

## Decision map

**P1:** resolve before the affected public release. **P2:** important hardening or maintainability work. **P3:** useful follow-up. A conditional P1 becomes a blocker only if we choose that feature or distribution model.

| ID | Topic | Priority | State |
| --- | --- | --- | --- |
| CT-01 | Define the release target | P1 | Open |
| CT-02 | Separate personal data and release contents | P1 | Done 2026-12-30: out of the repository and its history |
| CT-03 | Preserve branded cubes locally, exclude them publicly | P1 | Done: invented emblems, see cube-logos.md |
| CT-04 | Asset rights, dependency notices and app license | P1 | Partly done: `LICENSE.md`, `THIRD_PARTY.md`; some origins to confirm |
| CT-05 | File structure and navigation | P2 | Open |
| CT-06 | Split the application controller by responsibility | P2 | Open |
| CT-07 | Explicit module contracts and shared registries | P2 | Open |
| CT-08 | Choose authoritative storage for each platform | P1 | Done: SQLite, see library-schema.md |
| CT-09 | Transactional saves and complete recovery | P1 | Done: SQLite, see storage.md |
| CT-10 | Full workspace backups and restore | P1 | Done, except recordings: see storage.md |
| CT-11 | Video durability, retention and camera behavior | P1 | Open |
| CT-12 | One versioned settings system | P1 | Open |
| CT-13 | Turn Alejo's current selections into defaults | P1 | Open |
| CT-14 | Unified settings export, import and reset | P1 | Open |
| CT-15 | Accounts and optional cloud sync | Decision / conditional P1 | Ready, not connected: `cloud/README.md` |
| CT-16 | Security boundaries for local and hosted releases | P1 for hosted; P2 for local | Open |
| CT-17 | Complete validation and safe CSV exports | P2 | Open |
| CT-18 | Video range and asset response bugs | P2 | Open |
| CT-19 | Large-library save performance | P1 | Done: one change per save |
| CT-20 | Analytics and long-list performance | P2 | Partly done |
| CT-21 | Graphics memory and work scheduling | P2 | Partly done |
| CT-22 | Startup and stalled-operation behavior | P2 | Done |
| CT-23 | Reproducible tests and release checks | P1 | Open |
| CT-24 | Browser, mobile and install support | P1 | Open |
| CT-25 | Keyboard access and accessibility | P1 | Open |
| CT-26 | Replace the current guide with useful help | P2 | Done |
| CT-27 | Operational errors and privacy-respecting diagnostics | P2 | Open |
| CT-28 | Reliable project docs and maintenance procedures | P2 | Open |
| CT-29 | Practice-scramble flags and personal records disagree | P2 | Open |
| CT-30 | Modular solve imports and explicit format support | P2 | Open |

## Findings and options

### CT-01 — Decide what “production” means

**Finding:** The current product is a local HTML/CSS/JS app with an optional Node server and Windows launchers. A hosted browser app, downloadable local app and Android app have different persistence, permission and packaging requirements. There is no production build or deployment configuration in `package.json`.

**Options:** Release a local desktop tool first; release a browser app first; or maintain multiple packages over shared application logic.

**Recommendation:** Choose one initial target and supported browser/device list. Retain portable core logic so the second platform does not require a rewrite. A framework migration is not inherently required.

**Decision to make:** Who is the first release for, how do they open/install it, and must it work offline or across devices?

**Done when:** A short release contract defines installation, storage, supported devices, offline behavior and whether accounts exist. All conditional issues below can then be scoped against it.

### CT-02 — Personal data is mixed with distributable files

**Evidence:** Git tracks `.cubetracker.json`, personal category CSVs, prototype output under `Claude outputs/`, and numerous screenshots/test artifacts. `.gitignore` currently excludes videos, backups and a few generated paths, but not the personal manifest or category CSVs. The manifest was about **14.6 MB** at review time. `server.mjs:12` puts writable data alongside the application.

**Impact:** Sharing the folder or repository can include personal history. Shipping a static directory can expose files that the current Node server deliberately refuses to serve. App updates and data also compete for the same filesystem location.

**Options:** Separate application and user-data directories; generate a release from an explicit allowlist; or publish a separately prepared source snapshot/repository.

**Recommendation:** Separate user data from application files and generate an allowlisted release. Keep developer tools, screenshots, private assets and real solves outside that artifact. If source is public, review its contents and history separately. Adding a tracked file to `.gitignore` does not untrack it or erase past commits; [Git documents that distinction](https://git-scm.com/docs/gitignore/).

**Decision to make:** Public executable/site only, public source too, or both? Any history cleanup is separate work requiring explicit approval and a verified backup.

**Done when:** A clean release starts with no personal solves or identifiers, the release-content check rejects private files, and local history remains intact after installation/update.

### CT-03 — Keep the cubes; separate the brand decals

**Evidence:** `assets/cube-realistic.js:1839` selected the brands' logos from the model itself. `server.mjs:534` onward explicitly serves both logos. (Those files are gone since 2026-12-30). Branding is coupled to rendering rather than a release asset profile.

**Recommendation:** Keep the cube models and materials, give the public profile a neutral center cap, and load Alejo's existing decals from a private local asset pack. The release generator should exclude the original logo files and any branded previews. Prefer a small declarative asset manifest over executable third-party plugins.

**Branch answer:** Use short-lived branches for implementation if useful. A permanent “personal” and “release” branch would create ongoing merge work and does not remove assets from their shared history. One maintained codebase with separate asset profiles is the cleaner default. If the current repository itself must stay private, an allowlisted public snapshot/repository is another option.

**Decision to make:** Blank centers or an original CubeTracker decal publicly? Should private artwork be loaded automatically only in Alejo's local package or selected through a local setting?

**Done when:** Public installation and network requests contain no excluded logos; local branded cubes still render correctly; public screenshots/loading sprites are also checked; public source/history is handled separately if included.

### CT-04 — Rights inventory is incomplete

**Finding:** MIT notices for cubejs and Three.js and OFL notices for fonts are present. There is no first-party app license at the repository root. Source/redistribution evidence for every HDR, supplied normal/texture, fingerprint input, audio cue and generated derivative is not collected in one place. A filename suggesting a familiar asset provider is not license evidence. Trainer comments cite SpeedCubeDB; distinguish move sequences from copied descriptions, diagrams and a compiled dataset.

**Why it matters:** Logos can involve trademark and copyright concerns. Removing the decals is a sensible release design choice, but it is not a legal finding that every remaining visual is cleared. Copyright and trademark protect different interests; see the [USPTO explanation](https://www.uspto.gov/trademarks/basics/trademark-patent-copyright). The [U.S. Copyright Office](https://www.copyright.gov/help/faq/faq-fairuse.html) also explains permission and why changing artwork alone does not establish ownership. These are general references, not clearance for Argentina or every release market.

**Recommendation:** Maintain an asset register containing original source, author, license/version, retrieval evidence, permitted redistribution, required attribution, and derivatives. Include a third-party notices file in distributed packages, not just in development. Choose an app license deliberately if publishing source. Review the app name/branding and intended markets before commercial distribution.

**Decision to make:** Open-source license, source-available terms or closed distribution? Which assets should be replaced if their provenance cannot be established?

**Done when:** Every shipped asset has a documented redistribution basis and required notices are included. Unverified assets are replaced or excluded.

### CT-05 — Give application, assets, data and tooling clear homes

**Finding:** `assets/` contains application code, CSS, vendor code, HDRs, sound, artwork and artwork-edit notes. The root also holds personal data and launchers; `tests/package/` is an unpacked dependency fixture. There are useful topic docs but no architecture/navigation index.

**Recommendation:** Organize by responsibility and feature. A possible target is `src/app`, `src/features/{timer,trainer,library,insights,cube}`, `src/domain`, `src/storage`, `src/ui`, `public`, `server`, `tools`, `tests` and `docs`. Keep writable user data and private artwork outside the public asset tree. This is a proposed direction, not a requirement to create every directory now.

**Decision to make:** A minimal reorganization retaining the no-build workflow, or a small build step that also prepares release profiles? Avoid moving everything before boundaries are agreed.

**Done when:** A new agent can locate a feature, shared control, business rule, persistence adapter and test without searching a monolith. Moving files cannot accidentally expand what the server publishes.

### CT-06 — `app.js` owns too many jobs

**Evidence:** `assets/app.js` is roughly 6,000 lines and 280 KB. It owns preferences, persistence/recovery, navigation, HTML templates, Trainer UI, cube lifecycle, camera capture, video storage, timer input, imports, dialogs and global event routing. `style.css` is similarly broad. `server.mjs` combines transport, validation, library writes, media and developer calibration.

**Impact:** Small feature changes can affect unrelated state and cleanup. Testing the timer currently requires loading and instrumenting the whole application source (`tests/timer.test.cjs:101`).

**Recommendation:** Extract along existing responsibility boundaries: settings, workspace persistence, physical timing, Trainer controller, media capture/storage, cube presentation, and shared dialogs/navigation. Keep pure calculations in domain modules and retain the existing Library/Insights injected-context pattern. Split styles along those same boundaries while keeping shared tokens and controls centralized.

**Decision to make:** Prioritize the settings/storage extraction because it directly supports release requirements, or isolate timer/media first? Avoid a simultaneous rewrite of features and framework.

**Done when:** Each extracted feature has a small public interface, no implicit dependency on unrelated controller locals, explicit cleanup, and behavior equivalent to the current app.

### CT-07 — Make module dependencies and feature capabilities explicit

**Evidence:** `CTU.html:28` onward relies on ordered classic scripts and globals such as `CT`, `CTVirtual` and `CT_ENVIRONMENTS`; the renderer is an ES module that still reads those globals. Cube model IDs, quality choices and lighting limits are duplicated across UI, renderer and server. The launcher/server “environments” capability number also covers unrelated additions.

**Recommendation:** Move gradually toward explicit imports and a composition entrypoint. Use shared data definitions for public model/quality/settings metadata and validation limits. Keep actual rendering implementation separate from metadata. Give capabilities meaningful names or an API/schema compatibility version. Extend the existing category registry when adding puzzles; don't copy the timer/library for each puzzle.

**Decision to make:** Native ES modules or a lightweight bundler? Also decide whether future puzzles are real scope now; modularity should not become a generic plugin framework with no users.

**Done when:** Adding a setting/model does not require manually synchronizing several unrelated lists, and missing dependencies/unsupported capabilities fail clearly.

### CT-08 — Define one authoritative store per runtime

**Evidence:** Library state is in `.cubetracker.json` with CSV projections in server mode; standalone mode stores the whole workspace in `localStorage`; connected-folder mode adds another writer. Videos use either disk or IndexedDB. Preferences always use browser storage (`app.js:449`). Lighting calibration writes source (`server.mjs:65`).

**Impact:** “Keep the folder together” does not preserve browser-only preferences. Different hostnames, ports and browser profiles have separate settings. A temporary API failure at startup silently selects a different storage path (`app.js:5891`), which can leave users working in a disconnected copy.

**Options:** For a browser release, use IndexedDB for structured local data and blobs, with explicit backups and optional sync. For a desktop/server package, use an application data directory with transactional database storage or a carefully specified file store. SQLite is an option for a local package, not a requirement for the web client.

**Recommendation:** Define repository interfaces for workspaces, settings and media; implement only the adapters required by CT-01. Make the active storage mode explicit. Do not treat a transient local-server outage as permission to silently switch the user's primary store. Browser storage quotas/eviction still require backup design; see [MDN](https://developer.mozilla.org/en-US/docs/Web/API/Storage_API/Storage_quotas_and_eviction_criteria).

**Decision to make:** Browser-first, disk-first or both? Is connected-folder mode a supported product path or an advanced export feature?

**Done when:** Every runtime has a documented source of truth, cross-mode migration preserves metadata and media, storage failures are visible, and settings survive the promised move/update flow.

### CT-09 — Atomic files are not an atomic workspace

**Evidence:** `server.mjs:293` writes changed category CSVs sequentially, then replaces the manifest. `atomic()` replaces one file at a time; it does not create a workspace transaction. CSV backups are single previous copies. `saveFolder()` (`app.js:749`) writes CSVs and the manifest separately. Server revision checks and connected-folder manifest comparisons already help prevent ordinary stale writes.

**Impact:** A crash/disk error can leave different file generations. The manifest remains authoritative, but exported CSVs can disagree with it. Corrupt manifest handling does not include automatic validated restore. Two connected-folder writers also have a check-then-write race rather than a shared lock/transaction.

**Recommendation:** Use a transactional store or explicit journal/generation commits. Treat CSVs as derived exports with repair/rebuild rules. Keep validated, versioned manifest backups and a recovery path for interrupted writes, corrupt data and disk-full errors. Preserve the current conflict protection.

**Decision to make:** Transactional database versus strengthening the current file format? Define the expected durability guarantee before choosing an implementation.

**Done when:** Failure injection at every save stage leaves one recoverable authoritative generation. Recovery includes Trainer data, notes, physical DNF times, archives and media links; it does not rely solely on CSV re-import.

### CT-10 — CSV export is not a full backup

**Reproduced:** Exporting and re-importing a physical DNF with `rawMs: 12340`, a note and `invalidScramble: true` produces `rawMs: 0` and omits the note and warning flag. `core.js:281` deliberately exports only four ordinary columns. Virtual CSVs preserve additional reconstruction data, but still do not represent the entire workspace. Settings, Trainer progress/alternatives and video bytes are also outside ordinary CSV.

**Recommendation:** Keep CSV for interoperability, and add a versioned complete workspace backup/restore. A single archive can contain manifest/settings/media with a content index; a lighter backup can omit videos explicitly. Show what is included before export. Validate and preview restore, create a pre-restore backup, then commit it as one operation. The current recovery dialog (`app.js:5653`) only offers per-category CSV downloads and should offer complete recovery too.

**Decision to make:** One complete archive, or separate “Workspace backup” and “Workspace backup with videos”? Merge and replace should be explicit separate restore choices.

**Done when:** A fresh installation restores exact IDs, notes, flags, raw DNF times, algorithms, training stats, settings, reconstructions, archives and included recordings. CSV remains compatible and is labelled accurately.

### CT-11 — Video needs its own durability and privacy lifecycle

**Evidence:** `app.js:3657` stores a clip asynchronously, then attaches its metadata in another deferred save. `beforeunload` (`app.js:4237`) checks `dirty` and timer activity but not the full video job/tail lifecycle. Recording accumulates chunks in memory; the 512 MB limit is enforced when uploading. “Keep under” filters completed solve duration, not maximum recording length, and DNFs are always kept. Deletion timers/errors are browser-memory based (`app.js:3688`). Camera warming can persist across screens; startup invokes it when recording is enabled.

**Impact:** Closing after a solve can lose a pending clip or leave an orphan file. Long attempts can consume memory before hitting the upload limit. Browser closure can cancel scheduled deletion; swallowed delete errors can retain files. Current saved settings enable recording, and a missing/denied camera blocks physical timer start through `cameraReadyForAttempt()`.

**Recommendation:** Track capture, pending upload and metadata commit as a durable job lifecycle; distinguish “solve saved” from “clip saved.” Add a real capture ceiling, total-storage visibility, retry and orphan cleanup with safe retention. Keep recording local by default unless cloud media upload is separately chosen. Keep microphone capture off as today.

**Decision to make:** How should recording-enabled defaults activate on a new device? Prefer explicit camera activation/permission and an obvious “continue without video” path, while preserving Alejo's chosen recording preference. Decide whether navigation/backgrounding stops the warm camera or retains it with a visible indicator.

**Done when:** Close/reopen during tail capture/upload, camera denial/disconnection, full storage, failed metadata saves, Undo and interrupted deletion all have tested outcomes. No clip is shown as saved before its durable commit.

### CT-12 — Create one settings model

**Evidence:** `app.js:211` defines many defaults; `app.js:338` merges saved preferences and runs scattered repairs; `cube-play.js:19` owns additional defaults/binding rules; lighting defaults/calibrations live elsewhere. Preferences also contain ephemeral workspace selections and derived milestone state. `savePref()` silently catches storage failures.

**Recommendation:** One versioned settings definition covering defaults, validation, migration, persistence, export and reset. Features can own subsections while using the same service. Separate transferable preferences from device state, workspace references and derived history. Use ordered migrations and normalized types rather than spreading arbitrary saved JSON over defaults. Provide save failure feedback and an intentional multi-window policy.

**Decision to make:** Which settings are global, per-workspace or per-category? Appearance can remain a convenient shortcut into the same settings model; one model does not require one enormous dialog.

**Done when:** All settings, including virtual keybindings, move speed and lighting overrides, use the same service. Corrupt/old values recover predictably; saving cannot silently fail; settings migrations never modify solves.

### CT-13 — Preserve the current selections as release defaults

**Verified:** The live preferences differ from current code defaults. For example, the code starts with system/forest/standard/cabin and inspection off, whereas Alejo currently uses dark/ocean/UV/cinematic/Studio small 08 with inspection and voice on. The virtual defaults also differ from the live modifier bindings and zoom.

**Requirement:** Use the sanitized live snapshot below as the proposed baseline, not whatever happens to be hardcoded today. Preserve all current lighting calibrations already stored in `assets/environments.js` as factory appearance data unless deliberately changed later. The current selected calibration is `studioSmall08` / `uv`.

**Boundaries:** Do not ship Alejo's camera device ID, active category UUID, Trainer-set UUID, per-category milestone map, solves or migration bookkeeping as universal preferences. Resolve defaults by meaning rather than copying generated IDs. The selected Trainer set was verified against the local manifest as **OLL**, built-in key `oll`, with 57 cases; that semantic key should determine selection in a fresh workspace.

**Decision to make:** Are cinematic graphics and recording-enabled defaults applied literally to every device, or does the product offer an explicit first-run compatibility/camera choice? This is a tradeoff to approve; an agent must not quietly replace Alejo's requested defaults with “safer” ones. Also define whether restoring defaults means the current app version's factory profile or a saved custom profile.

**Done when:** A clean profile matches the approved snapshot throughout the app. Existing users keep their explicit choices across upgrades. Device-bound IDs and personal references are absent from the release defaults.

### CT-14 — One settings file; clear import and reset semantics

**Finding:** The app has solve CSV import/export, but no unified settings import/export or whole-app restore-defaults flow. The virtual keyboard has its own binding reset, and lighting has a renderer reset with different semantics.

**Recommendation:** Export one versioned `.cubetracker-settings.json` file covering every transferable preference, including appearance, timer, analytics preferences, video preferences, Trainer, virtual controls and user lighting overrides. Keep solve/workspace backups separate in purpose, even if they can include that same settings payload. Include a format identifier, schema version and creation metadata; schema controls the content, not an arbitrary object dump.

**Import flow:** Parse and validate the entire file, check supported versions and references, show a concise change preview, preserve a rollback copy, then apply once. Reject invalid/future-incompatible files without partial writes. Define missing-field behavior, unknown-field behavior and merge versus replace. Reconfigure live features through the settings service after commit. Camera permission itself cannot be imported.

**Reset flow:** Whole-app reset restores the approved factory profile while preserving solves, training history and recordings. Optional per-section reset is useful if it calls the same definitions. A separate “save my preset” feature can follow later; it should not redefine factory defaults accidentally.

**Decision to make:** Whole-profile replace by default or user-selectable sections? Does reset retain the last selected category as navigation state? How should absent private assets map to public ones?

**Done when:** Export/import round trips across clean installations; keybindings and lighting survive; a bad file changes nothing; reset clears overrides and uses the approved defaults; settings actions never erase user data or start camera capture without the approved activation flow.

### CT-15 — Accounts are optional; sync is substantial work

**Finding:** There is no authentication, user identity, cloud database, tenant boundary or synchronization protocol. The local server owns a single library. It should not become a shared cloud backend merely by adding a login screen.

| Option | Benefit | Work and tradeoff |
| --- | --- | --- |
| No account | Fast offline use, minimal operations and personal-data collection | Backups/transfers are the user's responsibility unless another backup method is provided |
| Optional account and sync | Guest use plus multi-device continuity | Auth, isolation, conflict handling, offline queue, migrations, deletion/export and ongoing service costs |
| Account required | A consistent online identity | Sign-in friction and an account/service dependency for a timer |

**Recommendation:** Keep guest/local use. Add optional accounts only if cross-device continuity is part of the first release. Separate solves/settings synchronization from video uploads, which have different cost and privacy implications. Define per-device camera/graphics settings versus synced preferences.

**Decision to make:** Do users need cross-device history, backup, sharing or competition features? Which data synchronizes, and should deletions propagate? How are guest data and existing cloud data merged?

**Done when:** If accounts are chosen, account lifecycle, recovery, sign-out behavior, guest migration, account deletion/export and offline conflict rules are specified and tested. Every server-side record/media request enforces ownership. A managed identity provider is an option; do not build password handling casually. If accounts are deferred, record that decision and keep local use fully supported.

### CT-16 — Keep local security boundaries; design hosted security separately

**Evidence:** `server.mjs:105`, `408` and `576` implement origin/Host/loopback checks. There is no user authorization. Library and videos are readable to an eligible local client. The mutation origin helper also accepts requests without Origin, which is reasonable for local tools but is not authentication. Static responses have `nosniff` and referrer restrictions, but no explicit Content Security Policy. Calibration writes application source.

**Recommendation:** Retain loopback-only behavior in local distribution. Document the trust boundary; consider a per-install local capability token if the release threat model requires restricting other local clients. Disable the source-writing calibration endpoint in normal releases. For hosting, create authenticated APIs with per-owner authorization, HTTPS, request/resource limits, private media access, secret handling and backup controls. Do not expose the existing single-user server as-is. [OWASP recommends checking permissions on every request](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html).

**Decision to make:** Local-only threat model or a hosted service? Is the lighting studio a developer tool or an end-user feature? If it ships, its edits belong in settings/data rather than source code.

**Done when:** The chosen distribution has explicit allowed callers and data owners; private media cannot cross accounts; developer mutation routes are absent or separately protected; header policy is tested against workers, dynamic imports and current rendering needs. This review did not establish an exploitable XSS or a production cloud security posture.

### CT-17 — Finish schema validation and handle spreadsheet formulas

**Evidence:** Server validation covers many fields, but `s.id` is checked only as a string, duplicate solve IDs are not rejected, notes/original dates/extra solve fields are not normalized into an allowlisted shape, and some Trainer relationships/statistical ranges are unchecked (`server.mjs:232`, `293`). IDs also select video storage. CSV import preserves unsupported scramble text; `csvEscape()` only quotes/escapes it.

**Reproduced:** An imported scramble `=1+1` survives export as a formula-looking cell. The app is not executing it as JavaScript; opening that CSV in spreadsheet software creates the risk described by [OWASP's CSV injection guidance](https://community.owasp.org/attacks/CSV_Injection).

**Recommendation:** Share explicit schemas at every input boundary: API, settings/workspace import and stored-data loading. Enforce unique IDs, meaningful bounds, field types, relationship integrity and format versions. Keep imported text as data. Offer a spreadsheet-safe CSV policy that does not silently corrupt cube notation or archival round trips; exact backup should use the structured backup format.

**Decision to make:** Strict rejection versus a repair preview for legacy records? Is ordinary CSV intended for exact interchange, spreadsheet use, or two clearly labelled export modes?

**Done when:** Malformed/null/nested/oversized/duplicate-ID inputs fail before writes. Notes and identifiers have clear bounds; legacy data is migrated without loss. Formula payloads are inert in the supported spreadsheet export workflow.

### CT-18 — Fix two transport edge cases

**Reproduced video bug:** `serveVideo()` (`server.mjs:186`) handles `bytes=-4` incorrectly. For a 16-byte file it calculates the suffix start, then overwrites the end with `4`, returning **416** instead of **206 / bytes 12-15/16**. Explicit `bytes=4-9` works. The current test covers the latter only.

**Source-confirmed asset bug:** The allowlist includes `plastic_0010_roughness_2k.jpg` and `plastic_0010_color_2k.jpg`, but the response MIME map (`server.mjs:556`) omits `.jpg`. Passing an undefined Content-Type to Node's response writer prevents these from being served correctly through that path. The test's MIME expectations include JPEG, but those dynamically addressed texture files are not covered by its current asset traversal.

**Recommendation:** Correct the range branches and use a shared MIME/asset manifest for allowed release assets. Audit runtime-resolved textures, worker imports and font URLs against the real server, not only a permissive test server.

**Decision to make:** No product decision needed; implement as focused fixes when approved.

**Done when:** Explicit, open-ended, suffix, invalid and HEAD video requests behave correctly; all runtime assets return the expected content type via the actual packaged server.

### CT-19 — Stop saving the entire library for every small change

**Evidence:** `persist()` (`app.js:669`) serializes all categories/alg sets, and the API returns the full saved library. `save()` reads/validates the manifest and regenerates CSV text for every active category, even when one note or penalty changed. The current workspace had **37,983 active solves**, a **14,612,020-byte JSON manifest** and about **11.1 MB of generated CSV text**.

**Measurement:** A single Node probe on this computer took about **35 ms** to stringify the manifest and **117 ms** to export all active CSVs. This excludes filesystem writes, JSON parsing, validation, response serialization and browser work; it is not a browser performance benchmark. Full saves also approach the API's 60 MB limit as history grows. The browser recovery path attempts the same complete state in `localStorage`, whose small quota is already below this library's size.

**Recommendation:** Save changed records/collections rather than the whole workspace, and return revision/acknowledgement data instead of echoing history. If retaining files temporarily, coalesce writes, track dirty categories, serialize immutable snapshots and keep CSV generation out of the input-critical path. Use asynchronous structured storage for large browser data; [MDN explains the synchronous nature of Web Storage](https://developer.mozilla.org/en-US/docs/Web/API/Web_Storage_API).

**Decision to make:** Incremental file persistence or database transactions under CT-08/09? Define expected history size and acceptable save/input latency.

**Done when:** Adding one solve or editing one note does not process unrelated history. Benchmarks cover the current library and larger synthetic libraries, including API outages and recovery without sufficient localStorage space.

### CT-20 — Bound statistics work and long-list growth

**Evidence:** `core.js:312` computes rolling averages by repeatedly slicing and sorting windows; `insights.js:106` rescans candidate windows for best averages. Library selection filters/sorts the selected history. Both library and timer list incrementally add rows but do not recycle old ones, so a long scroll can eventually build a very large DOM. Existing caches and incremental record profiles already improve common paths.

**Recommendation:** Measure whole-screen latency before changing algorithms. Reuse record profiles and cached derived series by data revision/range; use incremental rolling windows where worthwhile. Cap plotted point counts without changing summary values. Consider row virtualization once measured list size warrants it, preserving keyboard navigation and selected-row behavior.

**Decision to make:** Which history sizes and devices must remain responsive? Avoid replacing readable calculations with complex caching without evidence.

**Done when:** Overview/Insights, search, penalty edits and deep scrolling meet explicit budgets on large synthetic histories, including DNFs, missing dates and reconstructions. Rendered row count stays bounded if virtualization is adopted.

### CT-21 — Put a lifetime and budget on graphics caches

**Evidence:** The asset directory totals about **185.6 MB**; several HDRs are roughly 24–26 MB each. `ENV_CACHE` (`cube-realistic.js:353`) retains decoded environments indefinitely; `GEOMETRY_CACHE` (`:807`) and shared maps also persist. Failed environment promises remain cached. `warmCubeStudio()` (`app.js:4414`) imports/prepares every model even when the selected cube is standard. The initial busy check does not cancel the entire subsequent warm-all run when a solve begins. There are already slot reuse, cleanup and cinematic pixel budgets worth retaining.

**Impact:** Package size is not the same as initial download, but switching environments can accumulate substantial decoded memory. A 4096×2048 RGBA float buffer alone is roughly 128 MiB before other CPU/GPU copies. Prewarming unused models competes with the timer and camera on limited devices.

**Recommendation:** Load selected content first; make background warm-up cancelable and platform-aware. Bound environment/geometry retention and allow retry after transient load failure. Use smaller/processed environment assets where quality permits, then measure the visual result. Preserve Alejo's chosen cinematic baseline unless CT-13 explicitly approves adaptive behavior.

**Decision to make:** Download high-resolution environments on demand, include only selected ones, or ship an optional visual pack? What is the release size/memory budget?

**Done when:** Repeated environment/model/quality changes do not grow memory indefinitely; warm-up yields to timing; context loss and load failure recover; selected visuals remain acceptable on supported devices.

### CT-22 — Remove artificial waits and distinguish failures from fallback

**Evidence:** Initialization waits at least 800 ms (`app.js:5894`), and lighting loading includes a 700 ms minimum. Only the initial library fetch has a short timeout; save/video jobs can stall their chains. Worker generation has an error fallback but no explicit response watchdog. Startup API errors are swallowed into standalone mode.

**Recommendation:** Let content readiness determine display timing; retain intentional entrance animation without holding a ready screen behind a timer. Add cancellation, timeouts and retry states to operations that can stall. Detect a dead scramble worker. Present “local saver unavailable” as a recoverable condition rather than silently treating it as a different install.

**Decision to make:** Which transitions are deliberate visual pacing, and which delays should disappear? How long should retryable operations wait?

**Done when:** Ready content appears promptly, a never-resolving worker/request cannot trap the app, and users can identify where new changes are being stored.

### CT-23 — Turn the existing tests into a reproducible release check

**Evidence:** The expanded automated run passed 83 checks. `package.json` omits the existing Library/Insights unit files from `npm test`. Browser suites require externally available Playwright/Chrome; `tests/browser-helper.cjs` has a machine-specific fallback path and disables Worker. Many browser tests serve simplified/mocked APIs or permissive static files. Server tests use a fixed port and test a temporary copy. No repository CI workflow was found.

**Impact:** Passing tests demonstrate useful covered behavior, but not the full packaged product. The server's own comments document historical wear-map failures hidden by permissive browser-test servers; the JPEG/range gaps above show the same coverage boundary. Source-instrumenting timer tests also couple tests to `app.js` internals.

**Recommendation:** Declare/pin development test dependencies; keep the zero-install user experience if desired. Include all relevant unit suites in the normal check. Add a small real-server release suite for fresh data, actual worker, media/assets, settings defaults/import/reset, restart/recovery and private-file exclusion. Separate visual diagnostics from repeatable assertions. Use dynamic test ports and bounded process startup/cleanup.

**Decision to make:** CI platform and supported browser matrix under CT-01/24. Keep expensive GPU screenshot comparisons focused; don't make every exploratory screenshot a release gate.

**Done when:** A clean checkout can run documented checks reproducibly, and an actual release artifact passes the critical user journey. Report unit, real-server, visual and device results separately.

### CT-24 — Define browser and installation support honestly

**Evidence:** The app uses native dialogs, File System Access, IndexedDB, module imports/WebGL, Workers, MediaRecorder, clipboard and modern CSS. Windows launchers are the documented happy path. Direct `file://` use falls back for scrambles, while the module-based renderer and camera depend on browser/security capabilities; no installable web manifest/service worker is present. The exact direct-file feature matrix was not exercised here.

**Recommendation:** Publish a tested feature matrix. Prefer a supported HTTP/HTTPS or packaged-app entrypoint over promising all functionality from a double-clicked HTML file. If offline install is a requirement, design app-shell caching and update/data-migration behavior deliberately. A native wrapper can be evaluated later; it must replace Node-only storage APIs rather than simply package the HTML.

**Decision to make:** Desktop browsers only initially, mobile web too, or a native package? Is Windows the only local launcher target?

**Done when:** First launch, offline behavior, upgrades, camera/codec handling, storage limits and unsupported-browser fallback work on the declared matrix. No device-support claim relies solely on desktop emulation.

### CT-25 — Keyboard access needs visible focus and reachable actions

**Evidence:** `style.css:532` broadly removes focus outlines and explicitly says “No focus rings anywhere.” Some specialized controls restore their own indication, but there is no equivalent universal keyboard focus treatment. Library row tools use `tabindex="-1"` (`library.js`, `rowHTML`), leaving quick actions outside ordinary Tab navigation; the row keyboard handler opens details rather than exposing those tools. Desktop navigation is primarily edge-hover; selection/context-menu suppression is global (`app.js:5669`).

**Recommendation:** Add intentional, tasteful keyboard focus styles. Provide a clear keyboard/touch way to reveal navigation. Choose an accessible action-menu or roving-focus pattern for row controls and avoid nesting interactive semantics ambiguously. Scope text-selection/context-menu restrictions to cube interactions. Respect zoom, reduced motion, screen-reader names and non-color status cues.

**Decision to make:** Keyboard navigation pattern for the hidden sidebar and solve actions. Focus indicators can fit the visual design; they do not need to be bulky default rings.

**Done when:** Users can navigate, import, time, edit penalties, manage settings and inspect/delete a solve using keyboard alone, with visible focus and predictable return after dialogs. Validate at 200% zoom and representative phone widths; include a screen-reader pass.

### CT-26 — The current guide is the wall of text Alejo wants to avoid

**Evidence:** `help()` (`app.js:5181`) opens a long dialog mixing rank formulas, import/storage implementation details, timer/video instructions, cube behavior and a short shortcut list. It leads with Animation studio and ranking rules before basic use. The hardcoded title list omits Sub 12 although the reward engine includes it. It tells users to start white-up/green-front even though orientation is configurable. It does not cover the virtual bindings, virtual 1/2 controls or Library `/` shortcut. Global shortcuts are bypassed in the virtual timer, so help access needs context awareness too.

**Recommendation:** “Help” or “How it works” is a sensible destination. Its main job is to answer the task the user is trying to do. Show a short, visual first-solve interaction; show relevant shortcuts for the current screen; put explanations next to unusual controls. Keep optional deeper topics as concise searchable answers or demos rather than one long article. Reuse Animation studio as an optional interactive example, not the opening lecture.

**Possible entry view:** Three useful actions: **Start a solve**, **Bring my times**, **Keys for this screen**. Then link to **Keep my data safe** and **How progress works** when needed. Aim for one action or a few lines per answer, with an animation only when it teaches something.

**Decision to make:** Sidebar label and whether `?` opens contextual shortcuts first. Keep a single shortcut/action registry so help and actual handlers stay aligned, including remapped virtual keys and international layouts.

**Done when:** A new user can time and find their first solve without reading a manual; help reflects enabled features/current bindings; ranking details are accurate and optional; no introductory dialog dominates the workspace.

### CT-27 — Make failures actionable without collecting private content

**Evidence:** Preferences silently ignore failed writes, renderer/prewarm failures are frequently swallowed, video deletion errors are ignored, and startup failure can silently change storage mode. Toasts disappear after a few seconds; the storage label tracks library saving, not every pending media/settings operation. Useful status/retry UI already exists for some library and camera failures.

**Recommendation:** Give persistent settings/storage/media problems a clear state and one recovery action. Use consistent error categories and safe diagnostics: app/schema version, runtime capabilities, storage usage and sanitized error codes. A user-triggered diagnostic export can exclude solves, notes, recordings, camera identifiers and tokens. Define orphan cleanup/reporting rather than silently dropping deletion failures.

**Decision to make:** Local-only diagnostic export or optional telemetry? Keep the current no-telemetry behavior unless explicitly approved; errors can be debuggable without uploading content.

**Done when:** Each important operation distinguishes pending, saved, failed and recovered states. Users can retry/export relevant recovery data after the toast is gone. Diagnostic output is useful and demonstrably sanitized.

### CT-28 — Keep docs useful to the next agent

**Evidence:** Topic docs already explain many controls and renderer decisions. Missing pieces are a navigation index, storage/settings schemas, migration policy, release preparation and recovery procedures. There is already drift: README training instructions mention a two-case minimum while the Trainer supports one, and the in-app guide has different rank/shortcut facts from the implementation.

**Recommendation:** Add a concise `docs/README.md` index linking architecture, features, data model, launch/test procedures and this backlog. Keep detailed rendering/history notes out of the main onboarding path. Record source-of-truth ownership, how to add a setting/model/feature, backup/restore procedures and how to prepare an artifact without private content. Prefer generated lists from registries where practical.

**Decision to make:** Which existing docs are maintained specifications versus historical handoffs? Avoid multiple competing status documents.

**Done when:** A new agent can identify current behavior, launch safely, locate tests and implement a scoped change using documented patterns. Each implemented issue updates the relevant guide and this decision log with evidence.

### CT-29 — The practice-scramble warning does not control records

**Evidence:** `scrambleWarning()` and `help()` tell users that random-move practice scrambles are not valid for records; `finishSolve()` stores `invalidScramble`. However, `CTEffects.profile()`, `achievements()` and the ordinary statistics functions do not filter or separately classify this flag.

**Reproduced:** Starting with a valid 12-second solve, adding a 10-second solve with `invalidScramble: true` makes the record profile's best time 10 seconds and emits a `Single PB` improvement of 2 seconds. The warning is currently informational, not an eligibility rule. CSV also loses the flag as described in CT-10.

**Options:** Count all practice attempts in personal progress and correct the wording; or distinguish practice statistics from eligible records, applying that rule consistently to personal bests, averages, ranks and rewards. Neither random-state nor random-move mode is an official competition scramble source, as the current guide already explains.

**Recommendation:** Decide the meaning of a personal record explicitly. If the product promises ineligible solves cannot earn records, centralize that eligibility rule instead of adding isolated UI filters. Keep those solves available in history and make the reason visible.

**Decision to make:** Should flagged practice solves count toward personal PBs, means, rank progress and averages? Mixed windows need a defined rule; silently dropping attempts changes the meaning of consecutive averages.

**Done when:** Warning text, history flags, backup/import and all record/reward/statistical calculations follow the same approved semantics, with examples covering flagged solves inside an average window.

### CT-30 — Support solve imports through small format adapters

**Added October 31, 2026, after Alejo asked about supported solve formats and modular extensibility. Status: Open / not approved.** This is a design proposal; no importer implementation was changed.

**Current implementation:** `CTU.html:116` accepts `.csv,text/csv`; `app.js:4590` reads one file, calls `CT.parseCSV()`, validates reconstructions, and presents a destination dialog. `core.js:143` handles comma-separated quoting, `:174` parses time strings, and `:197` maps rows into solves. The import limit is 50 MiB. There is no source-format registry, content-based detection, generic column mapper, or multi-session import plan.

#### What is supported today

| Input | Current support and boundaries |
| --- | --- |
| CubeTracker ordinary CSV / the legacy CubeDesk-style CSV already in this repository | Comma-separated columns named `Time`, `Scramble`, `Date`; `Index` is optional in the actual parser despite the error message suggesting otherwise. Headers are case-insensitive, trimmed and can be reordered. Compatibility is with this layout, not every export ever produced by CubeDesk. |
| CubeTracker extended CSV | Optional `Source`, `Reconstruction`, `RawMs` columns retain virtual source/reconstruction and underlying duration. Reconstructions are validated before the destination dialog. |
| Time values | Decimal seconds with up to three fractional digits, `minutes:seconds`, a trailing `+` for an already-penalized total, plain `DNF`, and `DNF(time)`. `14.34+` becomes 12,340 raw milliseconds plus a two-second penalty. |
| CSV variations | UTF-8 BOM, LF/CRLF, quoted commas/newlines and doubled quotes. There is a targeted legacy repair for unquoted date commas when Date is the final header. |
| Missing/unknown dates or unsupported scramble notation | Required column headers must exist, but values can be missing/unsupported. These rows are retained with warnings. Dates use JavaScript `Date.parse`, not a source-specific date convention. |
| Extra columns | Most are ignored. For example, an extra `Note` column is not imported. This is not full metadata preservation. |
| Other CSV dialects | Semicolon/tab separators, decimal-comma times, alternative headers such as Duration/Timestamp, and separately encoded penalty columns are not generally supported. A file working in Excel does not establish compatibility. |
| Other file formats | No native csTimer JSON/text backup adapter, Excel workbook importer, ZIP importer, or general workspace JSON restore in the current solve-import UI. A JSON string in a Reconstruction cell is not general JSON-file support. |

**Existing import behavior:** A file can create one physical category or append to one existing category. Exact matches on date/original date, raw time, penalty and scramble are skipped when appending, including repeated rows within that append. New-category imports retain repeated rows. Any invalid time/extended-data row rejects parsing rather than silently importing a subset. The current duplicate key ignores notes/reconstruction metadata and there is no preview for resolving metadata differences.

**Type limitation:** If any incoming row is virtual, the UI requires a virtual destination; once that destination is selected, it sets every imported row's `source` to virtual. It does not plan multiple destinations for a mixed physical/virtual file. This needs an explicit mapping policy before importing richer backups with several sessions/events. A named practice session, a physical/virtual category type, and a puzzle/event are separate concepts.

**Read-only verification:** In-memory probes confirmed ordinary/reordered headers, an absent Index column, missing-date DNF handling, ignored Note data, rejection of semicolon data and csTimer-shaped JSON, and rejection of an invalid time row. Existing virtual CSV tests cover extended reconstruction round trips. No real solves were imported during this assessment.

#### Proposed structure

Use a small internal registry of trusted adapters. Each adapter understands one named format/version and converts it into a common draft representation. It must not know about dialogs, write application state, choose storage, or call the network.

```text
File -> detect format -> format adapter -> normalized import draft
     -> shared validation -> session/destination and duplicate preview
     -> confirmed import plan -> shared persistence transaction
```

A possible home under CT-05's proposed structure:

```text
src/imports/
  registry.js           registered adapters and detection/selection
  service.js            validation, preview, duplicate plan and commit
  schema.js             shared import draft and diagnostic definitions
  adapters/
    cubetracker-csv.js   current format, retained compatibly
    cstimer-json.js      potential first new source
    mapped-csv.js        optional explicit column mapping
```

The names and layout are proposals, not a requirement to introduce a build system. Reuse existing CSV tokenization and domain validation where their semantics match. Do not force other sources through `parseTime()` if their penalty or time-unit conventions differ.

Each adapter needs only a few defined responsibilities:

- **Identity:** Stable format ID, supported versions, readable label and file-picker hints.
- **Detection:** Inspect content/headers and return confidence plus a reason. A filename or `.txt`/`.csv` extension alone is insufficient. Ambiguous files require a format choice; do not guess and save.
- **Parsing/normalization:** Return draft sessions and solves with source locations, explicit raw milliseconds, penalty, date/original date, scramble, notes and supported extra metadata. Keep source session IDs/names, puzzle/event hints and external record IDs when available. Assign app IDs through the common plan/commit process.
- **Diagnostics:** Return row/session errors, warnings, unsupported fields and version information in a common shape. Track missing values rather than fabricating a timestamp or real DNF duration.

The shared service owns size/count bounds, schema validation, puzzle/category mapping, duplicate decisions, summaries and persistence. Source-specific importers should never each implement their own database writes, Undo, deduplication or dialog.

**Provenance:** Use a separate field such as `importOrigin` for provider/format/version/external IDs. The current solve `source` means `physical` or `virtual`; setting it to `cstimer` or `cubedesk` would break that existing contract. Avoid storing complete original backups inside every solve. Preserve unsupported source metadata in a bounded namespaced structure only if we approve that policy, and always disclose what will not be retained.

#### Formats to consider first

1. **Keep the current CSV format as adapter one.** This protects Alejo's existing files and provides the compatibility baseline for extracting the importer from `app.js`/`core.js`.
2. **csTimer native export as the first new adapter.** Its own [export implementation](https://github.com/cs0x7f/cstimer/blob/master/src/js/export.js) serializes a JSON object with exported session data and properties. Its [solve representation](https://github.com/cs0x7f/cstimer/blob/master/src/js/stats/stats.js) carries penalty/time values, scramble, comment, timestamp and optional extra data. Parse solves/sessions without applying the source application's settings. Native structured exports avoid unnecessary CSV flattening; still specify the supported source versions and test representative exports.
3. **Optional mapped CSV for other tools/spreadsheets.** Let users explicitly map time, penalty, scramble, date, note and session columns, separator, decimal convention, time units and date/timezone convention. Show a few correctly interpreted examples before import. Named presets can later reuse this adapter's parser without growing conditionals in the main app.
4. **Additional named adapters on demand.** Twisty Timer distinguishes external solves from full backups even though both use `.txt`, as its [export utility](https://github.com/aricneto/TwistyTimer/blob/master/app/src/main/java/com/aricneto/twistytimer/utils/ExportImportUtils.java) shows. Current CubeDesk exports may also differ from the legacy CSV here. Obtain representative files and verify their structures before promising support for either; support an export format/version, not just a product name. Excel/ZIP are separate complexity and need not ship initially.

The upstream sources above were checked during this follow-up. They establish useful format distinctions, not tested compatibility between CubeTracker and those applications. Implement adapters independently against documented formats/fixtures; do not copy upstream implementation code without checking its license.

#### Rules that need an explicit decision

- **Timing and penalties:** Does the source store raw time or penalized time, and in seconds, centiseconds or milliseconds? Preserve physical DNF duration when present; distinguish unknown from a real zero. Never add +2 twice.
- **Dates:** Epoch seconds versus milliseconds, offset-bearing timestamps versus local wall times, day/month order and missing dates need source-specific handling. Ask for an import timezone/date convention when the file cannot establish one; retain the original text.
- **Session mapping:** Preserve sessions by default, allow explicit merge into existing categories, and do not silently map unsupported puzzles or events to 3x3. A source's virtual classification must be supported by evidence, not inferred from its provider name.
- **Repeated imports:** Prefer trustworthy external identity scoped to the source dataset when available, with a conservative normalized fingerprint fallback. Distinguish an exact repeat, a possible duplicate and a metadata update. Do not silently discard two legitimate identical-looking attempts or lose an enriched note/reconstruction because the timing matches.
- **Partial success:** Keep the current reject-before-write behavior by default. Importing only valid rows, if offered, must be an explicit choice with skipped-row diagnostics. Parsing/preflight success is not a durable commit; the storage layer must prevent partial imports on write failure (CT-09).
- **User experience:** One Import entrypoint, automatic detection when confident, concise counts/warnings and per-session mapping only when necessary. Show issues on demand. Keep source backups/settings and CubeTracker's own settings import (CT-14) separate from solve migration.
- **Large/untrusted files:** Enforce limits before state mutation, parse large inputs off the timing/UI path when warranted, and use structured decoding without evaluating file contents. Archive expansion would need additional limits if ZIP is added. Follow CT-17's schema and CSV-export protections.

**Decision to make:** Approve the adapter approach and choose the first additional source: csTimer native backups, configurable CSV, or another named timer. Decide whether multi-session mapping, metadata-conflict resolution and partial-import selection belong in the first iteration. No format expansion is approved merely by adding this issue.

**Done when:** Existing CSV behavior remains compatible through its adapter; adding a source requires a new adapter/registration/fixtures without changing timer, charts or persistence logic. Tests cover normal/+2/DNF timing, missing/ambiguous dates, notes, source metadata, multiple sessions/events, unsupported fields, repeat imports and malformed/oversized files. Preview makes losses/ambiguity clear, cancelled or rejected imports change nothing, and a failed commit leaves the prior workspace intact. A clean restart and complete backup/restore retain the imported data and provenance.

**Dependencies:** CT-06/07 for module boundaries; CT-08/09 for storage/transactions; CT-10 for lossless backups; CT-17 for input validation; CT-19/23 for large-file behavior and representative fixture coverage. Adapter extraction itself can begin without a wholesale project reorganization once its scope is approved.

## Current preference baseline

Read from the existing local browser profile on October 31, 2026. This is a **sanitized specification snapshot**, not an import file for an implemented settings system. Values below preserve current choices; identifiers and bookkeeping are intentionally excluded. Numeric range strings are shown as normalized numbers for the proposed schema.

| Area | Current selection |
| --- | --- |
| Theme | Dark; Ocean accent |
| Cube | 3D; Vivid palette; UV Speedcube; Cinematic quality |
| Environment | Studio small 08; existing calibration in `assets/environments.js` |
| Cube options | Wear off; floor shadow off; black core; white cross (`U`) |
| Motion | Scramble animation on; reward animations on |
| Timing | Inspection on; voice cues on; hold-to-start; mouse start off; running time hidden |
| Analytics | Target 10 s; consistency window 500; timer mean last 500; trend ao5; Overview all; Insights last 10,000 |
| Library | Group by day off; Sub-T value 10 s |
| Video | Recording enabled; inspection recording off; 1080p; 60 fps; keep solves under 10 s; current rule also keeps DNFs |
| Trainer | OLL (`oll`, 57 cases); 3D previews; 60 ms per move; 30 attempts; random mode |
| Virtual cube | Separation 15; pitch -38; yaw 0; radius 3; outline 0.5; zoom 1.8; perspective 96 |
| Virtual options | Outlines on; app cube off; exploded app cube off; animations on |

Current virtual keybindings, expressed as physical `KeyboardEvent.code` keys:

```json
{
  "KeyE": "B",
  "KeyO": "B'",
  "KeyS": "U",
  "KeyD": "L'",
  "KeyF": "F'",
  "KeyK": "F",
  "KeyL": "R",
  "Semicolon": "U'",
  "KeyC": "L",
  "KeyV": "D'",
  "KeyM": "D",
  "Comma": "R'",
  "ShiftLeft": "x",
  "ShiftRight": "x'",
  "AltLeft": "y'",
  "AltRight": "y",
  "Space": "M'"
}
```

The live Shift/Alt rotation directions above differ from `DEFAULT_KEYS` in `cube-play.js`. Preserve the live choices when implementing CT-13. Digit 1 and Digit 2 remain reserved for Scramble and Reset under the current interface; they are not user bindings in this snapshot.

The selected Studio small 08 / UV lighting calibration currently has exposure `0.84`, ambient `0.85`, key `3.25`, rim `0.72`, fill `0.02`, reflections `0.16`, clearcoat `0.58`, and highlight spread `0.12`. Other existing environment/model calibrations also form part of the authored appearance; do not overwrite them while centralizing settings.

## Suggested order of discussion

1. **CT-01:** Choose the initial release and platform promise.
2. **CT-02–04:** Define a clean distribution and preserve private artwork/data.
3. **CT-08–11 and CT-19:** Agree on storage, backup and video durability at the current data size.
4. **CT-12–14:** Approve the settings schema, exact defaults and import/reset experience.
   Discuss **CT-30** alongside CT-08–10 if importing history from other timers is part of the first release.
5. **CT-15–18:** Decide accounts and complete the relevant security/transport work.
6. **CT-05–07, CT-20–22:** Make the necessary structural/performance improvements alongside the affected features.
7. **CT-23–29:** Verify the real release, supported devices, accessibility, help, record semantics and maintenance process.

Refactoring is not a gate that must finish before every feature. Extract the module touched by an approved change, preserve behavior, and verify that boundary. A public release is ready only when its applicable P1 items are verified, remaining risks are explicitly accepted, and a clean artifact passes the fresh-user and restore flows.
