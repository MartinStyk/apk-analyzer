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
* `engagement/` - `SessionAccomplishments`, an in-memory signal that the user finished something
  worthwhile this run (a qualified app-detail session or a finished export), and
  `EngagementPromptCoordinator`, which serialises the prompts the app shows unasked. Each prompt is an
  `EngagementPrompt` bound `@IntoMap` under its `EngagementPromptId`; the enum's declaration order is
  the priority. The coordinator shows one prompt at a time: the others wait, and the highest-priority
  waiting one shows once the app shell reports the open one handled. There is no cooldown between
  different prompts. Each prompt decides when it is due; the policy stays in the module that owns it.
  To add a prompt, add an id, bind its `EngagementPrompt`, and present it in the app shell, which
  maps every id to its presenter.
* `settings/` - generic typed DataStore persistence and preference keys.
* Feature flags live in [`core:feature-flags`](../feature-flags/AGENTS.md), not in this foundation
  module. Each application supplies its `ApplicationVariant` through Hilt; these identity bindings
  remain an exception to the platform-only `@Provides` rule.
* `model/` - genuinely cross-module value types such as app references, source classification, and
  file sizes.
* `resources/`, `clipboard/`, `digest/`, `device/`, `file/`, and `io/` - shared platform adapters and
  focused utilities. `file/`'s `ShareFileManager` creates an empty file in a cache subdirectory and
  returns its `content://` URI for sharing; it recreates the subdirectory on every call so only the
  latest shared file stays on disk. The URI comes from the app's `FileProvider` (authority =
  application ID), whose `cache-path` in `app` must keep covering the cache directory. `device/`'s `DeviceInfoProvider` wraps `Settings.Secure.ANDROID_ID` and the `android.os.Build`
  manufacturer and model behind an interface so callers never touch `@SuppressLint("HardwareIds")`,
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
* `AppSource.isSideloaded` intentionally groups sideloaded, local-install, and unknown sources while
  excluding recognized stores and system-preinstalled apps.
* Add preference keys to the typed persistence contract rather than creating feature-local
  DataStore instances.
* Read a preference with `persistenceRepository[key]` in a suspend context; use `observe(key)` for
  reactive reads and `save(key, value)` for writes.
* Play Core review APIs stay inside `review/`'s internal adapter, same rule as Firebase Performance.
  The review tracker's `EngagementPrompt.requests` is a one-shot event stream (`Flow<Unit>`), not
  observable state — showing the review dialog is a side effect, and this codebase's rule that
  one-shot signals go through an event channel rather than state applies here too, even though this
  tracker sits below the ViewModel layer. It deliberately has no cooldown or lifetime cap beyond
  "ask once" — Play's own quota governs repeat frequency, and reimplementing that policy locally is
  unnecessary.
