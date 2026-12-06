# core:apps Module

## Purpose and Boundary

Core domain module for installed-app and APK analysis. It owns platform extraction, normalization,
caching, and the domain models consumed by features.

Expose repositories and typed models, not Android framework structures. Features may interpret the
domain data for presentation but must not repeat extraction or security policy.

## Modules

The domain is split per [core API/impl split](../../docs/app/technical/core-api-impl-split.md).

* `api` (`sk.styk.martin.apkanalyzer.core.apps.api`) - repository and resolver interfaces, models,
  the `*Text.kt` labels with their strings, pure predicates and helpers over the models (`filterBy`,
  `search`, `comparator`, `requirements`, `groupedByLibrary`, `resolveAppInstallSource`,
  `resolveCertificateTrustLevel`, the `isLaunchable`/reachability predicates), and the fakes and
  model factories in `testFixtures`. No Hilt and no platform access.
* `impl` (`sk.styk.martin.apkanalyzer.core.apps.impl`) - every `*Impl`, the `AppsModule` bindings,
  manifest and signing-block parsing, and the `PackageInfo`/`ApplicationInfo` helpers
  (`isSystemInstalledApp`, `resolveAppCategory`). Everything is `internal`; only the app shells
  depend on it.

## Domain Package Map

The module uses package-by-domain organization. Each domain package exists in both modules under the
same name: `api` keeps its interface, models, and labels; `impl` keeps its implementation and private
analysis helpers.

* `model/` - the small set of app-level models composed across domains.
* `signing/` - certificates, signer history, trust, algorithms, and signing-scheme inspection.
* `permissions/` - one app's declared and used permissions and typed protection metadata.
* `components/` - activities, services, receivers, providers, intent filters, and path permissions.
* `manifest/` - binary manifest parsing and readable XML rendering.
* `intentfilters/` - cached, on-demand lookup of parsed component intent filters, built on
  `manifest/`'s `ManifestParser`.
* `installsource/` - raw installer chain and source classification.
* `devicefeatures/` - device capabilities and app/device requirement comparison.
* `packaging/` - installed splits, the APK files behind an app reference, native-library existence
  and breakdown, and APK size.
* `usagestats/` and `storagestats/` - permission-gated device statistics.
* `export/` - single-app APK and icon export. Multi-app inventory export lives in
  [`core:app-export`](../app-export/AGENTS.md).
* `sdkversion/` - Android version labels. `SdkVersionResolver` is in `api`; the version array it
  reads is an `impl` resource.
* `sorting/` - `AppSortType` and its comparator over `InstalledApp`, shared by the phone and TV app
  lists so both order apps identically. Which options a screen offers stays with the screen.
* `filtering/` - `AppFilterState`, the `filterBy` predicate, permission presets, quick filters, and
  the in-memory `AppFilterRepository` both app lists filter through. `AppFilterRepositories` hands out
  an independent repository per `AppFilterScope` id (the list scope is the shared one above), so a
  feature that filters apps for its own purpose, such as inventory export, never changes the
  visible app list and `core:apps` never names that feature.
* `search/` - `List<InstalledApp>.search(query)`, the fuzzy name-and-package matcher both search
  screens use.

Keep the Hilt bindings grouped by these domains. A new independent repository family earns its own
domain package; do not return to flat `analysis/`, `model/`, or `util/` grab-bags.

Shared presentation text lives next to its domain, in `api`'s `*Text.kt` files with the strings in
`api`'s `res/`: labels and explanations for install sources, certificates, components, device
requirements, split APKs, and the General info fields. Both app-detail UIs (phone and TV),
`core:app-history`, and inventory export use them, so every explanation is written and translated
once. Requirement sectioning (`requirements`) and native-library grouping (`groupedByLibrary`) live
here for the same reason. Copy only `feature:app-detail` shows lives in that feature: its `domain`
when phone and TV both show it, its `phone` module otherwise.

## Repository and Cache Boundaries

`InstalledAppsRepository` is the live source for installed apps. `AppDetailRepository` orchestrates
the domain analyzers for one installed package or APK file.

App-detail cache entries describe the app only. Do not fold device-dependent availability into a
cached `AppDetail`; consumers combine app facts with device repositories separately.

`PackageChangesObserver` invalidates installed-package data. APK-file inputs and device state have
different lifecycles and must not be smuggled into that cache key.

`PackageChangesObserverImpl.observe()` is one `BroadcastReceiver` shared across every caller
(`shareIn(appScope, SharingStarted.WhileSubscribed(), replay = 0)`), not a fresh registration per
subscriber — independent consumers each registering their own receiver for the same broadcasts was
the previous, wasteful shape. `InstalledAppsRepositoryImpl`, `AppSigningRepositoryImpl`, and
`core:app-history`'s fast-path capture are genuine reactive consumers of the event stream and still
subscribe via `observe()`; each subscribes permanently at construction (`shareIn(appScope,
Eagerly/Lazily, ...)` or `.launchIn(appScope + ...)`), so in practice the shared receiver stays
registered for the app's lifetime; a future consumer that subscribes and later fully unsubscribes
would see the receiver tear down and re-register around that gap, which `replay = 0` makes safe to
reason about (a late subscriber only ever sees events after it attaches).

`AppDetailRepositoryImpl`, `IntentFiltersRepositoryImpl`, `NativeLibrariesRepositoryImpl`, and
`SigningSchemeRepositoryImpl` don't need the event stream at all — they only ever clear their cache
on any change — so they call `PackageChangesObserver.runBeforeNotifying { cache.clear() }` instead of
subscribing to `observe()`. This isn't just a simpler call site: it fixes a real race. Their old
`.onEach { cache.clear() }.launchIn(...)` collectors ran as independent coroutines with no ordering
guarantee relative to any other `observe()` collector reacting to the same broadcast — including
`core:app-history`'s fast-path capture, which could read a stale cached `AppDetail` before the
invalidating collector got scheduled, and permanently persist it under the new install timestamp.
`runBeforeNotifying`'s registered actions run synchronously inside `onReceive`, before `trySend`, so
every cache is guaranteed clear before the event is observable by anyone — a structural
happens-before, not a probabilistic one from coroutine scheduling.

Expensive device-wide signing work is shared lazily. Single-app signing-scheme inspection is itself
expensive (it reads the APK's signing block directly) and only the Certificates screen shows it, so
it is fetched lazily and separately by `SigningSchemeRepository` rather than being collected as part
of the device-wide signer index or the app-detail path.

## Loading Observability

Use direct, readable messages in the form `<operation> loading <started|finished|degraded|failed>`
with useful result counts or context. INFO marks successful public-load completion, WARN marks
degraded results, and ERROR marks terminal failures.

DEBUG marks the start and finish of an internal stage only when that stage is itself expensive — a
platform/IPC query, a file or manifest read, a loop that calls into the platform once per item. A
pure in-memory mapping over data already fetched does not earn a DEBUG pair. Use
`PerformanceTrace.timedSection` (`core:common`) for every such stage instead of logging and setting a
trace metric by hand: it logs the started/finished pair and records the duration as a `<metric>`
trace attribute in one call. `AppDetailRepositoryImpl.timedStage` is a thin wrapper around it for that
file's `"App detail <stage> loading"` wording; repositories with only one or two timed stages
(`InstalledAppsRepositoryImpl`, `StorageStatsRepositoryImpl`, `UsageStatsRepositoryImpl`) call
`timedSection` directly. If a stage can also degrade to a fallback, add a WARN for that outcome on
top of the timing — don't stack a WARN onto every stage, only the ones that actually can degrade.

Attach a throwable only for unexpected recoverable degradation or terminal failure, and only at the
layer that owns that outcome. Let coroutine cancellation propagate without logging it. Package names
and APK file paths are valid diagnostic context.

`AppDetailRepositoryImpl` owns one `app_detail_load` trace around the complete public request,
including cache hits. Every internal stage (package query, certificates, permissions, packaging,
...) records its own `<stage>_ms` metric via `timedStage`, alongside the bounded analysis mode,
cache result, and terminal outcome attributes; package names and APK paths remain local log context,
not trace attributes. Component intent-filter parsing is not one of these stages: it is fetched
lazily and separately by `IntentFiltersRepository`, which owns its own `intent_filters_load` trace,
because only the Components and Intent Filters screens ever need that data — the hub only needs
component counts. Native library detail and signing-scheme detection follow the same pattern: they
are fetched lazily and separately by `NativeLibrariesRepository` (`native_libraries_load` trace) and
`SigningSchemeRepository` (`signing_scheme_load` trace) respectively, because only the
general-info/native-libraries screens and the Certificates screen need that detail — the hub does
not need any of it.

Use `startCancellableTrace` for trace lifetime and cancellation outcome. Classify cached and uncached
results from facts persisted in `AppDetail`; nullable storage, usage, certificate, and packaging data
must not be promoted into guessed telemetry outcomes.

## Signing Semantics

* `apkContentsSigners` is the current signer set. Multiple current signers form one package identity
  and cannot use signing-key rotation.
* For one current signer, `signingCertificateHistory` is Android's verified rotation lineage in
  oldest-to-current order. Keep current and historical certificates as separate lists.
* Historical certificates are previously trusted keys. Do not claim they can sign normal updates;
  capabilities depend on lineage metadata Android does not expose here.
* Preserve X.509 validity as `Instant`. Convert only for display and compare exact instants.
* Equal issuer and subject means self-issued, not self-signed. Call a certificate self-signed only
  after verifying its signature with its own public key.
* Signature-algorithm assessment describes the digest only. Unsupported names stay unknown, and
  overall security also depends on key type and size.
* `SigningInfo` does not expose APK signing schemes. Scheme detection reads the APK directly,
  verifies v1 through the JAR verifier, and parses recognized v2/v3/v3.1/v3.2 signing-block IDs.
* Structural ambiguity or verification failure yields unknown scheme data, never a guessed list.
* v3.2 is a hybrid signature: a classical and a post-quantum signer. Android 17+ makes the
  post-quantum key the current signer and inserts the hybrid classical key into
  `signingCertificateHistory` just before it. Signing-block pairs are not covered by any signature,
  so anyone can add one; like Android, read only the first block per ID. `ApkSignatureChecker`
  confirms a v3.2 signer only when its signature checks out and its declared content digests equal
  the ones every v2/v3/v3.1/v3.2 signer agrees on. Only confirmed signers become
  `SigningSchemes.isHybridSigner`, so screens never present the classical partner as a past key and
  a planted block cannot relabel a real past key. The post-quantum signer cannot be checked on the
  JVM, so it is never confirmed; Android reports it as the current key anyway. Say the hybrid
  signature is present, never verified.
* `SourceStampVerifier` mirrors the platform's hidden `SourceStampVerifier`: no `stamp-cert-sha256`
  entry or no stamp block is `Absent`; otherwise it checks the stamp's signatures over the digests
  the APK's own v3/v2 signers declare and over the JAR manifest's SHA-256. It relies on Android
  having verified the APK's signers against its contents, at install or when parsing an APK file,
  and Android may have verified a different scheme than the stamp covers. So every v2/v3/v3.1/v3.2
  signer must declare the same content digests, and an APK with any v2+ block needs a v2 or v3
  block for the stamp to cover; JAR-only coverage counts only for v1-only APKs. Zip entries are read
  with size caps. Anything that fails to check is `Mismatch`. `GooglePlay` needs the verified stamp
  certificate to match Google Play's stamp key, which Google does not publish; its SHA-256 was taken
  from Play-installed apps, where `apksigner` verifies the stamp. Any other verified key is
  `Unrecognized`, carrying the stamp certificate's subject, which its maker chose freely — show it
  as unverified, never as an identity.

## Device Requirement Semantics

`AppDetail` describes what an app requires; device features describe what this device provides.
Consumers combine the two while mapping UI state.

Device feature discovery is memoized because the platform feature set cannot change without reboot.
Read the complete set once rather than calling `hasSystemFeature` repeatedly.

Hardware feature names and OpenGL ES versions are different domain variants. Device support can be
available, unavailable, or unknown; a failed device query must not become "missing."

Native-library data follows a stricter version of the same boundary: it is not part of `AppDetail` at
all. The full shipped ABI/library set comes from `NativeLibrariesRepository` instead, fetched lazily
by the screens that need it; compare it with `Build.SUPPORTED_ABIS` at that consuming layer.

## Manifest and Component Semantics

Components are what the APK declares, not what is enabled right now. `AppDetailRepositoryImpl`
passes `MATCH_DISABLED_COMPONENTS` to the package query and to launcher detection, so a component
the manifest or the app itself disabled is still listed, and `isLauncher` means "declares a launcher
intent filter". Enabled state is runtime device state, like grant state: apps toggle it without an
update, and `core:app-history` must never see it change. Keep it out of `AppDetail`.

`DisabledComponentsRepository` reads that state live and uncached for an installed package. It
queries the package with and without `MATCH_DISABLED_COMPONENTS`; the platform omits components that
are effectively disabled from the second query, whether the manifest or a runtime toggle turned them
off, so declared-but-absent means disabled. `DisabledComponents` keys names by `ComponentKind`,
because different kinds may share a class name. APK files and recorded versions have no such state.

`PackageInfo` does not enumerate declared intent filters. Query APIs only return filters matching an
intent the caller already knows, so manifest parsing is required.

Parse the base manifest and every installed split manifest. Normalize relative component class names
before keying filters by `ComponentIntentFilterKey`, and include component kind in the key because
different kinds may share a class name. `IntentFiltersRepository` returns this keyed map as-is;
joining it to a specific component list is a feature-layer concern, since only the Components and
Intent Filters screens need it.

Preserve actions, categories, data rules, priority, order, and link-verification requests. Multiple
`<data>` elements accumulate within one filter. Host and port are one authority rule; flattening them
independently creates invalid cross-products. Ignore a port without a host, matching Android.

Split parsing is all-or-nothing. If any required split manifest fails, return failure rather than a
partial result that callers could misread as "no filters."

## External Reachability Semantics

These are technical facts for component filtering, not a general security verdict.

* Exported alone is not a finding.
* A disabled component is unreachable. The reachability and `isLaunchable` predicates take
  `isDisabled`, so a disabled component is neither unguarded nor launchable, and
  `exportedExplanationRes` has no reachability sentence for it. Inputs without live state pass
  `false`.
* Launcher activities are expected to be exported and are excluded from the installed-app
  "unprotected" classification.
* An installed activity is unguarded only when launcher status is known to be false and no permission
  is required.
* Services and receivers are unguarded when exported without a required permission.
* A provider is unguarded when top-level read or write access is open or any path permission opens a
  path.
* APK-file activities have unknown launcher status. Their technical filter may include the launcher;
  features must not promote that uncertainty into a finding.

`ProviderInfo.pathPermissions` is already available when providers are queried. Model each path,
match type, and optional read/write permission. A path entry with neither permission opens that path.

Path permissions can add exposure but cannot prove an otherwise open provider is guarded: uncovered
paths remain subject to the top-level permission.

## Packaging Semantics

`ApkFilesResolver` is the one way to find the APK files behind an `AppReference`: the base APK and
installed splits of an installed package, or the file itself for an APK file, which must parse as an
APK. Code that reads APK contents directly, such as native libraries, signing schemes, and
`core:trackers`, goes through it so installed apps and APK files are read alike. Callers that need a
full `ApplicationInfo` or `PackageInfo` for resources, icons, or flags query `PackageManager`
themselves.

Compute installed APK size from the same split list exposed to consumers so totals and breakdowns
cannot diverge. Split-APK size and classification live as private helpers in
`AppDetailRepositoryImpl`, their only consumer.

Read native libraries from base and split ZIP entries. Keep one file record per library name and ABI;
derive distinct ABI and library-name summaries rather than storing competing copies. This logic lives
as private helpers in `NativeLibrariesRepositoryImpl`, their only consumer — none of it is part of
`AppDetail`. The per-file breakdown (`NativeLibraries`, with size and containing-APK per library) is
expensive to build and only two screens need it, so it is fetched lazily and separately through
`NativeLibrariesRepository` rather than computed eagerly on every app-detail load.

Install-source models preserve the installing, initiating, and originating chain. Source
classification is a pure function over that chain and app flags, not another platform resolver call.
