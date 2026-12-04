# Nearby discovery

SpotConnect notices other users by Bluetooth Low Energy. This document covers how it works, what
was measured on real hardware, and what it deliberately does not do yet.

## Ground rules

- **Signed in: discovery is always on.** The phone advertises its own token, scans for other
  people's, and holds a connected-device foreground service so both survive backgrounding and the
  screen going off.
- **Signed out: nothing runs.** Advertising and scanning stop, the service stops, and the tokens
  published for that user are deleted. Nothing restarts until somebody signs in.
- **Hidden means hidden.** The profile's visibility switch (`User.visible`) gates discovery. While
  it is off the phone neither advertises nor scans and the notification disappears; turning it back
  on starts both again. Someone who has hidden their profile is not recorded either, even if their
  phone was heard before the switch was flipped.

## What crosses the radio

Only a 16-byte token. No user id, name, photo or profile field is ever transmitted, and the token
is opaque: it rotates every 24 hours and a phone that receives one has to ask the cloud which user
it belongs to.

```
phone A:  advertisement  = flags + 128-bit service UUID 6f1b6a3c-…
          scan response  = manufacturer data 0xFFFF + 16-byte token

phone B:  ScanRecord -> token bytes -> Base64url -> tokens/{token} -> userId -> encounter
```

`SpotAdvertisements` owns the UUID, the company id and the encoding. It uses the same URL-safe,
unpadded Base64url alphabet as `BluetoothTokenRepository.newToken`, so bytes seen over the air
produce exactly the string stored in Room and Firestore.

## Why the token rides the scan response

Measured on a SM-G781W (Android 13, API 33) with the throwaway prototype:

| Transport | Payload | Result |
| --- | --- | --- |
| Service UUID + manufacturer data, one packet | 16 B | `advertise_failed: data_too_large` (31 B budget: 3 flags + 18 UUID + 4 overhead + 16) |
| Same transport, 6 B | 6 B | `advertise_started` — confirms the 31-byte boundary |
| Service UUID in the advertisement, token in the scan response | 16 B | `advertise_started`, and the only transport that fit a real token |
| 16-bit service data under 0xFD6F | 16 B | starts, but squats a Bluetooth SIG UUID and cannot be filtered |
| Extended advertising, non-connectable + non-scannable | 16 B | starts only with dBm transmit power; `internal_error` when scannable |

So production uses the third row: the 128-bit service UUID in the advertisement, which lets the
scanner filter in the controller, and the token in the 31-byte scan response, where 16 bytes fit
with room to spare. A scan response requires connectable advertising, which is why the advertiser
stays connectable even though nothing connects.

## Lifecycle

`BleDiscovery` is the only coordinator. It collects `SessionProvider.userIdFlow` — the same signal
`DataSyncer` uses — and starts or stops everything as that emits.

| Event | What happens |
| --- | --- |
| Sign-in, permissions granted | `tokens.rotateToken(uid)`, advertise it, start scanning, start the service |
| Sign-in, permissions missing | nothing starts; the profile screen explains it and the next grant retries |
| Sign-out | advertiser, scanner and service stop; `tokens.deleteTokensForUser(uid)`, and that user's pending sightings are deleted |
| Profile hidden | the same stop, without deleting the tokens, because the user is still signed in |
| Profile visible again | discovery starts again with a fresh token |
| Token close to expiry | rotated and re-advertised in place every 15 minutes check, one hour before `validDate` |
| Sighting | skip own token, resolve via `tokens/{token}`, then `EncounterRepository.saveEncounter` |
| Unresolved sighting | kept in Room (`pending_sighting`, in the spots database that no backup includes) and retried every 60 s while discovery runs, for up to a day; it is recorded at the time it was heard |
| Service recreated after process death | re-checks the session, stops itself if signed out, otherwise restarts discovery |

Resolution results are cached in memory (10 minutes for a known token, 2 minutes for an unknown
one) and only one lookup per token runs at a time, because a nearby phone advertises several times
a second. `EncounterRepository.saveEncounter` applies the 30-minute per-pair cooldown, so a phone
that stays nearby all afternoon produces one encounter per half hour, and records nothing for a pair
where either user blocked the other.

Sightings that can't be resolved yet (offline, or a token that hasn't reached Firestore) are stored
in the `pending_sighting` table (in `spotconnect_spots.db`, which cloud backup and device transfer
exclude), at most 64 per user. They survive the app being closed and are
retried once discovery is running again. A day is the limit because tokens are valid for a day, so
an older one can't resolve any more.

## Permissions

`BlePermissions` computes what is needed for the running Android version:

- Android 12+ (API 31): `BLUETOOTH_SCAN` (with `neverForLocation`), `BLUETOOTH_CONNECT`,
  `BLUETOOTH_ADVERTISE`
- Android 11 and older: `ACCESS_FINE_LOCATION`, plus install-time `BLUETOOTH`/`BLUETOOTH_ADMIN`
- Android 13+ (API 33): `POST_NOTIFICATIONS`, for the persistent notification

`MainActivity` checks on every app open, on resume and after sign-in, and requests only what is
actually missing. A grant starts discovery immediately through `BleDiscovery.recheckPermissions`;
a denial stops discovery without crashing and is asked again on the next app open. If the user
refuses for good, the profile screen points at the app's settings page.

## Known limits

1. **Same account on two phones.** `BluetoothTokenRepository.rotateToken` replaces every token for
   a user, so two phones signed into one account invalidate each other's advertisement. Fixing it
   means per-device token identity, which is a schema change.
2. **Tokens are not proof of presence.** Anyone in radio range can read a token and replay it, so an
   encounter means "this phone was nearby", not "this person was".
3. **Battery cost is unmeasured** in the app. Scan mode is `LOW_POWER` with a controller-side UUID
   filter, advertising is `BALANCED`; both are constructor parameters, and a 30-minute unplugged
   soak on two phones is the measurement to run.
4. **No boot start.** Discovery resumes when the app is next opened, rather than at boot, which
   also avoids the Android 12+ restriction on starting foreground services from the background.
5. **Visibility travels through the sync queue.** Hiding your profile updates Room immediately, so
   your own phone stops advertising at once, but another phone reading `users/{uid}` may still see
   the old value until the queued write reaches Firestore (the write queue flushes every minute
   while the app is open).
