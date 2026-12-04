# build-logic Module

## Purpose

`build-logic/convention` owns the Gradle convention plugins used throughout the repository. Android
SDK levels and the Kotlin JVM toolchain are centralized here and must not be repeated in module
build scripts.

## Convention Plugin Contracts

| Plugin | Responsibility |
|---|---|
| `apkanalyzer.agent-context` | Registers the root `validateAgentContext` task. |
| `apkanalyzer.architecture` | Registers the root `validateArchitecture` task. |
| `apkanalyzer.library` | Configures Android libraries, Kotlin, SDK levels, and formatting. |
| `apkanalyzer.application` | Configures the Android app, Google services, Firebase, and release builds. |
| `apkanalyzer.core.api` | Configures a core domain `api` module: Android library, coroutines and serialization runtimes, the serialization plugin, and `apkanalyzer.tests.unit` for `testFixtures`. No Hilt or Compose. |
| `apkanalyzer.core.impl` | Configures a core domain implementation module: Android library plus Hilt. |
| `apkanalyzer.feature.api` | Configures serialization and Navigation 3 for dependency-light feature APIs. |
| `apkanalyzer.feature.phone` | Configures Compose, Hilt, Navigation 3, and shared UI/navigation modules. |
| `apkanalyzer.hilt` | Applies Hilt and KSP compiler configuration. |
| `apkanalyzer.tests.unit` | Enables `testFixtures` and supplies the shared test libraries. A module declares only a test library no other module needs. |
| `apkanalyzer.compose` | Applies Compose, serialization, the BOM, and shared Compose/navigation bundles. |
| `apkanalyzer.spotless` | Applies the repository ktlint and Compose formatting rules. |
| `apkanalyzer.detekt` | Applies baseline-free, type-resolved static analysis plus the custom `apkanalyzer` rule set from `build-logic/detekt-rules`. |
| `apkanalyzer.sarif-merge` | Merges module Detekt and Lint SARIF reports for CI upload. |
| `apkanalyzer.appfunctions` | Applies KSP and the `androidx.appfunctions` runtime/compiler for App Functions declarations. |
| `apkanalyzer.tracker-signatures` | Registers `updateTrackerSignatures`, which downloads the Exodus Privacy tracker list into the module's bundled assets. Applied only by `core:trackers:impl`; see [`core/trackers/AGENTS.md`](../core/trackers/AGENTS.md). |

## Non-Obvious Build Behavior

* `AndroidSdk.kt` and `Kotlin.kt` are the canonical SDK and toolchain sources.
* Spotless targets are project-relative so root and module formatting scopes do not overlap.
* Android modules run Detekt against the debug variant; convention code runs against its JVM main
  source set.
* Detekt and Android Lint already emit SARIF. The merge plugin combines those reports; do not add a
  second parser or reporting pipeline.
* `validateAgentContext` enforces module-scoped `AGENTS.md` coverage, adjacent `CLAUDE.md` adapters,
  skill metadata, unique adapters, and valid local Markdown links.
* `validateArchitecture` parses module build files as text, never through the Gradle model, so it
  stays configuration-cache safe. It maps `projects.*` accessors back to module directories and
  checks the module graph, build file hygiene, and source sets. The rule IDs are listed in
  [`docs/engineering/guardrails.md`](../docs/engineering/guardrails.md).
* `build-logic/detekt-rules` is a plain JVM project in this included build. `DetektPlugin` adds it
  as a `detektPlugins` dependency, so every module's detekt run loads the custom rules. See
  [`detekt-rules/AGENTS.md`](detekt-rules/AGENTS.md).
* The release `signingConfig` in `ApplicationPlugin` falls back to the debug keystore/credentials
  when the `signing.storeFile`/`signing.storePassword`/`signing.keyAlias`/`signing.keyPassword`
  Gradle properties aren't set, so a local `assembleRelease`/`bundleRelease` is always a signed,
  installable build rather than failing or producing an unsigned one. CI supplies the real `-P`
  properties, decoding the keystore from the `SIGN_KEY` secret first.
* Compose compiler stability reports and metrics are opt-in: pass `-PcomposeCompilerReports=true`
  and each Compose module writes them to `build/compose_compiler/`. Strong skipping is on, so an
  unstable class alone is not a finding; a composable that is restartable but not skippable is.
* `ApplicationPlugin` applies `com.github.triplet.play` (Gradle Play Publisher) by string ID with no
  extension configuration — every real invocation (`publishBundle`, `promoteArtifact`) passes its
  track/status/artifact-dir explicitly via CLI flags from the release workflows, so build-script
  defaults would never be read. It reads its service account credentials from the
  `ANDROID_PUBLISHER_CREDENTIALS` environment variable (its own convention, not a Gradle property).
  Its tasks don't need `app/google-services.json` to exist, even though this module also applies
  `com.google.gms.google-services` — that plugin's file check is lazy, not a configuration-time
  requirement.

## Adding a Convention Plugin

Implement the plugin in the convention source set, register it in the convention build, then expose
its alias through `gradle/libs.versions.toml`. Reuse the existing configuration helpers rather than
configuring SDK, Kotlin, Compose, Hilt, formatting, or analysis independently.
