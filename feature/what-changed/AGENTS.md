# feature:what-changed Module

## Purpose

Top-level "What changed" destination: a device-wide view of app history recorded by
[`core:app-history`](../../core/app-history/AGENTS.md) (roadmap `HI-14`, with the `HI-07` full change
log). Phone only and debug only: the tab is shown when `FeatureFlag.WhatChangedTab` is
on. It stays debug only until the release that swaps the `noop` entitlements binding for real
billing. Without Pro, most rows are locked behind the paywall in
[`feature:pro`](../pro/AGENTS.md); see [Pro gate](#pro-gate).

The API module exposes `WhatChangedNavKey` and the tab label. The phone implementation uses the
package `sk.styk.martin.apkanalyzer.feature.whatchanged.phone`. There is no TV module.

## Package Map

* The root package owns the tab: State/Action/Event/ViewModel/Screen, the selectable
  `WhatChangedRange`, `WhatChangedVisitTracker`, and the "How this works" sheet.
* `log/` owns the full change log ("Full history"), opened from the tab's top bar, and the same log
  for another phone ("History from Pixel 6"), opened from the tab's Other devices section or the
  full log's top bar. Its internal key carries `RecordedOn` from `feature:app-detail:api`.
* `access/` owns the Pro gate: `WhatChangedAccessPolicy`, the `WhatChangedAccess` it produces,
  `LockableRow`, the readable-or-locked wrapper every row in both screens' state goes through, and
  `WhatChangedProSummarizer`, which counts what the paywall quotes.
* `components/` owns `AppChangeItem` (one change or first-recorded entry for one app) with its
  injected mapper, the row composables both screens share (including `LockedRow`), and the
  loading/error/empty content.
* `navigation/` owns the entry provider and the internal log key. Rows open the per-app timeline,
  change detail, and historical app detail through the keys in `feature:app-detail:api`; locked rows
  open `ProNavKey` from `feature:pro:api`. The tab header's settings button opens
  `AppHistorySettingsNavKey` from `feature:settings:api`.

## Rules

* **All history rules live in `core:app-history`** (`AppHistoryDeviceSummary.kt`): counts, net change,
  needs-attention, revert dates. The ViewModels only choose the range and map to UI models; never
  recompute "needs attention" or a count here, or the tab and the per-app timeline will disagree.
* **The range filters the summary, Needs attention and Changed apps.** No longer installed and the
  full log always cover all recorded history. There is no "Latest change" section: it only repeated
  rows already listed. An empty range names the date of the last change instead, so the user knows
  how far to widen it.
* **Until the first change, the tab explains that history has started.** While recording is on and
  `isFirstRecordedOnly` holds, a "Your app history has started" card replaces the summary and the
  range chips are hidden, because every range would read "No changes". The card has no dismiss: it
  goes away on its own with the first change. With recording off, the Recording is off card shows
  instead, because history isn't growing. Below the card, an Example section shows one
  non-interactive `AppChangeRow` for a made-up app. Never build the example from a real installed
  app: a made-up change on a real app reads as fact.
* **"How this works" is always one tap away.** The summary's info button and the history-started
  card open `WhatChangedHowItWorksSheet`. The Needs attention header carries the same definition as
  the sheet. That copy restates `needsAttention` in `core:app-history`, so change both together. The
  history-started card only says it checks in the background; the sheet's timing copy says when
  capture really runs (app start and a weekly job), never "when an app updates", because broadcasts
  are only observed while the app is running.
* **The opening range depends on Pro.** Without Pro the tab always opens on All time, so the preview
  shows the most rows; a picked range lasts for that screen only and is never stored. With Pro it
  opens on the stored range, or Since last visit, and a picked range is stored. The opening range is
  chosen once per screen, so buying Pro on the tab doesn't narrow it. `WhatChangedRange.initial`
  owns this choice.
* **"Since last visit" means the previous app run that opened the tab.** `WhatChangedVisitTracker`
  reads and replaces the stored visit once per process, so reopening the tab in the same run never
  moves the start. Never visited means all recorded history. There is no 7-day floor, so "No changes
  since …" is a valid summary.
* **Changed apps show the net change over the range** (state before the range vs now), so a
  permission added and removed again reads "No net change". Needs attention stays per event and marks
  an undone event with its revert date.
* **Other phones are listed, never merged.** The tab, its summary, and the full log cover this phone
  only. Other phones with history appear in an Other devices section, also under the empty state,
  and behind a top-bar icon on this phone's full log, because the section sits below a long list.
  Each opens that phone's own log; its rows open change detail and recorded versions for that
  phone. That log follows the same Pro gate as this phone's.
* Section rows can repeat an app across sections, so LazyColumn keys carry the section prefix. Locked
  rows keep the same key as their readable form; the key is never rendered. Rows and section headers
  use lazy-item animations for insertion, removal, and movement as history arrives; never force
  scrolling to new entries or enable these animations globally in the shared list helper.
* **Recording off is shown, not hidden.** When `AppHistoryRecordingRepository` reports `Off`, the
  tab (loaded or empty) shows an attention card above its content with a Turn on action, so stale
  history never reads as "nothing changed". `Unavailable` shows nothing; the full log has no card.

## Pro gate

Applies to this tab and its full log only. Per-app history in `feature:app-detail` stays free for
every app.

* **One decision per row, from one class.** `WhatChangedAccessPolicy` reads
  `EntitlementsRepository.entitlements()` and builds a `WhatChangedAccess`; both ViewModels ask it
  whether each row is readable.
* **Without Pro, previews are positional:** the first five rows in each tab section and the first
  ten rows in the full log are readable, in their existing newest-first order. A readable row never
  unlocks later rows for the same app. The log assigns access before category filtering and month
  grouping, so filters cannot reveal additional rows. Also free: any certificate change (and a
  Changed apps row whose net change includes one) and all first-recorded rows. These exceptions
  still occupy their normal positions in the preview. Summary counts and range chips stay free.
  Everything else is a locked row. With Pro (and in release, where `noop` grants it) nothing is locked.
* **A locked row carries the app's identity, never its change.** State holds
  `LockableRow.Locked(key, packageName, appName)`; `LockedRow` shows the app icon and name, a
  placeholder bar where the detail would be, and a `ProBadge`. Never render the real detail, even
  blurred: `Modifier.blur` does nothing below Android 12 and TalkBack reads text. There is no
  long-press on a locked row.
* **One Pro card, then a bar.** The tab places one `ProUnlockCard` where the first locked row of the
  first section with locked rows begins. Once the card has scrolled off the top, `ProUnlockBar`
  appears above the tab bar; the two are never visible together and the bar never shows above the
  free rows.
* **Tapping a locked row, the card or the bar opens the paywall only**, with
  `PaywallReason.WhatChanged` naming the placement and carrying a `WhatChangedProSummary`.
  `WhatChangedProSummarizer` builds it at tap time with a no-Pro `WhatChangedAccess`, so the sheet's
  counts come from the same rule that locks the rows; the sheet only displays them. Nothing comes back
  from the sheet: rows unlock when `entitlements()` reports Pro. The free-row limits and the
  certificate exception live only in `WhatChangedAccess`.
* The log's filter chips still filter locked rows by their categories, so a locked row can appear
  under a filter it matches.
