#!/usr/bin/env bash
# Ships the committed HEAD to komyuter.com. Run from Git Bash on the dev machine:
#
#   deploy/deploy.sh [ssh-host]      # default host: the "omaykan" entry in ~/.ssh/config
#
# Builds the website and the admin portal and packs backend/, all exactly as committed
# (no .env, no vendor, no local storage), uploads it as a new release folder,
# and runs deploy/release.sh there. The server must have been set up once with
# deploy/setup-server.sh.
set -euo pipefail

HOST=${1:-omaykan}
cd "$(git rev-parse --show-toplevel)"

if [ -n "$(git status --porcelain -- backend website admin-web deploy)" ]; then
    echo "Commit (or stash) your changes first: a deploy ships what is committed." >&2
    exit 1
fi

RELEASE="$(date -u +%Y%m%d%H%M%S)-$(git rev-parse --short HEAD)"
STAGE=$(mktemp -d)
trap 'rm -rf "$STAGE"' EXIT

# Built from a clean copy of HEAD, not the working folders: it ships exactly
# what is committed, and a dev server running there (which locks files that
# npm ci would delete on Windows) is left alone. Ignored .env.local files, if
# any, come along for the build.
echo "== Building the website and the admin portal"
mkdir -p "$STAGE/src" "$STAGE/pack"
git archive HEAD website admin-web | tar -x -C "$STAGE/src"
for app in website admin-web; do
    if [ -f "$app/.env.local" ]; then cp "$app/.env.local" "$STAGE/src/$app/"; fi
    (cd "$STAGE/src/$app" && rm -rf node_modules dist && npm ci --no-audit --no-fund --silent && npm run build --silent)
done

echo "== Packing $RELEASE"
git archive HEAD backend | tar -x -C "$STAGE/pack"
cp -r "$STAGE/src/website/dist" "$STAGE/pack/web"
cp -r "$STAGE/src/admin-web/dist" "$STAGE/pack/admin"

echo "== Uploading"
tar -czf - -C "$STAGE/pack" . | ssh "$HOST" "mkdir -p /var/www/patulod/releases/$RELEASE && tar -xzf - -C /var/www/patulod/releases/$RELEASE"

echo "== Releasing"
ssh "$HOST" "bash -s -- $RELEASE" < deploy/release.sh

echo "== Checking"
CODE=$(curl -s -o /dev/null -w '%{http_code}' https://komyuter.com/up || true)
echo "https://komyuter.com/up: $CODE"
if [ "$CODE" != "200" ]; then
    echo "The health check failed: see /var/log/nginx/patulod.error.log and storage/logs on the server." >&2
    exit 1
fi
