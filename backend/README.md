# Komyuter API

**The name.** The app is called Komyuter (it was Patulod until December 2026). Code and servers keep the working name: package and module names, `config/patulod.php` and `PATULOD_*` settings, `patulod:*` commands, the `patulod` database, `/var/www/patulod` and the `patulod-*` services, and the API value `cancelled_by: patulod`. "Patulod" is still the name of the passenger-ride service inside the app.

Laravel 13 + Sanctum. Phase 1 (plan §12) covers sign-in, roles, rider applications and their review, service areas, and the administrators' audit trail.

Exit criteria, each pinned by a feature test:

| Criterion | Tests |
|---|---|
| Customers can register | `tests/Feature/SignInTest.php` |
| Riders can apply and be approved | `tests/Feature/RiderApplicationTest.php`, `AdminTest::test_an_administrator_approves_…` |
| Unauthorized users can't reach rider or admin functions | `RiderApplicationTest::test_rider_functions_refuse_…`, `AdminTest` (tokens, customers, wrong codes) |

## Run it

Needs PHP 8.3+ with `pdo_sqlite`, `gd` and `openssl`, plus Composer.

```powershell
cd backend
composer install
copy .env.example .env
php artisan key:generate
php artisan migrate --seed                     # SQLite at database/database.sqlite; seeds the two service areas
php artisan patulod:admin you@example.com      # prompts for a password (12+ characters)
php artisan serve --host=0.0.0.0 --port=8100   # the apps and the admin portal expect :8100
php artisan reverb:start --host=0.0.0.0        # live updates for the apps, on :8080 (reverb:install once first)
php artisan queue:work                         # sends the live updates, and pushes once Firebase is set up
php artisan test
```

### Production (komyuter.com)

Komyuter runs on the shared VPS behind komyuter.com, on one host split by path: the website at `/`, the admin portal at `/admin/`, the API at `/api/`, and Reverb WebSockets at `/app/`. It uses PHP 8.4 (its own FPM pool), PostgreSQL 16, Redis for the queue and cache (databases 3 and 4 of the server's shared Redis, keys prefixed `patulod_`), and systemd units `patulod-queue` and `patulod-reverb`, with the scheduler in `/etc/cron.d/patulod`. Development keeps the database queue. Everything is in `../deploy/`:

- `deploy/setup-server.sh`: one-time server setup. It writes `/var/www/patulod/shared/.env` with fresh secrets from `deploy/env.production`; that server file is the real configuration from then on.
- `deploy/deploy.sh`: run from Git Bash to ship the committed HEAD as a new release under `/var/www/patulod/releases/`, then switch `current` to it. Keeps the last five releases.
- Backups: `patulod-backup` runs nightly at 03:15 PHT and writes the database (`pg_dump` custom format), `storage/app` (rider documents and photos) and their checksums to `/var/backups/patulod`, root-only, keeping 14 nights. `patulod-restore-check` restores the newest into a scratch database every Sunday and compares it with the live one; run it by hand with a stamp to check any night. Both log to `/var/log/patulod-backup.log`. The shared `.env` isn't in the backups, so keep your own copy of it somewhere safe.
- `deploy/pull-backups.sh`: copies the backups off the server to `~/Backups/patulod` on the dev machine, checking each against its checksums and keeping 30 nights. The Windows task "Patulod backup copy" runs it daily at 10:00 (or at the next logon after a missed run) and logs to `pull.log` there.

To restore a night onto the server: `runuser -u postgres -- pg_restore --clean --if-exists --no-owner --role=patulod -d patulod < patulod-db-<stamp>.dump` with the queue and Reverb stopped, then `tar --zstd -xf patulod-files-<stamp>.tar.zst -C /var/www/patulod/shared/storage` and `chown -R www-data:www-data` that folder.

Since 13 Dec 2026 production emails sign-in codes from support@omaykan.com, through Hostinger's SMTP (`smtp.hostinger.com`, smtps on 465). The mailbox password is only in the server's shared `.env`, in single quotes because it starts with `#`. After changing any `MAIL_*` value there, run `artisan config:cache`, reload `php8.4-fpm` and restart `patulod-queue`.

The test suite also passes against PostgreSQL. Run it with `DB_CONNECTION=pgsql` and the `DB_*` settings of an empty database.

### Email

Sign-in codes are emailed. With `MAIL_MAILER=log` (the default) they land in `storage/logs/laravel.log`, which is enough for development. To send real mail from a development machine, copy production's `MAIL_*` settings (see `deploy/env.production`), or use Gmail as the comment above `MAIL_MAILER` in `.env.example` describes.

### Database

Development uses SQLite. The migrations are portable, so moving to PostgreSQL (stack.md §2) means changing the `DB_*` values in `.env` and running `php artisan migrate --seed`. PostGIS isn't needed until dispatch in Phase 2.

## How sign-in works

**Customers and riders (mobile apps):**

1. `POST /api/v1/auth/email-code {email}` emails a 6-digit code. It answers the same whether or not the address has an account.
2. `POST /api/v1/auth/verify {email, code, device_name}` returns a Sanctum token. The first time, it also creates the account with the `customer` role.
3. `PATCH /api/v1/me {name, mobile, consent}` completes the profile. A Philippine mobile number is required, and consent is recorded once.

A code is good for 10 minutes, five tries and a single use. Asking for a new code retires the old one, and a new code can be requested once a minute. Only a keyed hash of each code is stored. Tokens expire after 60 days (`SANCTUM_EXPIRATION_MINUTES`).

**Administrators (admin portal):** sign-in needs a password, then a code emailed to them. It ends in a session cookie. Admin routes accept only that session, so a token from the apps can't reach them, even for an account that is an administrator.

## Roles and rider applications

Every account is a `customer`. Sending a rider application (`POST /api/v1/rider/application`, multipart) requires:

- a motorcycle plate number
- a license number and expiry date
- three photos: `license_photo`, `orcr_photo` and `selfie` (JPEG, PNG or WebP, up to 8 MB each)

The application waits as `pending`. An administrator then decides, and the `rider` role follows the status in the same transaction:

| From | Decision | To | Rider role |
|---|---|---|---|
| (none) or `rejected` | the rider applies | `pending` | — |
| `pending` | approve | `approved` | granted |
| `pending` | reject, with a reason shown to the rider | `rejected` | — |
| `approved` | suspend, with a reason | `suspended` | revoked |
| `suspended` | reinstate | `approved` | granted |

Other rules:

- An administrator can't decide on their own application.
- Resubmitting deletes the rejected application's photos.
- Rider-only routes (`role:rider`, e.g. `PUT /api/v1/rider/availability`) answer 403 to everyone else.

## Errands and offers (Phase 2)

A customer posts an errand, approved riders quote their own fee, and the customer accepts exactly one offer. Each stop names a service area; a map pin is optional, and when there is one it must lie inside that area. Money is integer centavos.

| From | Who | To |
|---|---|---|
| (new) | customer posts, with an `Idempotency-Key` header | `open` |
| `open` | customer accepts an offer, at the fee they saw | `assigned` |
| `open` | nobody chosen in time (`patulod:expire-errands`, every minute) | `expired` |
| `assigned` → `on_the_way` → `picked_up_or_purchased` → `delivering_or_in_progress` | the rider, one step at a time | the next step |
| `delivering_or_in_progress` | the rider, or the customer confirming | `completed` |
| `open`, `assigned`, `on_the_way` | customer or rider, with a reason | `cancelled` |

Every change is one conditional update (it only applies if the errand is still where the caller saw it), so two requests can't both win, and each change is written to `errand_status_events`. The rules a product decision may change live in `config/patulod.php`: how long an errand stays open (3 hours, or sooner if the customer needs it sooner), errands per customer at once (3), pending offers per rider (5), and errands a rider carries at once (1). Choosing a rider closes their other pending offers when they reach that limit.

Riders browsing see what to do, the fees and the areas. The pickup street shows only for stores and restaurants. The customer's name, number, drop-off street, landmark and pins arrive with the assignment, and only for that rider. `PATULOD_RIDES_ENABLED` turns passenger rides on (off by default).

An errand may carry `distance_meters`, the road distance the customer's phone got from Mapbox. It is shown to both sides, rounded to 100 m, and sets no fee.

## Live updates and push notifications (Phase 3)

**Reverb.** While an app is open it holds a WebSocket to Laravel Reverb and listens on two private channels: `users.{id}` for its own errands, offers and messages, and `riders` (approved riders only) for changes to the feed. Each event (`errand.changed`, `offer.changed`, `message.sent`) carries only ids and a status. The app re-reads the details from the API, so the usual privacy rules apply to everything shown. Apps join channels with their Sanctum token at `POST /api/v1/broadcasting/auth`, and learn where Reverb is from `GET /api/v1/realtime` (204 when broadcasting is off). Events are sent from the queue, so run `queue:work`. `REVERB_CLIENT_HOST` sets the address the apps use; left empty, they use the API's own host.

**Push (Firebase Cloud Messaging).** Phones register at `PUT /api/v1/devices/push-token`. Each registration belongs to the sign-in that made it, so signing out stops pushes to that phone. The same three events become pushes for whoever didn't cause them: a new offer, the customer's choice (and "another rider was chosen" for the others), each rider step, done, cancelled, expired, and new messages. Pushes are queued notifications sent over FCM HTTP v1. Nothing is sent or queued until `FIREBASE_CREDENTIALS` points at a Firebase service-account JSON (Firebase console → Project settings → Service accounts).

## Reviews and messages (Phase 3, first part)

Once an errand is done, the customer and the rider rate each other once (1–5 stars, optional comment). Customers' ratings of a rider become the average and count shown on that rider's offers. A rider's own ratings of customers are kept but not shown anywhere yet.

The customer and the assigned rider message each other about the errand. Nobody else can read or write. Sending stays open while the errand runs and for 24 hours after it ends (`patulod.messages.open_hours_after`); after that the conversation is read-only. Each errand keeps how far each side has read (`PUT /api/v1/errands/{id}/messages/read {message_id}`; the marker only moves forward), and shows each side `unread_messages`: the other side's messages after it.

A customer can open the profile of a rider who offered on, or is carrying, one of their errands (`GET /api/v1/riders/{id}`): first name, verified, vehicle type (no plate), errands done, rating average and breakdown, and the latest 20 customer reviews without the reviewers' names. Anyone else gets a 404. Riders list the errands they carried at `GET /api/v1/rider/errands`, the way back to a finished errand's conversation.

## Notifications, profiles and saved places (Phase 3)

**In-app history.** Every errand notice (a new offer, the customer's choice, "another rider was chosen", each step, done, cancelled, expired, a proof photo, and "your offer closed" when an open errand is cancelled or expires) is stored in Laravel's `notifications` table, whether or not Firebase is set up, and pushed as well once it is. Messages are pushed only; each conversation has its own unread count. One account can be a customer and a rider, so each entry says which app it belongs to: `GET /api/v1/notifications?app=customer|rider` (latest 50 and the unread count), `GET /api/v1/notifications/unread?app=…`, `POST /api/v1/notifications/read {app}`. Entries are pruned after 60 days (`patulod.notifications.keep_days`).

**Deleting an account.** `DELETE /api/v1/me` deletes the signed-in account, customer and rider together (`App\Services\AccountDeletion`). It answers 409 while an errand is under way, for administrators and for suspended riders. The `users` row stays, emptied, because other people's errands point at it: `deleted_at` is set, the email becomes `deleted-{id}@deleted.invalid`, and others see "Deleted account". The number, photo, saved places, notices, tokens, rider application and documents go, and so do the details of the errands they posted and the messages they sent. Errands that were reported keep their details.

**Profile.** `PATCH /api/v1/me` also takes `contact_preference` (`call_or_message` or `message_only`); the other side of an errand sees `prefers_messages`. Consent is asked only the first time. `POST /api/v1/me/avatar` (multipart `photo`) and `DELETE /api/v1/me/avatar` set the profile photo. It is served at the `avatar_url` the API gives (`users/{id}/avatar?v=…`), only to the person and to whoever shares an errand with them.

**Changing the email address.** `POST /api/v1/me/email-code {email}` sends a code to the new address, and `PUT /api/v1/me/email {email, code}` moves the account there (`App\Services\EmailChange`). The old address isn't asked, since losing it is a reason to change; it gets a notice with the account number, which the admin portal's account search accepts. An address that already has an account is refused only once the code proves the person reads it. Signed-in phones stay signed in. Administrators and the store reviewers' accounts get a 409. Someone who is signed out and has lost the mailbox still needs support.

**Saved places.** `GET`, `POST /api/v1/me/places` and `DELETE /api/v1/me/places/{id}`: up to 10 per customer (`patulod.saved_places.max_per_user`), with the same fields and pin check as an errand's stop.

**A rider's own record.** `GET /api/v1/riders/{id}` also answers a rider about themselves, adding `earnings`: errands done and agreed fees over 7 and 30 days and in total. Komyuter never handles the money; it only adds up the agreements.

## Photos (Phase 3)

`POST /api/v1/errands/{id}/photos` (multipart: `kind`, `photo`; JPEG, PNG or WebP up to 8 MB) answers with the errand. Rides take no photos.

| Kind | Who adds it | When | Who sees it |
|---|---|---|---|
| `reference` | the customer | while it's open (and removes it, `DELETE …/photos/{photo}`) | anyone who may see the errand, so riders browsing the feed |
| `pickup` | the assigned rider | from `on_the_way` until it's done | the customer and the rider |
| `completion` | the assigned rider | on the last leg, or within an hour of finishing | the customer and the rider |

At most three of each kind (`config/patulod.php` → `photos`). Files sit on the private disk and come only through `GET /api/v1/errands/{id}/photos/{photo}` with the person's token. Proof photos can't be removed. A new proof photo pushes the customer. Administrators open photos through ten-minute signed links, and each view is written to the audit log.

## Moderation (Phase 3)

Administrators browse errands (`GET /api/v1/admin/errands`, filtered by `status` (or `active`, `in_progress`), `category`, `area`, and `search` over code, text, and the customer's or rider's name or email), read one with its timeline, offers, ratings and photos, and can call off any unfinished errand with a reason (`POST …/errands/{id}/cancel`). That writes `cancelled_by: patulod`, closes waiting offers, pushes both sides the reason, and goes in the audit log. Conversations stay private unless someone reports the errand (see Phase 4 below).

**Repeated cancellations** (plan §15.5, defaults in `config/patulod.php` → `cancellations`): an account that cancels 3 or more errands within 30 days lands on `GET /api/v1/admin/cancellation-reviews`, and the dashboard counts it. A rider counts the errands they were carrying and cancelled; a customer counts the ones they cancelled after choosing a rider. Cancelling an open errand nobody was chosen for doesn't count. Nothing happens to the account by itself: an administrator reads the reasons and decides, for example suspending a rider.

## Reports, blocks and suspensions (Phase 4)

**Reports.** Either side of an errand reports the other: `POST /api/v1/errands/{id}/report` with a `reason`, optional `details` (required for `other`), `block` (true to block them as well) and, for a customer still comparing offers, the `offer_id` of the rider they mean. A rider browsing an open errand can report it too (a prohibited or fake errand). The reasons are `unsafe`, `harassment`, `no_show`, `payment`, `fake`, `other`, plus `items` (customers only) and `prohibited` (riders only). One open report per person, errand and reported person at a time. Filing changes nothing by itself: the errand goes on, and the reported person isn't told.

Administrators read reports oldest first (`GET /api/v1/admin/reports?status=open`), see the reported person's earlier reports, and may read the errand's conversation (`GET …/reports/{id}/messages`), which is otherwise private: each read goes in the audit log. They act from the errand's or the person's page, then close the report as `resolved` (something was done) or `dismissed`, with a note only administrators see (`POST …/reports/{id}/close`). The reporter then gets an in-app notice that it was looked into. An administrator can't close a report about themselves.

**Blocks.** `POST /api/v1/errands/{id}/block` (same `offer_id` rule) blocks the other side. A block either way keeps the two apart: the rider stops seeing that customer's errands in the feed and can't open or offer on them, and offers waiting between them close. An errand they already share runs to its end, messages included; once it ends, its conversation closes at once instead of staying open a day. `GET /api/v1/me/blocks` lists who someone blocked (a customer blocked from the feed shows by errand code only, since the rider never saw their name) and `DELETE /api/v1/me/blocks/{user}` unblocks. The blocked person isn't told.

**Suspending an account.** `POST /api/v1/admin/users/{id}/suspend {reason}` keeps a whole account out, customer and rider alike (suspending a rider application only takes away riding). It signs the person out on every phone, closes their waiting offers, switches them unavailable and calls off their unfinished errands; the other side is told only that "an account on this errand was suspended". Signing in then answers 403 with the reason. `…/reinstate` lets them back. Administrators can't be suspended this way. The Accounts pages list and search everyone (name, email, or the number as people type it) and show each person's errands and reports.

**Anti-spam on messages.** 20 a minute and 200 an hour per person, and the same words at most 3 times in 10 minutes (`config/patulod.php` → `messages`). Reports and blocks share a limit of 20 an hour.

## Security baseline (stack.md §9)

- **Verification photos:** stored on the private disk (`storage/app/private`) and never served publicly. Admins open them through ten-minute signed links (`signed:relative`), and every view is written to `admin_audit_logs`.
- **Audit log:** every decision and service-area change is recorded with the administrator, reason and IP. Rows are only ever added.
- **Rate limits:** sending codes (5 a minute per IP, 10 an hour per address), checking codes, admin sign-in, uploads, and the API overall.
- **Data minimisation:** spent codes and expired tokens are pruned daily by `routes/console.php`. Run the scheduler (`php artisan schedule:work`) wherever the API runs.

## Endpoints

| Method | Path | Who |
|---|---|---|
| POST | `/api/v1/auth/email-code`, `/api/v1/auth/verify` | anyone |
| GET | `/api/v1/service-areas` | anyone (enabled areas) |
| POST | `/api/v1/auth/logout` | token |
| GET, PATCH, DELETE | `/api/v1/me` | token |
| GET, POST | `/api/v1/rider/application` | token (GET is 204 if never applied) |
| PUT | `/api/v1/rider/availability` | token + `rider` |
| POST | `/api/v1/admin/login`, `/api/v1/admin/login/verify` | password, then code |
| GET | `/api/v1/admin/me`, `/dashboard`, `/audit-logs` | admin session |
| GET | `/api/v1/admin/rider-applications[/{id}]` | admin session |
| POST | `/api/v1/admin/rider-applications/{id}/approve`, `/reject`, `/suspend`, `/reinstate` | admin session |
| GET | `/api/v1/admin/rider-documents/{id}` | admin session + signature |
| GET, PATCH | `/api/v1/admin/service-areas[/{id}]` | admin session |
| GET, POST | `/api/v1/errands` | token (the customer's own; POST needs `Idempotency-Key`) |
| GET | `/api/v1/errands/{id}` | token: the customer, the assigned rider, or a rider while it's open |
| POST | `/api/v1/errands/{id}/confirm` | token: the customer |
| POST | `/api/v1/errands/{id}/cancel` | token: the customer or the assigned rider, with `reason` |
| GET | `/api/v1/errands/{id}/offers` | token: the customer |
| POST | `/api/v1/errands/{id}/offers/{offer}/accept` | token: the customer, with the `fee` they saw |
| POST | `/api/v1/errands/{id}/review` | token: either side, once, after completion (`rating` 1–5, `comment`) |
| GET, POST | `/api/v1/errands/{id}/messages` | token: the customer and the assigned rider (`?after=` the last id) |
| PUT | `/api/v1/errands/{id}/messages/read` | token: the customer and the assigned rider (`message_id`) |
| POST | `/api/v1/errands/{id}/photos` | token: the customer (`reference`) or the assigned rider (`pickup`, `completion`) |
| GET, DELETE | `/api/v1/errands/{id}/photos/{photo}` | token: see Photos (DELETE: the customer's own reference, while open) |
| GET | `/api/v1/riders/{id}` | token: the rider, or someone who shares an errand with them |
| GET | `/api/v1/notifications`, `/api/v1/notifications/unread` | token, with `app` |
| POST | `/api/v1/notifications/read` | token, with `app` |
| POST | `/api/v1/me/email-code` | token: a code to the address in `email` |
| PUT | `/api/v1/me/email` | token, with `email` and its `code` |
| POST, DELETE | `/api/v1/me/avatar` | token |
| GET | `/api/v1/users/{id}/avatar` | token: the person, or someone who shares an errand with them |
| GET, POST, DELETE | `/api/v1/me/places[/{id}]` | token: their own |
| GET | `/api/v1/rider/errands` | token + `rider` |
| GET | `/api/v1/admin/errands[/{id}]`, `/api/v1/admin/cancellation-reviews` | admin session |
| POST | `/api/v1/admin/errands/{id}/cancel` | admin session, with `reason` |
| GET | `/api/v1/admin/errand-photos/{id}` | admin session + signature |
| GET | `/api/v1/rider/feed`, `/api/v1/rider/offers`, `/api/v1/rider/active` | token + `rider` |
| POST | `/api/v1/errands/{id}/report`, `/api/v1/errands/{id}/block` | token: the customer, their rider, or a rider browsing it while open |
| GET, DELETE | `/api/v1/me/blocks[/{user}]` | token: their own |
| GET | `/api/v1/admin/reports[/{id}]`, `/api/v1/admin/reports/{id}/messages` | admin session (reading messages is audited) |
| POST | `/api/v1/admin/reports/{id}/close` | admin session, with `outcome` and `note` |
| GET | `/api/v1/admin/users[/{id}]` | admin session |
| POST | `/api/v1/admin/users/{id}/suspend`, `/reinstate` | admin session (suspend needs `reason`) |
| PUT, DELETE | `/api/v1/rider/errands/{id}/offer` | token + `rider` |
| POST | `/api/v1/rider/errands/{id}/status` | token + `rider`, the assigned one |
