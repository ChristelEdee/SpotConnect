# Firestore schema

What the app stores in Firestore, how it is shaped, and how it relates to the Room database on the
phone. Rules live in [`firestore.rules`](../firestore.rules), indexes in
[`firestore.indexes.json`](../firestore.indexes.json), and the code that talks to Firestore is in
`app/src/main/java/com/example/spotconnect/data/remote/`.

## How it fits together

Room is the phone's copy; Firestore is the shared one.

- `DataSyncer` follows the signed-in user and keeps one snapshot listener per collection.
- `CacheMirror` writes each snapshot into Room, skipping rows that have a queued local change.
- Repositories write Room first and then `SyncQueue` records the change in the `pending_write` table.
- `WriteQueue` sends those queued changes to Firestore, and only clears them once Firestore accepts.

The user id is always the Firebase Auth uid, never an email or a username.

## Collections

| Path | Document id | Fields |
|---|---|---|
| `users/{uid}` | uid | `username`, `displayName`, `visible`, `dailyStepGoal`, optional `age`, `photoUrl`, `bio` |
| `users/{uid}/encounters/{encounterId}` | client UUID | `ownerId`, `otherUserId`, `time`, optional `areaName` |
| `users/{uid}/dailyActivity/{date}` | `yyyy-MM-dd` | `userId`, `date`, `steps`, `activeMinutes`, `peopleMet` |
| `friendships/{requesterId}_{receiverId}` | both uids | `requesterId`, `receiverId`, `status`, `createdAt` |
| `blocks/{blockerId}_{blockedId}` | both uids | `blockerId`, `blockedId`, `createdAt` |
| `tokens/{token}` | the token | `userId`, `validDate` |
| `usernames/{username}` | the username | `uid` |
| `reports/{reportId}` | Firestore auto id | `reporterId`, `reportedId`, `reason`, `createdAt` |

Every document the app writes also carries `updatedAt`, set by `FieldValue.serverTimestamp()` and not
by the phone, so a wrong device clock can't decide who wins.

Field conventions:

- Timestamps are milliseconds since the epoch, stored as numbers.
- `Friendship.status` is the enum name as a string: `PENDING`, `ACCEPTED` or `DECLINED`. A status the
  app doesn't recognise makes the document unreadable rather than silently pending.
- `Report.reason` is the enum name too: `SPAM`, `HARASSMENT`, `INAPPROPRIATE_PROFILE` or `OTHER`.
- Optional fields are left out of the document instead of being written as null, so "not set" and
  "empty" stay distinguishable.
- Document ids are taken from the path, never trusted from the body, so a damaged document can't
  claim to belong to someone else.

## Why the paths look like this

- **Encounters live under their owner.** Each user keeps their own copy of a meeting, and can delete
  only that copy. The recording phone is the only writer.
- **Friendships and blocks live at the top level.** They belong to two users, so they can't sit under
  either one. The id joins the two uids with an underscore, which is safe because a uid never
  contains one.
- **Tokens are top level.** Discovery starts from a token seen over Bluetooth and has to resolve to a
  user in a single read by id.
- **`dailyActivity` is mapped but not synced.** Step data stays on the phone for now; the mapping and
  the rules exist so it can join the cloud later without changing the local model.
- **`reports` is write-only, and reviewed in the Firebase console.** A report has to reach the team
  without telling the reported user anything, so the app can create one and nothing else: no user,
  not even the reporter, can read, edit or withdraw it, and only the fields above are accepted. The
  team reads new reports in the console, which the rules don't apply to. The id is Firestore's own,
  so the same person can be reported more than once. Reports have no Room table, because the app
  never shows them; Firestore's own offline queue holds one made offline until it can be sent.
  We chose this over a moderation inbox (email or a Cloud Function), which would need a paid plan
  and a server, for a class project that only needs reports to be kept and reviewable.
- **`usernames` is a claim, not a lookup table.** It is created once and never rewritten, which is
  what makes a username unique across devices. A claim is created in a transaction, and given back if
  the profile it was made for couldn't be saved.

## Reading and writing

Who may do what (enforced in `firestore.rules`, covered by `firestore-tests/`):

| Collection | Read | Write |
|---|---|---|
| `users` | one document at a time, any signed-in user; listing denied | owner only |
| `encounters`, `dailyActivity` | owner only | owner only |
| `friendships` | either participant | requester creates `PENDING`; only the receiver changes the status; either may delete |
| `blocks` | either participant | blocker creates and deletes; never updated |
| `tokens` | one document by id, any signed-in user; listing denied | current owner only, and ownership never moves |
| `usernames` | one document by id | create only, for yourself; delete only by the owner |
| `reports` | nobody | create only, as yourself, about someone else, with a known reason; never updated or deleted |

## Testing the rules

The rules have their own suite in `firestore-tests/`, which runs against the local Firestore
emulator, never the real project. It needs Node.js and Java 11 or newer (the emulator is a Java
program); the first run downloads the emulator.

```bash
cd firestore-tests
npm install
npm test
```

`npm test` starts the emulator, runs every test in `rules.test.js` against `firestore.rules`, and
stops it again. Rules changes still have to be deployed by hand with
`firebase deploy --only firestore:rules`.

## Indexes

`firestore.indexes.json` declares:

- `friendships` by `receiverId` + `status` + `createdAt` (incoming requests)
- `friendships` by `requesterId` + `status` + `createdAt` (outgoing requests, and friends)
- `friendships` by each id with `createdAt` (a user's friends in either direction)
- `encounters` as a collection group by `ownerId` + `time`

The encounters query the app makes today is scoped to `users/{uid}/encounters` and ordered by `time`,
so it needs no composite index; the collection-group entry is there for a cross-user query that isn't
written yet.

## Resetting the local copy

The Room cache is disposable: deleting the app's data and signing in again refills it from Firestore.
The step data in `daily_activity` and the step counter's own preferences are local-only and are lost
with it.
