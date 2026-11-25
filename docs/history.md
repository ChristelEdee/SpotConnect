# The History screen

How the list is put together, where its data comes from, and how to change it without touching the
parts that do not care. The routing and shared layout around it are described in
[navigation.md](navigation.md); `docs/auth.md` shows the same split applied to another screen.

## The four files

| Piece | File | Holds state? | Changes when |
|---|---|---|---|
| Entry point | `ui/history/HistoryScreen.kt` | no, apart from the ViewModel it creates | a repository or navigation callback changes |
| Content | `ui/history/HistoryContent.kt` | no | the layout changes |
| Row | `ui/history/EncounterCard.kt` | no | a card's look, its Add action or its Block / Report menu changes |
| Block and report | `ui/safety/` and `ui/viewmodels/BlockReportViewModel.kt` | the ViewModel does | the dialogs or the blocked users list change |
| Search | `ui/history/HistorySearchBar.kt` | no | the search field changes |
| State and work | `ui/viewmodels/HistoryScreenViewModel.kt` | yes | the data, the filtering or the headings change |
| Data access | `data/local/HistoryDataSource.kt` | no | the queries behind the list change |
| Row model | `ui/history/HistoryEncounter.kt` | — | a row shows something new |

```
MainActivity's graph
└── HistoryScreen()                     stateful: builds the ViewModels, forwards taps, shows the block/report dialogs
    └── HistoryContent(state, …)        stateless: search bar, empty state, grouped LazyColumn
        ├── HistorySearchBar(…)         reusable, stateless
        └── EncounterCard(…)            stateless; AddSpotButton is private to it, the ⋮ menu is SafetyMenuButton
```

The ViewModel lives in `ui/viewmodels`, next to the auth and profile ViewModels, so every screen's
state is found in the same place; the screen, its content, its card and its search field stay
together in `ui/history`. The list rules (`filterEncounters`, `groupByDay`, `dayLabel`) travel with
the state they compute, and are visible to the screen because both live in this module.

## Where the list comes from

Nothing on this screen talks to Firestore. The shared sync fills the Room cache in the background,
so History opens instantly, works offline, and updates itself as encounters and names arrive:

```
Room: encounter, block, friendship, user
        │
        ▼
RoomHistoryDataSource.watchEncounters(userId)     data/local/HistoryDataSource.kt
        │  leaves out anyone hidden by a block in either direction,
        │  names each row from the cached user, flags friends
        ▼
Flow<List<EncounterSummary>>                      data-layer model
        │
        ▼
HistoryViewModel                                  ui/viewmodels/HistoryScreenViewModel.kt
        │  EncounterSummary → HistoryEncounter (adds the day label),
        │  filters by the query, groups by day
        ▼
HistoryUiState(query, days)  →  HistoryContent
```

The `EncounterSummary` → `HistoryEncounter` step is why `data/` never imports `ui/history/`: the data
source describes rows the way a database can, and the screen decides how they read. It is the same
split the profile work uses between `User` and `ProfileDetails`.

## State ownership

`HistoryViewModel` owns the whole visible state: the search text and the days to draw. It collects
`session.userIdFlow`, so switching accounts empties the list before the new rows arrive instead of
showing the previous account's history, and it re-filters the cached list when the query changes
rather than asking the database again.

`HistoryUiState.isEmpty` is the single rule for "show the empty text": no rows at all, or no rows
matching the search, both mean there is nothing to group.

The three list rules are plain functions so they can be unit tested without Compose:

| Function | Rule |
|---|---|
| `filterEncounters` | case-insensitive "contains" on the display name against the trimmed query; a blank query keeps everything; order is untouched |
| `groupByDay` | groups rows by their day label, keeping the order they arrived in |
| `dayLabel` | `dd-MM-yyyy`, as the mock-up writes dates |

A person whose profile hasn't synced yet is shown as "Someone" rather than dropped — the encounter
is real even when the name is not cached yet.

The search text survives rotation because it lives in the ViewModel; it is deliberately not restored
after the process is killed, which only costs the user a retype.

## Adding to the screen

- **A new thing on a card** — add the property to `HistoryEncounter`, fill it in
  `HistoryScreenViewModel.toHistoryEncounter` (or in the data source, if the database can answer it),
  then draw it in `EncounterCard`.
- **A new filter or sort** — a pure function beside `filterEncounters`, applied in `buildDays`, and a
  test in `HistoryListTest`.
- **A second screen wanting the search field, the avatar or the Add button** — move that composable
  out of `EncounterCard.kt` or `HistorySearchBar.kt` then; nothing else has needed them yet.

## Tests

- `app/src/test/java/com/example/spotconnect/ui/history/HistoryListTest.kt` — filtering, grouping,
  order and the day label.
- `app/src/test/java/com/example/spotconnect/ui/history/HistoryViewModelTest.kt` — a fake
  `HistoryDataSource` and a fake `SessionProvider`, covering signed out, name/friend mapping,
  grouping, and searching then clearing the query.

## Routing

The screen is reached through `composable<HistoryRoute> { HistoryScreen() }` in `navigation/Router.kt`,
and `historyViewModel()` builds its state from `LocalAppServices.current`, so nothing in `ui/` casts
the `Application`. `RoomHistoryDataSource` takes the same `AppServices` interface, which is why the
routing refactor needed no change to the ViewModel, the content or the components.
