# AI Usage

## General usage

AI was used in the following **_general applications_**:

- Helping generate robust documentation for features added to the code
- Filling gaps regarding missing comments in created code
- Aiding in creating issues for milestones (Issues were first curated and created by a team member, and AI was used to help see exactly what would need to be implemented and how conflicts could occur between issues by looking at the existing codebase)

## Specific usage

AI was used in the following **_specific situations_**:

- Creating the bluetooth testing app & implementing ble into the project (Abdul - Research was done beforehand to understand the theory of using BLE, AI was used to help create the UI and the settings for the BLE prototype app, as well as transfer over all the proper findings found throughout my testing into the app itself. View appendix-1 & appendix-2 for sources)
- Landing page UI rework (Abdul - Designs were all hand-made, and all the theming was done manually. AI was used to help animate elements on the home screen, including adding the spring effect on the title text and the animated scrolling background. View appendix-3 for source)
- Integrating map UI onto home screen (Abdul - basic API integration and display was AI assisted. Fine-tuning and error correction was done later on manually to ensure accurate locational information and connectivity with the other elements of the app. View appendix-4 for the source)
- Connecting Profile and Edit profile to Room and Firestore (Christel - I already had the screen designs ready to go. Once the database was implemented, AI was used to connect everything together.)
- Integrating real History data and friendship requests (Christel -  AI was used mostly for implementing incoming and outgoing friend requests. Manual testing + a couple manual changes were needed )
- Implementing friends’ activity sharing (Christel - AI helped implementing shared daily step summaries, offline caching, standings and daily updates, along with Firebase security rules restricting access to accepted, unblocked friends.)
- Refactoring social screen (Makan - I followed the team's stateful/stateless/ViewModel pattern and the Social mock-up from our design document. AI was used to write the sample data and the previews; I reviewed it and tested it in the app before opening each pull request.)
- Recording encounters offline and skipping blocked users (Makan - The rules came from our design document: the 30-minute cooldown, no exact location and blocked users never recorded. AI was used to write the database migration and the unit tests.)
- Telling incoming and sent friend requests apart (Makan - Based on beta tester feedback. AI was used to redesign the Requests tab, fix a cut-off avatar letter at large font sizes, and write the tests, checked with screenshots at normal and large text.)
- Commit messages and pull request descriptions for the changes above (Makan - AI drafted them; I read them and made the commits and pull requests myself.)
- Encounter alert: notification and Home card (Léa-Maude - Following the privacy and blocking rules from our design document. AI helped write the alert logic, the Home card and the unit tests. I manually had to fix bugs the tests caught, fixed the lint errors and tested it on the emulator.)
- Notifications panel for the bell (Léa-Maude - Based on beta tester feedback. AI helped implement the dismissed-notifications table and the panel. I limited it to recent connections.)
- Pull request descriptions for the changes above (Léa-Maude - AI created a first version and I read through, manually changed details for more accuracy and made the pull requests myself.)

## Appendix

1. https://developer.android.com/develop/connectivity/bluetooth/ble/ble-overview
2. https://developer.android.com/reference/android/bluetooth/le/BluetoothLeAdvertiser
3. https://source.android.com/docs/core/graphics/layers-displays
4. https://wiki.openstreetmap.org/wiki/Openstreetmap-website
