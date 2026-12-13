# Komyuter — Design System

**Visual reference:** the three boards in [design/reference/](design/reference/). They show a lime-and-black delivery concept: onboarding, a home screen with a current-delivery card, and a tracking screen with a map and slide-to-confirm.
**Mark:** a crowned rider on a scooter, in [design/brand/](design/brand/). `patulod-mark.png` is the source; `build_mark.py` traces it into the vector drawables both apps use (the in-app mark and both launcher icons) and `patulod-mark.svg`. Re-run the script when the PNG changes; never edit the generated XML. The mark is one colour and is always shown in the palette: black on lime, lime on black.
**Implemented in:** [android/core/designsystem](android/core/designsystem/) (theme and kit), used by [android/app-customer](android/app-customer/) and [android/app-rider](android/app-rider/).
**Status:** first build, November 2026. The screens run on fixture data; no backend yet.

The boards set the **look**: palette, type, shapes and layout. Komyuter's own name, copy and illustrations replace the reference's. The reference's brand name, 3D artwork and shop content ("Hot Deals") are not used.

---

## 1. Palette

| Token | Light | Dark | Role |
|---|---|---|---|
| `lime` | `#D5E970` | `#D5E970` | The errand in progress: the current-errand card, in-progress chips, highlight blocks. Never a warning, never decoration near a price. |
| `frame` | `#000000` | `#000000` | Top bars and the area behind them |
| `action` / `onAction` | black / white | lime / black | Primary button and slider thumb. Lime in dark theme, because a black button vanishes on a black page. |
| `page` / `surface` | `#FFFFFF` | `#0B0B0B` / `#141414` | Page; sheets and cards |
| `mist` | `#F3F3F3` | `#202020` | Ground for anything tappable: tiles, list cards, slider track |
| `line` | `#E6E6E6` | `#2C2C2C` | Hairlines and outlined cards |
| `ink` / `inkSecondary` / `inkTertiary` | `#0B0B0B` / `#6B6B6B` / `#9E9E9E` | `#F5F5F5` / `#A6A6A6` / `#767676` | Text |
| `onLimeMuted` | black @ 60% | same | Labels on lime ("Current errand · Delivering") |
| `danger` / `dangerSoft` | `#D13F3A` / `#FBE4E3` | `#FF6B63` / `#3A1B19` | Reported errands only |

- No dynamic colour. Dark theme follows the system.
- Material's `primary` is the action colour, so stock controls (switch, cursor) match the primary button.

## 2. Type: Inter Tight

The font is bundled as one variable font: `res/font/inter_tight.ttf`, under the SIL OFL ([android/licenses](android/licenses/)).

| Use | Style |
|---|---|
| Onboarding headline | 46/48 Bold, −3% tracking |
| Errand code on the lime card ("PT-1042") | 30/36 SemiBold |
| Sheet title ("Errand PT-1042") | 26/32 SemiBold |
| Frame title ("Track errand") | 21/26 Medium |
| Section heading ("Active errands") | 17/22 Medium |
| Body / secondary | 16/22 · 14/20 Regular |
| Chips | 13/16 Medium |
| Money (fees, the offer field) | 28/32 SemiBold |

**Gotcha:** set the variable font's weight axis explicitly through `FontVariation`. Otherwise every weight renders as Regular.

## 3. Shape

| Radius | Used for |
|---|---|
| 6 dp | Status chips and the logo tag |
| 14 dp | Slider thumb |
| 20 dp | Tiles, cards, highlight block, primary button, slider track |
| 28 dp | The lime card's top corners and the white sheet that overlaps it |

Buttons are 60 dp tall. Round icon buttons are 44 dp (inside a 48 dp target): a thin white ring on the frame, a white disc on lime, a lime disc on black.

## 4. Kit (`core/designsystem`)

| Component | What it is |
|---|---|
| `FrameTopBar`, `FrameTitle`, `LogoPill`, `Avatar`, `CircleIconButton` | The black header: round buttons either side, logo or title centred. `LogoPill` is the lockup: the lime mark, then "Komyuter" on a lime tag |
| `PatulodMark` | The mark on its own, sized by height and tinted (black on the onboarding, lime on the frame) |
| `LimeCardScaffold` | Home layout: lime card on the frame, white sheet riding 28 dp over its bottom |
| `MapSheetScaffold` | Tracking layout: map, floating black card at the top, sheet over the bottom. The sheet body scrolls and a footer stays pinned |
| `RouteProgress` | Dotted track: black ticked discs, the motorcycle on the current step, rings ahead |
| `SlideToConfirm` | Black thumb on a mist track. It must travel 85% to count and springs back otherwise. TalkBack gets it as a normal button |
| `ActionTile`, `MistCard`, `OutlinedCard`, `SectionHeader`, `IconDisc` | Home-screen building blocks |
| `StatusChip(tone)` | Active = lime · Done = black with lime text · Neutral = mist · Alert = red |
| `HighlightBlock`, `InfoRow`, `EstimateCard` | Tracking sheet: lime block with a round action, label/value rows, black floating card |
| `PrimaryButton`, `PillButton` | The one action on a screen; its compact form inside a card ("Make offer") |
| `RoutePreview`, `OnboardingArt` | Drawn illustrations (see §6) |
| `dial()`, `openMaps()` | Hand-offs to the phone's dialler and maps app |

## 5. Rules carried by the screens

- **One filled action per screen.** Destructive choices are text links ("Cancel this errand"), never a second filled button.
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
| `RoutePreview`, a drawn route diagram. The tracking screens now use `RouteMap` (`:core:maps`): Mapbox streets, the road route from the Directions API, black pickup and lime drop-off stops, and the rider badge at a confirmed stop. `RoutePreview` remains its fallback when a build has no Mapbox token, a stop has no point, or in previews | Place search that pins typed ride destinations; live rider location (plan §10) |
| `SampleData` behind both view models, except sign-in, rider applications and availability, which use the API since Phase 1 | Retrofit repositories against the Laravel API |
| "…isn't built yet" messages on tiles, menu, messaging, ratings and cancellation | The real screens |
| Offers arriving 2.5 s after a request, and an accepted errand stepping forward every 5 s (customer app) | Offers and status updates from the API over Reverb |
| Onboarding shown to everyone who is signed out | A DataStore flag, so it shows once per install |

## 7. Patulod rides (feature-flagged)

Passenger motorcycle rides are labelled **Patulod** in the app. They are behind `RIDES_ENABLED`: on in debug builds, off in release until transport authorization and insurance are verified. `-Ppatulod.rides=true|false` overrides it. With the flag off, release builds have no ride banner, no booking route and no ride requests on the rider feed.

| Screen | What it adds |
|---|---|
| Customer home | A black banner above the tiles: lime motorcycle disc, "Patulod", lime arrow |
| Book a ride | Pickup from saved places, destination from suggestions or a typed address (with its area: Baguio City or La Trinidad), a note, an optional suggested fare, and the safety line (one passenger, wear the helmet, check the plate). Button: "Find riders" |
| Offers (shared with errands) | Riders' quotes sorted by lowest fare, soonest or top rated. Tap a card to select it, then one "Accept Jun's offer · ₱70" button |
| Track ride | Ride wording; the floating card shows "arrives in", then the **plate number** at the kerb, then the destination. The customer confirms with "Slide to confirm you've arrived" |
| Rider feed | Ride requests show the pickup **area** as well as the destination area, because rides usually start at someone's home. "1 passenger" replaces the item count |
| Rider offer sheet | "Your fare", "At the pickup in 5/10/15/20 min", and a reminder to bring a spare helmet |

Rides reuse the errand lifecycle. For a ride, `picked_up_or_purchased` reads **Arrived** (the rider is at the pickup) and `delivering_or_in_progress` reads **Riding**.

## 8. Status → UI

| Status | Chip (customer / rider) | Rider's slide | Customer can |
|---|---|---|---|
| `open` | Open (Neutral) | — (feed card: "Make offer") | Compare offers (not built) |
| `assigned` | Assigned | "Slide when you head out" | Call, message |
| `on_the_way` | On the way | "…you've bought the items" / "…picked it up" | Call, message |
| `picked_up_or_purchased` | Bought / Picked up / Started / Arrived (ride) | "…heading to the drop-off" / "…your passenger is on board" | Call, message |
| `delivering_or_in_progress` | Delivering / In progress / Riding (ride) | "Slide to confirm it's done" / "…you've dropped them off" | **Slide to confirm it's done** / **…you've arrived** |
| `completed` | Done (black) | — | Rate the rider (not built) |
| `cancelled` / `expired` / `reported` | Neutral / Neutral / Alert | — | — |
