# Komyuter: unfinished tasks

Checked 23 December 2026 against the Obsidian task list, the plan, the code on `phase-2-marketplace` and the live server. Updated the same evening after the first round of work; what got done is at the end.

The full list, with finished work and past decisions, is `Patulod/Patulod Task List.md` in the Obsidian vault. This file holds only what is still open.

- **Built:** phases 1 to 3, and the core of phase 4 (reports, blocks, account suspension).
- **Open:** the rest of phase 4 (policy decisions, tests, security review) and nearly all of phase 5 (legal, stores, pilot).
- **Production:** the server runs `ef73e53`, which is behind the current code, and has no user accounts yet.

## 1. Broken now

- [ ] **komyuter.com opens the wrong site.** Its DNS points to Hostinger's web hosting, which serves "Salidumay — Anime Discovery Platform", instead of the VPS.
  - `/api/v1/service-areas` returns 404 there, so release builds of both apps can't reach the API. The admin portal and live updates use the same domain.
  - The VPS itself is fine: asked directly, the website and API both return 200.
  - Fix: in Hostinger's DNS settings, point the A record for `komyuter.com` back to the VPS, and remove the AAAA records that lead to Hostinger. Check `www` too; it also leads to Hostinger.
  - Do this before 5 February 2027, when the VPS certificate expires. Renewal will probably fail while the domain points elsewhere.

## 2. Do next

- [ ] Decide whether `komyuter-motorcycle-assets/` (32 MB) goes into the repo. Most of its reference photos are copyrighted.
- [ ] Deploy, once the DNS is fixed (`deploy.sh` checks the site through its domain). It adds two database columns.
- [ ] Create the production admin account with `artisan patulod:admin`. There are no accounts at all, so nobody can approve riders.
- [ ] Server access follow-up: see the Obsidian list. This repo is public, so server details stay out of it.
- [ ] Save these in a password manager:
  - [ ] The upload keystore and `android/keystore.properties`, which exist only on this PC
  - [ ] The server's `shared/.env`, which the backups leave out

## 3. Decisions only you can make

These hold up the legal pages, the data clean-up and rider onboarding.

- [ ] Rider eligibility: minimum age, and whether other vehicles are ever allowed
- [ ] How long to keep rider documents, addresses, messages and photos
- [ ] When phone numbers are revealed (today: once a rider is assigned)
- [ ] Who handles disputes, and what they can do
- [ ] Parcel size and weight limits, and allowed and restricted items
- [ ] Exact service boundaries (today: rough rectangles), and how requests that cross them work
- [ ] Komyuter's own suggested-fare rates (today: the 2019 Metro Manila pilot rates, in `FareGuide.kt`)

## 4. Build

### Needed before the pilot

- [ ] A web page for requesting account deletion. Google Play asks for a link as well as the in-app option, which is now built.
- [ ] Terms and Privacy pages. The footer links go nowhere (`#top`).
- [ ] Early-access form. It shows a success message but saves and sends nothing.
- [ ] Automatic deletion of old data (after the retention decision in section 3)

### Can wait

- [ ] Changing the email address on an account
- [ ] Admin portal: announcements, and export of aggregate reports
- [ ] Errand categories and their rules managed by admins (today: fixed in code)
- [ ] Move the fare rates to the server, so they can change without an app update
- [ ] OpenAPI spec
- [ ] Customer app: restyle My errands, Notifications and Account to match the newer screens
- [ ] Decide whether the website and admin portal drop lime for the new look
- [ ] Decide whether errand codes keep the "PT-" prefix

## 5. Test

- [ ] Release build of each app, end to end against production with a real account (after the DNS fix). Rebuild first: the rider APK dates from 13 December, before the 3D work.
- [ ] On real phones: place search, and the 3D motorcycles on a low-end Android phone (start-up, smoothness, memory)
- [ ] Device cases: notifications denied, app killed in the background, network loss, battery restrictions
- [ ] Android tests: view models and coroutines, API client (MockWebServer), Compose screens. Only the core model, map and place-search logic has unit tests today.
- [ ] Security review
- [ ] Load test on the VPS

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

- [ ] Terms of service, covering direct payment and that Komyuter can't guarantee refunds
- [ ] Privacy policy and retention schedule
- [ ] Policy on prohibited and restricted errands
- [ ] Review by Philippine counsel: data privacy, marketplace, courier, rider verification, business registration
- [ ] Passenger rides: confirm transport authorization and insurance before switching them on. They are off in production.

## 8. Launch

- [ ] Google Play developer account and store listings for both apps
- [ ] Onboard a small group of verified riders in Baguio and La Trinidad
- [ ] Invite pilot customers
- [ ] Track the plan's metrics (section 13 of the plan)
- [ ] Fix what the pilot turns up, then open to the public

## 9. 3D motorcycles (after the Aerox is approved)

- [ ] Finish the Aerox 155 V2 bodywork detail, then approve it as the quality reference
- [ ] Other scooters: Click 125/160, NMAX 155, ADV 160, PCX 160, BeAT, Mio Gear. Underbones and standard motorcycles come after those.
- [ ] Upgrade Filament past 1.75 once the project moves to Kotlin 2.4

## Local clean-up

- [ ] Cancel or delete errand PT-1004 in the development database. It holds map pins that Mapbox's terms don't allow storing.
- [ ] Copy the mail settings into `backend/.env`, only if you need real emails in development

## Not planned before the pilot

Live GPS tracking, automatic dispatch, surge pricing, smart ETAs, favourite riders, scheduled, recurring or multi-stop errands, advanced analytics, more cities, in-app payments, iOS.

## Done on 23 December 2026

- [x] Backup copies to this PC work again: 18 missing nights copied and checked, and a failure now shows a Windows notification
- [x] Committed the push setup, logo and 3D motorcycle work, separately
- [x] Account deletion in the API and both apps
- [x] Road distance sent with each errand and shown to riders
- [x] Support address in both apps and the API's messages: support@omaykan.com for now (set in `Support.kt` and `PATULOD_SUPPORT_EMAIL`)
- [x] Pushed `phase-2-marketplace` to GitHub
- [x] `website/node_modules` and `website/dist` are out of git
- [x] Removed the finished screens from the placeholder list in `design.md`
