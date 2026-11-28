# core:navigation Module

## Purpose

Provides the Navigation 3 infrastructure for independent top-level stacks — the phone's bottom
navigation bar and the TV side menu both use it. The package is
`sk.styk.martin.apkanalyzer.core.navigation`.

## Navigation Model

`NavigationState` owns one stack for top-level history and one sub-stack per top-level key.
Switching tabs must preserve each tab's sub-stack.

`Navigator.navigate()` has three distinct behaviors:

* A different top-level key switches to that stack.
* The current top-level key resets its sub-stack.
* A non-top-level key is pushed onto the current sub-stack.

Back navigation first pops the current sub-stack, then returns to the previous top-level stack. At
the start destination root it invokes the host-provided root-back callback.

Construct state with the complete top-level key set, retain the `Navigator`, and convert state
through `toEntries()` for `NavDisplay`. Do not reproduce stack management in a feature or app host.

## Screen Results

`ResultStore` carries a value from a screen back to the screen below it, keyed by the result's type.
`ApkAnalyzerApp` provides one through `LocalResultStore`. The sending screen calls `setResult` and
then goes back; the receiving screen reads `result(type)` in composition, so it sees the value as soon
as it is set, and calls `removeResult` once it has acted on it. Screens read the store, never entry
blocks. The store lives in composition, so a result not yet read is lost if the activity is
recreated. It exists for the one approved case, the Pro sheet's "Export basics only"; prefer state
over results everywhere else, and never add a result channel to `Navigator`.
