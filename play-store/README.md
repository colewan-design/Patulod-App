# Putting Komyuter on Google Play

Two apps: **Komyuter** (`com.komyuter.customer`) and **Komyuter Rider** (`com.komyuter.rider`). Everything to upload is in this folder.
Do the steps below once for each app. Google changes its forms now and then, so match by meaning if a label differs.

| File | Where it goes |
|---|---|
| `bundles/komyuter-<app>-<version>.aab` (this PC only, not in the repo) | The release |
| `<app>/listing.md` | Main store listing: name, descriptions, category |
| `<app>/icon-512.png`, `<app>/feature-1024x500.png`, `<app>/screenshots/` | Main store listing: graphics |

## 1. Create the app

App name from `listing.md` · default language English · App, not game · Free.

## 2. Signing: do this before the first upload

Google signs what people install from Play. The APKs on komyuter.com/download are signed with Komyuter's own key
(`~/.android/komyuter-upload.jks`). **If Google makes a new key, anyone who installed from the website has to uninstall before
they can move to the Play version.** To avoid that, choose to use your own app signing key when you set up the first
release (Release > App integrity > Play app signing > "Export and upload a key from Java keystore"). Google gives
you a tool (`pepk.jar`) and an encryption key for it. This choice can't be undone after the app is released.

## 3. App access

Both apps need a sign-in, and the code goes to an email address. Google's reviewers need a way in, or the app is rejected.
Use `play-customer@komyuter.com` for Komyuter and `play-rider@komyuter.com` for Komyuter Rider. The password is the six-digit `PATULOD_REVIEW_CODE` in the server's `.env`. It is a secret: never write it in this public repo.

## 4. App content answers

| Question | Answer |
|---|---|
| Privacy policy | https://komyuter.com/privacy |
| Ads | No ads |
| Target audience | 18 and over. Not made to appeal to children |
| Government app, financial features, health | No to each. Payments happen between people, outside the app |
| Advertising ID | Not used (neither app has the permission) |

**Content rating questionnaire:** category "All other app types". No violence, sexual content, drugs or gambling. Yes, people can
interact and exchange messages and photos. Personal details are shared between a customer and the rider they chose
(number, address). No sharing of a person's live location. No digital purchases. Users can report and block each other.

## 5. Data safety

- Does the app collect or share user data? **Yes, collects.**
- Encrypted in transit? **Yes.**
- Can people ask for deletion? **Yes:** in the app, and at https://komyuter.com/delete-account
- Everything below is linked to the person and used for **app functionality** and **account management**; nothing is for advertising.

| Data type | Customer app | Rider app |
|---|---|---|
| Name, email address, phone number | Collected, required | Collected, required |
| Address | Collected, required to post an errand | Not collected |
| Photos | Collected, optional (profile, errand photos) | Collected, required (license, OR/CR, selfie) |
| Other in-app messages | Collected, optional | Collected, optional |
| Other personal info / user content | Errand descriptions, ratings, reports | Government ID number (license), plate and motorcycle, ratings, reports |
| Device or other IDs | Collected: the notification address (Firebase) | Collected: the same |
| App interactions / diagnostics | Collected by the Mapbox map SDK (usage telemetry), analytics | The same |
| Location, precise or approximate | See below | Not collected |
| Payment info, contacts, calendar, files, audio, health, web history | Not collected | Not collected |

**Location:** neither app has the location permission and neither reads the phone's position. Customers type or pin the pickup and
drop-off, which is covered by "Address".

**Shared with others?** Google leaves out data sent to companies that work for you (Hostinger, Mapbox, Firebase) and
data people knowingly send to each other, so the answer to "shared" is **No**.

Check Mapbox's and Firebase's own data safety pages before submitting: they describe exactly what the libraries send.

## 6. Release

1. Countries: Philippines.
2. Start with **Testing > Internal testing** (up to 100 people by email, no long review). New personal developer accounts must also run
   a **closed test** before they can go public: check the number of testers and days Play Console shows you.
3. Upload the `.aab`, name the release `0.2.0`, notes: "First release for Baguio City and La Trinidad."

Every later upload needs a higher `versionCode` in both `android/app-*/build.gradle.kts`. Build bundles with
`./gradlew :app-customer:bundleRelease :app-rider:bundleRelease`.

## Before you submit

- [ ] Developer account made and verified
- [x] A way in for Google's reviewers
- [ ] The privacy notice names the person or business responsible (it says "Komyuter" for now)
- [ ] Counsel has looked at the Terms and privacy notice

The screenshots show made-up people and errands. The generator is `make_graphics.mjs`.
