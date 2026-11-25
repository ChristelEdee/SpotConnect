# Profile screens

The Profile tab observes the signed-in user's Room record and accepted friends.
The shared data sync fills this cache from Firestore. Missing friend profiles show
"SpotConnect user" until their names arrive.

Edit Profile changes the display name, bio and profile image URL. The username and
other settings are preserved. Edits and visibility changes save to Room with their
pending Firestore write in one transaction, so they work offline. The existing sync
sends queued changes while the app is open and connected.

Display names are required and limited to 50 characters. Bios are optional and
limited to 300 characters. Cancel and Android Back discard unsaved edits. Failed
saves keep the draft for retry.

## Profile image URLs

Paste a direct, publicly accessible HTTPS image link (up to 2048 characters), then
use Preview picture to check it. Blank removes the picture. Website/sharing links
may return HTML instead of an image; inaccessible or invalid images show an initial.
URL validation checks the address format, not whether its host currently serves an
image. Saving a valid URL does not require downloading it, so edits work offline.

The existing nullable `photoUrl` field is used in both Room and Firestore. No schema
migration is needed. No images are uploaded and Firebase Storage is not required.
Existing HTTPS photo URLs continue working if their host permits access.

Pictures are downloaded from their URL when displayed. The external host receives
normal image requests. Viewed images are cached on disk for offline display;
Android may clear this cache. Images over 5 MB are not downloaded in full.

Log Out signs out of Firebase Authentication and clears the signed-in navigation
history before returning to Login. Cached records and pending writes are preserved
for the next sign-in; the shared sync is scoped to the signed-in account.
Blocked users opens a sheet listing everyone the user blocked, with Unblock
(`ui/safety/BlockedUsersList.kt`, driven by `BlockReportViewModel`). Account
deletion remains a placeholder action.
Unit tests use a fake data source and do not verify a live Firebase project.
