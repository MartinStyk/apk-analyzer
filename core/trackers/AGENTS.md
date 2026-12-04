# core:trackers Module

## Purpose and Boundary

Detects known tracker SDKs (advertising, analytics, crash reporting, location, profiling,
identification) in an installed app or APK file by matching the classes in its DEX files against
the [Exodus Privacy](https://exodus-privacy.eu.org) tracker list. It is split per
[core API/impl split](../../docs/app/technical/core-api-impl-split.md):

| Module | Package | Holds |
|---|---|---|
| `api` | `core.trackers.api` | `TrackersRepository`, `DetectedTracker`, `TrackerCategory` with its label and explanation strings (`TrackerCategoryText.kt`), and `TrackersRepositoryFake` in `testFixtures` |
| `impl` | `core.trackers.impl` | The bundled tracker list, DEX class-name reading, signature matching, and the Hilt binding |

This is its own module rather than a `core:apps` domain package because the tracker list is a
separate data source with its own license and update cycle. An online refresh of the list belongs
here. App detail reads trackers through `feature:app-detail:domain`'s `AppDetailSectionRepository`,
which phone and TV share, so both `app` and `tv` link `impl` for their Hilt graphs even though only
the phone shows trackers so far.

## Tracker List

* `impl/src/main/assets/trackers/exodus-trackers.json` is generated. Never edit it by hand, and never
  download it during a build. `./gradlew :core:trackers:impl:updateTrackerSignatures`, registered by
  the `apkanalyzer.tracker-signatures` plugin, downloads the Exodus list and keeps each tracker's id,
  name, website, categories, and code signatures. It drops trackers without a code signature and
  writes one tracker per line, sorted by id, so a diff shows only real changes.
* The task fails instead of writing a list the app would misread: a signature using pattern syntax
  other than `.`, a missing field, or a list below 90% of the bundled tracker count. Delete the file
  and rerun the task to accept a genuinely shorter list.
* The `Tracker signatures` workflow runs the task weekly, runs this module's unit tests, and pushes
  the file to `develop` when it changed. `TrackerCatalogTest` is that gate: an Exodus category the
  `TrackerCategory` enum doesn't know fails decoding until the enum gains it. The assets folder is
  also a test resource folder, so Gradle reruns the test when only the list changes.
* The list is licensed under the Open Database License, its contents under the Database Contents
  License. The file carries its source, attribution, and license. A screen that shows detected
  trackers credits Exodus Privacy.

## Detection Semantics

* Class names come from the class definitions of every root `classes*.dex` in the APK files
  `core:apps`'s `ApkFilesResolver` reports: the base APK and every installed split. These are
  classes the app ships, not types it only references. DEX files inside nested APKs or assets are
  not scanned.
* A signature matches anywhere in the dotted class name, like the Exodus regular-expression search,
  with `.` as a literal dot. One Aho–Corasick automaton over all signatures matches each class name in
  a single pass. `DetectedTracker.matchedSignatures` is the evidence for each result.
* A result means the tracker's code is in the APK, not that it runs or collects data. Renamed or
  obfuscated SDKs are missed, and SDKs the app never initializes are still reported, so copy says the
  app contains a tracker, never that it tracks the user.
* DEX files are untrusted input. Reads are capped at 64 MiB per file and every table offset and index
  is bounds-checked. The class names of one DEX file may not be longer in total than the file: valid
  files define each class once, so a crafted file that points many classes at one long name fails
  instead of decoding that name over and over for hours. The class loop checks for cancellation. A
  malformed DEX file, or a DEX version outside 035 to 040, fails the whole result rather than
  returning a partial list that reads as "no trackers".
* Results are cached per `AppReferenceCacheKey` and cleared through
  `PackageChangesObserver.runBeforeNotifying`. Each uncached load records a `trackers_load` trace.
* A second request for an app whose scan is still running waits for that scan and reads its cached
  result, through a per-app `Mutex`, instead of scanning the same APK twice. The app detail hub card
  and the Trackers screen it opens rely on this. The wait happens outside the trace, so a waiting
  request records a fast cache hit.
