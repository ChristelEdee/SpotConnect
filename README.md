# SpotConnect

SpotConnect is an Android app for meeting the people you cross paths with. It notices other
SpotConnect users nearby over Bluetooth Low Energy, records the people you meet in a history, and
turns those meetings into connections: friend requests, shared step standings, and a private map of
the places where you met.

The app is built with Kotlin and Jetpack Compose. Profiles, encounters and friendships stay in sync
through Firebase, while the phone keeps its own Room cache so most of the app works offline.

## What you can do

- **Sign up and sign in** with an email, username and password, then walk through four welcome
  pages the first time.
- **Be discovered nearby.** While you are signed in, the phone advertises a rotating anonymous
  token over Bluetooth LE and scans for other users' tokens. Meeting someone adds them to your
  history, at most once every 30 minutes per person.
- **See where you met.** Home shows a map of the places you met somebody in the last 24 hours,
  centred on your own position.
- **Track your day.** Home counts today's steps against your daily goal and charts the last days.
- **Look back.** History groups the people you met by day, with search and filters, an Add button
  for friend requests, and a menu to block or report someone.
- **Stay social.** Social ranks your friends' steps and shows their recent updates; the Requests
  tab handles incoming and outgoing friend requests.
- **Control your profile.** Edit your display name, bio, photo link and step goal, hide yourself
  from discovery, review blocked users, or log out.
- **Get notified.** The bell in the top bar lists people you met and new friends, and each item can
  be dismissed.

## Screenshots

<img width="391" height="710" alt="SpotConnect Home screen" src="https://github.com/user-attachments/assets/4dabd959-2813-4617-ae5f-9312add30786" />

## Tech stack

| Area | What the app uses |
|---|---|
| Language and UI | Kotlin 2.2.10, Jetpack Compose with Material 3 (BOM 2026.02.01), Navigation Compose |
| Local data | Room 2.8.4 with KSP: `spotconnect.db` for the synced cache and `spotconnect_spots.db` for location spots |
| Cloud | Firebase Authentication and Cloud Firestore (BOM 34.17.0), configured by `app/google-services.json` |
| Nearby discovery | Android Bluetooth LE: advertising, scanning and a connected-device foreground service |
| Map | osmdroid 6.1.20 drawing OpenStreetMap tiles (no API key and no Play Services required) |
| Build | Gradle 9.6, Android Gradle Plugin 9.4.1, JDK 17 in CI, ktlint |
| Android | `minSdk` 24 (Android 7.0), `compileSdk` and `targetSdk` 37 |

## Project structure

```text
SpotConnect/
├── app/                              The Android application module
│   ├── src/main/java/com/example/spotconnect/
│   │   ├── MainActivity.kt           The app's only activity
│   │   ├── SpotConnectApp.kt         Application: builds and owns the app-wide services
│   │   ├── alerts/                   Encounter notifications
│   │   ├── ble/                      Bluetooth advertising, scanning, tokens, foreground service
│   │   ├── data/
│   │   │   ├── local/                Room entities, DAOs and repositories (both databases)
│   │   │   ├── remote/               Firestore documents and remote data sources
│   │   │   ├── session/              The signed-in user
│   │   │   ├── steps/                Step sensors and the daily step calculation
│   │   │   └── sync/                 Cache sync, the write queue and the shared activity sync
│   │   ├── layout/                   Shared top bar, bottom bar and log-out prompt
│   │   ├── location/                 Spot locator and OpenStreetMap tile setup
│   │   ├── navigation/               Routes, router, transitions and tab swiping
│   │   ├── permissions/              The permission groups the app asks for
│   │   ├── provider/                 AppServices and the CompositionLocals screens read
│   │   └── ui/                       Screens, grouped by feature, plus shared components and theme
│   ├── src/main/res/                 Strings, colours, icons, theme and backup rules
│   ├── src/test/                     JVM unit tests
│   └── src/androidTest/              Compose UI and instrumented tests
├── docs/                             Design notes for each feature (see below)
├── firestore-tests/                  Jest tests for the Firestore security rules
├── gradle/                           Version catalog (`libs.versions.toml`) and the Gradle wrapper
├── .github/workflows/                CI: Kotlin/Android lint and a debug build
├── build.gradle.kts                  Top-level build file
├── settings.gradle.kts               Module list and repositories
├── firebase.json                     Emulator configuration for the rules tests
├── firestore.rules                   Security rules for every collection
├── firestore.indexes.json            Composite indexes the queries need
└── Team_Practices.md                 How the team works together
```

### Packages in `app/src/main/java/com/example/spotconnect`

| Package | Responsibility |
|---|---|
| `alerts` | Turns a new encounter into a notification and opens the right profile when it is tapped |
| `ble` | Advertises the user's token, scans for other tokens, and keeps discovery alive in a foreground service |
| `data/local` | Room entities, DAOs and repositories: users, encounters, friends, blocks, notifications, steps, spots and the pending-write queue |
| `data/remote` | Firestore document shapes and the sources that read and write them |
| `data/session` | The current Firebase user, as a flow |
| `data/steps` | The step counter and step detector, and how their readings become a daily total |
| `data/sync` | `DataSyncer`, `SyncQueue` and `WriteQueue`: the cache follows Firestore, and offline writes are sent later |
| `layout` | The bars drawn around every screen, and the prompt shown when back would end the session |
| `location` | The phone's own fix, the meeting spots, and the tile cache and User-Agent for osmdroid |
| `navigation` | Every destination (`Route.kt`), the single `NavHost` (`Router.kt`), transitions and tab swiping |
| `permissions` | Which permissions the app needs, grouped by feature |
| `provider` | `AppServices` (the app-wide objects) and the CompositionLocals that publish them |
| `ui/components` | Small pieces shared by several screens (avatars, bar chart, halftone background, day header) |
| `ui/history`, `ui/home`, `ui/social`, `ui/profile` | The tab screens, each split into a stateful entry point, stateless content and ViewModel |
| `ui/login`, `ui/onboarding` | Sign-in, sign-up and the welcome pages |
| `ui/notifications`, `ui/safety`, `ui/permissions` | The notification panel, block/report dialogs, and the post-login permission prompt |
| `ui/theme` | Colours, type and the Material theme |
| `ui/viewmodels` | The state and work behind each screen |

### Documentation

| Document | Covers |
|---|---|
| [docs/auth.md](docs/auth.md) | How the sign-in and sign-up screens are put together |
| [docs/navigation.md](docs/navigation.md) | Routing, the shared layout, and how to add a screen |
| [docs/history.md](docs/history.md) | The History list, search, filters and the block/report menu |
| [docs/social.md](docs/social.md) | Step standings, friend updates and the Requests tab |
| [docs/profile-integration.md](docs/profile-integration.md) | Profile data, editing and the visibility switch |
| [docs/steps.md](docs/steps.md) | How the step sensors are combined into a daily count |
| [docs/ble-discovery.md](docs/ble-discovery.md) | Nearby discovery, the token format and what crosses the radio |
| [docs/nearby-spots.md](docs/nearby-spots.md) | What location is stored, where, and why it is never uploaded |
| [docs/firestore-schema.md](docs/firestore-schema.md) | Firestore collections, sync rules and testing the rules |

## Run the app

### What you need

- Android Studio with support for Android Gradle Plugin 9.4.1 (a current stable release).
- Android SDK Platform 37; Android Studio offers to install it on the first sync.
- JDK 17 or newer. CI uses Temurin 17; the Gradle wrapper downloads Gradle 9.6 and the JDK 25
  daemon toolchain if they are missing.
- An Android 7.0 (API 24) or newer phone or emulator. Use a **physical phone for Bluetooth
  discovery**; the Android emulator has no Bluetooth LE, though the rest of the app runs there.
- An internet connection for Firebase sign-in and for OpenStreetMap tiles.

No map API key is needed, and the shared Firebase configuration is already committed in
`app/google-services.json`, so there is nothing to configure before the first build.

### Steps

1. Clone the repository and open the project folder in Android Studio:

   ```bash
   git clone https://github.com/Kube-slide/5A6-group-project.git
   cd 5A6-group-project
   ```

2. Let Android Studio sync Gradle and install anything it asks for on the first sync.

3. Start an emulator, or connect a phone with USB debugging enabled and accept the debugging
   prompt on the phone.

4. Select the `app` run configuration, pick the device, and press **Run**.

From a terminal, the same steps are:

```bash
./gradlew :app:assembleDebug     # build the debug APK
./gradlew :app:installDebug      # build and install it on the connected device
adb shell am start -n com.example.spotconnect/.MainActivity
```

On Windows use `gradlew.bat` instead of `./gradlew`. The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`.

## Use the app

1. **Create an account.** On first launch the app opens Log In. Choose **Sign up** and enter an
   email, a username and a password (Firebase requires at least six characters). A new account
   sees the four welcome pages; **Get started** saves that and opens Home.

2. **Grant the permissions.** The first time you reach Home the app asks for Bluetooth,
   notifications and physical activity. Location is asked separately, when the map needs a fix.
   Everything still opens if you decline, but the related feature explains what is missing: steps
   show an **Allow** or **Open settings** button, and discovery offers to open the app's settings.

3. **Read Home.** The greeting sits above today's step count and daily goal, a bar chart of the
   last days, the number of spots crossed recently, and the map. The map draws a pin for each
   meeting from the last 24 hours and centres on your dot; it is fixed in place, with no pan or
   zoom. It needs internet for the OpenStreetMap tiles. If location is off or refused, the card
   says so instead of drawing an empty map.

4. **Meet someone.** Install the app on two phones, sign in with two different accounts, and keep
   both apps open with Bluetooth on. Each phone advertises an anonymous 24-hour token and scans for
   the other. When they meet, both users get an encounter (once per pair per 30 minutes) and a
   notification; tapping it opens the other person's profile. Hiding your profile in the Profile
   tab stops both advertising and recording.

5. **Open History.** The tab lists the people you met, grouped by day. Use the search field and
   the filter chips to narrow the list. On a card, **Add** sends a friend request, and the ⋮ menu
   blocks or reports the person. Deleting an encounter removes only your own copy.

6. **Open Social.** **Activity** shows the step standings of your friends and their recent updates;
   use the period selector to change the window. **Requests** lists incoming and outgoing friend
   requests, where you can accept, decline or cancel one. A badge on the tab and in the bottom bar
   counts the requests waiting for you.

7. **Use the bell.** The top-bar bell opens the notifications panel, which lists people you met and
   new friends. Dismiss a single item with its ✕, or clear the whole list.

8. **Set up your Profile.** The Profile tab shows your photo, name, username, bio and friends.
   **Edit profile** changes your display name (up to 50 characters), bio (up to 300), photo link
   (a public HTTPS image URL) and daily step goal. The visibility switch hides you from discovery.
   **Blocked users** lists and unblocks people, **View intro again** replays the welcome pages
   without changing your account, and **Log out** ends the session. Backing out of the tabs asks
   before logging you out. (Delete account is present but not connected yet.)

9. **Know what stays on the phone.** Encounters — who you met and when — sync to Firestore.
   Location never does: spots live in a separate database, `spotconnect_spots.db`, that is excluded
   from cloud backup and device transfer. See
   [docs/nearby-spots.md](docs/nearby-spots.md) for the details.

## Tests and checks

| Suite | What it covers | Run it with |
|---|---|---|
| Unit tests, `app/src/test/` (222) | The Home, History, Profile, profile connection, Social, Requests and block/report ViewModels; the BLE discovery lifecycle and advert format; the Firestore mappers; routing; and the data rules below | `./gradlew :app:testDebugUnitTest` (also run by CI) |
| Compose UI tests, `app/src/androidTest/` (67) | Home, the History list (search, filters, Add, the Block / Report menu), the profile editor, Social, Requests, and the block and report dialogs | `./gradlew :app:connectedDebugAndroidTest` with a phone or emulator connected |
| Security rules, `firestore-tests/` (52) | Who may read and write each Firestore collection | `cd firestore-tests && npm install && npm test` (see [docs/firestore-schema.md](docs/firestore-schema.md#testing-the-rules)) |

Other checks used by CI and worth running before a pull request:

```bash
./gradlew :app:ktlintCheck        # Kotlin style
./gradlew lint                    # Android lint
./gradlew :app:assembleDebug      # compile the app
```

How the rules in section A.2 of the design document are covered:

| Rule | Tests |
|---|---|
| An encounter needs two different users, and the same pair waits 30 minutes | `EncounterRepositoryTest` |
| A hidden profile is not detected or recorded | `BleDiscoveryTest` |
| A friend request only goes to someone met, never to yourself, a friend, a pending request or across a block; one record per pair | `FriendshipRepositoryTest`, rules suite |
| A block hides both users from each other everywhere | `BlockFilteringTest`, `BlockRepositoryTest`, `BlockReportViewModelTest`, rules suite |
| Display name and bio length limits | `ProfileViewModelTest`, `EditProfileScreenTest` |
| One step count per day, never negative, reset at midnight | `DailyStepCalculatorTest` |
| Deleting an encounter only removes your own copy | `EncounterRepositoryTest`, rules suite |
| Users only read and write their own data | rules suite |

Not covered by unit tests yet: sign-up and log-in, whose ViewModels call Firebase directly.

## Team members

- Makan Homayoun makan.h07@gmail.com
- Léa-Maude Montpetit leamaude.montpetit.dev@gmail.com
- Abdul Raja rajaabdul006@gmail.com
- Christel Edee christeledee2710@gmail.com
