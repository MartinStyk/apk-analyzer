# core:common Module

## Purpose and Boundary

Foundation module for infrastructure and models shared across otherwise independent domains. The
package is `sk.styk.martin.apkanalyzer.core.common`.

Keep this module small and dependency-safe. Feature-specific policy, UI components, and app-analysis
logic do not belong here.

## Package Map

* `applanguage/` - reads the per-app language setting (API 33+ `LocaleManager`) behind
  `AppLanguageRepository`.
* `coroutines/` - injectable dispatchers, flow helpers, and cancellation-safe result capture.
* `logger/` - the repository logging facade.
* `performance/` - performance instrumentation contracts and the internal Firebase adapter.
* `analytics/` - shared event transport and the internal Firebase adapter. Feature-specific events
  and mappings stay in their feature's domain module. Both applications set the `form_factor`
  user property (`phone` or `tv`) at startup so their events can be separated in Firebase reports.
* `review/` - in-app review eligibility tracking and the internal Play Core adapter.
* `prompt/` - the popups the app shows without being asked. Each one is a `PromptCheck` bound
  `@IntoSet`: it names its `Prompt`, pushes `isDue`, and records itself in `onShown`. The
  `PromptCoordinator` hands out the first due check in `Prompt` declaration order, which is the
  priority, and counts a check as not due until it reports. The phone app shell asks for one prompt
  per main-tab visit and maps each `Prompt` to how it is shown. To add a popup, bind a check; a new
  kind of popup also adds a `Prompt` value and its branch in the shell. Each check owns its policy in
  the module that owns the feature. `SessionAccomplishments` is the in-memory signal that the user
  finished something worthwhile this run (a qualified app-detail session or a finished export).
* `settings/` - generic typed DataStore persistence and preference keys.
* Feature flags live in [`core:feature-flags`](../feature-flags/AGENTS.md), not in this foundation
  module. Each application supplies its `ApplicationVariant` through Hilt; these identity bindings
  remain an exception to the platform-only `@Provides` rule.
* `model/` - genuinely cross-module value types such as app references, source classification, file
  sizes, and the phone identity `DeviceId`.
* `resources/`, `clipboard/`, `digest/`, `device/`, `file/`, and `io/` - shared platform adapters and
  focused utilities. `file/`'s `ShareFileManager` creates an empty file in a cache subdirectory and
  returns its `content://` URI for sharing; it recreates the subdirectory on every call so only the
  latest shared file stays on disk. The URI comes from the app's `FileProvider` (authority =
  application ID), whose `cache-path` in `app` must keep covering the cache directory.   `device/`'s `DeviceInfoProvider` wraps `Settings.Secure.ANDROID_ID` (as a `DeviceId`), the name
    the owner gave the phone (`Settings.Global.DEVICE_NAME`, `null` when unset), and the `android.os.Build`
  manufacturer, model, and supported ABIs behind an interface so callers never touch `@SuppressLint("HardwareIds")`,
  `ContentResolver`, or `Build` directly. It also exposes Android's `ActivityManager.isLowRamDevice`
  classification for callers deciding whether to do speculative work; this is not current memory
  pressure or an app-defined RAM threshold. `io/`'s
  `InputStream.limited(byteCount)` wraps a stream so it EOFs after exactly `byteCount` bytes without
  ever closing the underlying stream — for callers handed a stream they don't own the lifecycle of,
  e.g. a platform callback multiplexing several files over one shared file descriptor, where closing
  or over-reading breaks delivery of whatever comes next. Wrapping first lets the caller use ordinary
  `copyTo` (check its `Long` return against the expected count to detect truncation) and, on failure,
  call `LimitedInputStream.drainRemaining()` to consume whatever of that byte range was never read,
  so the shared stream's position is still correct for the next consumer. Ordinary "copy this whole
  file" callers still want a plain `use { input.copyTo(output) }`.

## Durable Contracts

* `Context.shareFile(uri, mimeType)` opens the system share sheet with temporary read access to a
  content URI. Screens choose the MIME type and handle an unavailable share sheet from its `Result`.

* `file/`'s `DocumentFileManager` writes destination URIs, reads source URIs, and reads document display names on the IO
  dispatcher. `writeOrDeleteOnFailure` closes the stream, empties the incomplete output, and then deletes it on
  failure, including cancellation, because some document providers report a delete as successful without
  removing the file; use it only for disposable output, never edits to an existing document.
  `read` closes the input it opened. Read and write failures return `Result.failure`, cancellation propagates, and metadata lookup failures
  are logged before returning the caller's fallback name.

* Inject `DispatcherProvider`; never hardcode a dispatcher.
* Cancellation-safe result helpers must rethrow coroutine cancellation rather than convert it into
  a failure value.
* Use `Logger`, never Timber or Crashlytics directly outside this module.
* Use severity-specific `Logger` methods with plain, readable messages. Do not add typed logging
  events, formatter helpers, or logging-only wrapper functions.
* Throwable-bearing WARN and ERROR logs record Crashlytics non-fatals. Attach the throwable once at
  the boundary that owns the degraded result or terminal failure.
* Crashlytics only receives INFO and above (`Logger.d`/`Logger.v` never reach it). Its `.log()` buffer
  is a limited-size breadcrumb trail sent only alongside a crash or non-fatal, not a live stream —
  DEBUG-level per-stage detail belongs in local logcat only, or it crowds out the breadcrumbs that
  matter by the time a crash actually happens.
* Firebase Performance imports stay inside the internal adapter in this infrastructure module.
  Domain core modules and feature modules depend only on `PerformanceTracker` and
  `PerformanceTrace`. This module already owns the Firebase-backed logging facade, while the app
  convention plugin remains responsible for packaging and instrumenting the SDK.
* Time an expensive stage with `PerformanceTrace.measuredSection` (records a metric, no logging) or
  `PerformanceTrace.timedSection` (same, plus a paired DEBUG started/finished log) instead of calling
  `measureTimedValue` and setting the trace metric by hand at each call site.
* `AppReference` is the shared type-safe distinction between an installed package and an APK file.
  `PackageManager.resolveApplicationInfo(reference)` is the one way to get its `ApplicationInfo`; for
  an APK file it points `sourceDir` at the file, so APK readers treat both kinds alike.
* Pass a phone's identity as `DeviceId`, never a raw `String`. Only Room columns and feature
  navigation keys, whose `api` modules depend on nothing, keep the raw value.
* `AppSource.isSideloaded` intentionally groups sideloaded, local-install, and unknown sources while
  excluding recognized stores and system-preinstalled apps.
* Add preference keys to the typed persistence contract rather than creating feature-local
  DataStore instances.
* Read a preference with `persistenceRepository[key]` in a suspend context; use `observe(key)` for
  reactive reads and `save(key, value)` for writes.
* Play Core review APIs stay inside `review/`'s internal adapter, same rule as Firebase Performance.
  The review popup is a `PromptCheck`: it is due after two qualified app-detail sessions and records
  `ReviewFlowRequested` when the coordinator hands it out. It deliberately has no cooldown or
  lifetime cap beyond "ask once" — Play's own quota governs repeat frequency, and reimplementing that
  policy locally is unnecessary.
