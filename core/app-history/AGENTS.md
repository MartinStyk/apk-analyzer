# core:app-history Module

## Purpose and Boundary

Room-backed storage for full-state app history snapshots — one row per captured install instance,
enough to reconstruct the existing app-detail screens against a past point in time. It is split per
[core API/impl split](../../docs/app/technical/core-api-impl-split.md): `api`
(`sk.styk.martin.apkanalyzer.core.apphistory.api`) holds `AppHistoryCaptureRepository`,
`AppHistoryRecordingRepository`, `AppHistoryStorageRepository`, `AppHistoryRepository`, and
`timeline/model/` with its strings; `impl`
(`sk.styk.martin.apkanalyzer.core.apphistory.impl`) holds everything else, the Room schemas included.

**Status:** capture is implemented and running (schema, pipeline, four triggers — fast-path
broadcast, on-launch reconciliation, periodic `WorkManager` reconciliation, and phone detail opening). Restore merging
(`HI-17`'s "merge, don't overwrite" for Android's free Auto Backup path) is also implemented — see
[Restore Merge](#restore-merge). The diff engine (`HI-03`) is implemented as the per-app timeline
read API — see [Timeline and Diff](#timeline-and-diff). `feature:app-detail:phone` reads it for the
per-app timeline, change detail, and historical detail (`HI-08`, `HI-15`), behind the debug-only
`FeatureFlag.AppDetailHistory`; capture is gated separately by
[recording](#recording), `FeatureFlag.AppHistoryRecording` (on by default in every phone build) plus the user's own
switch. The device-wide read (`deviceTimeline()`), the summary
rules behind it, and the `HI-18` significance rules are implemented and read by
[`feature:what-changed`](../../feature/what-changed/AGENTS.md) (`HI-14`, `HI-07`), which also owns
that tab's Pro gate. Storage size, export, and import of the whole history are implemented — see
[Export and Import](#export-and-import). Not yet built:
the stubs (`HI-19`), the first run (`HI-05`/`HI-21`),
retention/pruning (`HI-04`), a Pro gate on export, and the `HI-10` runtime-state
(enabled/install-source) tier. See
[`docs/app/technical/app-history-capture-schema.md`](../../docs/app/technical/app-history-capture-schema.md)
for the full design, including the entity/DAO schema — read it before touching this module; it is the
source of truth for schema and capture semantics, not this file.

## Package Map

Four domain subpackages: `storage/` (`AppHistoryPersistenceRepository` and
`AppHistoryStorageRepositoryImpl` at the root, its
`AppHistoryRecordEncoder`/`AppHistoryRecordDecoder` in `storage/util/`, and everything that is the stored
data in `storage/database/` — the Room database, DAOs, `entity/`, the serialized blob DTOs in
`snapshot/`, and blob compression; see [Persistence Repository](#persistence-repository)),
`capture/` (the pipeline, its triggers, the recording switch, and
Hilt bindings in `capture/di/`), `restore/` (the `BackupAgent` and the restore-merge routine — see
[Restore Merge](#restore-merge)), and `timeline/` (the public `AppHistoryRepository`, its
implementation, and the internal differ, with its public read models — `AppHistoryTimeline`,
`AppHistoryEntry`, `AppHistoryDiff` and their parts — in `timeline/model/`, next to the shared rules and
text a timeline screen reads; see [Timeline and Diff](#timeline-and-diff)). See
[Reading a Snapshot](#reading-a-snapshot) for `storage/`'s read path and
[Capture Pipeline](#capture-pipeline) / [Triggers](#triggers) for `capture/`'s. Only `capture/`'s
`AppHistoryCaptureRepository` and `AppHistoryRecordingRepository`, `storage/`'s
`AppHistoryStorageRepository`, `timeline/`'s repository interface, and `timeline/model/` are in `api`;
everything in `impl` is `internal`, including `AppHistoryBackupAgent`, which the manifest still
instantiates by name because Kotlin `internal` compiles to a public JVM class. Phone app detail
requests capture through the capture repository; nothing outside this module reads Room or wire-format
types, or calls the scheduler directly.

`storage/` splits gate-checking, writing, and reading into three separate `@Dao` interfaces rather
than one combined DAO — not because Room requires it, but because those are genuinely different
call sites with different needs. Outside `storage/`, only the restore merge touches DAOs directly
(it copies raw rows between two databases of the same schema, a storage job with no domain step);
capture and the timeline go through `AppHistoryPersistenceRepository`.

## Persistence Repository

`AppHistoryPersistenceRepository` (internal, `storage/`) is the only translation layer between
`core:apps` domain types and the stored format, in both directions. Callers hand it and get back an
`AppHistoryRecord`: the capture identity (`AppHistoryCaptureKey` — `deviceId` plus the app's own
`firstInstallTime`/`lastUpdateTime`/`versionCode`, compared by the gate), `capturedAt`, a full `AppDetail`, and the
two separately fetched sections as `CapturedSection<T>` (`Captured(value)` / `Unavailable`). The key
holds exactly what the *live* app can be compared on: `deviceId` belongs in it, because install
timestamps can be identical across devices and a restored row from another device must not match the
live app; `capturedAt` deliberately does not, because the live app has no capture time and including
it would make every app look changed on every sweep. Every read except `read(id)` and
`observeOtherDevices`, and both gate lookups, take a `deviceId` and see only that phone's rows —
see [One Phone per History](#one-phone-per-history). `observeOtherDevices` lists every other phone
with rows.

* **Write** (`save`, via `AppHistoryRecordEncoder`): maps to the `storage/database/snapshot/` DTOs, serializes canonical JSON, hashes,
  compresses, and inserts the device row (`IGNORE`, then refreshing its `name` when the capture has
  one), blobs, and snapshot row in one transaction, so
  the snapshot's `deviceId` foreign key always resolves. An `Unavailable` section is stored as
  a `null` hash.
* **Read** (`observe`, via `AppHistoryRecordDecoder`): decodes every snapshot row, with the blobs its hashes name, back into an `AppDetail` with
  `AnalysisMode.Historical`, recomputing what the schema doc says is derived rather than stored
  (`source` via `resolveAppInstallSource`, SDK labels via `SdkVersionResolver`, certificate trust via
  `resolveCertificateTrustLevel`, `hasMultipleSigners`). Grant state is not stored, so every
  `UsedPermission.isGranted` is `false`; every consumer already reports grant state only for
  `InstalledPackage`. Split file paths are not stored, so `InstalledSplitApk.filePath` is `null`.
  Permission descriptions are not stored, so every `PermissionDetails.description` is `null`: they
  are localized text that belongs to the declaring package, and were the largest part of the
  permissions blob. Activity labels are not stored either, so every `Activity.label` is `null`: a
  device language change would otherwise rewrite every app's activities blob on its next update.
  Each distinct section is decoded and mapped to its domain value once per emission, so snapshots
  with equal hashes share one domain instance; re-decoding only happens when the package's snapshot
  rows change (see [Reading a Snapshot](#reading-a-snapshot)).
* **Failure granularity.** A missing or undecodable blob for one of the two separately fetched sections
  degrades that section to `Unavailable` with a logged non-fatal. The eight `AppDetail` sections are
  written together from one `AppDetail` (capture aborts otherwise), so one of them missing or
  undecodable is corruption, not a partial capture: that one snapshot is left out with a logged
  non-fatal, so its neighbours diff against each other and the rest of the history stays readable. A
  failing Room query emits a failed `Result` for that emission, which the timeline reports as
  `AppHistoryTimeline.Unavailable`; the flow keeps running, so the next change can recover.

## DTO Boundary — Not a Detail

`core:apps` domain types (`Activity`, `Certificate`, `Permissions`, ...) are **never** `@Serializable`
and never serialized directly into a blob. `core:app-history` defines its own mirror types in
`storage/database/snapshot/` (one `@Serializable internal` DTO per captured section, with a `toSnapshot()`
mapper from the domain type and a `toDomain()` mapper back), used only by
`AppHistoryRecordEncoder` and `AppHistoryRecordDecoder`.

This was a deliberate correction mid-implementation, not the original design. Serializing the live
domain model straight into permanent storage means an ordinary `core:apps` change unrelated to
history — renaming or retyping a captured field — silently breaks deserialization of every historical
blob written before the change. For a security-positioned app, corrupting old data silently is worse
than the alternative's real cost: a field added to a domain type isn't captured until someone updates
the matching DTO + mapper, which is a visible compile-time/code-review gap, not silent drift. A
polymorphic DTO (`FeatureSnapshot`'s `Hardware`/`OpenGlEs` variants) carries an explicit
`@SerialName` on every variant for the same reason — the default discriminator is the Kotlin class
name, which would tie the wire format to a name nobody would think twice about renaming. Nested
enums, by contrast, are stored as their plain `.name` string rather than mirrored as DTO enums, to
keep file count down — lossless either way; `toDomain()` maps them back with `valueOf`, so a stored
name the enum no longer has fails that section's decode rather than being guessed.

**A field added to an existing DTO must be nullable with a `null` default, meaning "not recorded",
and the differ must ignore it when either side is `null`.** Old blobs decode without the field, so a
non-null default would stand in for the real value in every snapshot written before the change, and
the first update after release would report that default changing to the real value — "exported: no
→ yes" for an app that changed nothing. The same holds when a `core:apps` fix changes how a captured
value is computed.

**Bump `BLOB_FORMAT_VERSION` (`storage/database/util/SnapshotJson.kt`) whenever the serialized form
changes** — a DTO field added, removed, renamed or retyped, an enum name stored differently, or a
`snapshotJson` setting changed. Format 2 added `SigningSnapshot.hybridSignerCertificateHashes`, the
confirmed v3.2 hybrid classical signers the Certificates screen keeps out of signing history; it is
left out when empty, so a
non-hybrid app's signing blob is byte-identical to format 1 and still deduplicates against older rows. Every snapshot row records the version its sections were encoded
with in `blobFormatVersion`, so old content stays identifiable: a decoder that has to treat a past
format differently, or a one-off job that rewrites old blobs, can select exactly those rows. Room
cannot see this change — the blob columns stay `BLOB` — so the constant is the only record of it.
A blob shared between snapshots of different versions has byte-identical content, since the hash
matched, so it decodes the same under either.

The `kotlin-serialization` plugin and every `@Serializable` annotation are scoped to this module
alone — `core:apps`/`core:common` carry no serialization dependency or annotations because of this
module's needs.

## Reading a Snapshot

`AppHistoryReadDao.observeSnapshots(packageName)` watches only the package's `app_history_snapshot`
rows, oldest first: no blob bytes and no joins. Room invalidates per table, so every capture of any
package re-runs it, which is why it must stay cheap; `distinctUntilChanged` on the entities then
stops anything that did not change this package. Only a real change reaches `mapLatest`, which loads
the blobs those rows' hashes name, once each, with `AppHistoryReadDao.blobs(hashes)` in chunks of
500 — SQLite on Android 9 and 10 accepts only 999 bound parameters — and hands rows and blobs
to the decoder; a newer change cancels a decode still in progress. Blobs are shared across apps and
phones, so never look them up by package. The two reads need no
transaction: blobs are inserted before their snapshot in one transaction and never deleted, so
every row the first read sees already has its blobs. An earlier version joined all eleven blobs in
one `@DatabaseView`, which repeated a shared blob's bytes in every row and re-ran the whole join on
unrelated captures.

Hashes stay inside `storage/`: callers above it receive full `AppDetail`s, and the differ compares
domain data only. Skipping unchanged sections by hash comparison was considered and rejected for
that reason; per-hash caching already limits decoding to distinct section contents.

Blob content is Deflate-compressed JSON (`ByteArray`), compressed and decompressed only through
`storage/database/util/BlobCompression.kt`; the hash is the first 64 bits of SHA-256 over the
uncompressed JSON, stored as a `Long`. Decompression stops at 8 MB per blob and fails like a corrupt
blob, so a crafted import file can't unpack a tiny blob into an out-of-memory crash on every history
read. The database file is
`app_history_v2.db` — the uncompressed `app_history.db` from 4.1.3–4.2.0 is deleted on startup rather
than migrated, see the schema doc's
[`app_history_blob`](../../docs/app/technical/app-history-capture-schema.md#app_history_blob) for why.
Blobs decode with `ignoreUnknownKeys`, so removing a DTO field never breaks old history. Encoding,
hashing, and decoding all go through the one `snapshotJson` in `storage/database/util/SnapshotJson.kt`,
which sets `explicitNulls = false`: a `null` field is left out of the JSON and decodes back as `null`.
Hashing with any other `Json` configuration would give identical content a different hash.

## One Phone per History

History is kept per phone and never compared across phones; the product reasoning is in
[`app-history.md`](../../docs/app/product/features/app-history.md#history-belongs-to-one-phone).
`deviceId` is `DeviceInfoProvider.deviceId` (`ANDROID_ID`), which a backup does not carry, so the
[restore merge](#restore-merge) brings another phone's rows in still marked as that phone's. Capture
compares the live app only with this phone's latest row, so a new phone starts its own baseline
instead of diffing against a restored one. `timeline()` and `deviceTimeline()` read only this phone's
rows, reading `deviceId` inside the flow so the `ANDROID_ID` lookup runs on the background dispatcher
rather than on the caller's thread. `snapshot(id)` reads any row, because an id already names one
snapshot. A phone is a `DeviceId` everywhere above the Room columns, which keep the raw string.

Rows from other phones are kept and read only as that phone's own history. `otherDevices()` and
`otherDevices(packageName)` list them as `AppHistoryDevice` (id, display name, first and last
capture), newest first, and report a failed read as an empty list. `timeline(packageName, device)`
and `deviceTimeline(device)` read one of them with the same builder as this phone's, so its entries
are diffed only with each other; they are not shared between collectors and do not retry, so a
failure emits `Unavailable`. Keep this phone's reads as overloads without a device. A nullable
device would be a variant in disguise, and a this-phone-or-that-phone type would restate the feature
navigation's `RecordedOn`, which core cannot see. Callers never need this phone's id either: these
reads resolve `ANDROID_ID` lazily inside the flow. The display name is the phone's own name
(`app_history_device.name`); without one it is the manufacturer and model, or the model alone when
it already starts with the manufacturer.

## Timeline and Diff

`AppHistoryRepository` has two public reads. `snapshot(packageName, id)` returns one past state as
`AppHistorySnapshotRead`: `Found`, `NotFound` (no such row, nothing a retry would change), or
`Unavailable` (the read failed, including a row whose required sections no longer decode). Its two
separately fetched sections are `AppHistorySection` — `Recorded` or `NotRecorded` — so a failed capture
can never read as "no native code". `timeline(packageName)` returns this phone's snapshots newest first, one
`AppHistoryEntry` per snapshot — `FirstSeen` for the oldest, then one `Change` per later snapshot,
carrying the previous snapshot, an `AppHistoryDiff` against it, and a `Change.Kind`: `Reinstalled`
(different `firstInstallTime`, the schema doc's chain break) or `Updated`. The kind is the only thing
the two differ in besides their date, so they are one class rather than two; `Change.timestamp`
switches on it. No kind marks a move to another phone, because a timeline never holds two phones.
Diffs are computed on read and never stored, per the schema doc. Snapshots
are ordered by `capturedAt`, never by `lastUpdateTime`, which moves backwards on a system-app rollback;
for the same reason an `Updated` change whose `lastUpdateTime` went backwards is dated by its
`capturedAt` instead of the factory timestamp it rolled back to.

An `Updated` change with no changed and no uncomparable category is dropped from the timeline. The
gate writes a row whenever the key moves — a same-APK reinstall or a Play re-delivery moves it
without changing content — and skipping those at write time would need somewhere to record the
observed key, or the gate would re-capture the app on every trigger. Hiding on read costs about 1 KB
per such row, since its blobs dedupe. The next change still diffs against the hidden row, whose
visible content equals the one before it. `Reinstalled` is never dropped: the event itself is the
information.

It emits `AppHistoryTimeline`, not a bare list: `Available(entries)` — where an empty list honestly
means "no history" — or `Unavailable` when the database read fails, so a screen can show an error
instead of an empty timeline that looks like "nothing recorded". The failure is logged once, as a
non-fatal, in the repository; `Unavailable` carries no `Throwable` into UI state. `catch` completes the
flow, so a retry is a fresh collection of `timeline()`. There is deliberately no `Loading` variant —
the consuming ViewModel's initial state covers it. An `Unavailable` separately fetched section is not a
timeline failure: it degrades to `SetChange.Uncomparable` inside an otherwise `Available` timeline.

**The differ works on domain objects only.** `AppHistoryDiffer` compares two `AppHistoryRecord`s —
`AppDetail` plus the two `CapturedSection`s — with plain equality; it knows nothing about hashes,
JSON, or compression. `Unavailable` on either side, or a signing scheme captured as unknown (`null`),
is `SetChange.Uncomparable` (`HI-20` — a failed section must never read as "removed everything").

**Categories come from the decoded diff, not from raw hash inequality.** `HI-19` describes stub labels
as "which set IDs differ", but a differing hash does not always mean a visible change — a requested
permission's details (protection level, group) change when its *declaring* package updates, and that
changes this app's permissions hash with no added/removed name. `AppHistoryDiff.changedCategories` is derived from the
same `SetChange`/`ValueChange` values a detail screen renders, so a row label can never name a
category whose detail is empty. Localized text (permission descriptions, activity labels) is not
stored at all, so a device language change can never read as an app change.

`modified` means a user-visible field differs, using the same `fieldChangesFrom` functions a detail
screen renders from, so a modified item always has something to say. `Activity.isLauncher` is compared
only when both sides know it. A change of nothing else is therefore not a change at all.

Screens read shared rules from `timeline/model/`, so the per-app timeline and the What Changed tab
agree: `hasCertificateChange` (the one predicate; it reads `certificates`, never the `Signing`
category, which also fires on a scheme change), `addedDangerousPermissions` and `needsAttention` (the
`HI-18` rule, one predicate for what a timeline row highlights and what the tab lists under "Needs
attention": a certificate change, a dangerous permission added, an install source change, debugging
turned on, or the APK growing by 25% or by 20 MB — a dangerous permission added is its own
`DangerousPermissionsAdded` part, never folded into `PermissionsAdded`), `direction` (a
`core:common` `ChangeDirection`, shared with the design system's change token — an exhaustive
`when`, so a new part must choose), `summaryParts` (on an entry or any `AppHistoryDiff`), `isQuiet`
(never true for a change that needs attention), `changeCount`, `recordingSince`, `overview`, the
and the matching text in `AppHistoryText.kt` with its
strings in this module. Date a `FirstSeen` row with `snapshot.capturedAt`, never `timestamp`, which
can be a factory date (`occurredAt` does this).

### Device-wide read

`deviceTimeline()` emits one `AppHistoryAppTimeline` per package recorded on this phone, built by the same
`AppHistoryTimelineBuilder` as `timeline()`, so per-app entries and counts are identical in both. It
watches snapshot rows only (`observeHeaders`, no blobs). A package with one snapshot becomes a
`FirstSeen` straight from its row and is never decoded; a package with more is decoded and diffed.
Results are cached per package in the repository, keyed by that package's row list, so a capture
rebuilds only that app. All callers share one device-timeline observer and build pipeline, replaying
the latest result. Observation stops when the last subscriber leaves; the result and per-package
cache survive, and the next subscription checks current headers. The first build starts immediately;
subsequent header versions are conflated with a one-second pause after each build, before decoding
and diffing. Intermediate versions can be skipped, but the newest pending version is processed even
when writes stop. Selected builds are sequential, not cancelled by each capture. Each build is traced
as `app_history_device_timeline` (`app_count`, `decoded_count`, `cached_count`, `build_ms`) with DEBUG
start/finish and rebuilt/cached counts. Failures emit `Unavailable` and restart the shared upstream
after one second while subscribers remain, so a transient query failure recovers even when both
history screens are open. The first failure is logged with its throwable; repeated retry failures
use DEBUG breadcrumbs rather than repeating the non-fatal.

An internal process-lifecycle observer schedules one preload twenty seconds after process creation
on the application coroutine scope's injected background dispatcher. It checks `WhatChangedTab` and
`DeviceInfoProvider.isLowRamDevice` before scheduling the delay or obtaining the repository lazily;
disabled tabs and low-RAM devices do not preload. It takes one shared timeline result and finishes, without waiting for the
installed-app list or managing foreground/background transitions. Opening a screen before the delay
loads normally. Preloading does not capture history or record a tab visit. INFO logs report scheduling,
start, completion, and skip reasons; failures are explicit.

Besides entries, each app carries the timestamps of updates the timeline hides as unchanged (they
still count as updates) and `diffsToLatest`: a diff from every earlier snapshot to the latest, so a
range's net change needs no second decode. A row that repeats the previous row's capture key with no
visible difference is dropped before the timeline is built: the gate never writes one, so it only
comes from merging a restore or an import next to a capture made after app data was cleared, and
keeping it would add a phantom update dated at the app's last real one. A repeat whose content does
differ stays as a change: two observations of the same install that disagree are a real difference,
not something to hide. Component enabled state never causes one, because capture lists every
declared component (see the schema doc's excluded data). `AppHistoryDeviceSummary.kt` holds the rules over it:
`summarySince(since)` counts updates and new apps (by install date, never by first recording, which
would call every app new when recording starts), lists changed apps with their net change, and lists
the newest attention-worthy change per app with the date a later update undid it, if all its reasons
were undone. A certificate change or a size jump is never "undone". `latestChange` and `allEntries`
ignore the range. `isFirstRecordedOnly` is true while recording has started but nothing has happened
since: no change, no update, and no app installed after recording started. Other phones' rows are
never read, so moving to a new phone never counts as an app change.

Install source is compared as `AppHistoryInstallSource`: the resolved `AppSource` plus the installing
package. A move between two unrecognized stores resolves to Unknown on both sides, and must still read as
a change, so the package counts. A re-delivery that only changes the initiating or originating package does
not, and its category, drop rule, count, row and detail all agree it never happened. Text shows the source
labels when they differ and the installer package names when they match.

Diffed: version, min/target SDK, APK size, install source, the three manifest flags, requested and
defined permissions, the four component types, current signing certificates, signing schemes,
native libraries, and device requirements. Captured but deliberately not diffed, per `HI-03`: installed splits.
Intent filters are not captured at all: they were the second-largest section, the differ never read
them, and starting to capture them later only covers history recorded from then on.

`SetChange.Changed` carries the `core:apps` items themselves — `UsedPermission`, `Permission`,
`Activity`, `Service`, `BroadcastReceiver`, `ContentProvider`, `Certificate`, `NativeLibrary`,
`SigningSchemeVersion` — not just their keys, and `modified` holds a `ValueChange` with both versions,
so a detail screen can explain an item ("dangerous permission", "signed by …") and show what changed
in it ("exported: no → yes") without going back to the store. Each set is matched by a key (component
or permission name, certificate SHA-256, native library name) and judged
"modified" by a comparison value: the whole item, except never for requested permissions and
certificates — a requested permission's details
belong to its declaring package, and a certificate with the same SHA-256 is the same certificate.
Native libraries are diffed per library name, matching how app detail lists and counts them: a
`NativeLibrary` holds every ABI copy of one name. Names are matched with any version digits before
`.so` stripped (`libcronet.130.0.6723.58.so` matches `libcronet.131.0.6778.2.so`), so a library that
carries its version in its file name reads as one modified library with a `FileName` change, not as a
removal plus an addition; when two names on one side strip to the same name, they fall back to exact
matching so two libraries are never merged. It is added or removed only when the name appears or
disappears; gaining or losing ABI copies, or one copy changing size, is a modification whose field
changes say so ("Built for · added: x86_64"). A copy that only moved between base and split APKs at
the same size is not a visible change.

## Capture Pipeline

`AppHistoryCaptureRepositoryImpl` implements the schema doc's
[Capture Gate](../../docs/app/technical/app-history-capture-schema.md#capture-gate) and
[Capture Pipeline](../../docs/app/technical/app-history-capture-schema.md#capture-pipeline) sections
exactly — read there for the gate/write steps. Both capture entry points check
[recording](#recording) before reading installed apps or history storage, so every
capture call from a trigger becomes a no-op when capture is disabled. Three invariants live only in
this implementation, not in the design doc:

**A sweep can target an app that is already gone.** `reconcileAll()` reads the replayed list from
`InstalledAppsRepository.apps()`, which is stale whenever the sweep starts before the reload a
removal triggers — on-device, the one-minute delay and a queued removal broadcast fire together when
the process resumes. A failed detail load for a package that is no longer installed is a skipped
capture, not a sweep failure. `AppDetailRepository` still records its own non-fatal for that load.

**Observability.** `reconcileAll()` and each `capture()` call each run inside their own
`PerformanceTracker` trace (`app_history_reconcile`, `app_history_capture`), matching the
`<operation>_load` convention `core:apps` already uses everywhere. `capture()` itself returns a
private `CaptureOutcome` (`Aborted(cause)` / `Completed(degradedSectionCount)`) rather than owning
its own trace, since it needs `coroutineScope` for its `async`/`await` fan-out — making it a
`PerformanceTrace` extension function would shadow that receiver with `CoroutineScope`; the caller
(`captureIfGateOpen`) owns the trace instead, records `Aborted` as any other capture failure, then
rethrows `cause` after the trace closes — an aborted capture must count as a real failure for both
`reconcile` and `reconcileAll`, not a captured-but-empty result.

**Concurrent-capture race.** Reconciliation and the fast path run as two independent coroutines (see
[Triggers](#triggers)) and can both target the same package — e.g. a change broadcast arrives while
reconciliation's sweep hasn't reached that package yet. Without serialization, both would read the
gate before either writes, both see "changed," and both insert a snapshot row with an identical
natural key. `AppHistoryCaptureRepositoryImpl` guards this with a per-package `Mutex`
(`ConcurrentHashMap<PackageName, Mutex>`, `computeIfAbsent`) — matching
`AppAiDescriptionRepositoryImpl`'s (`core:ai-insights`) per-key coalescing for the same class of
problem — and does the gate re-check *inside* the lock: the loser of the race re-checks after
acquiring it, sees the winner's just-written row, and returns without capturing. `reconcileAll`'s own
batched gate comparison stays the cheap first-pass filter it was designed to be; only the
per-package re-check inside the lock is authoritative.

## Triggers

The three background triggers live in `AppHistoryCaptureSchedulerImpl.start()`, called once from its
`onCreate(owner)` override — not `onStart`, which re-fires on every foreground return and would
double-run reconciliation and double-subscribe the fast-path collector. `onCreate` fires once, when
`ProcessLifecycleOwner` reaches `CREATED`; Lifecycle dispatches the backlog of already-passed states
to an observer added slightly late, so this fires reliably even though `ApkAnalyzer.onCreate()`
registers the observer set itself. The `@IntoSet DefaultLifecycleObserver` binding exists solely so
that registration forces Hilt to construct this singleton at app launch in the first place — nothing
else in the app injects `AppHistoryCaptureScheduler` directly, so without that forced construction
background capture would never start.

Startup observes [recording](#recording) before starting any trigger or restore merge. Only `On`
merges a pending restore and starts the triggers; `Off` and `Unavailable` cancel the periodic work. A
backup restored while the user has recording off stays staged and merges once recording is back on.
The phone variant records in debug and release; TV never records. Disabled recording cancels the existing
periodic reconciliation. `AppHistoryStorageCleanup` runs independently to delete only legacy uncompressed databases.
Disabling history never deletes or closes the current compressed database or its restore staging file.
The scheduler observes recording configuration with `distinctUntilChanged` and
`collectLatest`. Capture collectors and the delayed sweep are children of the enabled recording scope,
so disabling recording cancels them and the periodic work without deleting snapshots. Re-enabling
recording starts one fresh scope; repeated identical configuration emissions do not restart it.

**Phone detail opening.** After a successful installed-package hub load, the phone ViewModel calls
`AppHistoryCaptureRepository.requestCapture(packageName)`. It launches `reconcile(packageName)` in the
application scope using `DispatcherProvider`, so detail loading never waits for capture and leaving
detail does not cancel it. The existing recording gate and per-package mutex apply; the display flag
does not control recording. The History card and timeline already observe persisted changes, so no
manual refresh is needed. APK-file and historical inputs do not request capture, and TV has no
capture-on-open trigger. `AppHistoryRepository` remains read-only.

`start()` guards itself with an `AtomicBoolean` so a second call is a no-op: `onCreate` is the only
caller today, but `start()` is also reachable through the separately bound `AppHistoryCaptureScheduler`
interface, and neither the delayed reconciliation launch nor the flow subscription is otherwise
idempotent.

`PackageChangesObserver` (`core:apps`) surfaces the changed package name and
`PackageChangeAction` (`Added`/`Removed`/`Replaced`) parsed from the broadcast `Intent`; this module
was the reason that observer was extended off a bare `Flow<Unit>`.

**Periodic `WorkManager` reconciliation.** Covers the case the other two triggers can't: the app
never opened for a long stretch, so no process ever runs to fire the on-launch sweep or observe a
broadcast. `schedulePeriodicReconciliation()` enqueues a weekly `AppHistoryReconciliationWorker`
(`@HiltWorker`, delegates straight to `captureRepository.reconcileAll()`) via
`enqueueUniquePeriodicWork(..., ExistingPeriodicWorkPolicy.UPDATE, ...)` — `UPDATE` so calling
`start()` on every app launch re-affirms the schedule without resetting its window each time, and so an
already-enqueued request picks up a new worker class name. WorkManager stores the worker's fully
qualified name; under `KEEP`, work enqueued before the worker moved to the `impl` package would keep
pointing at a class that no longer exists. Constraints
(`setRequiresBatteryNotLow`, `setRequiresStorageNotLow`) are the "favorable conditions" gate; no
network constraint, since reconciliation is entirely on-device. This worker races the other two
triggers' calls to `reconcileAll()`/`reconcile()` under the same per-package `Mutex` described in
[Capture Pipeline](#capture-pipeline) — no additional synchronization needed here.

`HiltWorkerFactory` wiring lives in `app`: `ApkAnalyzer` implements `Configuration.Provider` and the
manifest removes `androidx.work`'s default `WorkManagerInitializer` startup entry, since Hilt must
construct the worker to inject `AppHistoryCaptureRepository` into it. `apkanalyzer.work` (this
module and `app`) is the convention plugin adding `androidx.work`/`androidx.hilt.work` and the
`androidx.hilt` KSP compiler that generates the `@HiltWorker` binding.

`AppHistoryCaptureSchedulerImpl` takes `Lazy<WorkManager>`, not `WorkManager` directly — this isn't
a style choice. `ApkAnalyzer` field-injects `lifecycleObservers: Set<DefaultLifecycleObserver>`
(which eagerly constructs this singleton) before it field-injects `workerFactory: HiltWorkerFactory`.
Resolving a bare `WorkManager` while building that set calls `WorkManager.getInstance(context)`,
which — since the manifest disabled the default initializer — falls into WorkManager's on-demand
path and reads `ApkAnalyzer.workManagerConfiguration`, which reads `workerFactory` back off the very
`ApkAnalyzer` instance still being injected: `UninitializedPropertyAccessException`, reproduced on a
real device, not caught by any compile-time check. `Lazy<WorkManager>` defers that resolution to
`schedulePeriodicReconciliation()` inside `start()`, called from `lifecycleObservers.forEach { ... }`
in `ApkAnalyzer.onCreate()` — after `super.onCreate()`'s field injection has fully completed.

## Restore Merge

`AppHistoryBackupAgent` (`restore/`, `internal` but a public JVM class — the manifest names it
directly) is wired via `app`'s `android:backupAgent` manifest attribute. It
exists because Android's default Auto Backup (`android:allowBackup="true"`, already set for other
reasons) includes `app_history.db` in whole-app backups by default, and restoring it verbatim onto
a fresh install — the observed, verified-on-device behavior before this existed — silently replaces
the fresh capture with whatever was last backed up, discarding anything captured since. That is
exactly the gap `app-history.md`'s `HI-17` ("Restore & reconcile... merge by install instance and
mark the gap rather than overwriting or silently dropping") describes; this implements the merge
half of it against the free Auto Backup path, not the Pro-gated Drive backup (`HI-16`) — no new
dependency, no product decision on `OQ-08` (Drive vs. Auto Backup) required first.

**`android:fullBackupOnly="true"` is required, not optional.** A custom `BackupAgent` (as opposed
to `BackupAgentHelper`) defaults to *key/value* backup — `onBackup`/`onRestore`, both intentionally
no-ops here — unless this flag opts it into full-data Auto Backup instead. Without it, verified via
`bmgr backupnow` invoking `KeyValueBackupTask` against this agent, the app's backups (not just
`app_history.db` — everything Auto Backup used to carry) silently stop happening at all, and
`onRestoreFile` never fires on restore. `bmgr fullbackup` bypasses this distinction (it forces the
full-data path directly), which is why testing with it alone looked fine before this flag existed.

**Mechanism.** `onRestoreFile` intercepts only `app_history_v2.db`(`-wal`/`-shm`) by filename and
manually copies exactly `size` bytes to `app_history_v2_restore_staging.db` instead of the live path.
A backup taken before the v2 rename carries the old `app_history.db`, which this agent ignores, so
it restores through the default path and the scheduler's startup cleanup deletes it — see the schema
doc's [`app_history_blob`](../../docs/app/technical/app-history-capture-schema.md#app_history_blob).
Matching by filename alone, not also the restored file's parent directory: an earlier version of
this also required `destination.parentFile == getDatabasePath(APP_HISTORY_DATABASE_NAME).parentFile`
as a guard against a same-named file landing somewhere unexpected (e.g. device-protected storage,
not applicable to this app today), and that comparison — `File.equals()` between a `File` the
framework hands `onRestoreFile` and one built locally via `getDatabasePath()` — was reproduced on a
real device to always evaluate false, silently routing *every* restored file (including
`app_history.db` itself) through `super.onRestoreFile(...)` instead, defeating the whole feature
with no error or log line, since the non-matching branch logs nothing. Reverted rather than fixed
with a canonical-path comparison, since the scenario it guarded against cannot occur here.
This must read exactly `size` bytes from a plain `FileInputStream(data.fileDescriptor)` and never
close `data`: the platform contract reuses one shared pipe across every file restored for the
package, so an unbounded `copyTo` (reads to EOF) or closing the descriptor breaks delivery of
whichever file comes after this one. `android.app.backup.FullBackup.restoreFile`, which the default
`onRestoreFile` uses internally, is `@hide` and unavailable to app code — no platform or stdlib API
does a bounded, non-closing copy either, hence [`core:common`'s `InputStream.limited`](../common/AGENTS.md)
(`core/common/io/`), not a hand-rolled loop here: the input is wrapped with `.limited(size)` first, so
an ordinary `copyTo` naturally stops at exactly `size` bytes, and its `Long` return is checked against
`size` to catch a truncated transfer instead of silently staging a short file. On any failure —
truncation included — `LimitedInputStream.drainRemaining()` consumes whatever of that byte range was
never read, so the shared pipe still lands on the right offset for the next file even when staging
this one failed outright. Every non-matching file falls through to `super.onRestoreFile(...)`
unchanged. Redirecting instead of merging in-place matters because restore typically runs before the
live database has ever been opened this process lifetime — landing bytes on the live path directly
would make the restored copy *become* the live database, the exact behavior being fixed.

`AppHistoryRestoreMergerImpl.mergeIfPending()` runs from `AppHistoryCaptureSchedulerImpl.start()`
(fired first, before the other triggers) on the next ordinary app launch, not from
`onRestoreFinished()` — the restore-time callback's process invocation is not guaranteed to have a
live `AppHistoryDatabase` ready to merge into, whereas by the time `start()` runs the database is.
It is a no-op unless the staging file exists. When it does: opens the staging file as a second,
ordinary `Room.databaseBuilder(..., AppHistoryDatabase::class.java, ...)` instance and imports its
rows via `AppHistoryWriteDao.mergeRestoredData`, one `@Transaction` (matching the shape of the
capture path's own `insertSnapshotWithBlobs`, so a mid-import failure can never leave orphaned blob
rows with no matching snapshot). Device rows are imported first in the same transaction, skipping
ones the live database already has, because staged snapshots reference them through the
[`app_history_device`](../../docs/app/technical/app-history-capture-schema.md#app_history_device)
foreign key.

**Every migration must also apply to the staging database.** The staging file is a backup from
whatever app version wrote it, so it can hold an older schema. The live, staging, and export/import
builders in this module must share one migration setup: when the first migration arrives, add it as
one `RoomDatabase.Builder<AppHistoryDatabase>` extension in `AppHistoryDatabase.kt` that all three
builders apply. Version 1 is the first schema any release created on a user's device, so it is a
production contract and needs a real migration, never a destructive fallback. The schema is exported
to `core/app-history/impl/schemas/` for writing migrations. Blobs insert IGNORE-on-conflict, safe because they're
content-addressed by `hash`. Snapshots also insert IGNORE-on-conflict, relying on the
table's `UNIQUE(deviceId, packageName, capturedAt, lastUpdateTime, firstInstallTime)` index to skip ones the live database
already has — but only after resetting each row's `id` to `0` first, never carrying a foreign
autoincrement id into the live table (Room would insert at that literal id, potentially colliding
with an unrelated live row that happens to share the number).

That `id` reset is exactly why [the capture gate](../../docs/app/technical/app-history-capture-schema.md#capture-gate)
orders by `capturedAt` rather than raw `id` — a restored row always lands with a higher `id` than
anything already live (autoincrement only grows), so if the gate still picked "latest" by `id`, an
imported row that is chronologically *older* than the live data would outrank it and the gate would
keep re-capturing that package. A restored row keeps its original `capturedAt`, so it sorts where it
was observed. (`lastUpdateTime` was the ordering key before and is not safe either: it moves
backwards when a system app's updates are uninstalled — see the schema doc's
[Capture Gate](../../docs/app/technical/app-history-capture-schema.md#capture-gate).)

The merge is split into two `runCatchingCancellable`-wrapped phases, each owning its own outcome
because a failure means something different depending on which side it happens on. Reading the
staging file (`readStagedData()`) is the untrusted half — a corrupt file, a truncated transfer, or
a staging file written by a newer app version's schema will fail here, and there is no version of
"retry" that fixes an unusable file, so any
non-cancelled failure deletes the staging files immediately and gives up on that restore. Writing
the already-validated rows into the live database (`liveWriteDao.mergeRestoredData`) is the
trusted half — the staged data is known-good by this point, so a failure here (disk full, an I/O
hiccup) is assumed transient and the staging files are deliberately *not* deleted, leaving the whole
merge to retry from scratch on the next launch. That retry is safe because the merge is idempotent —
blobs and snapshots both insert IGNORE-on-conflict — so replaying an already-partially-merged staging
file only re-skips what already landed. Neither phase deletes the staging files after a
`CancellationException`, which propagates instead of being caught, per
[`core:common`'s contract](../../core/common/AGENTS.md#durable-contracts): a cancelled merge (e.g.
process teardown mid-import) leaves the staging file in place to retry whole on the next launch,
rather than discarding a pending restore no coroutine ever got to finish.

The merge's bulk insert is not guarded by the per-package `Mutex` [Capture Pipeline](#capture-pipeline)
uses to serialize the fast path against reconciliation, so it is possible in principle for a live
capture and the merge to race on the same package's natural key at the exact same instant, aborting
that one capture attempt with a constraint violation. Deliberately not fixed with a shared lock here:
`reconcileAll()` already catches and logs each package's capture failure individually and continues
the sweep (see [Capture Pipeline](#capture-pipeline)'s concurrent-capture note), so a raced package
simply gets picked up again on the next trigger — exactly the tolerance already built for the fast
path racing reconciliation. That tolerance only holds because of the gate-ordering fix above; without
it, a raced (or even non-raced) restored row would poison the gate permanently instead of just once.

**Verifying this on-device is slow, not instant.** `bmgr backupnow <pkg>` exercises *key/value*
backup (`onBackup`, intentionally a no-op here) — it does not touch `onRestoreFile` at all. Use
`bmgr fullbackup <pkg>` for the actual full-data path this feature depends on. Even then, restoring
immediately after a same-session `bmgr fullbackup`/`bmgr backup`+`bmgr run` against the real Google
transport consistently reported `initiateOneRestore packageName=@pm@` /
`No more packages; finishing restore` on the device this was verified on — the transport appears to
need real server-side propagation time before a backup is exposed as restorable, independent of any
on-device command. `com.android.localtransport` doesn't help either: it does not persist a full-data
backup across an app uninstall, so `restoreAtInstall` finds nothing for it post-reinstall regardless.
The one clean, real reproduction of the original bug (and thus the only way this fix's `onRestoreFile`
path has been observed running end-to-end) came from a *naturally aged* backup the OS had already
propagated days earlier — not from anything forced in the same session.

## Recording

`AppHistoryRecordingRepository.recording()` is the one answer to "is history being recorded", read by
the capture repository, the scheduler, and every screen that shows the switch or its state. It is
`Unavailable` when `FeatureFlag.AppHistoryRecording` is off (TV by default, or a phone debug override),
otherwise `On` or `Off` from the user's
`Key.AppHistoryRecordingEnabled` preference, which defaults to on. Turning it off stops capture and
the restore merge exactly like the flag does, and never deletes what is already recorded; a backup
restored while it is off stays staged until recording is turned back on. Turning it back on
resumes from the current state: the sweep captures each app that changed once, so several updates
made while it was off collapse into one change, and apps installed and removed in between are never
seen. Never read the flag or the preference alone for recording decisions. Phone release collects
history by default while the timeline UI stays hidden; history settings remain available.

## Export and Import

`AppHistoryStorageRepository` (`storage/AppHistoryStorageRepositoryImpl`) owns the history as a
whole file. `usage()` re-emits on every snapshot-table change: the live database's on-disk size
(database, `-wal`, and `-shm`) and the number of recorded apps.

**The export is an ordinary history database of the current schema, not the live file.** Copying
`app_history_v2.db` directly is unsafe while capture writes to it (WAL checkpoints rewrite the main file
mid-copy). Export opens the user's document first and, inside `DocumentFileManager.writeOrDeleteOnFailure`,
builds a fresh `AppHistoryDatabase` in `noBackupFilesDir`
(`app_history_v2_export.db`, `TRUNCATE` journal so the result is one self-contained file), copies rows
into it, then streams that file to the document. Building inside the write means a failed or
cancelled copy also discards the document the picker already created, instead of leaving an empty
file the user could later try to import. The copy
reads all snapshot rows first, then devices, then one package at a time the blobs its snapshots
reference, looked up by hash with `blobsOf`: devices and blobs are
written before their snapshot in one transaction and never deleted, so every snapshot read has its
references, and memory holds one package's blobs at a time. Ids are reset to `0` as in the
[restore merge](#restore-merge).

**Import is the restore merge for a user-picked file.** The document is copied into
`noBackupFilesDir` (`app_history_v2_import.db`, never the restore staging name, so a pending Auto
Backup restore is not overwritten), checked for `room_master_table` before Room opens it (Room would
otherwise create empty tables in any unrelated SQLite file and report "nothing new"), opened with
Room (which rejects another identity hash or a newer schema version), and merged into the live
database per package with the same IGNORE-on-conflict `mergeRestoredData`. The count of apps with at
least one inserted snapshot is the user-facing result, so importing the same file twice reports zero.
Unlike the Auto Backup restore, nothing is retried later: every failure deletes the copy, and
packages merged before a failure stay, which is harmless because the merge is idempotent. Transfer
files live outside the databases directory so Auto Backup never carries them. A `Mutex` serializes
export and import. Like the restore staging file, the transfer database must open with the same
migrations as the live database, so an older export goes through them.

## Module Wiring

Only the phone supports history. `app/build.gradle.kts` and `tv/build.gradle.kts` depend on this module
directly (`implementation(projects.core.appHistory)`) to pull its Hilt bindings into the graph. Both
keep `apkanalyzer.work`, a `Configuration.Provider` application with `HiltWorkerFactory`, and the
manifest removing `WorkManagerInitializer`: phone starts capture, while TV cancels previous work and
cleans up legacy uncompressed files without creating a history database. Only phone registers `AppHistoryBackupAgent`
with `fullBackupOnly`; TV excludes history from backup and device transfer.
`feature:app-detail:domain` depends on this module too, for reading history, but startup and cleanup
must not hinge on a feature dependency. Keep each app's direct dependency even though it looks unused
from its own Kotlin code.
