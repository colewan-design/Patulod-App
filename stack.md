# Komyuter — Technical Stack & Architecture

## 1. Product scope

Komyuter is a local ride-booking and errand platform initially intended for Baguio City and La Trinidad. Customers and riders transact directly; Komyuter does not collect commissions or booking fees. Passenger transport must be enabled only after applicable transport authorization and insurance requirements are verified.

## 2. Recommended technology stack

| Layer | Technology | Purpose |
|---|---|---|
| Customer mobile app | Native Kotlin + Jetpack Compose | Android-first customer application |
| Rider mobile app | Native Kotlin + Jetpack Compose | Separate Android app for accepting jobs, navigation and background location |
| Mobile state management | AndroidX ViewModel + StateFlow + Kotlin Coroutines | Authentication, bookings, location and app state |
| Admin web portal | Vue 3 Options API + Vuetify 3 + Vite | Rider verification, reports, incident management |
| Web state management | Pinia | Shared stores, API actions, dialogs and loading states |
| Backend | Laravel 11 initially; upgrade to a supported Laravel release before production | REST API, authorization and booking lifecycle |
| Authentication | Laravel Sanctum | Revocable mobile API tokens and first-party web session authentication |
| Primary database | PostgreSQL + PostGIS | Transactions, geographic queries and nearby rider discovery |
| Cache and queues | Redis | Temporary rider presence, locks, rate limiting and background jobs |
| Queue monitoring | Laravel Horizon | Failed jobs, throughput and worker monitoring |
| Real-time events | Laravel Reverb + Laravel Broadcasting | Private booking channels and live status updates |
| Maps | Mapbox Maps SDK for Android + its Compose extension | Pickup/drop-off selection and map display |
| Geocoding and routing | Mapbox Search Box / Geocoding API, Directions API | Address search (Search Box, for the moment only), the stored street and pin of each pick (Geocoding, permanent mode), distance and estimated travel time |
| Push notifications | Firebase Cloud Messaging (FCM) | Booking offers and status updates |
| File storage | S3-compatible private object storage | Rider documents, profile images and errand proof |
| Hosting | Ubuntu LTS VPS, Nginx, PHP-FPM | Initial API and admin deployment |
| TLS | Let's Encrypt | HTTPS and secure WebSocket connections |
| CI/CD | GitHub Actions | Tests, builds and controlled deployment |
| Monitoring | Sentry + uptime monitoring + structured logs | Application errors and service health |

**Framework note:** Laravel 11 is retained as the familiar starting point, not a recommendation to deploy an unsupported release. Select a currently security-supported release before implementation or upgrade before public launch. Pin compatible package versions in lockfiles.

## 3. Architecture

```mermaid
flowchart TD
    C[Customer Kotlin app] --> API[Laravel REST API]
    R[Rider Kotlin app] --> API
    A[Vue admin portal] --> API
    API --> DB[(PostgreSQL + PostGIS)]
    API --> REDIS[(Redis)]
    API --> OBJ[Private object storage]
    API --> MAP[Mapbox APIs]
    REDIS --> Q[Laravel Horizon workers]
    Q --> PUSH[Firebase Cloud Messaging]
    API --> WS[Laravel Reverb]
    WS --> C
    WS --> R
    PUSH --> C
    PUSH --> R
```

Use a modular monolith rather than microservices for the MVP. Keep PostgreSQL as the source of truth; Redis and WebSockets must not be the sole record of bookings. Clients reconnect and fetch the authoritative booking state after connection loss.

## 4. Backend modules

- Authentication and account management
- Customer and rider profiles
- Rider onboarding, document verification and vehicle information
- Ride booking and errand booking
- Dispatch and rider availability
- Location tracking and route estimation
- Fare or service-price proposal and agreement
- Notifications and booking communication
- Ratings, disputes, cancellations and reporting
- Admin moderation, audit logs and service-area configuration

Suggested endpoints (prefix `/api/v1`):

```text
POST   /auth/login
POST   /auth/logout
GET    /me
POST   /bookings
GET    /bookings/{id}
POST   /bookings/{id}/accept
POST   /bookings/{id}/status
POST   /bookings/{id}/cancel
POST   /bookings/{id}/price-proposals
POST   /bookings/{id}/price-proposals/{proposal}/accept
POST   /riders/availability
POST   /riders/location
GET    /riders/nearby
POST   /devices/push-token
```

Enforce role and ownership checks server-side. Use idempotency keys for booking creation and transactional acceptance with row locks or equivalent constraints to prevent two riders from accepting one job. Never trust client-supplied fare, ownership or status transitions without validation.

## 5. Database design

| Table | Responsibility |
|---|---|
| users | Identity, account status |
| customer_profiles | Customer details |
| rider_profiles | Rider status and verification |
| vehicles | Vehicle information |
| rider_documents | Private verification metadata |
| rider_availability | Online/offline status and latest presence |
| bookings | Shared booking record, service type, agreed price, status |
| booking_stops | Pickup, intermediate stops, destination |
| errand_details | Instructions, purchase requirements and proof |
| booking_offers | Dispatch offers, expiry and rider response |
| price_proposals | Proposed and agreed service prices |
| booking_status_history | Auditable lifecycle transitions |
| rider_location_latest | Latest known rider position and timestamp |
| booking_location_samples | Limited active-booking tracking history |
| device_tokens | Push notification registrations |
| ratings, reports, audit_logs | Trust, safety and administration |

Use PostGIS `geography(Point,4326)` with GiST indexes for geographic searches, integer minor units (centavos) for money, and UTC timestamps displayed in Asia/Manila. Keep price proposals and the final agreed service fee distinct from errand purchase reimbursements.

## 6. Dispatch and live tracking

1. Customer submits pickup, destination and service details.
2. Server finds eligible, verified, available riders within a configurable radius using PostGIS.
3. Server sends time-limited offers to a small batch of nearby riders through FCM and Reverb.
4. The first valid acceptance atomically claims the booking; other offers expire.
5. Rider and customer agree to a service price before the job proceeds, subject to applicable fare rules.
6. Active rider location updates are authorized and broadcast to the assigned customer only.
7. Completion records the final status and direct-payment acknowledgement, if applicable.

Suggested booking states: `requested`, `searching`, `assigned`, `price_agreed`, `en_route`, `arrived`, `in_progress`, `completed`, `cancelled`, `expired`. Validate allowed transitions per service type. For errands, add collection/purchase/delivery milestones where needed.

Start with location updates every 5–10 seconds during active moving trips and less frequently when stationary or merely available. Tune based on battery, latency and data usage. Mark stale locations explicitly. Use FCM for background alerts, not as a guaranteed real-time location transport. Use an Android foreground service with the location service type, a persistent notification, and the required runtime permissions. Start tracking from a visible rider action and handle Android background-start restrictions. Request background location permission only if the actual implementation requires it. Stop tracking when no longer necessary.

For Baguio's steep terrain and road network, straight-line proximity should shortlist riders, not determine final ETA. Use route-based ETA for finalists and offer landmark-based pickup notes and draggable map pins.

## 7. Application organization

```text
patulod/
  backend/             # Laravel API, migrations, jobs, policies
  admin-web/           # Vue Options API, Vuetify, Pinia
  android/             # Shared Gradle Kotlin DSL project
    app-customer/      # Customer Android application
    app-rider/         # Rider Android application
    core/
      network/         # Retrofit, OkHttp, API contracts
      model/           # Shared Kotlin data models
      database/        # Room cache
      auth/            # Session and secure token storage
      location/        # Location provider and tracking utilities
      designsystem/    # Shared Compose UI and theme
    feature/           # Booking, dispatch, profile and other features
  infrastructure/      # Nginx, deployment scripts, service configs
  docs/                # API contracts, architecture, runbooks
```

Backend modules should use Form Requests, Policies, service classes, domain enums, API Resources, events and queued listeners. Keep controllers thin. Maintain an OpenAPI specification for Kotlin and Vue integration.

Admin Pinia stores: `useAuthStore`, `useBookingStore`, `useRiderStore`, `useReportStore`, `useMapStore`, `useLoadingStore`, `useDialogStore`, `useSnackbarStore`. Use Options API components consuming these stores; keep shared API actions inside stores or a shared API client.

### Native Android implementation

| Concern | Kotlin / Android technology |
|---|---|
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM, unidirectional data flow, repository pattern |
| State | ViewModel, StateFlow, Coroutines; lifecycle-aware collection |
| Dependency injection | Hilt |
| Networking | Retrofit + OkHttp + kotlinx.serialization |
| Realtime | Pusher-protocol-compatible Android client for Laravel Reverb; private channel authentication |
| Navigation | Navigation Compose |
| Local persistence | Room for cached bookings; DataStore for non-sensitive preferences |
| Credentials | Android Keystore-backed token encryption; exclude secrets from backups |
| GPS | Fused Location Provider + foreground location service in rider app |
| Maps | Mapbox Maps SDK (Compose extension), Mapbox Directions, external navigation intents for MVP |
| Push | Firebase Messaging + Android notification channels |
| Deferred work | WorkManager for retryable uploads and non-urgent synchronization, not continuous GPS |
| Images | Coil |
| Build | Gradle Kotlin DSL + version catalog, separate application IDs and signing configurations |
| Tests | JUnit, coroutine tests, MockWebServer, Compose UI tests, physical-device tracking tests |

Use repositories as the shared data layer and expose immutable UI state from ViewModels. Persist only necessary booking information locally and reconcile it with the server after reconnecting. Do not put GPS streaming in a ViewModel or WorkManager; the rider foreground service owns the active tracking lifecycle. Test notification permission denial, process death, network loss, and manufacturer battery restrictions. Use separate customer and rider builds with shared Gradle library modules. Select a compatible Android Gradle Plugin, Kotlin and Compose BOM combination during setup. Suggested minimum SDK is API 26, subject to target-device coverage; target the Play-required API level at release. No iOS build is included in the MVP.

## 8. Payments and operating model

- No platform commission, wallet, escrow or mandatory integrated payment gateway for MVP.
- Customer pays rider directly using cash or a mutually agreed method such as GCash.
- Record agreed charges and optional payment acknowledgement, not a falsely verified payment status.
- Display service fees and purchase reimbursements separately.
- Do not collect payment credentials or imply that Komyuter guarantees off-platform transfers.

## 9. Security and privacy

Use TLS, secure token storage, token revocation, rate limits, private broadcast channel authorization, least-privilege admin roles, MFA for administrators, and restricted map API keys. Keep backend API secrets server-side. Use signed expiring URLs for verification documents and validate file types and sizes.

Collect only necessary location data, disclose tracking purpose, establish retention and deletion schedules, restrict location access to assigned parties, and audit sensitive admin access. Implement report/block features, rider verification, trip sharing with consent, and incident response procedures. Review Philippine data privacy and transport requirements before launch. No claim of regulatory compliance is made by this architecture alone.

## 10. Infrastructure and deployment

Initial sizing assumption: a single 2–4 vCPU / 8 GB RAM VPS for a small pilot, subject to load testing. Run Nginx, PHP-FPM, PostgreSQL/PostGIS, Redis, Horizon and Reverb. Manage workers and Reverb with systemd or Supervisor. Use separate staging and production environments, secrets outside Git, scheduled encrypted off-site backups and tested restores. Keep database and Redis ports private.

Suggested hostnames: `api.<domain>`, `admin.<domain>`, `ws.<domain>`. Configure WebSocket proxy upgrades and appropriate timeouts. Store uploaded documents off-server in private object storage. Add health checks, log rotation and automated alerts. Scale database, Redis or workers independently when measurements justify it.

CI pipeline: backend lint/tests → frontend tests/build → Android lint, unit tests and signed release build validation → staging deployment → smoke tests → approved production deployment. Include a migration rollback/recovery plan.

## 11. Cost controls

Free-to-use does not mean free-to-operate. Budget for VPS, domain, maps/geocoding/routes usage, object storage, backups, optional SMS verification and app-store accounts. FCM and self-hosted Reverb reduce dependence on paid notification and WebSocket services but still require operating infrastructure. Use map quotas, request throttling, legally permitted caching, and billing alerts. No exact provider prices are assumed.

## 12. Implementation order

1. Foundation: API, database, authentication, roles, admin portal and rider verification.
2. Booking: customer and rider apps, service types, status transitions and pricing agreement.
3. Dispatch: nearby search, transactional acceptance, push notifications and reconnect handling.
4. Tracking: map pins, routing, background location and private real-time updates.
5. Trust: reports, ratings, errand proof, safety features and audit logs.
6. Pilot: security review, device tests, load testing, backup restore, operational and regulatory checks.

## 13. Decisions and assumptions to confirm

- Native Kotlin and Jetpack Compose are selected for Android-first delivery. iOS is outside the initial scope; Kotlin Multiplatform or a separate iOS app can be evaluated later.
- Separate customer and rider apps are recommended, with shared Kotlin Gradle library modules to reduce duplication.
- PostgreSQL/PostGIS is preferred over MySQL because geographic queries are central to dispatch.
- Mapbox is the map provider (chosen November 2026, replacing the Google Maps proposal); actual budget, licensing and API quotas still require review.
- Authentication (decided November 2026, Phase 1): customers and riders sign in with a 6-digit code emailed to them (Gmail SMTP), with no password. Administrators use a password plus an emailed code, and their portal session can't be reached with a mobile token.
- Rider documents (decided November 2026, Phase 1): driver's license photo, number and expiry; motorcycle plate; OR/CR photo; and a selfie to match against the license. Only motorcycles for now; other vehicle types are still plan §15.1.
- Phase 1 runs on Laravel 13 (the current supported release), with SQLite in development and PostgreSQL for staging and production. The admin portal resolved Pinia 4, vue-router 5 and Vite 8 alongside Vuetify 3.
- Pricing agreement, service radius and dispatch timeout remain product decisions.
- Ride-hailing and errands share the same backend, but passenger rides should remain feature-flagged until authorization is confirmed.
- This is a proposed architecture, not an inspection of an existing Komyuter repository or a verified package-version compatibility matrix.
