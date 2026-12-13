# KOMYUTER
## Product & Development Plan

**Tagline:** Local errands, handled by local riders.  
**Initial service area:** Baguio City and La Trinidad, Benguet, Philippines  
**Product type:** Community-based errand and delivery marketplace  
**Pricing model:** Free to use for customers and riders; **zero platform commissions, service fees, booking fees, and required subscriptions**  
**Payment model:** Customers pay riders **directly**, outside the platform; Komyuter does not collect, hold, split, or transfer their payments  
**Plan status:** MVP product specification — November 2026

---

## 1. Product Overview

Komyuter connects customers who need errands completed with nearby independent riders who are willing to fulfill them. A customer posts a request, interested riders submit service-price offers, and the customer chooses a rider. The two parties coordinate the errand and settle payment directly.

Komyuter is **a discovery, matching, communication, and task-management platform**. It is **not** a payment intermediary, and it does not set mandatory rider fares.

### Core value proposition

- **For customers:** Find someone nearby to purchase, pick up, deliver, or handle a permitted errand; compare rider offers before hiring.
- **For riders:** Find local opportunities, decide which tasks to accept, propose their own fees, and keep 100% of the agreed service fee.
- **For the community:** Provide a focused, locally relevant marketplace for errands in Baguio and La Trinidad.

### Non-negotiable product principles

1. **Zero platform fees:** No customer booking fees, commissions, or mandatory rider subscriptions.
2. **Direct payments:** Customer and rider independently agree on and exchange payment; Komyuter does not process it.
3. **Voluntary pricing:** Riders quote their own fee; customers choose among offers.
4. **Choice over automated dispatch:** Riders opt in to tasks, and customers select the rider.
5. **Local-first:** Launch only within the supported Baguio / La Trinidad service boundary.
6. **Trust and safety:** Rider verification, reporting, moderation, privacy controls, and clear prohibited-item rules are essential.

---

## 2. Target Users

### Customer

A person seeking a permitted errand, purchase, pickup, or small delivery without doing it personally.

### Rider

An independently participating person who uses a motorcycle or another approved mode of transport, chooses jobs, and negotiates their own service fee. Riders are not assigned jobs automatically.

### Administrator

A platform operator who reviews rider applications, handles abuse reports, manages geographic coverage and permitted categories, and monitors service quality. The administrator does not arbitrate or process payments on behalf of users.

> A single account may hold a customer role and an approved rider role; rider functionality requires separate approval.

---

## 3. Errand Categories

| Category | Customer use case | MVP |
| --- | --- | :---: |
| Parcel pickup and delivery | Documents, forgotten items, small packages | Yes |
| **Pabili** / shopping | Purchase groceries, pharmacy-eligible OTC essentials, household items | Yes |
| Food pickup | Collect already-prepared food or restaurant takeout | Yes |
| Queueing / simple errands | Queueing or dropping off documents where allowed | Yes |
| Custom errands | A customer-described task subject to approval and category rules | Yes |
| Multi-stop errands | Several separate stops in a single request | Later |
| Recurring errands | Weekly or scheduled repeat tasks | Later |
| Passenger rides (motorcycle, called **Patulod** in the app) | Transporting one passenger | **Built, switched off:** on in debug builds, off in release until transport authorization and insurance are verified |

**Prohibited or restricted errands:** Illegal goods, controlled substances, dangerous materials, unlawful activity, and tasks requiring credentials, permits, or delegated authority that the rider does not possess. The administrator must maintain clear rules and a way to report violations.

---

## 4. End-to-End Customer and Rider Workflow

1. **Customer creates request.** Select category, task description, pickup location, destination (if relevant), preferred time, item details, photos (optional), and suggested budget (optional).
2. **Request becomes discoverable.** Approved riders within the supported area can view relevant unassigned errands.
3. **Riders submit offers.** Each offer includes a proposed **rider service fee** and optional message, estimated completion time, or conditions.
4. **Customer compares offers.** View price, rider rating, verified status, completed-errand count, and comments.
5. **Customer accepts one offer.** The agreed fee is recorded; other offers become inactive. No platform commission is added.
6. **Both parties coordinate.** Chat to confirm pickup instructions, item costs, timing, and purchase-funding arrangement before work begins.
7. **Rider fulfills the task.** Update status and optionally attach a proof-of-pickup or completion image.
8. **Customer confirms completion.** Both parties can mark the task as completed; disputes or reports remain available.
9. **Customer pays rider directly.** Cash, GCash, or another mutually agreed method, handled wholly outside Komyuter.
10. **Both parties rate/report.** Review the completed interaction and submit a report if necessary.

### Recommended task statuses

`open` → `assigned` → `on_the_way` → `picked_up_or_purchased` → `delivering_or_in_progress` → `completed`

Alternative terminal statuses: `cancelled`, `expired`, `reported`.

### Status and pricing safeguards

- Accepting an offer must be atomic: only **one active rider assignment per request**.
- Once an offer is accepted, the agreed service fee is recorded as an immutable agreement snapshot; changes require explicit mutual confirmation.
- For pabili errands, **purchase cost** is recorded separately from the **rider service fee**.
- A rider **must not be required** to advance the cost of goods; the customer and rider must agree on purchase funding before pickup.
- An app-level “payment marked as sent/received” is **self-reported**, not evidence of a verified GCash or bank transfer.
- Cancellations must have a reason, timestamp, and simple limits to prevent repeated abuse.

---

## 5. MVP Features by User Role

### 5.1 Customer mobile app

**Account and profile**
- Register, log in, log out, recover access.
- Edit name, avatar, contact preferences, and saved addresses.
- Provide consent for required data processing and permissions.

**Post an errand**
- Choose errand category.
- Set pickup point and drop-off point using map pins **and** text landmarks.
- Describe request; attach optional reference photos.
- Set preferred completion window and optional suggested rider-fee budget.
- Separate estimated purchase budget from delivery/service fee when applicable.
- Preview and publish the request.

**Browse and select offers**
- Receive rider quotations and notifications.
- Compare price, rating, completion history, and verified status.
- Open rider profile and accept one offer.
- Cancel an errand subject to cancellation rules.

**Manage errands**
- See active, open, completed, cancelled, and expired requests.
- View task progress and basic timestamps.
- Send messages to assigned rider.
- Confirm successful completion and leave a rating.
- Report abuse, safety concerns, or non-completion.

### 5.2 Rider mobile app

**Registration and verification**
- Create rider profile.
- Submit identity details and applicable driver's-license/vehicle information for admin verification.
- View verification status and resubmit rejected documentation where permitted.
- Rider access becomes available only after approval.

**Find local errands**
- Toggle **Available / Unavailable**.
- Browse unassigned local requests with category, distance/area indicators where available, pickup/destination summary, and request age.
- Filter by area, category, and newest requests.
- See the full request before making an offer.

**Manage offers**
- Submit service-fee quote and message.
- Edit or withdraw a pending offer before customer acceptance.
- Receive accepted/rejected/expired offer notifications.

**Perform errands**
- Open accepted-job details and directions externally if needed.
- Chat with customer.
- Update job status.
- Attach completion evidence if appropriate and with attention to privacy.
- Mark completion and flag problems.
- Review completed jobs and ratings.

### 5.3 Administrator web dashboard

- View dashboard statistics: new users, rider applications, open requests, accepted tasks, completions, cancellations, reports.
- Review, approve, reject, suspend, or revoke rider verification.
- Moderate accounts, offers, listings, conversations reported for abuse, and suspicious activities in accordance with clear rules.
- Manage service boundaries, errand categories, prohibited requests, and notices.
- Resolve user reports through documentation, mediation guidance, or account actions; **do not claim to guarantee refunds or hold funds**.
- Maintain audit logs for consequential actions and verification decisions.
- Export aggregate operational reports without exposing unnecessary personal information.

---

## 6. Screens and Navigation

### Customer navigation

1. **Home:** Start an errand, recent activity, local service coverage.
2. **Post Errand:** Category, locations, instructions, timing, and budget.
3. **My Errands:** Open, assigned, completed, and cancelled requests; detailed activity.
4. **Messages:** Conversations tied to tasks.
5. **Profile:** Account, saved addresses, ratings, support, terms, and settings.

### Rider navigation

1. **Errand Feed:** Nearby requests with filters and availability toggle.
2. **My Offers:** Pending, withdrawn, declined, and accepted proposals.
3. **Active Errand:** Current assignment and status actions.
4. **Messages:** Task-linked customer conversations.
5. **Profile:** Rider verification, service settings, history, and reviews.

### Admin dashboard sections

Dashboard · Users · Rider Verification · Errands · Reports & Disputes · Areas & Categories · Announcements · Audit Logs

---

## 7. Service Geography

**Initial boundary:** Baguio City and La Trinidad, Benguet, Philippines.

- Accept requests whose defined service points fall within the enabled service area, subject to permitted category-specific rules.
- Allow within-Baguio, within-La Trinidad, and Baguio ↔ La Trinidad errands.
- Use map pins alongside street/barangay text, establishments, landmarks, floor/unit notes, and rider instructions.
- Prefer explicit location confirmation: hillside roads, building entrances, and landmark-based navigation can make a pin alone insufficient.
- Show only the location precision required at the current task stage; do not expose a user's live location to all browsing riders.
- Expand service boundaries through an admin configuration later, rather than assuming province-wide coverage.

---

## 8. Direct Payment and Pricing Rules

Komyuter **does not** facilitate payment within the app. Customers and riders negotiate the service fee and choose how to settle it independently.

**Illustrative pabili request (not a recommended market rate):**

| Item | Amount |
| --- | ---: |
| Purchased groceries | ₱500 |
| Agreed rider service fee | ₱100 |
| Komyuter fee or commission | **₱0** |
| **Total paid by customer directly to rider** | **₱600** |

The rider retains the entire **₱100 service fee**. The ₱500 purchase amount is reimbursement for the customer's items, **not rider earnings**.

**MVP requirements:**

- Do not build a checkout, digital wallet, escrow, payment gateway, or platform-issued invoices for settled funds.
- Allow users to record mutually agreed price and payment method as **informational task details**.
- Display a clear disclaimer that Komyuter does not process or verify direct transfers.
- Never automatically deduct a commission or calculate a hidden platform fee.
- Let users report nonpayment; define platform responsibilities carefully in the terms.

---

## 9. Trust, Safety, Privacy, and Compliance

### MVP safeguards

- Require admin approval for rider accounts; keep submitted identity documents access-restricted.
- Support reporting and blocking; include emergency/safety guidance.
- Keep a detailed event history for offer acceptance, status changes, cancellations, and reports.
- Apply rate limits and anti-spam checks on accounts, offers, and messages.
- Use secure authentication, role/permission checks, protected uploads, and encryption in transit.
- Set access restrictions and retention periods for IDs, addresses, message attachments, and task history.
- Avoid public display of full customer addresses and personal contact information before assignment.
- Allow users to manage their personal data and contact support about privacy concerns.
- Clearly prohibit dangerous or unlawful errands and address misuse and harassment.

### Pre-launch legal review

Review relevant Philippine rules for online marketplaces, data privacy, courier/delivery services, rider identity verification, local business registration, and any transport-related permits **with qualified local advice before public launch**. A commission-free model does not automatically eliminate legal obligations. Confirm which requirements actually apply to Komyuter's specific operating model.

---

## 10. MVP Release Scope

### Must launch with

- Customer registration and profiles
- Rider onboarding and administrator verification
- Category-based errand posting
- Pickup and destination selection using map pins plus written instructions
- Rider availability and local errand feed
- Rider price offers, customer acceptance, and offer withdrawal
- Task-linked in-app messaging
- Task assignment and progress updates
- Push or in-app notifications for key events
- Task history, ratings, reporting, and basic cancellation handling
- Basic admin web dashboard, moderation, and service-area configuration
- Direct-payment disclaimer and informational fee breakdown

### Defer until after MVP

- Continuous real-time GPS tracking
- Automated assignment, surge pricing, and platform-set fares
- Smart ETA/route optimization
- Repeat/favorite rider matching
- Scheduled or recurring errands
- Multi-stop journeys
- Advanced analytics and reputation scoring
- Additional cities or municipalities
- Any in-app payment processing

### Built but switched off for launch

- **Passenger motorcycle rides ("Patulod").** Rides use the same marketplace as errands: riders quote a fare, the customer chooses, and they pay each other directly. They sit behind the `RIDES_ENABLED` build flag, which is on in debug builds and off in release. Turn it on only after the applicable transport authorization and passenger insurance are confirmed (see §9 and `stack.md` §13).

---

## 11. Recommended Data Model (Logical)

| Entity | Core purpose |
| --- | --- |
| `users` | Login identity, base profile, status |
| `user_roles` | Customer / rider / admin authorization |
| `rider_profiles` | Rider availability, vehicle details, verification state |
| `rider_verification_documents` | Protected submissions and admin review outcomes |
| `service_areas` | Enabled geographic boundaries |
| `errand_categories` | Task categories and rules |
| `errands` | Category, description, budget, timings, current status |
| `errand_locations` | Pickup/drop-off points, landmarks, location visibility |
| `errand_attachments` | Customer item photos or task references |
| `offers` | Rider quotes, notes, offer statuses, timestamps |
| `assignments` | Selected rider and agreed fee snapshot |
| `errand_status_events` | Immutable lifecycle events and audit trail |
| `conversations` / `messages` | Task-scoped communication |
| `reviews` | Post-completion feedback |
| `reports` | User complaints and moderation workflow |
| `notifications` | In-app and push event records |
| `admin_audit_logs` | Administrator actions and reason history |

**Architecture note:** Keep the app implementation flexible. For the user's existing development workflow, a Laravel 11 API with Vue 3 Options API and Pinia for global state is a reasonable starting point, but the product specification does not require a specific stack. Strong role-based permissions, transactional offer acceptance, real-time message delivery, and privacy-preserving location access matter more than framework selection.

---

## 12. Development Phases

### Phase 1 — Foundation

Authentication, roles, customer profiles, rider verification, service-area configuration, administrative access, and data security baseline.

**Exit criteria:** Customers can register; riders can apply and be approved; unauthorized users cannot access rider/admin functions.

### Phase 2 — Marketplace and Matching

Errand creation, local feed, pricing offers, offer acceptance/withdrawal, atomic task assignment, and cancellation handling.

**Exit criteria:** A customer can post a valid request; multiple riders can quote; exactly one can be assigned after customer selection.

### Phase 3 — Communication and Fulfillment

Messaging, notifications, task status timeline, proof of completion, direct-payment informational display, ratings, and history.

**Exit criteria:** One complete test errand can run from posting to completion without the platform handling funds.

### Phase 4 — Moderation, Testing, and Safety

Abuse reports, blocking, account sanctions, auditability, privacy review, prohibited-task policy, and end-to-end QA.

**Exit criteria:** Report handling works; key private data stays restricted; high-risk account and task workflows have been tested.

### Phase 5 — Local Pilot and Public Launch

Onboard a small set of approved Baguio / La Trinidad riders, invite customers, monitor completed jobs and incidents, refine matching and onboarding, and expand gradually.

**Exit criteria:** Marketplace can handle a representative pilot workload with measurable completion, response, and safety performance.

---

## 13. Success Metrics

Track marketplace health **without tracking platform revenue from commissions**:

| Metric | Why it matters |
| --- | --- |
| Requests posted per week | Customer demand |
| Percentage receiving at least one rider offer | Rider availability and local liquidity |
| Median time to first offer | Customer response experience |
| Offer acceptance rate | Quality and affordability of proposals |
| Completion rate | Operational effectiveness |
| Cancellation rate and reasons | Reliability and process problems |
| Median time from assignment to completion | Fulfillment efficiency |
| Repeat customers and riders | Value and retention |
| Reported incidents per 100 completed errands | Safety and trust |
| Rider verification approval / rejection rates | Onboarding quality |

Avoid presenting gross value of customer-to-rider transactions as revenue earned by Komyuter.

---

## 14. Comparable App References (US Market)

These apps are design and workflow references, **not** exact copies of Komyuter's business model:

| Product | Useful concept for Komyuter | Website |
| --- | --- | --- |
| Gopher | Task requests, offers/counteroffers, local independent workers | https://gophergo.io/ |
| Airtasker | Public task listings and competing worker offers | https://www.airtasker.com/us/ |
| Taskrabbit | Worker profiles, availability, ratings and reviews | https://www.taskrabbit.com/ |
| Favor | Purchase-and-deliver / personal-runner task flow | https://www.favordelivery.com/ |
| Roadie | Nearby delivery jobs and pickup/drop-off progression | https://www.roadie.com/ |
| Dumpling | Independent personal shoppers and repeat-customer relationships | https://www.dumpling.us/ |
| GoShare | Delivery matching and vehicle capabilities | https://goshare.co/ |

**Suggested synthesis:** Gopher-style negotiation + Airtasker-style task marketplace + Roadie-style delivery progress, combined with **zero platform fees and entirely direct customer–rider payments**. Competitors' fees, service areas, and current features may change and should be verified independently before benchmarking.

---

## 15. Product Decisions and Open Questions

These decisions should be settled before implementation, but none prevents planning the MVP:

1. **Rider eligibility:** Minimum rider age, required vehicle type, document checks, and whether bicycles are allowed.
2. **Identity verification:** Manual review rules, acceptable documents, and document retention schedule.
3. **Service boundaries:** Precise geographic polygon(s) for supported locations and handling cross-boundary requests.
4. **Offer window:** Whether quotes expire automatically and how many pending offers one rider may have.
5. **Cancellation policy:** When cancellation is allowed and when repeated cancellations trigger review.
6. **Pabili settlement:** How purchase costs and proposed advances are coordinated without requiring a rider to fund purchases or the app to handle money.
7. **Task scope:** Maximum parcel dimensions/weight, allowed item classes, and restricted errands.
8. **Communication privacy:** When direct phone contact is revealed, if at all.
9. **Moderation:** Who reviews disputes and what account-level actions are possible.
10. **Long-term operating cost:** Hosting, map usage, notifications, document storage, and support still cost money even when the service remains free.

---

## 16. Final Product Definition

> **Komyuter is a free, local-first errand marketplace serving Baguio City and La Trinidad. Customers post errands, independent riders quote their own prices, and customers choose whom to hire. Komyuter provides discovery, communication, task tracking, and safety controls. The customer and rider negotiate and pay each other directly, while Komyuter charges neither party a platform fee.**

**MVP emphasis:** First build a safe, reliable **request → rider offer → customer selection → task completion** workflow. Avoid passenger ride-hailing, automated dispatch, and payment infrastructure during the initial release.
