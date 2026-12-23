# Komyuter — Design System

**Visual reference:** the fourteen ride screens in [design/reference/ride/](design/reference/ride/), from home to the trip summary: white pages, near-black type and buttons, light grey tiles, maps that fill the screen with a white sheet over them. Komyuter is **motorcycles only**, so every vehicle in the reference becomes a motorcycle: the scooter illustration, the plate on the rider's card, the marker on the map. There is no choice of vehicle; the reference's car chooser becomes the one ride there is (a motorcycle, one passenger), and its single driver offer becomes riders' competing quotes. The older lime-and-black boards are still in [design/reference/](design/reference/) for history.
**Mark:** a crowned rider on a scooter, in [design/brand/](design/brand/). `patulod-mark.png` is the source; `build_mark.py` traces it into the vector drawables both apps use (the in-app mark and both launcher icons) and `patulod-mark.svg`. Re-run the script when the PNG changes; never edit the generated XML. The mark is one colour, black or white: the customer app shows it black on white and the rider app white on black, in both the launcher icon and the in-app lockup, so the two apps are told apart at a glance.
**Icons:** Komyuter's own line set, in [design/icons/](design/icons/). `sheet-a.png` and `sheet-b.png` are the sources (the same 46 icons drawn twice); `build_icons.py` picks one drawing per icon, traces it onto a 24-unit grid and writes `PatulodIcons` in the design system, plus `svg/` for the web. Use `PatulodIcons`, not Material icons, in the apps. Re-run the script when a sheet or a pick changes; never edit `PatulodIcons.kt` by hand. A few stroked glyphs the ride screens need and the sheets lack (search, home, work, heart, clock, locate, shield, share, cash, chevron down) are in `PatulodGlyphs`.
**Illustrations:** flat, full-colour drawings in [design/art/](design/art/): the scooter, and one per errand category (parcel box, grocery bag, takeout bag and drink, queue ticket and clock, checklist). `build_art.py` turns the SVGs into `PatulodArt` ImageVectors (standard library only; it refuses SVG features it can't carry over). They stand in for the reference's 3D renders and are drawn with `ArtImage`, never tinted. Re-run the script when an SVG changes; never edit `PatulodArt.kt` by hand.
**Riders' motorcycles in 3D:** where Komyuter has a model of the rider's own bike (so far only the Yamaha Aerox 155, from `komyuter-motorcycle-assets/`), it replaces the drawn scooter: a still, nose to the right like the drawing, on offer cards, the tracking card and the trip summary (`MotorcycleArt`), and a turnable one on a grey stage on rider profiles and in the rider's service settings (`MotorcycleShowcaseCard`). It wears the colour the rider typed (English or Tagalog names, "matte" and "metallic" finishes, a second colour for two-tone), lit like the asset library's studio renders and tone-mapped to keep the paint true. Every other bike keeps the drawing, so a customer is never shown a motorcycle they won't see at the pickup.
**Implemented in:** [android/core/designsystem](android/core/designsystem/) (theme and kit), used by [android/app-customer](android/app-customer/) and [android/app-rider](android/app-rider/).
**Status:** redesigned after the ride reference, December 2026.

The reference sets the **look and the flow**: palette, type, shapes, layouts, the order of the ride screens. Komyuter's own name, copy, illustrations and rules replace the reference's. Its brand name, car photos and features Komyuter doesn't have (trip PIN, reserving ahead, rentals, a live driver position, nearby cars on the map) are not used.

---

## 1. Palette

| Token | Light | Dark | Role |
|---|---|---|---|
| `accent` / `onAccent` | `#111111` / white | `#F4F4F4` / `#111111` | The highlighted thing: the errand in progress (the home card), the chosen chip or tab, the arrival badge, "Best price". Never a warning |
| `action` / `onAction` | same as accent | same as accent | The primary button and the slider thumb |
| `page` / `surface` | `#FFFFFF` | `#0E0E0E` / `#161616` | Page; sheets and cards |
| `frame` / `onFrame` | the page | the page | Top bars: they are the page now, not a black band |
| `mist` | `#F2F2F2` | `#242424` | Ground for anything tappable: tiles, the search bar, secondary buttons, round icon buttons, the slider track |
| `line` | `#EAEAEA` | `#2E2E2E` | Hairlines, card borders, empty step bars |
| `ink` / `inkSecondary` / `inkTertiary` | `#111111` / `#6F6F6F` / `#A3A3A3` | `#F4F4F4` / `#A8A8A8` / `#767676` | Text |
| `pickup` | `#E5383B` | `#FF5A5F` | Where a route starts: the red pin and dot, in every list of stops. Also the "something new" badge |
| `dropoff` | `#2F6BFF` | `#5B8CFF` | Where it ends: the blue pin and dot. Also the verified tick |
| `danger` / `dangerSoft` | `#D13F3A` / `#FBE4E3` | `#FF6B63` / `#3A1B19` | "Cancel ride", reported errands |

- No dynamic colour. Dark theme follows the system.
- Material's `primary` is the action colour, so stock controls (switch, cursor) match the primary button.
- The launch window is the page colour (white, or `#0E0E0E` at night), so the system splash shows the app's black-and-white icon on it.

## 2. Type: Plus Jakarta Sans

The font is bundled as one variable font: `res/font/plus_jakarta_sans.ttf`, under the SIL OFL ([android/licenses](android/licenses/)). It has the peso sign.

| Use | Style |
|---|---|
| Onboarding headline | 40/44 Bold, −3% tracking |
| A page's own title ("You've arrived") | 30/36 SemiBold |
| A sheet's headline ("Jun is on the way", "Plan your ride") | 25/31 SemiBold |
| Greeting, card headline ("Good morning, Ana") | 21/27 SemiBold |
| Top bar title, section heading ("Suggestions") | 19/24 SemiBold |
| List rows and names ("Home", "Jun") | 16/21 Medium |
| Body / secondary | 16/22 · 14/20 Regular |
| Money (fares, the offer field) | 24/30 Bold |
| Arrival badge figure ("7") | 26/30 Bold |
| Plate ("NBC 1234") | 24/28 Bold, +4% tracking, over 9 pt capitals ("PILIPINAS") |

**Gotcha:** set the variable font's weight axis explicitly through `FontVariation`. Otherwise every weight renders as Regular.

## 3. Shape

| Radius | Used for |
|---|---|
| 8 dp | Chips and tags |
| 16 dp | Buttons, the search bar, tiles, highlight blocks, the status pill |
| 18 dp | Cards with several rows (the rider card, the stops, the fare); 22 dp for the home card |
| 28 dp | Sheets over a map, the tab bar's capsule |
| 12 dp | Slider thumb |

Buttons are 56 dp tall. Round icon buttons are 44 dp (inside a 48 dp target): a grey disc on the page, a white disc with a shadow over a map. Anything that floats (sheets, the pill, round buttons on a map, cards) has the same soft shadow (`Modifier.floating`).

## 4. Kit (`core/designsystem`)

| Component | What it is |
|---|---|
| `FrameTopBar`, `FrameTitle`, `LogoPill`, `Avatar`, `CircleIconButton` | A plain screen's bar on the white page: round buttons either side, title or logo centred. `LogoPill` is the lockup: the mark on a tile, then "Komyuter"; black on white in the customer app, white on black with `inverted = true` in the rider app |
| `PatulodMark` | The mark on its own, sized by height and tinted |
| `HomeCardScaffold` | Rider home: top bar, the black card for what's going on, then the page |
| `MapSheetScaffold`, `MapTopBar`, `MapStatusPill` | Tracking layout: the map fills the screen; round buttons and a white status pill ("● Rider on the way …… 7 min") float over its top; a white sheet with a grab bar covers its bottom. The sheet body scrolls and a footer stays pinned |
| `BottomBar` | The tab bar in both apps: a white capsule, icon over label, the chosen tab on a grey pill. Customer: Home, Errands, Alerts, Account. Rider: Home, Offers, Messages, Account |
| `RouteProgress`, `StepBar`, `SearchingBar` | The reference's short bars: finished stretches black, the one under way half filled. `SearchingBar` glides while riders are being asked |
| `EtaBadge` | The black square beside a sheet headline: "7 / min", "6:16 AM / Arrival", "Now / here" |
| `PlateBadge`, `PersonRow`, `VerifiedTick` | The rider card: the plate as stamped, then the rider with their rating, trips, and call and message buttons |
| `RouteStops`, `RouteStop` | Stops joined by a thin line, red pickup, blue drop-off; passed stops turn grey |
| `ListRow` | A list row: icon on a grey disc (or plain), title, a line under it, a hairline. Saved places, menu, search results |
| `ArtTile`, `ArtImage` | An illustration on a grey tile with its name under it (home suggestions); any `PatulodArt` drawing |
| `SlideToConfirm` | Black thumb on a grey track. It must travel 85% to count and springs back otherwise. TalkBack gets it as a normal button |
| `PrimaryButton`, `SecondaryButton`, `PillButton` | The one filled action; the grey one beside it ("Profile", "Cancel request", "Share trip"); the compact one inside a card ("Make offer") |
| `StatusChip(tone)` | Active = black · Done = grey · Neutral = outlined · Alert = red |
| `ChoiceChips` | One of several: the chosen one black, the rest outlined |
| `ActionTile`, `MistCard`, `OutlinedCard`, `SectionHeader`, `IconDisc`, `InfoRow`, `HighlightBlock` | Building blocks. `OutlinedCard` is the reference's card: white, hairline border, faint shadow |
| `StarPicker`, `RateSheet` | Stars to rate with (inline on the trip summary), and the sheet the rider app still uses |
| `RoutePreview`, `OnboardingArt` | Drawn pictures (see §6) |
| `dial()`, `openMaps()` | Hand-offs to the phone's dialler and maps app |
| `PatulodMotion`, `pressScale`, `RollingText`, `Arrival`, `BadgeDot(visible)` | Motion (see below) |

### Motion

The motion tokens and helpers are in `Motion.kt`. Every animation shows what changed, plays once and stops. The exceptions are the slide-to-confirm arrow, which nudges every couple of seconds while it waits, and `SearchingBar`, which runs while riders are being asked. Compose follows Android's animator duration scale, so "Remove animations" turns all of it off.

| Where | What moves |
|---|---|
| Screens (both NavHosts, sign-in, sign-out, approval) | 300 ms. A new screen slides in from the right edge over the current one, which stays still. Going back slides it off to the right, starting gently and leaving fast; the predictive back gesture scrubs that. Each destination slides itself in through `PushedScreen`, whose clock starts once the screen is built, so the slow first moments of a new screen can't skip part of the slide. Each app's four tabs swap in place. Signing in or out fades the next screen up |
| Buttons, tiles, chips, clickable cards | Shrink a little under the finger and spring back (`pressScale`). Round buttons give most (88%), wide cards least (98%) |
| Chips, filters, tabs, the accepted offer | The colour or outline eases over 250 ms when the choice changes |
| Home card | Swaps between errands with a crossfade, and its height glides. Status changes to the same errand don't swap; the headline rolls over instead |
| `RouteProgress` / `StepBar` | The bars fill along to the new stage |
| `MapStatusPill`, `EtaBadge`, `HighlightBlock`, rating word | The value rolls up when it changes (`RollingText`) |
| Badges | Pop in when something new arrives and shrink away when it's seen |
| Lists (offers, chat, notifications, errands, saved places, blocked, photos) | Rows fade in and slide into place as they come and go. New offers and new errands in the rider feed lift in |
| Rating stars | Each star up to the one tapped pops, left to right |
| `RoutePreview` | The rider's marker glides along the road to its new stop |
| `PrimaryButton` | The label crossfades ("Email me a code" → "Sending…") |

## 5. Rules carried by the screens

- **One filled action per screen.** Destructive choices are text links ("Cancel this errand"), never a second filled button. The offers list is the one exception: each offer card carries its own "Accept ₱90", because each card is a separate choice, as in the reference.
- **Irreversible steps are slides, not taps:** confirming an errand is done, or that the items were bought.
- **Money**
  - The rider's fee is the big number, captioned "yours in full".
  - Pabili purchase money is always labelled as the customer's money, never as earnings.
  - Every breakdown shows **Komyuter fee ₱0**.
  - Every total carries the line "Komyuter doesn't process or verify payments."
  - Pabili totals are shown as "Up to", because the purchase amount is a budget.
- **Privacy**
  - The rider feed shows the drop-off **area** only, with no street, customer name or number (enforced in the sample data and unit-tested).
  - The full address and contact arrive with the assignment.
- **Status words come from one place.** `ErrandCopy` in `core/model` holds them, worded per category ("Bought" for pabili, "Picked up" for parcels). They are unit-tested, so both apps describe an errand the same way.
- **The rider's dot sits only where the rider is known to be.** It appears only at a stop they have confirmed reaching; the MVP has no live GPS.

## 6. Placeholders to replace

| Placeholder | Replace with |
|---|---|
| `RoutePreview`, a drawn street map: light blocks, white streets turned 14°, a park and a creek, the route in black between a red and a blue pin. The tracking screens use `RouteMap` (`:core:maps`): Mapbox streets, the road route from the Directions API in black, red pickup and blue drop-off stops, and the rider's motorcycle badge at a confirmed stop. `RoutePreview` remains its fallback when a build has no Mapbox token, a stop has no point (typed places, older errands), or in previews. The Mapbox logo and attribution sit just above the sheet and must stay visible there (Mapbox's terms) | Live rider location (plan §10) |
| `SampleData` behind both view models, except sign-in, rider applications and availability, which use the API since Phase 1 | Retrofit repositories against the Laravel API |
| "…isn't built yet" messages on tiles, menu, messaging, ratings and cancellation | The real screens |
| Offers arriving 2.5 s after a request, and an accepted errand stepping forward every 5 s (customer app) | Offers and status updates from the API over Reverb |

## 7. Patulod rides (feature-flagged)

Passenger motorcycle rides are labelled **Patulod** in the app. They are behind `RIDES_ENABLED`: on in debug builds, off in release until transport authorization and insurance are verified. `-Ppatulod.rides=true|false` overrides it. With the flag off, release builds have no ride banner, no booking route and no ride requests on the rider feed.

| Screen | What it adds |
|---|---|
| Customer home | The search bar reads "Where to?" and books a ride; saved places under it book a ride there; "Ride" leads the suggestion tiles. With rides off, the bar reads "What do you need done?" and starts a parcel, and saved places become its drop-off |
| Plan your ride | The reference's black hero: the pickup ("Pick up · Home ▾") over a white "Where to?" field, "Plan your ride", and the scooter riding the curve into the page. Below, saved places (hearts) and, with a Mapbox token, matching places. Choosing the destination asks for the pickup next ("Where are you?"); a typed name without a pick is kept and its street asked for on the next step |
| Confirm the ride | The route on the map; the one kind of ride, outlined black ("Patulod · Motorcycle · 1 passenger", the road distance and time, "Helmet provided", "Riders quote") with the suggested fare on its right; the stops with Change; the fare field, filled with the suggestion from `FareGuide` (placeholder rates) until the customer types their own; a note; the helmet-and-plate strip; Cash or GCash; a calendar button for when. Button: "Find riders" |
| Finding your rider | The tracking screen while open: the gliding bar, "Asking riders near …", the request card with the customer's suggestion, and "See 2 offers" once riders quote |
| Offers (shared with errands) | Each rider's quote as a card: photo, name, tick, rating and trips, price, "Best price" or "Soonest pickup", the motorcycle and how soon, their note, and Profile / "Accept ₱90". Sort by lowest fare, soonest or top rated |
| Track ride | The reference's sheet: bars, "Jun is on the way" with the minutes badge, the plate card with the scooter, the rider with call and message, "Before you get on: match the plate", the stops, the fare, and the payment pill with "Cancel ride". At the pickup: "Jun is here". Riding: "Heading to …" with the arrival time, Share trip and Safety, and "Slide to confirm you've arrived" |
| Trip summary | After arriving: the motorcycle and plate, the two stops, when it finished, the fare with Komyuter fee ₱0, how it was paid, and the rating inline. Button: "Send rating", or "Done" |
| Rider feed | Ride requests show the pickup **area** as well as the destination area, because rides usually start at someone's home. "1 passenger" replaces the item count |
| Rider offer sheet | "Your fare", "At the pickup in 5/10/15/20 min", and a reminder to bring a spare helmet |

Rides reuse the errand lifecycle. For a ride, `picked_up_or_purchased` reads **Arrived** (the rider is at the pickup) and `delivering_or_in_progress` reads **Riding**.

## 8. Status → UI

| Status | Chip (customer / rider) | Rider's slide | Customer can |
|---|---|---|---|
| `open` | Open (Neutral) | — (feed card: "Make offer") | See and accept offers |
| `assigned` | Assigned | "Slide when you head out" | Call, message |
| `on_the_way` | On the way | "…you've bought the items" / "…picked it up" | Call, message |
| `picked_up_or_purchased` | Bought / Picked up / Started / Arrived (ride) | "…heading to the drop-off" / "…your passenger is on board" | Call, message |
| `delivering_or_in_progress` | Delivering / In progress / Riding (ride) | "Slide to confirm it's done" / "…you've dropped them off" | **Slide to confirm it's done** / **…you've arrived** |
| `completed` | Done (grey) | — | See the summary and rate the rider there |
| `cancelled` / `expired` / `reported` | Neutral / Neutral / Alert | — | — |
