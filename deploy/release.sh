#!/usr/bin/env bash
# Runs on the server (as root) for each release that deploy/deploy.sh uploaded:
#
#   bash release.sh <release-name>
#
# Wires the release to the shared .env and storage, installs PHP dependencies,
# migrates, caches config and routes, then switches /var/www/patulod/current to
# it in one rename and restarts what holds old code. Keeps the last 5 releases.
set -euo pipefail

APP=/var/www/patulod
RELEASE=${1:?release name}
DIR="$APP/releases/$RELEASE"
as_web() { sudo -u www-data env HOME="$APP/shared" COMPOSER_HOME="$APP/shared/composer" "$@"; }

[ -d "$DIR/backend" ] || { echo "No release at $DIR" >&2; exit 1; }

cd "$DIR/backend"
rm -rf storage
ln -s "$APP/shared/storage" storage
ln -sfn "$APP/shared/.env" .env
chown -R www-data:www-data "$DIR"

as_web php8.4 /usr/local/bin/composer install --no-dev --optimize-autoloader --no-interaction --no-progress --quiet
as_web php8.4 artisan migrate --force
as_web php8.4 artisan db:seed --class=ServiceAreaSeeder --force
as_web php8.4 artisan config:cache
as_web php8.4 artisan route:cache
as_web php8.4 artisan event:cache
as_web php8.4 artisan view:cache

# The switch: one rename, so a request never sees half a release.
ln -sfn "$DIR" "$APP/current.next"
mv -Tf "$APP/current.next" "$APP/current"

systemctl reload php8.4-fpm
systemctl restart patulod-queue.service patulod-reverb.service

# Older releases beyond the last five go.
ls -1dt "$APP"/releases/*/ | tail -n +6 | xargs -r rm -rf

echo "Live: $RELEASE"
