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
| Update card | `ui/social/FriendUpdateCard.kt` | no | a card's look or its cheer button changes |
| State and work | `ui/viewmodels/SocialScreenViewModel.kt` | yes | the ranking, the grouping or the cheers change |
| Data access | `data/local/SocialDataSource.kt` | no | where the standings and updates come from changes |
| Row models | `ui/social/SocialItems.kt` | — | a bar or an update shows something new |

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
- **Friends' updates**: walked steps, reached their step goal, or met new Spots, grouped by day with
  the same heading as History. The cheer button toggles; cheers live in the ViewModel only, because
  there is nowhere to send them yet.
- **Empty states**: "No Spots to compete with yet" when the user has no friends in the standings, and
  "No updates from your Spots yet" when there are no updates. Signed out shows both.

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

### Implementation checkpoints

The first commit adds this sharing contract, its remote source, and security tests.
The running Social screen still uses `SampleSocialDataSource` at this point.
The next commits will publish the signed-in user's daily totals, cache friends'
summaries, replace the sample source, and hide Cheer until a persisted cheer feature
exists. No activity or rules are deployed by this first commit.

Cloud testing requires deployment of the reviewed rules with
`firebase deploy --only firestore:rules`. Local rules tests use the emulator and do
not change the live project.

## Tests

`SocialViewModelTest` drives the ViewModel with a fake source and session: signed out, ranking and
the lead, a user with no friends, switching periods, grouping updates by day, toggling a cheer, and
signing out clearing everything.
