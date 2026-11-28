# Patulod Admin

The administrators' portal (stack.md §2): Vue 3 (Options API), Vuetify 3, Pinia and Vite. It covers:

- **Overview:** counts only: accounts, riders, and errands open, with a rider, and done, cancelled or expired in the last week. A lime card appears when riders wait for review or accounts cancel too often.
- **Riders:** the review queue, oldest first. Each application shows its three photos and the decision to make: approve, reject with a reason, suspend with a reason, or reinstate.
- **Errands:** find one by code, person or text, by status and category. Each shows both stops, the people, the timeline, offers, ratings and photos (each photo view is audited), and can be cancelled with a reason both sides see. The "Frequent cancellations" tab lists accounts that cancelled 3+ errands in 30 days, with their reasons.
- **Service areas:** switch Baguio City and La Trinidad on and off, and edit their GeoJSON boundaries.
- **Audit log:** every decision, photo view and area change.

## Run it

```powershell
cd admin-web
npm install
npm run dev        # http://localhost:5180, forwarding /api and /sanctum to the API on :8100
```

The API must be running (`php artisan serve --port=8100` in `../backend`). Sign in with an account made by `php artisan patulod:admin`: password first, then the code emailed to it. In development the code is in `backend/storage/logs/laravel.log`.

`PATULOD_API=http://host:port npm run dev` points the dev server at another API.

## How it authenticates

Sign-in sets a Laravel session cookie, and the portal sends Laravel's CSRF token back on every write. Both only work same-origin. In development the Vite proxy provides that. In production the built `dist/` is served at `/admin/` on the API's own host (komyuter.com/admin/; `vite build` uses that base), so the cookie is same-origin. See `deploy/`.

## Optional: boundary previews

Put a Mapbox public token in `admin-web/.env.local` as `VITE_MAPBOX_TOKEN=pk.…` to show each service area on a map. Restrict that token to the portal's URL in the Mapbox console, because a web token is visible to anyone who opens the page.

## Versions

npm resolved newer majors than stack.md names: Pinia 4, vue-router 5 and Vite 8, alongside Vuetify 3. The Options-API helpers used here (`mapState`, `mapActions`, `mapStores`) are unchanged in these versions.
