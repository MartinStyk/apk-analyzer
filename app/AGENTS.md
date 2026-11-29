# app Module

## Purpose and Boundary

The top-level Android application module wires `core/*` and `feature/*/phone` modules together. It
owns application and Activity setup, app-scoped bindings, top-level navigation hosts, and manifest
entry points. Put no feature or analysis logic here.

This module uses the root package `sk.styk.martin.apkanalyzer`; unlike every other module, it has no
module suffix.

## Wiring Rules

`ui/ApkAnalyzerApp.kt` is the assembly point for the main Navigation 3 host. Every reachable feature
must register its `*Entries()` function in that file. `AppsNavKey` is the start destination, and the
top-level keys define the independent bottom-navigation stacks. It reads `ApkAnalyzerViewModel` with
`hiltViewModel()` outside `NavDisplay`, so it shares the launcher Activity's instance; inside a nav
entry the same call would create a second instance in that entry's store.

`ui/PromptEffect.kt`, called once from `ApkAnalyzerApp`, hosts the unasked popups from
`core:common`'s `prompt/`. A main-tab visit is time on a
top-level key while the app is at least started; the open support sheet counts as part of the visit
whatever the lifecycle, so returning to it never starts a new one. Each visit asks for at most one
prompt and maps its `Prompt` to how it is shown. The external-APK host shows none.

The external-APK Activity has its own Navigation 3 host and document task. Keep its temporary APK
ownership and back-stack lifecycle independent from the launcher Activity.

Both navigation hosts log `navigationState.currentKey` directly at INFO whenever the visible
destination changes. Keep navigation keys readable as data classes or data objects; do not add a
screen-name mapping layer.

Both activities use the shared theme host so the persisted color scheme is applied before feature
content renders. The same host provides the persisted fingerprint format through the design system's
`LocalFingerprintFormat`; feature ViewModels do not carry it just for rendering fingerprints.
Material3 is allowed directly here only for app-shell plumbing such as `Scaffold`
and theme hosting.

Firebase collection policy belongs in the application manifest, not a library manifest. Crashlytics
and Firebase Performance collection are enabled in debug and release. Validate real traces and
non-fatals in Firebase after their repository instrumentation lands; do not keep intentional crash
entry points in the app.

## Manifest Contracts

* The launcher Activity is the exported `MAIN`/`LAUNCHER` entry point.
* The external-APK Activity is an exported document entry point for APK content and runs in an
  isolated document task.
* The file provider is not exported and grants URI permissions through the application ID-based
  authority.
* Package visibility and usage-access permissions are intentional product requirements; preserve
  their lint suppressions when editing the manifest.
* The App Functions service and `res/xml/app_metadata.xml` are registered here; the functions
  themselves are declared in [`core:app-functions`](../core/app-functions/AGENTS.md).

Version name and code have local Gradle-property defaults. CI and release workflows override them;
do not introduce a second version source.
