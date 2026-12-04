# Spots met nearby

The Home screen shows a map with a pin for every place the user met somebody new. This document
covers what is stored, where it lives, and why none of it is uploaded.

## The promise

"SpotConnect will never upload your location to a cloud database" (the note under the map and on the
profile) has to stay true while encounters are still synced, so the two are kept apart:

| Data | Lives in | Reaches Firestore |
| --- | --- | --- |
| Encounter: who, when | `encounter` table, then the sync queue | Yes, as `encounters/{encounterId}` |
| Spot: where | `met_spot`, in `spotconnect_spots.db` | **Never** |

`MetSpotRepository` has no `SyncQueue` and no remote source, and nothing in `data/remote` or
`data/sync` mentions `met_spot`. The `areaName` column already on `Encounter` is therefore left
empty: it travels to the cloud with the document, so it is not a safe place for a fix.

## Backups

Android backs up files, not tables, so "not uploaded to Firestore" would still have left a copy in
the user's Google Drive through Auto Backup. The spots and the pending sightings therefore live in
their own database, `spotconnect_spots.db`, and both rule files exclude it:

| Android version | Rule file | Sections |
| --- | --- | --- |
| 11 and older | `res/xml/backup_rules.xml` | `full-backup-content` |
| 12 and newer | `res/xml/data_extraction_rules.xml` | `cloud-backup`, `device-transfer` |

Each section excludes the database file and the `-journal`, `-wal` and `-shm` files SQLite may write
beside it, because a backup copies files rather than a database. The osmdroid tile cache
(`files/osmdroid`) is excluded in the same sections: it holds no coordinates, but the tiles it
cached say which part of the map was looked at. `SpotLocationDatabase` is version 10
of the schema split: `SpotConnectDatabase.migration9To10` copies the rows into the new file and then
drops the two tables from `spotconnect.db`, so an upgrade neither loses the pins nor leaves a copy in
the database a backup does copy. `LocationBackupRulesTest` fails if a rule stops excluding them.

A new phone therefore starts with an empty map. That is the point: the pins were never uploaded, so
there is nothing to restore them from.

## When a fix is taken

Inside the `saveEncounter` lambda that `SpotConnectApp` hands to `BleDiscovery`, so it runs on the
same path that already decides an encounter is real:

1. `EncounterRepository.saveEncounter` applies the 30-minute per-pair cooldown and skips blocked
   pairs, returning `false` when nothing was recorded.
2. Only on `true` does the app ask `SpotLocator` for a fix and write a `met_spot` row on a background
   scope, keyed by the encounter's id.

A phone that stays nearby all afternoon therefore produces one fix per half hour, not one per
advertisement. Deleting an encounter from History deletes its pin (`EncounterRepository.deleteSpot`).

A sighting heard while offline keeps the fix taken at hearing time (`pending_sighting.latitude` and
`longitude`) and is retried, so resolving it later in another place still pins the meeting where it
happened; the encounter's time is the hearing time as well. Blocking removes a pin the same way it
hides an encounter: `RoomHomeDataSource` filters `met_spot` through
`BlockRepository.watchHiddenUserIds`, the same set History uses, so a blocked person's meeting place
does not stay on the map.

## How long a spot is kept

A meeting place is only useful while it is recent, and the least location the app can hold is the
least it can lose, so the table never keeps more than a day:

- `MetSpotRepository.recordSpot` deletes every spot older than `SPOT_RETENTION_MILLIS` (24 hours)
  immediately after it writes the new one, so a busy day trims itself as it grows.
- `SpotConnectApp.onCreate` prunes once at start as well. Without that, a phone that stops meeting
  people would keep its last meeting place indefinitely, because no write would ever trigger the
  trim.
- The delete is not scoped to an owner: a row left behind by an account that signed out is still a
  location, so it expires on the same schedule.
- A fix older than the window (a sighting resolved late, whose encounter keeps its hearing time) is
  removed by the same delete instead of appearing as if the meeting had just happened.

## Where the fix comes from

`AndroidSpotLocator` reads the platform `LocationManager`:

| Step | What happens |
| --- | --- |
| Recent fix | The most accurate `getLastKnownLocation` from the last two minutes across enabled providers; costs nothing and is usually there because discovery runs while other apps ask for location |
| Older than two minutes | One `getCurrentLocation` request (Android 11+) with a 5-second timeout, on the network provider (or GPS when precise has been granted), because a stored fix from another part of town would put the pin there |
| Still no fix | The stale copy is used when there is one; otherwise no spot is written, and the map shows the user's other spots rather than a guessed pin |

A missing or refused location grant is not an error for a pin: the spot is simply not written. Home
does say so, though — a refused grant or the phone-wide location switch replaces the map card with
`home_map_location_off` ("Please enable location in settings to see nearby spots") instead of an
empty map, which would look like a broken map. Nothing here asks for a fix while the app is in the
background.

## The map

`SpotsMap` draws the `met_spot` rows with osmdroid (`org.osmdroid:osmdroid-android`, the last release,
6.1.20, from an archived project) using OpenStreetMap's standard tile layer, so no map key, account or
Play Services dependency is involved. It opens centred on the user's own fix at street zoom, polled
through `SpotLocator` while Home is on screen (`rememberPolledLocation` in `HomeRoute`): once as Home
is resumed, which is what picks up a grant answered in the permission prompt, then every 30 seconds,
and not at all once Home is paused or left, so nothing wakes the radio in the background. With no fix
it falls back to the newest spot, and to a world view only when there is neither.

The user's own fix is drawn as a dot at the centre (`ic_user_location`), on top of the pins and only
when a fix exists, so the map shows where the user is rather than only where they have been. When
location is off the card is a placeholder with that message instead of a map, refreshed on the same
30-second clock, so turning location back on brings the map back without leaving Home.

The map cannot be moved by hand: a drag, a pinch and the zoom buttons are all ignored (`FixedMapView`
drops the touch in `dispatchTouchEvent`, where osmdroid does its panning), so the view always stays on
the user, and a drag over the card still scrolls Home. Pins come from Room as encounters are saved; it
is the fix, and with it the centre, that is polled, rather than the data. The camera is applied
only after the card has been laid out: osmdroid derives its scroll offset from the view's width
and height, so centring before the first measure subtracts zero and leaves the user's dot in the
top-left corner. `MapTiles` owns the tile
source, the User-Agent and the cache path, and `SpotConnectApp.onCreate` applies them once for the
process, before any map exists; the composable itself holds no global osmdroid state.

### Staying inside the tile policy

`tile.openstreetmap.org` is donation-funded and its [tile usage policy](https://operations.osmfoundation.org/policies/tiles/)
allows normal interactive viewing, but **blocks clients it cannot identify**. An earlier version of
this screen sent the package name as the User-Agent and drew no attribution, and the server answered
with `403 Access blocked: App is not following the tile usage policy`. Two things fix that, and both
are required rather than optional:

| Requirement | How this app meets it |
| --- | --- |
| Distinct, stable User-Agent naming the app | `SpotConnect/<version> (+https://github.com/Kube-slide/5A6-group-project)`, built from `BuildConfig.VERSION_NAME` |
| Visible licence attribution | `home_map_attribution`, a line under the map, so the map's edge can never clip it |
| Cache per the server's headers | osmdroid's on-disk cache, pinned to `files/osmdroid/tiles` |
| Viewport tiles only, no prefetch | No offline or background download feature exists |

The User-Agent alone is not enough, because osmdroid decides whether to send it from the tile
source's policy. `TileSourceFactory.MAPNIK` carries `FLAG_USER_AGENT_NORMALIZED`, so osmdroid swaps
in its own internal value, that value fails the policy's meaningfulness check, and the header is
dropped — Android's Dalvik string goes out and the server answers 403. `MapTiles` therefore declares
its own `XYTileSource` with an empty `TileSourcePolicy`, which sends `MapTiles.userAgent` as-is and
caps the source at two concurrent requests. The cache path is set explicitly for the same kind of
reason:
left to its defaults osmdroid picked no writable tile cache, so every view re-downloaded every tile
(loud in logcat as `Tile cache increased from 0 to 9` with no files on disk).

Native apps do not send a Referer, which the policy explicitly allows. If the server blocks this app
even with a correct User-Agent, the alternative is a provider whose terms allow app traffic — the
keyless option is OpenFreeMap's vector tiles, which needs MapLibre in place of osmdroid.

Tiles are fetched for the area on screen, which means the tile server sees roughly the part of the
world being viewed — never the stored spots and never a per-meeting request. The tiles that are
cached stay on the phone too: `files/osmdroid` is excluded from cloud backup and device transfer,
like the spots database, so a backup carries neither the pins nor the area looked at.

## Permissions

`ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION` are requested together with the rest of the
post-log-in prompt (`AppPermissions`) on Android 12+, where discovery no longer needs location at
all. Both are needed: the platform only offers precise location when coarse is requested in the same
call, and the map wants the precise fix because an approximate one is fuzzed to a street or more.
The user can still answer with approximate; that answer is kept, and precise is not asked for again.
Below Android 12 the fine grant comes with Bluetooth scanning, which the platform requires there,
and `BLUETOOTH_SCAN` is still declared `neverForLocation`. A refusal only costs the map, and
`canLocate` (in `SpotLocator.kt`) is what tells Home to replace the map with the settings message:
it checks both the grant and `LocationManager.isLocationEnabled`, so a refusal and the phone-wide
switch produce the same explanation.

## Known limits

1. **Fixes are best-effort.** A stored fix older than two minutes is replaced by one requested on
   the spot, but when that request times out (indoors, or a provider with nothing to report) the
   older copy is used, so a pin can still sit a little away from where the meeting happened. If the
   user answers the prompt with approximate location, which is their choice to make, the system
   fuzzes every fix to a street or more.
2. **One pin per encounter.** Meetings inside the cooldown reuse the first encounter and therefore
   the first fix.
3. **Spots outlive sign-out.** Rows are keyed by owner and every query filters by it, so another
   account never reads them, but they are not deleted the moment the user signs out. The 24-hour
   retention above removes them within a day of the last write; a "clear map" action would still be
   worth adding as an immediate delete by owner.
4. **Rows written before version 9 have no other user**, so a block cannot hide those older pins.
   Everything recorded since carries `otherUserId`, and the map filters on it.
5. **No clustering.** Every spot is its own marker, which is fine at the volumes one person produces
   and will need grouping if the map ever shows shared spots.
6. **The map is not backed up.** Reinstalling, clearing the app's data or moving to a new phone
   starts with no pins, by design: the file is excluded from cloud backup and device transfer.
7. **The map only covers the last day.** Spots expire after 24 hours, so with no new meetings the
   pins disappear and Home falls back to the user's own position.
