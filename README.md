# SpotConnect

## Goal
A location-based networking application (social media) that allows users to discover and connect with other users that are physically nearby. 
These connections could be done while running, working out, or going out, for example.

## Quick-start
1. Clone the following repository: https://github.com/Kube-slide/5A6-group-project.git
2. Open it in Android Studio & wait for the project to build.
3. It should be ready to run!

## Tests

| Suite | What it covers | Run it with |
|---|---|---|
| Unit tests, `app/src/test/` (143) | The Home, History, Profile, profile connection, Social, and block and report ViewModels, the BLE discovery lifecycle and advert format, the Firestore mappers, routing, and the data rules below | `./gradlew :app:testDebugUnitTest` (also run by CI) |
| Compose UI tests, `app/src/androidTest/` (33) | Home, the History list (search, filters, Add, the Block / Report menu), the profile editor, Social, and the block and report dialogs | `./gradlew :app:connectedDebugAndroidTest` with a phone or emulator connected |
| Security rules, `firestore-tests/` (44) | Who may read and write each Firestore collection | `cd firestore-tests && npm install && npm test` (see [docs/firestore-schema.md](docs/firestore-schema.md#testing-the-rules)) |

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

Not covered yet: the encounter alert and the Requests tab (their screens are still being built), and
sign-up and log-in, whose ViewModels call Firebase directly.

## Screenshots of application
<img width="391" height="710" alt="image" src="https://github.com/user-attachments/assets/4dabd959-2813-4617-ae5f-9312add30786" />


## Team members
- Makan Homayoun makan.h07@gmail.com
- Léa-Maude Montpetit leamaude.montpetit.dev@gmail.com
- Abdul Raja rajaabdul006@gmail.com
- Christel Edee christeledee2710@gmail.com
