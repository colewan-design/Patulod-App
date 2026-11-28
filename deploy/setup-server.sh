#!/usr/bin/env bash
# One-time (and safe to re-run) server setup for Patulod on komyuter.com.
# Run as root on the server from a copy of this deploy/ folder:
#
#   bash setup-server.sh
#
# It installs PHP 8.4's PostgreSQL driver, makes the database and the
# /var/www/patulod layout, writes shared/.env with fresh secrets (only if there
# isn't one), and installs the FPM pool, systemd units, cron entry, log
# rotation and the nightly backup scripts. It never touches nginx: switching komyuter.com over is a separate,
# deliberate step (see the end of this file).
set -euo pipefail
cd "$(dirname "$0")"

APP=/var/www/patulod

echo "== PHP 8.4 PostgreSQL and Redis drivers"
if ! php8.4 -m | grep -qi '^pdo_pgsql$' || ! php8.4 -m | grep -qi '^redis$'; then
    # The ondrej PPA has relabelled itself "deprecated", which makes a plain
    # apt-get update stop; the package lists already on the server are enough.
    apt-get install -y -qq php8.4-pgsql php8.4-redis || {
        apt-get update -qq --allow-releaseinfo-change
        apt-get install -y -qq php8.4-pgsql php8.4-redis
    }
fi

echo "== Database"
if ! sudo -u postgres psql -Atc "select 1 from pg_roles where rolname = 'patulod'" | grep -q 1; then
    DB_PASSWORD=$(openssl rand -hex 24)
    sudo -u postgres psql -qc "create role patulod login password '$DB_PASSWORD'"
else
    DB_PASSWORD=""
fi
if ! sudo -u postgres psql -Atc "select 1 from pg_database where datname = 'patulod'" | grep -q 1; then
    sudo -u postgres createdb -O patulod patulod
fi

echo "== Folders"
mkdir -p "$APP/releases" "$APP/shared/composer" \
    "$APP/shared/storage/app/private" "$APP/shared/storage/app/public" \
    "$APP/shared/storage/framework/cache/data" "$APP/shared/storage/framework/sessions" \
    "$APP/shared/storage/framework/views" "$APP/shared/storage/logs"
touch /var/log/patulod-schedule.log

echo "== shared/.env"
if [ ! -f "$APP/shared/.env" ]; then
    if [ -z "$DB_PASSWORD" ]; then
        echo "The patulod database role already exists but there is no .env: set DB_PASSWORD by hand." >&2
        exit 1
    fi
    sed -e "s|^APP_KEY=__GENERATED__|APP_KEY=base64:$(openssl rand -base64 32)|" \
        -e "s|^DB_PASSWORD=__GENERATED__|DB_PASSWORD=$DB_PASSWORD|" \
        -e "s|^REVERB_APP_ID=__GENERATED__|REVERB_APP_ID=$(shuf -i 100000-999999 -n 1)|" \
        -e "s|^REVERB_APP_KEY=__GENERATED__|REVERB_APP_KEY=$(openssl rand -hex 16)|" \
        -e "s|^REVERB_APP_SECRET=__GENERATED__|REVERB_APP_SECRET=$(openssl rand -hex 24)|" \
        env.production > "$APP/shared/.env"
    chmod 640 "$APP/shared/.env"
fi
chown -R www-data:www-data "$APP/shared" /var/log/patulod-schedule.log
chown root:www-data "$APP/shared/.env"

echo "== PHP-FPM pool, services, cron, log rotation"
install -m 644 php/patulod.conf /etc/php/8.4/fpm/pool.d/patulod.conf
php-fpm8.4 -t
systemctl reload php8.4-fpm
install -m 644 systemd/patulod-queue.service systemd/patulod-reverb.service /etc/systemd/system/
systemctl daemon-reload
systemctl enable patulod-queue.service patulod-reverb.service
install -m 644 cron/patulod /etc/cron.d/patulod
install -m 644 logrotate/patulod /etc/logrotate.d/patulod

echo "== Nightly backups (run at 03:15 PHT; copy them off with deploy/pull-backups.sh)"
install -m 755 backup/patulod-backup.sh /usr/local/bin/patulod-backup
install -m 755 backup/patulod-restore-check.sh /usr/local/bin/patulod-restore-check
install -d -m 700 /var/backups/patulod
touch /var/log/patulod-backup.log

echo "Done. Ship a release with deploy/deploy.sh, then switch the site over."

# Switching komyuter.com to Patulod (once, after the first release is live):
#   mkdir -p /root/komyuter-nuxt-backup
#   cp /etc/nginx/sites-available/komyuter /root/komyuter-nuxt-backup/nginx-komyuter
#   install -m 644 nginx/komyuter.com.conf /etc/nginx/sites-available/komyuter
#   nginx -t && systemctl reload nginx
#   systemctl disable --now komyuter-nuxt.service
# Undo: copy the backup back, reload nginx, systemctl enable --now komyuter-nuxt.
