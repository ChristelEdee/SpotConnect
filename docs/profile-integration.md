# Profile screens

The Profile tab now observes the signed-in user's Room record and accepted friends.
The shared data sync fills this cache from Firestore. Missing friend profiles show
"SpotConnect user" until their names arrive.

Edit Profile changes only the display name, bio and picture. The username and other
settings are preserved. Text edits and visibility changes save to Room with their
pending Firestore write in the same transaction, so they work offline. The existing
sync sends queued changes while the app is open and connected.

Display names are required and limited to 50 characters. Bios are optional and
limited to 300 characters. Cancel and Android Back discard unsaved edits. The form
keeps its draft if a save fails and prevents duplicate saves while working.

## Pictures

New pictures upload to `profilePictures/{uid}/{uniqueId}` in Firebase Storage before
their download URL is saved to the user record. Uploads need a connection. A failed
upload leaves the old picture in place. Previously viewed cloud pictures are cached
on disk for offline display; Android may clear this cache.

`storage.rules` allows signed-in image reads and owner-only uploads up to 5 MB.
The Firebase project must have Storage enabled and compatible rules deployed before
live uploads will work. The rules are included through `firebase.json`; they have
not been deployed by this change. Review any existing project rules before deploying
with `firebase deploy --only storage`.

Old picture objects are retained after replacement. Immediate deletion could break
the cloud profile while its new URL is still waiting in the offline queue. A later
cleanup job can delete unused objects after synchronization is confirmed.

Blocked-user navigation, logout and account deletion remain placeholder actions.
The view model's unit tests use a fake data source; they do not verify a live Firebase
project or its deployed security rules.
