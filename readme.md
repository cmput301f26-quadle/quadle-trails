# Trails — Campsite Reservation System

Created by **Team QUADLE** for **CMPUT 301 (Fall 2026)**.

**Trails** is an Android application (Kotlin, Jetpack Compose, Firebase) for fair, lottery-based campsite reservations across Alberta's National Parks.

- **[GitHub Wiki](https://github.com/cmput301f26-quadle/quadle-trails/wiki)** — Product Backlog, UI Mockups & Storyboards, CRC Cards, Project Part 1–4 summaries, Work Distribution, and Meeting Logs
- **[Dokka API Documentation](https://github.com/cmput301f26-quadle/quadle-trails/tree/main/doc/dokka)** — Generated Kotlin KDoc HTML reference (`doc/dokka`)
- **[UML Diagram](https://github.com/cmput301f26-quadle/quadle-trails/tree/main/doc)** — System class architecture (`doc/`)

---

## Key Features

### Core Platform
- **Campers (Entrants):** Passwordless Firebase anonymous sign-in, keyword/location/date/guest search & filtering, campsite QR code scanning, lottery waitlist enrollment with mandatory rules agreement, automated draw win/loss notifications (with opt-out toggle), single- and multi-site winning reservation booking, reservation management, policy-aware cancellation, CSV exports, owner-camper chat, and star ratings/reviews.
- **Campsite Owners (Hosts):** Campsite listing & Firebase Storage photo uploads, interactive map pin picker (osmdroid + MapTiler), open-availability & red booked-dates calendars, printable/shareable QR codes, single- and multi-owner shared lotteries with automated draws, waitlist entrant inspection & broadcast notifications, and reservation review/rejection with guest messaging.
- **Administrators:** Moderation dashboards for browsing/removing campsites, user profiles, uploaded images, ratings, and reviews; policy report review & owner removal; and full read-only notification and message logs. Multi-role users can switch seamlessly between Admin, Owner, and Camper modes (`US 03.11.01`).

### Bonus Features ("Wow Factor")
- **CampMatch Recommendation Engine (`matcher/`):** Weighted compatibility engine (`40%` amenities/tags, `25%` lottery win odds, `20%` nightly budget, `15%` rating + party-size check), persistent preferences (`LocalPreferencesRepository`), Home **CampMatch** preferences modal & score sorting, colour-coded `MatchScoreBadge` pills on Home & multi-site selection cards, and one-tap `OwnerAmenitySuggestions` when listing campsites.
- **Rolling Lottery (`ui/waitlist/`):** Configurable pre-booking cutoff days (`rollingCutoffDaysBeforeBooking`), 24-hour invite acceptance deadlines (`inviteExpiresAt`), fair random refills from `WAITING` (and fallback to `LOST` entrants) when winners decline or time out, `"Not picked yet"` standby notifications with a **Withdraw** action, `RollingLotteryBadge` indicators, and a second sample camper (`Alex`) for live end-to-end testing.

---

## Architecture & Data

- **Stack:** Kotlin, Jetpack Compose (Material 3), Coroutines/Flow, MVVM with a shared `AppContainer`, Navigation Compose, Coil, osmdroid, and `kotlin-csv-jvm`.
- **Firebase & Persistence:** `AppContainer` wires live **Cloud Firestore**, **Firebase Anonymous Authentication**, and **Firebase Storage** repositories across all domains (users, campsites, images, lotteries, collaborations, waitlists, reservations, reservation contacts, ratings, reports, notifications, and messages). CampMatch preferences are persisted locally via `SharedPreferences` (`LocalPreferencesRepository`).
- **Security Rules:** Firestore security rules are maintained in `doc/firestore.rules`.

---

## How to Run & Build

1. Open the **`Trails/`** folder (not the repository root) in Android Studio.
2. Let Gradle sync finish (`compileSdk` / `targetSdk` `37`, `minSdk` `24`, Java `11`).
3. Ensure Firebase config (`app/google-services.json`) is present; MapTiler tiles read `MAPTILER_KEY` from `gradle.properties` (or override it in `local.properties`).
4. Run the `app` configuration on an emulator or physical device (API 24+).

- **Application ID:** `com.example.quadletrails`
- **Kotlin Package:** `com.example.trails`

### Debug and Release Builds

Run from `Trails/`:

```bash
# Install debug build (enables BuildConfig.TESTING_TOOLS and "-testing" version suffix)
./gradlew installDebug

# Assemble release APK (disables TESTING_TOOLS; outputs to app/build/outputs/apk/release/)
./gradlew assembleRelease

# Generate Dokka HTML API documentation (outputs to ../doc/dokka)
./gradlew dokkaHtml
```

- **Debug (`testing` tools enabled):** Shows the startup role picker, multi-camper testing controls, and Firestore test seeder.
- **Release (`TESTING_TOOLS = false`):** Launches straight into device-based Firebase anonymous authentication (`US 01.09.01`) without sample-user or seeder UI. Note that `release` in `app/build.gradle.kts` currently references the debug signing config for test distribution; sign with your release keystore via **Generate Signed App Bundle or APK** for production publishing.

---

## Testing as Different Users (Debug Build)

Launching a fresh **debug** build opens **Choose your testing role**, letting you jump directly into any sample persona or sign in as the physical/emulated device:

| Button | User | Roles | Opens In |
|---|---|---|---|
| **Camper · Priya** | Priya Sharma | Camper | Camper (`Browse`) |
| **Camper 2 · Alex** | Alex Rivera | Camper | Camper (`Browse`) — for testing Rolling Lottery refills |
| **Owner · Daniel** | Daniel Whitehorse | Owner, Camper | Owner (`Hosting`) |
| **Admin · Morgan** | Morgan Lee | Admin, Owner, Camper | Admin (`AdminHome`) |
| **This device · Firebase sign-in** | Device user | Camper *(or assigned roles)* | Anonymous Firebase device identity (`US 01.09.01`) |

Sample sessions also sign in anonymously to Firebase in the background so Firestore security rules always see an authenticated `request.auth`.

### In-App Firestore Test Seeder & Switching
Inside the **Choose your testing role** dialog (accessible on launch or anytime via **Settings → Change testing role**):
- Tap **Seed Firebase Test Lotteries & Winners** (`FirebaseTestSeeder.seedAll()`) to populate sample campsites (including Rolling Lottery enrollment), multi-site & single-site wins with 24-hour deadlines, and Alex's `"Not picked yet"` rolling standby notifications.
- Tap **Clear Test Data & Reset Firebase** (`FirebaseTestSeeder.cleanAll()`) to wipe seeded test documents and reservations back to a clean baseline.
- **Switch active mode (`US 03.11.01`):** As Morgan or Daniel, open **Settings → Profile** and tap the top-right mode pill (`Admin ▾` / `Owner ▾`) to switch roles.

---

## Running Automated Tests

From the `Trails/` directory (with a connected device or emulator for `connectedDebugAndroidTest`):

```bash
# Run JVM unit tests (domain models, repositories, ViewModels, CampMatch, Rolling Lottery)
./gradlew testDebugUnitTest

# Run Compose UI & Firebase instrumentation tests
./gradlew connectedDebugAndroidTest
```

---

## Who Owns What

Paths are relative to `Trails/app/src/main/java/com/example/trails/` (files marked `OWNER: shared` can be updated via reviewed PRs).

### Core Stories (Part 3 & Part 4)
| Name | GitHub | Area | User Stories | Key Files / Folders |
|---|---|---|---|---|
| Neaz | [NeazMZ06](https://github.com/NeazMZ06) | Search & Discovery, QR Codes & Messaging | `01.01.01–01.01.05`, `01.12.01`, `01.14.01`, `02.02.01`, `02.12.01`, `03.12.01` | `ui/discovery/`, `ui/qr/`, `ui/messaging/`, `data/model/Message.kt`, `FirestoreMessageRepository` |
| Ibrahim | [ibr2309](https://github.com/ibr2309) | Campsite Management & Images | `01.08.02`, `02.01.01–02.01.04`, `02.03.01`, `02.06.01`, `02.07.01–02.07.03`, `02.08.01` | `ui/campsite/`, `ui/common/ImagePicker.kt`, `FirestoreCampsiteRepository`, `FirebaseImageRepository` |
| Skanda | [skandarajeev](https://github.com/skandarajeev) | Lottery Setup & Automatic Draw | `02.04.01`, `02.04.03–02.04.08`, `02.05.01` | `ui/lottery/`, `FirestoreLotteryRepository`, `FirestoreLotteryCollaborationRepository` |
| Chitkarsh | [chitkarshrathi](https://github.com/chitkarshrathi) | Waitlist, Multi-Site Booking & Wow Factor | `01.01.06`, `01.02.01`, `01.02.02`, `01.04.01–01.04.03`, `02.04.02`, `02.09.01`, `02.11.01` | `ui/waitlist/`, `matcher/`, `FirestoreWaitlistRepository`, `FirestoreReservationRepository`, `data/testing/FirebaseTestSeeder.kt` |
| Aarav | [aarav-kapoor-cs](https://github.com/aarav-kapoor-cs) | Identity, Profile, Notifications & Security Rules | `01.03.01`, `01.03.02`, `01.07.03`, `01.08.01`, `01.09.01`, `01.10.01`, `02.10.01`, `02.10.02`, `03.11.01` | `ui/profile/`, `ui/notification/`, `ui/ownernotify/`, `data/device/DeviceIdProvider.kt`, `FirestoreUserRepository`, `FirestoreNotificationRepository`, `FirestoreSentNotificationRepository`, `doc/firestore.rules` |
| Zainab | [zsaghir](https://github.com/zsaghir) | Admin Moderation, Ratings, Reviews & Policy | `01.11.01`, `01.13.01`, `01.13.02`, `03.01.01–03.10.01` | `ui/admin/`, `FirestoreRatingRepository`, `FirestoreReportRepository` |
| Kasey | [kcstarlight7](https://github.com/kcstarlight7) | My Reservations | `01.05.01`, `01.05.02`, `01.06.01`, `01.06.02`, `01.07.01`, `01.07.02` | `ui/reservation/`, initial `ui/notification/` (`NotificationList`, `NotificationViewModel`, `Notification`) |

### Wow Factor & Bug Fixes / Testing
- **Wow Factor (CampMatch & Rolling Lottery):** Designed and implemented by **Chitkarsh** ([`matcher/`](https://github.com/cmput301f26-quadle/quadle-trails/tree/main/Trails/app/src/main/java/com/example/trails/matcher), `ui/waitlist/`, `ui/discovery/`, `ui/lottery/`, `ui/notification/`, `ui/testing/`, `FirestoreWaitlistRepository`), with **Ibrahim** assisting on bug fixes, code fixes, and merge conflict resolution.
- **App-Wide Bug Fixes & Testing:** End-to-end bug fixes, integration wiring, security rules, Firestore seeding, and unit/UI testing across the app by **Chitkarsh**, **Ibrahim** (incl. `ReservationViewModel` keyed notifications & `RegistrationWindow`), **Aarav** (`doc/firestore.rules` & auth/notifications), **Zainab** (admin notification log visibility, review fixes & execution testing), and **Neaz** (waitlist/discovery/QR/messaging fixes & post-merge test runs).

---

## AI Usage

Files where AI tools assisted with implementation, refactoring, or documentation include an `// AI assistance:` (or equivalent header attribution) comment at the top of the file.
