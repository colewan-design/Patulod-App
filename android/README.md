# Komyuter Android

The app is called Komyuter (Patulod until December 2026). Package names, module names and Gradle properties keep the working name `patulod`, and "Patulod" is still the passenger-ride service.

Two apps in one Gradle build (`stack.md` §7):

| Module | What it is |
|---|---|
| `:app-customer` | `com.komyuter.customer`: onboarding, sign-in, home, errand tracking |
| `:app-rider` | `com.komyuter.rider`: sign-in, the rider application and its status, then (once approved) home with availability, the errand feed, the offer sheet, the active errand |
| `:core:auth` | The session and its Keystore-encrypted token, and the shared sign-in, profile and account screens |
| `:core:network` | The Komyuter API contract: Retrofit interface, JSON shapes, `ApiException` |
| `:core:designsystem` | Theme, Inter Tight, the component kit, the two screen layouts. See [../design.md](../design.md) |
| `:core:maps` | `RouteMap`: Mapbox streets with the road route between an errand's stops, for the tracking screens. `PlaceSearch`: Mapbox place and address suggestions for the post-errand form |
| `:core:model` | Errands, statuses, money, status wording, sample data. Plain Kotlin with JVM unit tests |
| `:core:motorcycle3d` | Riders' motorcycles in 3D with Filament: `MotorcycleArt` (a still, in place of the drawn scooter, on offers, tracking and the trip summary), `MotorcycleShowcaseCard` (turnable, on rider profiles and the rider's service settings) and `PaintSwatches`. Paint comes from the colour the rider typed. Only the Yamaha Aerox 155 is modelled; other bikes keep the drawing. Its `assets/motorcycles/` come from `komyuter-motorcycle-assets/scripts/export_app_assets.py` |
| `:feature:messaging` | The conversation between an errand's customer and its rider, shared by both apps |
| `:core:database` | What the phone keeps: a Room cache of the errands last read from the API (cleared on sign-out) and DataStore preferences (onboarding seen, the rider's service area) |
| `:feature:account` | Shared by both apps: the menu, the profile (photo, name, number, how to be reached, email address), the in-app notification history, the report-or-block sheet, blocked people and the safety page |
| `:feature:photos` | Photos on errands: camera and gallery capture (its `FileProvider` is declared here for both apps), shrinking to 1920 px JPEG, upload, and showing an errand's photos, fetched with the person's token |
| `:core:realtime` | `Live`: the Reverb connection while an app is open. `PatulodPush`: Firebase Cloud Messaging, dormant until an app has its `google-services.json` |

**Phase 1** is real and runs against the Laravel API (`../backend`):

- sign-in by emailed code, and profile completion
- the rider application, with license, OR/CR and selfie photos
- its review status, and rider availability

**Phase 2** runs against the API too:

- customers post errands (every category, and rides where they're on), compare offers, accept one, follow it, confirm it's done or cancel it with a reason
- riders browse open errands by category, send, change or withdraw offers, see "My offers", and take the active errand through its steps

From **Phase 3**:

- both sides rate each other after an errand; riders' averages show on their offers, and an offer card opens the rider's profile with their star breakdown and recent reviews
- the customer and rider message each other from the tracking screens, with a dot on the chat button for unread messages. The rider's Messages tile lists the errands they carried, so a finished errand's conversation stays reachable
- photos: up to three optional reference photos when posting (or later, while it's open), shown to riders in the feed and the offer sheet; and the rider's optional proof of pickup and of completion, from the camera only, which only the customer sees. No photos on rides
- a rider hears "Ana chose your offer" when it happens while the app is open
- a bell on both home screens with the in-app notification history, which works without Firebase: new offers, the customer's choice, "another rider was chosen", "your offer closed", steps and photos
- a menu in both apps: profile with photo and "messages only" (the other side is told), customers' saved places (one tap fills a stop in the post form), riders' own profile with earnings, their errands, and service settings (the feed's area)
- cold starts show the last known state at once, even offline: the account is kept encrypted with the token, and the errands in a Room cache
- onboarding shows once per install

From **Phase 4**:

- report or block the other side from the tracking or active-errand screen and from the conversation (so finished errands too); customers also from a rider's profile opened from an offer, riders from the offer sheet of an errand that isn't allowed. The sheet offers the reasons that make sense for that side and moment, and says the person isn't told
- a "Blocked people" list in the menu, with unblock
- a "Safety" page in the menu: 911 one tap away, what to check before and during an errand, what to do when it goes wrong, and what isn't allowed. The post form's review step lists what isn't allowed too
- a suspended account is signed out, and sign-in shows the administrators' reason

Hilt builds the app-wide pieces (`di/AppModule.kt` in each app: session, live connection, database, preferences, photo loader) and the two main view models. The sign-in, chat, profile and notification view models live in library modules and keep small manual factories.

While an app is on screen it holds a Reverb connection (see `../backend/README.md`). A new errand, offer, step or message makes it re-read straight away. It also re-reads on a timer, every 30 seconds while connected and every 8 (4 in a chat) while not, so the apps still work if Reverb is down. `SampleData` now only feeds the model's unit tests.

## Push notifications (Firebase)

The code is in place but dormant. To switch it on:

1. Create a Firebase project. Add four Android apps to it: `com.komyuter.customer`, `com.komyuter.customer.debug`, `com.komyuter.rider` and `com.komyuter.rider.debug`.
2. Download `google-services.json` and put a copy in `android/app-customer/` and in `android/app-rider/`. The build applies the Google services plugin only where that file exists; without it, it prints a warning and builds as before.
3. For the backend, download a service-account key (Project settings → Service accounts) and set `FIREBASE_CREDENTIALS` in `backend/.env` to its path.

Once that's done, the apps register their push token after sign-in and ask for notification permission on Android 13+ (only then, because without Firebase nothing could arrive). Notifications use two channels, "Errands and offers" and "Messages", which people can turn off separately.

## The API

Debug builds call `http://10.0.2.2:8100/api/v1/`, which is the emulator's name for this computer. Start the API there with `php artisan serve --host=0.0.0.0 --port=8100`. On a phone, build with `-Ppatulod.apiUrl=http://<this computer's LAN address>:8100/api/v1/`. Release builds use production, `https://komyuter.com/api/v1/`, unless `-Ppatulod.apiUrl` says otherwise. Plain HTTP is allowed only in debug builds (`src/debug/res/xml/network_security_config.xml`).

A rider who isn't approved sees their application and its status. The account is re-read whenever the app comes back to the screen, so an approval or a suspension shows without signing in again.

## Mapbox token

The tracking map and the place search need a Mapbox **public** token (`pk.…`). Place search is the dropdown under the post-errand form's place and street fields and in the ride planner (Mapbox Search Box API). Picking a place fills in the street, barangay and area and sets the map pin.

Search Box answers may only be used for the moment, and Komyuter keeps the places people pick (errands, saved places). So `PlaceSearch.retrieve` looks the picked spot up once more with the Geocoding API's permanent mode (`permanent=true`), whose answers may be stored, and the street, barangay and pin come from that: the nearest address or street, usually within a block of the place. A store or landmark keeps its name. Permanent lookups are billed per request and need a card on the Mapbox account; there is one per pick. Never store anything taken straight from a Search Box answer.

Put the token in `android/local.properties`, which git ignores:

```properties
MAPBOX_ACCESS_TOKEN=pk.your-token
```

A Gradle property or environment variable named `MAPBOX_ACCESS_TOKEN` works too. Without one the build still succeeds and prints a warning. The tracking screens then show the drawn route preview instead of a map, and the place fields are plain text with the area chosen by hand. The SDK itself downloads without a token. Restrict or rotate the token in the Mapbox console if it leaks: it ships inside the APK, as public tokens do.

## Build and run

Needs the Android SDK (API 36) and a JDK 17+. Android Studio's bundled JBR works.

```powershell
cd android
.\gradlew.bat :core:model:test :core:maps:testDebugUnitTest :core:motorcycle3d:testDebugUnitTest     # unit tests
.\gradlew.bat :app-customer:assembleDebug :app-rider:assembleDebug
adb install -r app-customer\build\outputs\apk\debug\app-customer-debug.apk
adb install -r app-rider\build\outputs\apk\debug\app-rider-debug.apk
```

Debug builds install as `com.komyuter.customer.debug` and `com.komyuter.rider.debug`, beside any release build.

## Release builds

`.\gradlew.bat :app-customer:assembleRelease :app-rider:assembleRelease` (or `bundleRelease` for Google Play) builds both apps shrunk with R8 and signed with the upload key. `android/keystore.properties`, which git ignores, says where that key is:

```properties
storeFile=C:/Users/ASUS/.android/komyuter-upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

Without the file, release builds come out unsigned. Keep the keystore and its password somewhere safe besides this computer: with Play App Signing, Google holds the key users' phones trust, and this one only uploads (it can be reset through Play support if lost, slowly). The libraries bring their own R8 rules; `core/realtime/consumer-rules.pro` adds the Reverb client's. The APKs are large (about 120 MB) because they carry Mapbox's and Filament's native code for every processor type; an app bundle from `bundleRelease` gives each phone only its own (Filament adds about 7 MB on a 64-bit ARM phone, 3 MB to download).

## Updates

The customer app from komyuter.com updates itself: Home asks the website for `app-version.json`, offers a newer version, downloads it and opens Android's installer (`app-customer/.../update/`). `deploy/publish-apps.sh` writes that file and `deploy/deploy.sh` puts it live. Only builds with `-Ppatulod.website=true` have this. **Never use that flag for a Google Play bundle**, as Play doesn't allow apps to update themselves.

## Feature flags

| Flag | Debug | Release | Override |
|---|---|---|---|
| `RIDES_ENABLED`: passenger motorcycle rides ("Patulod") | on | on (since 0.4.0) | `-Ppatulod.rides=true` or `false` |

The server has its own switch, `PATULOD_RIDES_ENABLED`. With it off, posting a ride is refused whatever the app shows. Transport authorization and passenger insurance: `stack.md` §13.

The toolchain matches the one the Omaykan store apps (`C:\omaykan`) build with on this machine: AGP 8.13.1, Kotlin 2.1.20, Compose BOM 2025.04.01, Gradle 8.14.3. Upgrade them together.
