# Patulod API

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
php artisan test
```

### Email

Sign-in codes are emailed. With `MAIL_MAILER=log` (the default) they land in `storage/logs/laravel.log`, which is enough for development. To send real mail through Gmail, see the comment above `MAIL_MAILER` in `.env.example`: it needs an App Password, not the account password.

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
| GET, PATCH | `/api/v1/me` | token |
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
| GET | `/api/v1/rider/feed`, `/api/v1/rider/offers`, `/api/v1/rider/active` | token + `rider` |
| PUT, DELETE | `/api/v1/rider/errands/{id}/offer` | token + `rider` |
| POST | `/api/v1/rider/errands/{id}/status` | token + `rider`, the assigned one |
