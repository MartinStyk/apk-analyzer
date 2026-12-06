# App History Capture Schema

**Roadmap:** [FR-31](../product/roadmap.md#17-invisible-infrastructure),
[HI-01, HI-02, HI-20](../product/roadmap.md#hi--snapshot--history-pillar-1--what-changed) — see
[app-history.md](../product/features/app-history.md) for the product design this implements.
**Status:** Implemented. `core:app-history` exists; the schema, capture pipeline, and all three
triggers (reconciliation on process start, fast-path broadcast, periodic `WorkManager`
reconciliation) are built and running — see
[`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md) for the as-built module reference.
The diff engine (`HI-03`) is built as `core:app-history`'s timeline read API. The per-app timeline
and app-detail entry (`HI-08`, `HI-15`) read it, in debug builds only for now. Still not built: the
What Changed tab (`HI-14`), retention (`HI-04`), backup (`HI-16`/`HI-17`), and the `HI-10`
runtime-state tier.
**Scope:** The on-device Room schema for full-state app history snapshots, what is and isn't
captured, the change-detection gate, and the three capture triggers. Does not cover the diff engine
(`HI-03`), UI (`HI-08`/`HI-14`), retention (`HI-04`), or backup (`HI-16`/`HI-17`).

**Implementation note (post-agreement correction):** this doc's "Why JSON Content" section below
still describes the *originally agreed* design — serializing the `core:apps` domain models
(`Activity`, `Certificate`, ...) directly. That was changed during implementation: those models are
never made `@Serializable`, because doing so would let an ordinary `core:apps` rename/retype silently
break deserialization of historical blobs. `core:app-history` instead defines its own mirror DTOs
(`storage/database/snapshot/`) and maps to them inside the persistence repository — see
[`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md#dto-boundary--not-a-detail) for the
full rationale. The content-addressing and "JSON absorbs a new field for free" arguments below are
unaffected; only *which* type gets serialized changed.

## Reconstruction Target

A snapshot must be enough to render the existing app-detail screens against a past point in time,
per `app-history.md`'s "state one tap down" requirement. That target is exactly:

* `AppDetail` (`core:apps`): `info`, `signing`, `activities`, `services`, `contentProviders`,
  `receivers`, `permissions`, `features`.
* Two of the three sections `AppDetail` deliberately excludes because they're expensive and only one
  screen each needs them live: native libraries (`NativeLibrariesRepository`) and signing scheme
  (`SigningSchemeRepository`). History captures both unconditionally, device-wide, reusing these
  repositories rather than re-implementing extraction. The third, intent filters
  (`IntentFiltersRepository`), is not captured: measured on a 480-app device it was 23% of all blob
  bytes, the second-largest section, and `HI-03` never diffs it. A historical intent-filter screen
  therefore has nothing to show, and capturing them later only covers history recorded from then on.

**Explicitly excluded**, all for the same reason `AppDetail`'s own cache boundary excludes
device-dependent facts (`core/apps/AGENTS.md`):

* Permission grant state. Originally scoped as an `HI-10` observation; dropped for R1 — see
  [Changes to the Product Design](#changes-to-the-product-design).
* Component enabled state. Apps switch their own components on and off at runtime
  (`setComponentEnabledSetting`) without an update — Chrome's incognito launcher, Docs' Trusted Web
  Activity aliases. `AppDetailRepositoryImpl` queries with `MATCH_DISABLED_COMPONENTS`, for both the
  component lists and launcher detection, so a snapshot holds every declared component whatever its
  current state, and a toggle can neither appear as "component added/removed" nor leak into the
  diff of the next real update. Before this, capture read only enabled components; that debug-only
  history shows one round of "components added" on each affected app's next update.
* Anything already excluded from live `AppDetail`: device-feature availability, usage stats,
  storage stats, last-used time. This specifically includes `AppInfo.totalSize` — despite living on
  `AppInfo` alongside genuine APK facts, it's populated from `StorageStatsRepository.queryTotalSize()`,
  which sums `appBytes + dataBytes + cacheBytes` (`StorageStatsRepositoryImpl.queryPackageSize`) — the
  same device/runtime cache-and-data size this section already excludes, just reachable through a
  field that looks like an APK fact. Only `AppInfo.apkSize` (base + split APK file sizes) is captured.
* Filesystem paths — `AppInfo.apkDirectory`, `AppInfo.dataDirectory`,
  `InstalledSplitApk.filePath`. Install-instance plumbing, not app content; would read as a
  spurious change across a device migration for zero product value.

## Why Snapshots, Not Event-Sourcing

Matches `app-history.md`'s "Snapshots are the only thing stored": diffs are computed on read,
never persisted, because arbitrary version comparison and "full detail at this version" both need
complete state at an arbitrary point, which a chain of deltas can't reconstruct without replay.
This repo has no test infrastructure, so replay-based reconstruction (ordering-dependent,
silently wrong if buggy) is avoided in favor of full snapshots deduplicated by content hash —
correctness by construction, not by careful replay logic.

## Identity: `packageName` + `firstInstallTime` + `lastUpdateTime`

A snapshot's identity is the install instance, not the version (`app-history.md`, "Identity is the
install, not the version") — two local builds can share a `versionCode`, and an uninstall followed
by a reinstall must show as a break in the timeline, not a continuous line.

`lastUpdateTime` is always `>= firstInstallTime`, and a reinstall bumps both to the same new
moment — there's no real scenario where `firstInstallTime` changes without `lastUpdateTime` also
changing. No synthetic "latest APK change" field is needed; the two raw values are stored and
compared as-is.

`versionCode` is compared by the gate too, though it is not part of the install identity. A system
app that was never updated through an app store reports the system image's file time as both
timestamps, and a system update can replace that app with a new version without moving either one.
In every other case `versionCode` moves together with `lastUpdateTime`, so it adds no rows of its
own.

**`lastUpdateTime` is not monotonic, so it is never the ordering key.** A system app whose updates are
uninstalled (or replaced by a system-image version) falls back to its factory `lastUpdateTime`, which
can be years older than rows already stored — and can equal the key of a row captured before the
update. Ordering by it once put that rolled-back state at the *start* of the timeline and made the
gate's "latest" row a stale one forever, surfacing in production as a recurring
`UNIQUE constraint failed` non-fatal on Samsung Keyboard during an ordinary reconciliation sweep.
Snapshots are therefore ordered by `capturedAt` — when this app observed the state — with `id` as a
tiebreak; the two install timestamps stay the identity compared by the gate, not the sort.

`deviceId` (read live from `Settings.Secure.ANDROID_ID`, never a self-generated persisted value —
a persisted UUID would itself be swept up by app-data backup/restore and defeat the purpose) is
stored per snapshot because history is kept per phone: the gate compares the live app only with this
phone's latest row, and every timeline read takes one phone's rows, so snapshots from two phones are
never diffed against each other (see
[`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md#one-phone-per-history)). Install
timestamps are facts about one device and can be identical on another — a never-updated system app
carries the same factory timestamps on every device of a model — so without it, after a restore the
latest row, captured on the old device, could match the new device's live app and the new device
would never be captured.

Not speculative on `HI-16`/`HI-17` (Drive backup, gated on unresolved `OQ-08`) specifically: Android's
own Auto Backup can already restore this app's private data — including the Room DB itself — to a new
device today, with zero product work on our part and independent of whether Drive backup ever ships.
`deviceId` protects against that platform behavior existing now, not against a future feature that
might not land.

## Why JSON Content, Not a Normalized Relational Schema

Each blob's `content` is a serialized value (kotlinx.serialization JSON, matching this project's
`@Serializable` convention for models), not a real relational table per section with typed columns.
Considered and rejected in favor of it: one table per section (`app_history_activity`,
`app_history_certificate`, ...) with columns mirroring each domain model, joined to snapshots via a
grouping/junction table.

* **The captured domain models aren't owned by this module.** `Activity`, `Certificate`,
  `PermissionDetails`, `NativeLibraryFile` all live in `core:apps` and
  evolve on its schedule. `core:user-preferences/AGENTS.md` requires a `Migration` for every schema
  change — fine for one or two small, stable entities, but a real ongoing tax across nine-plus
  actively-evolving domain models this module doesn't control. JSON can absorb a schema change
  without a `Migration`, but not automatically: a field added to a `storage/database/snapshot/` DTO must
  declare a Kotlin default, or decoding an old blob that lacks it throws
  `MissingFieldException` instead of defaulting; a future reader also needs
  `Json { ignoreUnknownKeys = true }` to tolerate blobs written by a newer app version. That
  discipline is still far cheaper than a `Migration` per section per change.
* **Nothing here ever queries into the content with SQL.** Every read path in `app-history.md` — the
  stub label, the diff detail screen, "since you installed it" — loads one section's content for one
  snapshot (or two, to diff) and works with it as a deserialized Kotlin object. Row-level SQL
  filtering into individual fields (`WHERE isExported = 1`) is not a capability anything here needs.
* **A relational version wouldn't avoid content-addressing anyway.** To get the same dedup (don't
  re-store an unchanged activity list on every version that doesn't touch it), a normalized schema
  still needs some way to decide "does this exact set of child rows already exist" before inserting —
  which converges back to hashing the set's content, just with nine extra tables and their
  join/grouping logic on top, for a storage-granularity benefit that doesn't matter once blobs are
  compressed (see [`app_history_blob`](#app_history_blob)).

The real cost: a raw SQLite browse of `app_history_blob` shows opaque compressed bytes, not scannable
columns — genuinely less convenient in the Database Inspector during development. That's a
dev-time-convenience cost, not a correctness or performance one.

## Schema

### `app_history_snapshot`

One row per captured install instance/version. Append-only — never updated in place.

```kotlin
@Entity(
    tableName = "app_history_snapshot",
    foreignKeys = [ForeignKey(entity = AppHistoryDeviceEntity::class, parentColumns = ["deviceId"], childColumns = ["deviceId"])],
    indices = [
        Index(value = ["deviceId", "packageName", "capturedAt", "lastUpdateTime", "firstInstallTime"], unique = true),
    ],
)
internal data class AppHistorySnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val deviceId: String,
    val capturedAt: Long,
    val blobFormatVersion: Int, // BLOB_FORMAT_VERSION the sections were encoded with
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val applicationName: String,
    val processName: String?,
    val versionCode: Long,
    val versionName: String?,
    val isSystemApp: Boolean,
    val isDebuggable: Boolean,
    val allowsBackup: Boolean,
    val usesCleartextTraffic: Boolean,
    val uid: Int?,
    val sharedUserId: String?,
    val description: String?,
    val installLocation: String,
    val installingPackage: String?,
    val initiatingPackage: String?,
    val originatingPackage: String?,
    val apkSize: Long,
    val targetSdkVersion: Int?,
    val minSdkVersion: Int?,
    val permissionsHash: Long?,
    val activitiesHash: Long?,
    val servicesHash: Long?,
    val receiversHash: Long?,
    val providersHash: Long?,
    val featuresHash: Long?,
    val signingHash: Long?,
    val nativeLibrariesHash: Long?,
    val signingSchemeHash: Long?,
    val installedSplitsHash: Long?,
)
```

Every column is write-once at insert — see [Removal Handling](#removal-handling) for why no
mutate-in-place field is needed here. A hash column is `null` **if and only if** that section's
extraction failed (`Result.isFailure`) — see [Partial-Capture Marking](#partial-capture-marking) for
why every successful result, including a legitimate "unknown," must still produce a real hash rather
than a bare `null`.

The index is the snapshot's identity per phone and the only index on the table. Leading with
`deviceId` matches every read: each gate, timeline, and history query asks for one phone's rows, so
it seeks straight to them, and `GROUP BY packageName` and per-package `capturedAt` order come from the
index order without a sort. Uniqueness is per phone, so two phones recording the same install at the
same millisecond are two rows; the restore merge's `IGNORE` still skips a row the live database
already has, because a restored row keeps its `deviceId`. The index also covers the `deviceId`
foreign key, which keeps Room's missing-index check clean and lets a future device cleanup seek
instead of scanning. It omits `id`: that is a Room `@PrimaryKey(autoGenerate = true) Long`, an alias
for SQLite's `rowid`, which every index entry already carries. The gate queries read `versionCode`,
which is not in the index, so they cost one row lookup per matched row — see
[Capture Gate](#capture-gate).

It replaced two indexes: a unique `(packageName, capturedAt, lastUpdateTime, firstInstallTime)` and a
separate `(deviceId)` for the foreign key. Once every read was scoped to one phone, the package index
had to scan every phone's rows and the planner preferred the narrow `deviceId` index, which needed an
`INDEXED BY` hint and a sort. Measured in SQLite 3.49 with 500 packages × 10 snapshots per phone and
another phone's rows restored: the reconciliation sweep took 2.5 ms against 19.9 ms and one app's
history 0.06 ms against 0.11 ms (medians of 15 runs), and inserting the other phone's 5,000 restored
rows took 27 ms against 47 ms. The one index takes 75 bytes per row against 83 for the two.

`uid` is included as a borderline call: OS-assigned rather than declared by the app, and can differ
across reinstalls/devices the same way timestamps can, but it's already surfaced in the live
`AppDetailState` and costs nothing to keep. Revisit if the "declared facts only" line should be
drawn tighter.

### `app_history_blob`

Content-addressed and shared by every package and phone. Written once per distinct value; a
snapshot whose section content matches anything already stored, for any app, just references the
existing hash.

```kotlin
@Entity(tableName = "app_history_blob")
internal class AppHistoryBlobEntity(
    @PrimaryKey val hash: Long,
    val content: ByteArray, // Deflate-compressed JSON
)
```

Insert with `OnConflictStrategy.IGNORE` against the `hash` key — no existence check needed first,
since the hash is a deterministic function of the content. A single `INTEGER` primary key is SQLite's
`rowid`, so the table is one B-tree with no separate key index.

**The hash is the first 64 bits of SHA-256, stored as a `Long`.** An accidental collision among
100,000 blobs is around 10⁻¹⁰. A deliberately crafted collision was considered and dismissed: an
app controls only its own content, so a birthday collision can at most make two of its own sections
look equal, hiding a change in its own timeline; landing on another app's blob needs a 64-bit second
preimage. Storing an integer keeps the hash portable across databases and devices — unlike a
database-assigned blob id, which the restore merge would have to remap — while taking about 90 bytes
per snapshot row instead of the 700 that 64-character hex strings took. Equality is by value, unlike
a `ByteArray` column.

**Compressed, hashed uncompressed.** `content` is the section's JSON compressed with zlib Deflate
(level 6, `java.util.zip`, `storage/database/util/BlobCompression.kt`); the hash is still computed over the
uncompressed JSON, so content addressing never depends on compressor output. Measured on a real
480-app device after one full capture: blob content went from 14.2 MB of JSON to 1.9 MB (7.3×), and
the vacuumed database file from 16.7 MB to 3.6 MB. The trigger was Android Auto Backup's 25 MB
per-app quota — exceeding it fails the whole app's backup, not just this file — which uncompressed
history would have crossed within weeks on a heavy device. Decompression costs about the same as the
JSON decode a reader already pays, and only for the blobs whose hashes differ. Reading a blob stops
at 8 MB of uncompressed JSON and treats it as unreadable; the largest section on a 500-app phone was
0.17 MB, and import files are untrusted input.

The uncompressed (`String`) format shipped from 4.1.3 under the file name `app_history.db`. It was
abandoned rather than migrated: no UI read the history yet, Room's destructive fallback would drop
tables but leave the old file's freed pages counting against the backup quota, and an in-place
migration needs a Kotlin row rewrite plus a separate `VACUUM` that can't run inside Room's migration
transaction. Instead the database moved to `app_history_v2.db` and
`AppHistoryCaptureSchedulerImpl.start()` deletes `app_history.db` and its old staging file. The next
reconciliation sweep recaptures every installed app, so only the change history recorded before the
switch is lost. An old backup still restores `app_history.db` through the default path; that same
deletion removes it on the next launch.

**Why no `sectionType` column.** An earlier version of this schema carried a `SectionType` enum
column on every blob row, and hashed content alone. That's unsound: most apps have several
genuinely empty sections (`"[]"` for `Receivers`, `Providers`, `Features`, ...), all identical
bytes, so they'd hash identically and collide onto the same `hash` row — leaving that
row's own `sectionType` correct for only whichever section won the insert race. On real captured
data, 68% of snapshot rows already had two or more section-hash columns pointing at one shared blob.
Forcing the section type into the hash to keep the column truthful would have turned every one of
those legitimate, storage-saving duplicates into a separately-stored copy — trading away the actual
point of content addressing to keep a column that nothing reads. A blob is just bytes; which
section(s) it represents is already fully answered by whichever snapshot column points at it
(`permissionsHash`, `activitiesHash`, ...), so the row doesn't need its own opinion.

**Why shared, not per package.** Blobs were first keyed by `(packageName, hash)`, so deleting one
app's history could delete its blobs directly, with no check of other apps. Measured on a real phone
with 502 apps and 951 snapshots, that key cost 17% of the database: a separate key index (192 KB),
the package name repeated in every blob row (112 KB), and 31% of blob rows repeating another app's
section — empty lists, a shared platform certificate, the same features — for 167 KB. Sharing took
the file from 3.2 MB to 2.6 MB. Nothing deletes history yet; when something does, it removes the
snapshots and then the blobs no snapshot references, in the same transaction:

```sql
DELETE FROM app_history_blob WHERE hash NOT IN (
    SELECT permissionsHash FROM app_history_snapshot WHERE permissionsHash IS NOT NULL
    UNION ALL SELECT activitiesHash FROM app_history_snapshot WHERE activitiesHash IS NOT NULL
    -- ... one line per hash column
);
```

That is one scan of the snapshot table, which suits a background cleanup. It cannot race a capture:
a capture writes its blobs and its snapshot in one transaction, and SQLite runs write transactions
one at a time. Reads look blobs up by the hashes in the snapshot rows they decode, at most 500 per
query, because Android 9 and 10 ship SQLite builds that accept only 999 bound parameters.

`app-history.md`'s `HI-04` (retention/pruning, capping generations *per app*, already deferred to its
own implementation step) uses the same cleanup after dropping a package's oldest snapshots, and
doesn't need further design until that milestone.

### `app_history_device`

Which hardware each `deviceId` was, and what its owner named it. Every capture inserts the current
device with `IGNORE` in the same transaction as its snapshot
(`AppHistoryWriteDao.insertSnapshotWithBlobs`), so the device's first capture writes the row and
`firstSeenAt` is that capture's `capturedAt`. The same transaction then sets `name` to the phone's
current device name (`Settings.Global.DEVICE_NAME`) when Android reports one, so a renamed phone
shows its newest name and a capture without a name keeps the stored one.

```kotlin
@Entity(tableName = "app_history_device")
internal data class AppHistoryDeviceEntity(
    @PrimaryKey val deviceId: String,
    val firstSeenAt: Long,
    val manufacturer: String,
    val model: String,
    val name: String?,
)
```

Recorded from a phone's first capture because it cannot be backfilled: once history has moved to another
device, nothing reveals what the old `deviceId` was. Manufacturer and model never change for a
`deviceId`, so one row is enough. The Android version is deliberately not stored: a single row would
freeze it at the first launch and go stale with the first system update, and tracking every update
is a separate table to add when a feature reads it. Snapshots reference this table with a foreign key,
which holds because the device row is written in the same transaction as the snapshot, so readers
can inner join it. The restore merge inserts staged devices before staged snapshots for the same
reason, skipping devices the live database already has.

The history screens name another phone by `name`, or by manufacturer and model when it has none
(the model alone when it already starts with the manufacturer).

## Field Audit

Every list/nested section, and what's stored in its blob versus derived at read time versus
dropped. "Derive" means the value is a pure function of already-stored fields and would go stale if
cached; recompute it with the same logic the live screens already use.

`Permissions` holds two structurally distinct lists — `defined` (custom permissions this app
declares for others) and `used` (permissions this app requests) — and conflating them is a known
foot-gun in this codebase (`core/ai-insights/AGENTS.md` calls out the same distinction explicitly).
Both are captured; only `used`'s per-entry `isGranted` is dropped.

| Section | Stored as-is | Derived at read time, not stored | Dropped |
|---|---|---|---|
| `permissions` | Both of `Permissions`' lists: `defined` (custom permissions this app declares for others) and `used.map { it.permissionData }` (permissions this app requests — `name`, `PermissionDetails`) with `isGranted` stripped | — | `UsedPermission.isGranted` (grant state); `PermissionDetails.description` in both lists (localized text owned by the declaring package — 46% of the permissions section when measured, and it changed this app's hash on a language change or a declaring-package update) |
| `activities` / `services` / `providers` / `receivers` | Every field on `Activity`, `Service`, `ContentProvider` (incl. `ProviderPathPermission`), `BroadcastReceiver`, except `Activity.label` | — | `Activity.label` (localized text: a device language change would rewrite every app's activities blob on its next update; 9% of the activities section when measured) |
| `features` | `Feature.Hardware`, `Feature.OpenGlEs` in full | `OpenGlEs.versionName` (already a computed getter, never a stored field) | — |
| `signing` | `Certificate`: `signAlgorithm`, all six MD5/SHA1/SHA256 hashes, `validFrom`, `validUntil`, `serialNumber`, `issuer`/`subject`, `isSelfSigned` (a genuine verification result, not recomputable without the raw cert); since blob format 2, `hybridSignerCertificateHashes` — the SHA-256 of each confirmed v3.2 hybrid signer certificate (the classical one; see `core/apps` signing semantics), left out when there are none so a non-hybrid app's blob stays byte-identical to format 1 | `AppSigning.hasMultipleSigners` (`= currentCertificates.size > 1`), `Certificate.trustLevel` (recomputed from the stored issuer by `resolveCertificateTrustLevel`, the same predicate the live extractor uses), `signatureAlgorithmAssessment`, `formattedSha256Fingerprint` (already computed getters) | — |
| `nativeLibraries` | `NativeLibraryFile` (`name`, `abi`, `size`, `containingApkFileName`) | `abis`, `libraryNames`, `hasNativeCode` (already computed getters on `NativeLibraries`) | — |
| `signingScheme` | `List<SigningSchemeVersion>`, or `null` for unknown (never a guessed list) | — | — |
| `installedSplits` | `InstalledSplitApk`: `fileName`, `size`, `kind`, `qualifier` | — | `filePath` (filesystem path) |

Snapshot-row scalars follow the same rule: `AppInfo.source` (`AppSource`) and `minSdkLabel`/
`targetSdkLabel` are dropped from the row and recomputed from `installingPackage`/`initiatingPackage`
(reassembled into an `InstallSourceChain`) + `isSystemApp`, and from `minSdkVersion`/`targetSdkVersion`
respectively, using the same classifiers `AppDetailRepositoryImpl` already calls — storing them would
cache a pure function's output and go stale if that classification logic is ever corrected.

`AppInfo.installSourceChain` is a real 3-field struct (`installingPackage`, `initiatingPackage`,
`originatingPackage`, each `PackageName?`), not a single value — flattened into three separate nullable
columns above rather than one opaque `String?` column, since `resolveAppInstallSource` (the classifier
`source` is derived from) reads `installingPackage` and `initiatingPackage` independently. Small and
fixed-shape, so plain columns rather than a JSON blob — it doesn't need the content-addressing this doc
uses for list-shaped sections.

## Capture Gate

Two query shapes, both reading only this phone's rows through the per-phone
`(deviceId, packageName, capturedAt, lastUpdateTime, firstInstallTime)` index — the key is never
matched in SQL; the latest row is projected whole and compared in Kotlin:

**Single package** (fast path):

```sql
SELECT packageName, deviceId, lastUpdateTime, firstInstallTime, versionCode, capturedAt
FROM app_history_snapshot
WHERE packageName = :packageName AND deviceId = :deviceId
ORDER BY capturedAt DESC, id DESC LIMIT 1
```

**All packages in one round trip** (reconciliation — never loop this per package):

```sql
SELECT packageName, deviceId, lastUpdateTime, firstInstallTime, versionCode, MAX(capturedAt) AS capturedAt
FROM app_history_snapshot
WHERE deviceId = :deviceId
GROUP BY packageName
```

SQLite guarantees that with a single `MAX()` aggregate, the other selected columns come from the row
holding the maximum. Only the `id` tiebreak is lost, and two rows of one package can share a
`capturedAt` only through a restore landing on the same millisecond. An earlier correlated
`NOT EXISTS` form was replaced because its cost depended on SQLite's planner statistics, which Room
never collects: without them the planner searched the index by its leading columns alone, so the
sweep grew with the square of each package's snapshot count — 824 ms against 78 ms for this form,
measured with 500 packages × 200 snapshots on a desktop.

Because the index leads with `deviceId`, the sweep seeks straight to this phone's rows and reads them
in package order: the `GROUP BY` needs no sort, and another phone's restored rows are never visited.
The earlier package-first index needed an `INDEXED BY` hint to keep the planner off a separate
`deviceId` index; see [`app_history_snapshot`](#app_history_snapshot) for that comparison.

Ordering by `capturedAt` (with `id` only as a tiebreak) is the gate's "what did we see most
recently." Not `id` alone: restore merge ([`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md#restore-merge))
inserts rows that are older than live data but numerically higher in `id`, and a restored row keeps
its original `capturedAt`. Not `lastUpdateTime`: it moves backwards on a system-app rollback (see
[Identity](#identity-packagename--firstinstalltime--lastupdatetime)), which left the gate comparing
against a stale row and re-attempting the same insert on every sweep.

The unique index includes `capturedAt` so a package returning to an earlier `(lastUpdateTime,
firstInstallTime)` — the rollback case — can be recorded as a new observation instead of colliding
with the old row. It does not admit duplicates in practice: the gate only writes when the live
timestamps differ from the latest captured row, so an unchanged app is never re-captured, and
concurrent captures of one package are serialized by the per-package `Mutex`. Its remaining job is
deduplicating a replayed restore, whose rows carry their original `capturedAt`.

Load the batch result into an in-memory `Map<packageName, LatestGate>` once, then compare every
installed app against it purely in memory — zero further DB round trips during the sweep.

Write a new snapshot only if the live `(deviceId, firstInstallTime, lastUpdateTime, versionCode)`
differs from this phone's latest captured row's, or this phone has none yet — including a new phone
whose store holds only restored rows. Comparing all four, rather than relying on `lastUpdateTime`
alone, costs nothing extra and matches the stated identity explicitly; `versionCode` catches a system
update that replaces a system app without moving its
timestamps (see [Identity](#identity-packagename--firstinstalltime--lastupdatetime)). Content is never
compared at write time: a key change whose content turns out identical still writes a row, and the
timeline hides it on read (see [`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md#timeline-and-diff)).

## Capture Pipeline

Capture is available in every phone build through `FeatureFlag.AppHistoryRecording`; TV keeps it off.
Both capture entry points check `AppHistoryRecordingRepository` before reading installed apps or
history storage, so the saved user preference is still respected.
The history display has separate debug-only flags: `FeatureFlag.WhatChangedTab` for the
What changed tab and `FeatureFlag.AppDetailHistory` for app detail's History card.
When recording is enabled, the pipeline runs once per package that the gate says changed:

1. Resolve the package's current `PackageInfo` (existence + `lastUpdateTime`/`firstInstallTime`).
   Not installed → nothing to do (see [Removal Handling](#removal-handling)); this only happens via
   reconciliation racing an uninstall, since reconciliation only visits currently-installed packages.
2. Compare against the gate (above). Unchanged → return, no further work.
3. Gate open → concurrently call `AppDetailRepository.details()`, `NativeLibrariesRepository`,
   `SigningSchemeRepository` on `DispatcherProvider.io()`.
   `AppDetailRepository` failing aborts the capture entirely — nothing is written, try again next
   time the gate opens. Either of the other two failing (`Result.isFailure`, not merely returning a
   legitimate `null`/empty content) for this one app records that section's hash as absent and
   keeps the rest — same tolerance `core:apps` already applies to a failed manifest split.
4. Serialize each list/nested section to canonical JSON (stable key/field ordering, so identical
   content always hashes identically) and hash it — including a successful-but-legitimately-unknown
   result (`signingScheme`'s inner `null`), so a hash column is only ever absent when extraction
   truly failed. See [Partial-Capture Marking](#partial-capture-marking).
5. `INSERT OR IGNORE` each section's `(hash, content)` into `app_history_blob`.
6. Insert one new `AppHistorySnapshotEntity` row with the scalars and the section hashes. Always a
   new row, never an update.

## Triggers

Four triggers, sharing the same gate and pipeline above:

* **Fast path** — `PackageChangesObserver`'s install/update broadcast. Only fires while the process
  is alive (a context-registered receiver can't survive process death), so it's best-effort
  latency, not the correctness guarantee. `PackageChangesObserver` now emits
  `PackageChangeEvent(packageName, action)` (extended for this — its other consumers, which only ever
  needed "something changed, reload everything," were adapted to the new shape) instead of the bare
  `Flow<Unit>` this section originally described as a prerequisite.
* **Reconciliation** — sweeps every installed app (`InstalledAppsRepository`) through the batched
  gate query above. This is what actually guarantees completeness, since install/update broadcasts
  missed while the app was dead are otherwise lost forever. Runs once per app process start,
  implemented by `AppHistoryCaptureScheduler`, a `DefaultLifecycleObserver` whose `onCreate` (not
  `onStart`, which re-fires on every foreground return) calls `start()`; see
  [`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md#triggers).
* **Periodic `WorkManager` reconciliation** — a weekly `AppHistoryReconciliationWorker` covers long
  stretches where the app is never opened, when neither of the above two triggers ever fires.
  Constrained to battery-not-low and storage-not-low ("favorable conditions"); no network constraint,
  since reconciliation never leaves the device. See
  [`core/app-history/AGENTS.md`](../../../core/app-history/AGENTS.md#triggers) for the scheduling and
  `HiltWorkerFactory` wiring.
* **Phone app detail opening** — after successfully loading an installed package's hub, request
  `AppHistoryCaptureRepository.requestCapture(packageName)` to cover the gap before the delayed
  startup sweep. The request runs in the application coroutine scope, without blocking detail or
  being cancelled when detail closes. It reuses single-package reconciliation, including the
  recording flag, gate, and per-package mutex; persisted changes update the existing History card
  and timeline observers. APK-file and historical detail remain read-only. TV does not request
  capture on detail opening.

## Removal Handling

Per `app-history.md`: uninstalled apps keep their history in its own section, and an uninstall
followed by a reinstall is a break in the chain, drawn as one. Both are fully answerable at read
time from data already being stored, with no capture-side work at all:

* **"Is this package still installed?"** — a live comparison between the distinct `packageName`s
  that have history and the currently-installed set (`InstalledAppsRepository`), evaluated when the
  screen renders. Not a fact to capture or store; it's true only about right now.
* **"Was there a break in the chain?"** — structurally visible without an exact timestamp: if two
  adjacent snapshots for the same package have different `firstInstallTime`, an uninstall happened
  between them. The identity key we already store is sufficient; nothing extra is needed to detect
  the break, only to know precisely when it occurred.

An earlier version of this doc added a mutate-in-place `removedAt` column to capture the exact
uninstall moment. Dropped: nothing in `app-history.md`'s screens actually renders a removal date —
the "No longer installed" section shows a change count, not a date — so it was a field with no
confirmed consumer. `PackageManager` gives no way to reconstruct that date after the fact if it
turns out to be wanted later, so if a concrete "removed 3 weeks ago" requirement shows up, this
needs revisiting then, deliberately, rather than being spent as a speculative field now. Until then,
reconciliation only ever sweeps currently-installed packages (it iterates
`InstalledAppsRepository`'s live list), so a removed package is simply never visited — there is
nothing to detect or write. `ACTION_PACKAGE_REMOVED` in `PackageChangesObserverImpl` needs no new
handler for this design.

## Partial-Capture Marking

`app-history.md`'s `HI-20`: "diffing an incomplete snapshot as though it were complete... fabricates
changes." No schema mechanism is needed for this, and no separate "completeness" concept — the
diff engine (`HI-03`) is always comparing one section's hash against another
section's hash, never a whole snapshot at once (that's what the "Permissions · Components · Size"
stub label is built from), so a `null` hash on either side simply makes that one section
uncomparable. Ordinary null-handling in that comparison is the entire safeguard; nothing above it
needs naming or storing.

The one thing that has to be correct for that to hold: **a hash column is `null` if and only if that
section's `Result` failed — never for a legitimate result, including "unknown."** This matters for
exactly one section. `SigningSchemeRepository` returns `Result<SigningSchemes?>`, and capture stores
only its `versions` as `List<SigningSchemeVersion>?`, where
the *inner* `null` is a legitimate, successfully-determined "structurally ambiguous, never guess"
answer (`core:apps/AGENTS.md`), not a failure — left as a bare `null` it would be indistinguishable
from a failed capture. Capture must hash that legitimate-unknown result too (a canonical sentinel,
e.g. serialized JSON `null`), so it dedups into its own shared blob like any other repeated value.
Every other section's success type is non-nullable (`Result<AppDetail>`, `Result<NativeLibraries>`),
so this ambiguity doesn't exist for them — a successful call always has real content to hash, even an
empty list.

Worth being precise about: `permissionsHash` through `installedSplitsHash` (eight of the ten hash
columns) all derive from the single `AppDetailRepository.details()` call, and a failure there aborts
the whole row (step 3) rather than producing a partial one — so in any row that exists, those eight
are always all-present together, never independently null. Only `nativeLibrariesHash` and
`signingSchemeHash` (each its own separately-fetched repository) can genuinely vary independently
today. Modeling all ten symmetrically isn't wrong — it's headroom for `AppDetail` itself later being
decomposed the way these two already are — but it's headroom, not a reflection of today's real
failure granularity.

## Open Questions

Not yet resolved — flagging rather than silently deciding:

* **Observation tier scope (`HI-10`).** Grant state is dropped (see below). Enabled-state and
  install-source observations are still notionally in scope per `app-history.md`, but have no
  schema here yet — they don't fit the content-addressed snapshot model (no new version, no full
  re-capture) and need their own lightweight append-only shape.
* **`uid` inclusion.** Flagged above as borderline; kept for now, worth revisiting.
* **Fast-path broadcast trigger not independently verified on-device.** Reconciliation was proven
  end-to-end on an emulator (real snapshot/blob rows, content-addressing visibly working, zero
  partial-capture failures). The fast path's `PackageChangesObserver` wiring compiles clean and
  reuses the same proven `capture()` path, but `ACTION_PACKAGE_REPLACED` is a protected broadcast
  `adb` can't synthesize, and a real reinstall kills the process before its own receiver reacts — so
  this is reasoned, not demonstrated, confidence. Worth a real install/update test on a throwaway
  package before relying on it. A real ordering bug was found (review, not on-device) and fixed on
  this path before it ever shipped: `AppDetailRepository` and its three siblings each independently
  subscribed to `PackageChangesObserver.observe()` to clear their caches, racing the fast path's own
  subscription with no ordering guarantee between them — a lost race could persist stale cached
  content under the new install timestamp, permanently, since the gate only compares timestamps and
  would never revisit it. Fixed by moving invalidation out of `observe()`'s independent collectors
  and into `PackageChangesObserver.runBeforeNotifying`, which runs synchronously inside `onReceive`
  before any event is emitted — see [`core/apps/AGENTS.md`](../../../core/apps/AGENTS.md).

## Changes to the Product Design

`app-history.md` originally scoped permission grant changes as part of the `HI-10` observation
tier. Dropped for R1: grant state is device/runtime state (who currently has what permission),
not a fact about the app, the same distinction that already excludes device-feature availability
from live `AppDetail`. `app-history.md` has been updated to remove grant-state examples and
rationale; enabled-state and install-source observations are unaffected by this change.
