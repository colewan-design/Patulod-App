# Komyuter Website

Public launch website for Komyuter, built with React and Vite.

## Run locally

```powershell
npm install
npm run dev
```

## Production build

```powershell
npm run build
```

The customer and rider buttons lead to `/download`, which offers both apps as APKs. `deploy/publish-apps.sh` builds and uploads them and writes `src/apps.json` and `public/app-version.json`, which the installed customer app reads to offer updates.
