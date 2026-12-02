# The Social screen

What the Social tab shows, where its data comes from today, and what has to change for it to show
real friends. It follows the same split as [history.md](history.md); the routing around it is in
[navigation.md](navigation.md).

## The files

| Piece | File | Holds state? | Changes when |
|---|---|---|---|
| Entry point | `ui/social/SocialScreen.kt` | no, apart from the ViewModel it creates | the data source changes |
| Content | `ui/social/SocialContent.kt` | no | the layout changes |
| Chart | `ui/social/StandingsChart.kt` | no | the bars change |
| Update card | `ui/social/FriendUpdateCard.kt` | no | a card's look changes |
| State and work | `ui/viewmodels/SocialScreenViewModel.kt` | yes | the ranking or grouping changes |
| Data access | `data/local/RoomSocialDataSource.kt` | no | where the standings and updates come from changes |
| Row models | `ui/social/SocialItems.kt` | — | a bar or an update shows something new |
| Requests content | `ui/social/FriendRequestsContent.kt` | no | the Requests layout changes |
| Requests state | `ui/viewmodels/FriendRequestsViewModel.kt` | yes | how requests are answered or counted changes |

```
Router
└── SocialScreen()                      stateful: builds the ViewModel, forwards taps
    └── SocialContent(state, …)         stateless: chips, title, chart, leader line, updates
        ├── StandingsChart(…)           stateless; top 7 bars, leader on the right with a crown
        ├── DayHeader(…)                shared with History (ui/components)
        └── FriendUpdateCard(…)         stateless; uses the shared DefaultAvatar (ui/components)
```

## What the screen does

- **Period chips** (Today, This week, This month) pick what the standings add up. Changing the
  period asks the data source again; the updates below do not change.
- **Standings**: the signed-in user and their friends by steps, most first. The chart draws the top
  seven, lowest on the left and the leader on the right with a crown; the user's own bar is outlined
  and labelled "You". A screen reader hears the ranking as one sentence.
- **Leader line**: who is ahead and by how many steps over second place, or "It's a tie" when the
  top two are level.
- **Friends' updates**: daily walked steps and reached step goals, grouped by day with
  the same heading as History. Cheer is hidden until a backend action exists.
- **Empty states**: "No Spots to compete with yet" when the user has no friends in the standings, and
  "No updates from your Spots yet" when there are no updates. Signed out shows both.

## The Requests sub-tab

Beta testers found incoming and sent requests hard to tell apart (issue #74), so the two sections
look different on purpose:

- **Incoming requests** (they asked you): a green heading band with an inbox icon, a count, and
  "Accept or decline". The cards are filled and have Accept and Decline buttons.
- **Sent requests** (you asked them): a grey heading band with a clock icon, a count, and "Waiting for
  them to answer". The cards are outlined, say "Waiting for a reply", and only offer Cancel request.
- Each heading stays pinned to the top while its section scrolls past, so you always know which
  half you are in. Two sub-tabs were not used because Requests already sits under the Activity /
  Requests tabs, and splitting the screen into two halves left too little room at large font sizes.
- TalkBack reads each band as one heading ("Incoming requests, They asked to connect with you.
  Accept or decline., 2 requests"), so swiping by headings jumps between the sections. The count is
  hidden when a section is empty, and the empty, loading and error messages are unchanged.
- At 1.5× and 2× font size the text wraps instead of being cut off, and the buttons move onto a new
  line when they no longer fit. The letter in a photo-less avatar stops growing once it fills its
  circle; the name next to it still grows.

## Daily progress sharing decision

Daily progress uses a dedicated `users/{uid}/socialActivity/{yyyy-MM-dd}` summary.
The summary contains only `date`, `steps`, `stepGoal`, and the server `updatedAt`
timestamp. The owner id comes from the path. Private `dailyActivity` records keep
owner-only access; active minutes, raw sensor readings, and encounters are not
included in the shared summary.

This is a rule change for a new summary collection, rather than copying each day's
numbers onto every friendship document. One owner-written summary serves every
accepted friend and supports the existing Today, This week, and This month chips.
Weeks use Monday as their start; dates represent the publishing phone's local day.

Only the owner may publish, change, or delete a summary. Accepted friends may read
summaries when there is no block in either direction. Pending or declined requests,
strangers, and signed-out users cannot read them. Ending the friendship or creating
a block revokes subsequent server reads. Already downloaded data cannot be recalled;
the client must also stop observing and hide cached rows when access is lost.

`SharedDailyActivityDocument` validates the shape of summaries before displaying
or writing them. `SharedDailyActivityRemoteSource` writes a server update time and
observes a bounded date range for a single user. Range queries use document IDs,
so they do not need another composite index.

### Sync and offline cache

`SharedActivitySyncer` runs inside the signed-in user's existing `DataSyncer` job.
It observes private daily totals and the owner's profile goal, then atomically saves
changed shared summaries and their pending writes in Room. There is one queued
intent per owner/day; the existing write queue coalesces changes and drains about
once a minute while the app is open. It also backfills available local days in the
current month and any earlier days needed for the current Monday-based week.

Today uses the current goal. Already-published past days keep their captured goal.
For a historical day first published after this feature is enabled, the current
profile goal is the only goal available and is used for that first summary.

Friend listeners follow accepted friendships minus blocks in either direction.
Their cache is scoped by viewer id, person id and date; a second account cannot
read the first viewer's downloaded rows through the repository query. Removing or
blocking a friend stops their listener and clears that viewer's cached summaries.
A permission-denied response also clears the affected cache. Temporary network
failures retain previously downloaded data and retry every 30 seconds. Date windows
are rechecked once a minute so a screen left open overnight can cross day, week and
month boundaries. Friends' cache is pruned to that window; owner summaries waiting
to upload are retained.

Room migration 6 → 7 adds the summary cache without changing existing activity or
pending writes. Cloud acknowledgements delete a pending write only if its revision
still matches, so an upload cannot discard a newer daily total queued during it.

### Screen data

`RoomSocialDataSource` observes accepted, unblocked friends, cached profiles and shared
summaries. The owner's standings use private local daily totals. Aggregation runs off
the main thread. Period chips select today, Monday through today, or month start
through today. The feed covers the synchronized window independently of the chips.

A friend without a summary is excluded from the chart rather than assigned an invented
zero. A waiting message appears when no friends have shared progress for the period.
An actual zero-step summary is a valid standing. Offline totals use cached days and
may lag behind current progress. Loading and local read failures have separate states
with a retry action.

Feed entries are daily snapshots with stable person/date/kind keys, so totals update
in place. Their dates are local calendar days, not exact activity timestamps. No
encounter information is published or inferred. Sample people exist only in previews.

No rules have been deployed by these changes.

Cloud testing requires deployment of the reviewed rules with
`firebase deploy --only firestore:rules`. Local rules tests use the emulator and do
not change the live project.

## Tests

`SocialViewModelTest` drives the ViewModel with a fake source and session: signed out, ranking and
the lead, a user with no friends, switching periods, grouping updates by day, missing summaries,
retrying failed reads, and signing out clearing everything.

`FriendRequestsContentTest` (device) checks the two headings, their counts and who has to answer,
that only sent cards say they are waiting, that each heading stays pinned while its section
scrolls, and that nothing is cut off or split mid-word at 1.5× and 2× font size on a 360dp-wide
screen.

`RoomSocialDataSourceTest` covers period boundaries, totals, viewer/friend isolation,
daily goal snapshots, friend removal and overflow. Compose tests cover the layout and
absence of the unsupported Cheer action. Device tests require an emulator or phone;
compiling their APK does not execute them.
