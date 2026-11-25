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

## Why it shows sample data

The standings need friends' step totals, and the app cannot read them yet: `dailyActivity` is not
synced, and `firestore.rules` only lets its owner read it (see [firestore-schema.md](firestore-schema.md)).
Until that changes, `SocialScreen` builds the ViewModel with `SampleSocialDataSource`, which returns
fixed people and updates.

Making it real needs, in order:

1. Sync each user's daily totals to `users/{uid}/dailyActivity/{date}`.
2. Let accepted friends read those documents in `firestore.rules`.
3. Write a Room-backed `SocialDataSource` that joins `friendships.watchFriends(uid)`, the friends'
   daily totals and `users.watchUsers(ids)` for the names, and emits updates from the same data.
   Blocked users need no extra filter there: blocking deletes the friendship in both directions
   (`BlockFilteringTest` checks it), so a blocked person is never in `watchFriends`.
4. Swap it in for `SampleSocialDataSource` in `socialViewModel()` in `SocialScreen.kt`.

Nothing in the ViewModel, the content or the tests changes for that: they only see `SocialDataSource`.

## Tests

`SocialViewModelTest` drives the ViewModel with a fake source and session: signed out, ranking and
the lead, a user with no friends, switching periods, grouping updates by day, toggling a cheer, and
signing out clearing everything.
