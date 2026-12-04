# Apk Analyzer Agent Instructions

Android app for inspecting installed apps and APK files — permissions, components, certificates,
device-wide statistics. Multi-module, Kotlin, Compose, Hilt.

**Every module has its own `AGENTS.md`. Read it before working inside that module** instead of
re-deriving the module's structure.

## Non-Negotiables

* Kotlin only. Jetpack Compose only — no XML layouts. Hilt only — no Dagger or Koin.
* Coroutines and flows only for concurrency. Never `Thread`, `Executor`, or `runBlocking`.
* Don't add a dependency. [`gradle/libs.versions.toml`](gradle/libs.versions.toml) is the only
  source of coordinates and versions; if a new library seems necessary, ask first.
* Never write comments or KDoc — not even when the WHY seems non-obvious. Use self-documenting
  names and structure. The only exceptions are an explicit request for a comment in that instance,
  and KDoc on `@AppFunctionDeclaration`/`@AppFunctionSerializable` declarations in
  `core:app-functions`, which the App Functions platform reads as the agent-facing tool
  description — see that module's `AGENTS.md`.
* Never hardcode a user-facing string in a Composable. Use `stringResource` backed by
  `res/values/strings.xml` in the module that owns the UI.
* Never hardcode SDK levels or the JVM toolchain in a module's `build.gradle.kts` — they come from
  [`AndroidSdk.kt`](build-logic/convention/src/main/kotlin/sk/styk/martin/apkanalyzer/utils/AndroidSdk.kt)
  and [`Kotlin.kt`](build-logic/convention/src/main/kotlin/sk/styk/martin/apkanalyzer/utils/Kotlin.kt).
* **Commits are authored as the human user only.** Never add `Co-Authored-By: Claude`,
  `Claude-Session:`, or any AI co-author trailer. See the `git-commit-author` skill.

## Development Workflow

Before changing code:

1. Understand the requirement and define its acceptance criteria.
2. Search the repository for existing implementations of similar behavior.
3. Identify the relevant modules, classes, interfaces, and module-level `AGENTS.md` files.
4. Understand the existing architecture, patterns, and constraints.
5. Create a concise implementation plan.
6. Implement the smallest clean solution that satisfies the requirement and fits the architecture.
7. Run the relevant build checks from [Verifying a Change](#verifying-a-change).
8. Inspect the complete Git diff, including changes made earlier in the worktree.
9. Perform a self-review for correctness, scope, architecture, failure states, and leftover code.
10. Fix every issue found during self-review.
11. Run the relevant verification again after the final fix.

Do not start implementing before understanding the existing implementation and patterns. Do not
introduce a new abstraction, framework, architecture pattern, or utility when an existing solution
can be reused.

## Engineering Principles

* Prefer existing patterns over introducing new ones.
* Keep changes focused on the requested behavior and do not modify unrelated files.
* Prefer simple solutions over clever ones and avoid speculative abstractions.
* Reuse existing functionality instead of duplicating it.
* Preserve the architecture. Move or restructure code when necessary for a clean implementation,
  but ask before making a large architectural change.
* Consider failure states, empty states, and cancellation paths.
* Do not hide errors with broad exception handling.
* Do not leave debug code, temporary logging, or TODOs in production code.

## Verifying a Change

Move fast: don't run `detektDebug`, `lintDebug`, `spotlessCheck`, or `validateAgentContext` after
every edit. CI runs the whole-app check on every push — let it catch those, and fix failures in a
follow-up commit instead of gating local iteration on them.

| When | Run |
|---|---|
| Iterating on one module | `./gradlew :feature:apps:phone:compileDebugKotlin` |
| Writing or changing a class with unit tests | `./gradlew :core:apps:impl:testDebugUnitTest` |
| Before committing | `./gradlew spotlessApply` — the only gate required locally |
| Changing a rule in `build-logic/detekt-rules` | `./gradlew -p build-logic :detekt-rules:test` |
| Whole-app check (what CI gates on — don't run this locally unless debugging a CI failure) | `./gradlew spotlessCheck detektDebug :build-logic:convention:detektMain :build-logic:detekt-rules:detektMain lintDebug testDebugUnitTest :build-logic:detekt-rules:test :app:assembleDebug :tv:assembleDebug validateArchitecture` |
| After changing a context file, skill, adapter, or the module graph | `./gradlew validateAgentContext` — skip this too; CI covers it |

A successful compile is not proof a Compose layout is correct. For visual or layout changes, render
the touched file's `@Preview` and look at the image:
`android studio render-compose-preview <file> <PreviewFunction> --project=ApkAnalyzer --output-image-file=<png>`.
It needs Android Studio open with the project `READY` in `android studio check`, but no device or
Gradle build. Fall back to the `run-app` skill when Studio isn't running or the change depends on
runtime state a preview can't fake. Two failure modes that pass every gate: text that wraps to three
lines inside a fixed-width column, and two indicators that disagree because each derived its own
answer.

`spotlessCheck` does not flag unused imports. Detekt's `UnusedImport` does. Deleting the last use of
something does not delete its import, so remove it in the same edit.

## Guardrails

Many rules in this file fail the build: the custom detekt rule set in
[`build-logic/detekt-rules`](build-logic/detekt-rules/AGENTS.md), built-in detekt and lint rules, and
`validateArchitecture`. [`docs/engineering/guardrails.md`](docs/engineering/guardrails.md) lists them.

* A finding means the code is wrong. Fix the code; never `@Suppress` it, add a baseline, or add an
  exclude to get the build green.
* When a rule is genuinely wrong, fix the rule and its test in the same change.

## Module Rules

Modules live under `app/`, `tv/`, `core/<name>/`, and `feature/<name>/{api,domain,phone,tv}/`;
`settings.gradle.kts` is the authoritative list.

* `feature/*/api` — depends on nothing, holds only `@Serializable` NavKeys and the tab-label string.
* `feature/*/domain` — optional, no UI: logic the feature's `phone` and `tv` share that belongs to
  this feature rather than to a domain, such as choosing between data sources for the feature's own
  navigation input. It depends on its sibling `api` and on `core` modules, never on `phone`, `tv`, or
  another feature. Create it when that logic gets its second consumer; until then it stays in `phone`.
* `feature/*/phone` — `api(projects.feature.<name>.api)`, its sibling `domain` if it has one, plus
  whichever `core` modules it needs.
* `feature/*/tv` — the TV screens for that feature, applied with `apkanalyzer.feature.tv`. Same rules
  as `phone`, but it never depends on its sibling `phone`. Logic both need moves to the feature's
  `domain` when it is about this feature, or to `core` when it is a domain rule other features use.
* `core/*` — may depend on other `core` modules. **Never** depends on a `feature` module.
* Every core domain module is split into `core/<name>/api` (applies `apkanalyzer.core.api`) and an
  implementation submodule (`impl`, applies `apkanalyzer.core.impl`). Everything else consumes it
  through `api` only; only the app shells depend on the implementation, so everything at its top
  level is `private` or `internal`. `design-system`, `common`, `navigation`, and `app-functions` stay
  single modules. See [core API/impl split](docs/app/technical/core-api-impl-split.md).
* A feature never depends on another feature's `phone` or `tv`. Cross-feature navigation goes through the
  target's `api` module.
* `app` — wiring only: the launcher Activity, the external-APK document Activity, nav hosts, and
  app-scoped Hilt bindings. Put no feature logic here.
* `tv` — the Android TV app, wiring only, shipped as a separate bundle under the same application
  ID. TV code depends only on shared `core` modules, `core:design-system:tv`, and feature `api`
  modules — never on `app`, `core:design-system:phone`, Material3, or a feature `phone` module. Phone code never
  depends on TV modules. See [`tv/AGENTS.md`](tv/AGENTS.md).
* `site/` — not a module: the public website the `Pages` workflow publishes to GitHub Pages from
  `develop`. Its pages are a user-facing contract; see
  [`core/app-export/AGENTS.md`](core/app-export/AGENTS.md#published-reference).
* Declare dependencies with typesafe accessors (`projects.core.appPermissions.api`), never
  `project(":core:app-permissions:api")`. Apply plugins with `alias(libs.plugins.apkanalyzer.*)`.
* A module's package matches its directory with hyphens removed: `core/user-preferences/api` →
  `core.userpreferences.api`, `feature/app-detail/phone` → `feature.appdetail.phone`. `app` uses the root
  package `sk.styk.martin.apkanalyzer` with no suffix.
## Architecture

### ViewModels

* Extend `ViewModel()` directly. No base class.
* Expose exactly one `val state: StateFlow<FeatureState>` and one
  `fun onAction(action: FeatureAction)` with a `when` dispatch. No other public methods.
* **Keep `onAction` easy to scan.** Prefer a `when(action)` that makes each action's effect clear.
  Keep simple assignments, short cohesive operations, guards, and state transformations inline.
  Extract a private handler when a branch contains substantial workflow logic, nested decisions,
  error handling, or sequencing that a meaningful name makes easier to understand. Extract to
  clarify responsibility, not merely to reduce statement count or move complexity elsewhere.
  Do not introduce action families solely to satisfy lint limits.
* Back `state` with an explicit backing field (`val state: StateFlow<S>` + `field = MutableStateFlow(...)`),
  never a private `_state` plus `asStateFlow()`. The same goes for any flow a class exposes.
* One-shot events go through `Channel<Event>(Channel.BUFFERED)` exposed as `receiveAsFlow()` —
  never as state.
* **State** — `sealed interface` or `@Immutable data class`. Never holds lambdas.
* **Event** — `sealed interface`. ViewModel→UI signals (navigation, toasts, system intents).
* **Action** — `sealed interface`. UI→ViewModel intents.
* Model back navigation as both an Action and an Event so the ViewModel never touches `Navigator`.
* In Composables: `collectAsStateWithLifecycle()` for state, `LaunchedEffect` for events.

### Data Layer

* Repositories and Managers are a public `interface` plus an `internal` `Impl` in the same module,
  bound with Hilt `@Binds` and scoped `@Singleton`. Keep the interface and implementation in
  separate files. Models declared alongside the interface stay in the interface file.
* Interface methods never throw. Return `Result<T>`, a nullable `T?`, or an empty collection.
* Inject `DispatcherProvider` and switch with `flowOn(dispatcherProvider.default())` or
  `withContext(dispatcherProvider.io())`. Never hardcode `Dispatchers.IO`.

### Hilt

* `@HiltViewModel` + `@Inject constructor`. When a ViewModel needs a runtime parameter, use
  `@HiltViewModel(assistedFactory = VM.Factory::class)` + `@AssistedFactory` + `@AssistedInject`.
* Modules are `@Module @InstallIn(SingletonComponent::class)` — an `interface` with `@Binds` for
  interfaces, a `class` with `@Provides` only for platform types.
* Prefer constructor injection over module `@Provides`.

### Navigation

* **Navigation 3** only. No legacy Jetpack Navigation.
* NavKeys are `@Serializable` and implement `NavKey`. `data class` when carrying parameters,
  `data object` when not. Keys reachable from other features go in `feature/*/api`; keys internal
  to one feature go in that feature's `phone/navigation/` or `tv/navigation/`.
* Register screens via `EntryProviderScope<NavKey>.<feature>Entries(navigator: Navigator)` in
  `feature/*/phone/navigation/`, then wire that call into the `entryProvider { }` block in
  `app/src/main/kotlin/sk/styk/martin/apkanalyzer/ui/ApkAnalyzerApp.kt`. A screen that isn't wired
  there is unreachable. TV screens register via `tv<Feature>Entries(navigator)` in
  `feature/*/tv/navigation/`, wired into `tv/src/main/kotlin/sk/styk/martin/apkanalyzer/tv/TvApkAnalyzerApp.kt`.
* **An `entry { }` block only delegates to one screen.** It calls a single `*Screen` with values from
  the key and lambdas that call `navigator`. Never compose anything else there: no wrapping
  composable, layout, `remember`, `LocalContext`, or platform call. Side effects such as opening
  system settings belong in the screen's event handling. Chrome shared by several screens (a banner,
  a frame) goes one level lower, inside the stateless content composable, so its `@Preview` shows
  what the user sees.
* Transitions: `bottomEntryMetadata()` / `slideFromEndEntryMetadata()` from
  `sk.styk.martin.apkanalyzer.core.designsystem.foundation.animation`.
* Multi-stack state lives in `:core:navigation` — see [`core/navigation/AGENTS.md`](core/navigation/AGENTS.md).

### Analytics

* A feature keeps its analytics in an `analytics/` package: `<Feature>AnalyticsEvent.kt` (what is
  tracked) and `<Feature>Analytics.kt` (the injected tracker plus the mapping to event and parameter
  names). An event that describes an app carries `analysis_mode`.

## Compose

* **Feature modules must never import `androidx.compose.material3`.** Use Compose foundation APIs
  plus the wrappers in `:core:design-system:phone`. If a component isn't wrapped yet, wrap it there first —
  see the `create-compose-component` skill. (`app` uses material3 directly for `Scaffold` and theme
  plumbing; that is the only exception.) TV code follows the same rule with
  `androidx.tv.material3` and the wrappers in `:core:design-system:tv`.
* Colors and type come from `AppTheme.colors` / `AppTheme.typography`, icons from
  `ApkAnalyzerIcons`. Never hardcode a color or reach for `MaterialTheme.colorScheme` outside
  `:core:design-system:phone`.
* Check the component inventory in [`core/design-system/AGENTS.md`](core/design-system/AGENTS.md) before
  calling a component — names don't always match file names.
* Collections in State classes and Composable parameters are plain read-only `List`, `Set`, and
  `Map`. [`.compose/stability.conf`](.compose/stability.conf) declares them stable to the Compose
  compiler, so never put a `MutableList`, `ArrayList`, or other mutable collection there — Compose
  would miss in-place changes. `@Immutable` on State data classes; `@Stable` on non-data classes
  used as Composable parameters.
* Every file with `@Composable` functions that draw UI has `@Preview` functions: `private`, suffixed `Preview`,
  wrapped in `ApkAnalyzerTheme { }` (`ApkAnalyzerTvTheme { }` in TV code), with realistic sample data. Preview the stateless content
  composable, never the ViewModel-dependent screen. A composable that draws nothing, such as a
  `*Effect` that only runs effects, needs no preview.
* Composable callbacks are present tense — `onClick`, `onSelectItem`, `onBack`. Never
  `onClicked`, `onItemSelected`, `onBackPressed`.
* **`LazyColumn` item keys must be unique across the whole list, not per section.** A sectioned list
  keyed on an item identifier crashes when the same identifier lands in two sections. Deduplicate in
  the ViewModel rather than compounding the key with the section.
* **Two indicators of the same fact must come from one predicate.** A verdict line and a row of
  icons that each recompute "is this a problem" will eventually contradict each other on screen.
* **A row that has nothing to show on tap means the item sheet is missing, not that the idiom is
  optional.** Don't neutralise the tap (`indication = null`, a no-op `onClick`) to hide a dead
  affordance — every list row in app detail is `tap = explain, long-press = copy`.

## Conventions

* `data object`, not plain `object`, for sealed interface members.
* **Logic lives in classes, not `object`s.** An evaluator, mapper, or policy is a class with an
  `@Inject constructor()`, injected where it is used, so it can take dependencies later and be
  replaced in tests. Keep `object` for constants and stateless holders with no logic.
* **A nullable primitive that encodes a variant or a third state is a type in disguise.** `Boolean?`
  meaning yes/no/unknown, or a `String?` whose null marks "a different kind of thing", belongs in an
  enum or a sealed interface. `Feature` (`Hardware` vs `OpenGlEs`) and `FeatureAvailability` in
  `core:apps` are the worked examples — both replaced exactly that shape.
* **Don't restate a variant in a second type.** When a fact already has a type
  (`AppDetailInput.Historical`), pass that type instead of mirroring it in another layer as a "target",
  "context", or capability set; each copy needs a mapping and drifts. Name what a caller needs with a
  value helper (`liveReference`) or one predicate per real fact (`isOnDevice`), not a flag per feature.
* **Extract a shared helper when the second consumer appears — and grep for a third before writing
  your own.** Duplicated composables here have reached three identical copies before anyone noticed.
* **A core module packages by domain once it holds more than one repository/manager family, not by
  layer.** A flat root full of repositories, a flat `model/` holding every data class, and a flat
  `analysis`/`util` grab-bag for internals is the shape to avoid — it forces you to open three
  unrelated folders to understand one concept. Once a second repository/manager family shows up,
  give each family its own subpackage holding its interface, impl, models, and any private
  supporting types together; keep only the handful of models every family composes into at the
  module's `model/` root. `core:apps`'s `signing/`, `permissions/`, `components/`, `manifest/`,
  `installsource/`, `devicefeatures/`, `packaging/`, `usagestats/`, `storagestats/`, `export/`, and
  `sdkversion/` packages are the worked example. A module with exactly one repository/manager family
  (e.g. `core:app-permissions`, `core:app-index`, `core:apk-files`) has no reason to do this yet —
  don't pre-split a module that hasn't earned it.
* No wildcard imports.
* **Time and byte sizes are typed.** A span of time is a `kotlin.time.Duration`, a point in time a
  `java.time.Instant` or `LocalDate`, and a byte size an `AppSize` — never an `Int`, `Long`, or
  `Double` whose name carries the unit (`timeoutMs`, `MAX_SIZE_BYTES`). Convert to a raw number only
  where an API needs one, such as Compose `tween(durationMillis = ...)`. App Functions schema
  declarations in `core:app-functions` stay primitive because the agent-facing schema needs them.
* Dates and times use `java.time` — never `java.util.Date`, `Calendar`, `TimeZone`, or the
  `java.text` date formats. Format an `Instant` for display with `localizedDate`/`localizedDateTime`
  from `core.designsystem.foundation.format`, which follow the user's locale and time zone.
* Combine input flows in one `combine(...)` call, never `combine(...).combine(...)` or
  `flow.combine(...).combine(...)`, even with other operators between them. For six inputs, use
  the typed `combine` overload in `core.common.coroutines`.
* Prefer `private`; `internal` for module-visible; `public` only for actual public API.
* `Logger` from `core.common.logger`, never raw Timber: `Logger.d("Tag", "msg")`,
  `Logger.e("Tag", throwable, "msg")`. Declare `private const val TAG` at file level.
* `@Serializable` for nav keys and new models. Parcelize only for existing Android-specific data
  already passed through intents/bundles.
* Any module can have JVM unit tests, including ViewModels in feature `phone` and `tv` modules,
  tested only through `state`, `events`, and `onAction`. Read the `write-unit-tests` skill before
  writing one: it defines the one test style. Write a test only if you can name the realistic bug it would
  catch; no coverage targets, no filler. Test libraries come from the `apkanalyzer.tests.unit`
  plugin; a library only one module's tests need goes in that module's build file. Don't add
  instrumentation or UI tests unless asked.

## User-Facing Copy

Write for non-technical users who understand Android basics. Active voice, present tense, sentence
case. Name the concrete thing rather than gesturing at it — "Shows which apps use the Camera
permission", not "View permission information". Never surface class names, internal identifiers, or
Android API names in a user-facing string.

## Skills

**Read the relevant skill in [`.claude/skills/`](.claude/skills/) before starting a matching
task** — skills hold the step-by-step procedures this file deliberately omits. Each skill's
frontmatter states when it applies.

`create-feature-module`, `create-core-module`, `create-compose-component`, `implement-navigation`,
`spotless-fix`, `git-commit-author`, `setup-local-tools`, `analyze-ci-failure`, `run-app`,
`navigate-app-adb`, `sync-design-changes`, `translate-strings`, `release-app`,
`capture-app-flow-media`, `triage-crashes`, `fix-crash`, `verify`, `appfunctions`,
`store-listing-carousel`, `write-unit-tests`.

All are shared by Claude and Copilot except `sync-design-changes`, which needs Claude's `DesignSync`
tool.

## Shared AI Context

* `AGENTS.md` files are canonical. Put guidance in the closest relevant `AGENTS.md`; never copy it
  into a tool-specific file.
* Scoped `AGENTS.md` files document durable context that cannot be inferred cheaply: module
  boundaries, package-level organization, required patterns, non-obvious behavior, and exceptional
  entry points.
* Do not maintain exhaustive file trees, copied interfaces, ordinary dependency lists, or
  implementation summaries that repository search can recover more accurately. Name a specific
  file only when it is a canonical reference, an assembly point, or misleadingly named.
* Prefer package or domain maps over source-file inventories. Adding or renaming an ordinary source
  file should not require an `AGENTS.md` update.
* `CLAUDE.md` files contain exactly `@AGENTS.md` and nothing else.
* `.github/copilot-instructions.md` is the Copilot adapter; Copilot also reads nested `AGENTS.md`
  directly. `.claude/skills/` is shared by both tools — never mirror skills into `.github/skills/`,
  `.github/prompts/`, or `.agents/skills/`.
* `validateAgentContext` enforces AGENTS/CLAUDE pairing, per-module coverage, skill frontmatter,
  duplicate skill locations, and that every local markdown link resolves.

## Production References

Read these instead of copying a template into a new file:

* [Assisted-injected ViewModel with `MutableStateFlow`](feature/app-detail/phone/src/main/kotlin/sk/styk/martin/apkanalyzer/feature/appdetail/phone/AppDetailViewModel.kt)
* [Standard flow-backed ViewModel with state, events, and actions](feature/settings/phone/src/main/kotlin/sk/styk/martin/apkanalyzer/feature/settings/phone/SettingsViewModel.kt)
