# Komyuter: unfinished tasks

Checked 23 December 2026 against the Obsidian task list, the plan, the code on `phase-2-marketplace` and the live server. Updated the same evening after the first round of work; what got done is at the end.

The full list, with finished work and past decisions, is `Patulod/Patulod Task List.md` in the Obsidian vault. This file holds only what is still open.

- **Built:** phases 1 to 3, and the core of phase 4 (reports, blocks, account suspension).
- **Open:** the rest of phase 4 (policy decisions, tests, security review) and nearly all of phase 5 (legal, stores, pilot).
- **Production:** the server runs the current code (deployed 23 December) and has one account, the administrator.

## 1. Broken now

Nothing known.

## 2. Do next

- [ ] Install 0.2.0 on your phone from https://komyuter.com/download, and try the download there
- [ ] Google Play: make the developer account, then follow `play-store/README.md`. Choose Komyuter's own signing key before the first upload, or people who installed from the website will have to reinstall.
- [x] Google Play: reviewers sign in with two test accounts and a fixed code, kept apart from real people. Switch it off by emptying `PATULOD_REVIEW_CODE` on the server; keep it on while the apps are on Google Play, as every update may be reviewed.
- [ ] Tell the early-access list the apps can be downloaded (`artisan patulod:early-access` prints it)
- [ ] Put the registered business or owner's name in the privacy notice once there is one. It says "Komyuter" for now.
- [ ] Give Google Play the account deletion link, `https://komyuter.com/delete-account`, and the privacy link, `https://komyuter.com/privacy`.
- [ ] Server access follow-up: see the Obsidian list. This repo is public, so server details stay out of it.
- [ ] Save these in a password manager:
  - [ ] The upload keystore and `android/keystore.properties`, which exist only on this PC
  - [ ] The server's `shared/.env`, which the backups leave out

## 3. Decisions only you can make

All six were decided, built and deployed on 23 December (`885d33e`).

- [x] Rider eligibility (decided 23 December): 18 or older, motorcycles and scooters only for the pilot, a valid professional driver's licence covering motorcycles (counsel to confirm), current OR/CR, and the owner's signed authorization if the motorcycle isn't theirs.
- [x] Phone numbers (decided 23 December): shown to both sides once a rider is chosen, hidden 24 hours after the errand ends (when messaging closes), and never shown for people who chose "message only".
- [x] Disputes (decided 23 December): the owner handles them during the pilot, with a backup administrator still to be named. Safety and harassment reports the same day, others within 3 days. Outcomes are a warning, cancelling the errand or suspending the account; never refunds or rulings on who owes whom. Suspend at once for threats, violence, theft, harassment, illegal items or a fake identity, and after three confirmed smaller problems in 90 days. Appeals to support within 14 days.
- [x] Items (decided 23 December): up to 15 kg, about 45 x 45 x 45 cm, parcels worth up to PHP 5,000, and a Pabili budget cap of PHP 3,000 (now 20,000). Also not allowed: cash, jewellery, bank cards, original IDs and land titles, alcohol, cigarettes and vapes, live animals, passengers. Riders may look inside and refuse.
- [x] Service areas (decided 23 December): the official boundaries of Baguio City and La Trinidad instead of rectangles, checked on a map before going live. Errands between the two are fine; both ends must be inside. Pins required for pickup and drop-off.
- [x] Suggested fees (decided 23 December): PHP 60 for the first 2 km, PHP 10 for each km after, plus PHP 30 for Pabili and PHP 50 for queueing. Kept on the server and only a suggestion. Compare with agreed fees after about 50 errands.

## 4. Build

### Needed before the pilot

- [ ] Name a backup administrator (they handle appeals and reports about the owner)

### Can wait

- [ ] Changing the email address on an account
- [ ] Admin portal: announcements, and export of aggregate reports
- [ ] Errand categories and their rules managed by admins (today: fixed in code)
- [ ] OpenAPI spec
- [ ] Customer app: restyle My errands, Notifications and Account to match the newer screens
- [ ] Decide whether the website and admin portal drop lime for the new look
- [ ] Decide whether errand codes keep the "PT-" prefix

## 5. Test

- [ ] Release build of each app, end to end against production with a real account. On 23 December the shrunk builds ran end to end against a test server on the emulator; production is what's left.
- [ ] On real phones: place search, setting a pin on the map, sending a rider application with photos, notifications while the phone saves battery, and the 3D motorcycles on a low-end Android phone (start-up, smoothness, memory)
- [x] Device cases on the emulator: notifications denied, app killed in the background, network loss, battery restrictions
- [x] Android tests: API client, both apps' view models, the rider application, the post form and the notifications screen. Run them with `gradlew testDebugUnitTest`.
- [x] Security review of the API, admin portal, website and apps. Every API route is now tested to be closed unless it is listed as public.
- [ ] Load test on the VPS, at a quiet time because other sites run there. It can wait until after the pilot: with a year of data (120,000 errands) in a test database, the apps' calls take 2 to 42 ms.

## 6. Server and operations

- [ ] Error tracking, uptime checks and alerts. An uptime check would have caught the DNS problem.
- [ ] Encrypted off-site backups in cloud storage
- [ ] GitHub Actions for tests and builds (no workflows exist)
- [ ] Private S3-compatible storage for rider documents
- [ ] Restrict the Mapbox token, and set quotas and a billing alert
- [ ] Move queues and cache to Redis (production still uses the database for both)
- [ ] Replace the deprecated PHP package source, which makes `apt-get update` fail
- [ ] Reboot the server for its pending update at a quiet time. This restarts every site on it.
- [ ] Staging environment, and PostgreSQL in development
- [ ] Delete or rehome the old KOMYUTER commuter guide in `/var/www/komyuter`

## 7. Legal

- [ ] Have counsel check the Terms, the privacy notice, the retention periods and the licence rule for riders
- [ ] Review by Philippine counsel: data privacy, marketplace, courier, rider verification, business registration
- [ ] Passenger rides: confirm transport authorization and insurance before switching them on. They are off in production.

## 8. Launch

- [ ] Publish both apps on Google Play (files and texts are ready in `play-store/`)
- [ ] Onboard a small group of verified riders in Baguio and La Trinidad
- [ ] Invite pilot customers
- [ ] Track the plan's metrics (section 13 of the plan)
- [ ] Fix what the pilot turns up, then open to the public

## 9. 3D motorcycles (after the Aerox is approved)

- [ ] Finish the Aerox 155 V2 bodywork detail, then approve it as the quality reference
- [x] Click125 (2026 body): in the apps since 23 December, for riders who type "Click 125" or "Vario 125". A Click 150 or 160 still gets the drawing.
- [ ] Decide whether the 2022-2025 Click125 needs its own body. Those riders see the 2026 one for now.
- [x] ADV160 (2026 refresh): added to the apps 24 December, for riders who type "ADV 160". The 2022-2025 one has nearly the same shape, so its riders see it too.
- [x] NMAX 155 V3: added to the apps 24 December, only for riders who give a model year of 2025 or later. Older ones, and riders who gave no year, keep the drawing.
- [ ] Other scooters: Click 160, PCX 160, BeAT, Mio Gear. Underbones and standard motorcycles come after those.
- [ ] Upgrade Filament past 1.75 once the project moves to Kotlin 2.4

## Local clean-up

- [ ] Cancel or delete errand PT-1004 in the development database. It holds map pins that Mapbox's terms don't allow storing.
- [ ] Copy the mail settings into `backend/.env`, only if you need real emails in development

## Not planned before the pilot

Live GPS tracking, automatic dispatch, surge pricing, smart ETAs, favourite riders, scheduled, recurring or multi-stop errands, advanced analytics, more cities, in-app payments, iOS.

## Done on 24 December 2026

- [x] Deployed the security review's server fixes (`c9447b3`) and the web server settings, with a fresh backup first, and pushed the code
- [x] Riders' licenses: a reminder two weeks before one expires, no new errands once it has, and a renewed one is sent in the app and checked in the admin portal. An errand under way can be finished.
- [x] Riders give their motorcycle's model year, when applying and in Service settings.
- [x] Download page, https://komyuter.com/download, with both apps (31 MB each). New versions: `deploy/publish-apps.sh`.
- [x] Google Play files: bundles, listings, icons, screenshots and form answers, in `play-store/`
- [x] `komyuter-motorcycle-assets/` stays out of the repo: it is public, and most of the reference photos are copyrighted. The folder exists only on this PC, so keep a copy somewhere.

## Done on 23 December 2026

- [x] Backup copies to this PC work again: 18 missing nights copied and checked, and a failure now shows a Windows notification
- [x] Committed the push setup, logo and 3D motorcycle work, separately
- [x] Account deletion in the API and both apps
- [x] Road distance sent with each errand and shown to riders
- [x] Support address in both apps and the API's messages: support@omaykan.com for now (set in `Support.kt` and `PATULOD_SUPPORT_EMAIL`)
- [x] Pushed `phase-2-marketplace` to GitHub
- [x] komyuter.com opens the right site again. Hostinger's CDN, switched on 21 December for the old hosting entry, had replaced the DNS record. The CDN is off and the record restored; leave it off.
- [x] Created the production admin account
- [x] Chose how long to keep data (`config/patulod.php`, "retention") and built the daily clean-up, the privacy notice and a working early-access form (`artisan patulod:early-access` prints the list)
- [x] Deployed `f1c5ddb`, with a fresh backup first
- [x] Built and deployed the web page for account deletion
- [x] Deployed the six decisions, the official boundaries and the Terms page (`885d33e`), with a fresh backup first
- [x] Fixed what the tests found: an errand could vanish from the rider's screen when the server had a hiccup, a Wi-Fi sign-in page could crash the apps, and the apps kept asking for notifications after a no
- [x] `website/node_modules` and `website/dist` are out of git
- [x] Removed the finished screens from the placeholder list in `design.md`
