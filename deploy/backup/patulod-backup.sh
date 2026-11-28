#!/usr/bin/env bash
# Nightly backup of Patulod's production data. Installed as
# /usr/local/bin/patulod-backup by setup-server.sh and run as root from
# /etc/cron.d/patulod.
#
# Each run writes three files into /var/backups/patulod (readable by root only):
#
#   patulod-db-<stamp>.dump         the database (pg_dump custom format, compressed;
#                                   load it with pg_restore)
#   patulod-files-<stamp>.tar.zst   storage/app: rider documents, errand photos,
#                                   profile photos
#   patulod-<stamp>.sha256          checksums of the two, for copies made elsewhere
#
# and keeps 14 nights. deploy/pull-backups.sh copies them off the server, and
# patulod-restore-check proves the newest one loads.
#
# shared/.env is deliberately left out so the copies hold no secrets; nothing in
# the database is encrypted with APP_KEY, so a restore doesn't need it.
set -euo pipefail
umask 077

DEST=/var/backups/patulod
STORAGE=/var/www/patulod/shared/storage
KEEP_DAYS=14

mkdir -p "$DEST"
chmod 700 "$DEST"
STAMP=$(date -u +%Y%m%d-%H%M%S)
DB="patulod-db-$STAMP.dump"
FILES="patulod-files-$STAMP.tar.zst"
cd "$DEST"

# pg_dump reads in one snapshot without blocking the live site. root's shell
# writes the file, so the postgres user never needs access to this folder.
runuser -u postgres -- pg_dump --format=custom patulod > "$DB.partial"
# A dump that pg_restore can't list is no backup.
pg_restore --list "$DB.partial" > /dev/null

tar --zstd -C "$STORAGE" -cf "$FILES.partial" app

# Only complete files get their real names, so a failed night can never leave
# a truncated file that looks like a good backup.
mv "$DB.partial" "$DB"
mv "$FILES.partial" "$FILES"
sha256sum "$DB" "$FILES" > "patulod-$STAMP.sha256"

find "$DEST" -maxdepth 1 -name 'patulod-*' ! -name '*.partial' -mtime "+$KEEP_DAYS" -delete
find "$DEST" -maxdepth 1 -name '*.partial' -mtime +1 -delete

echo "$(date -Is) backup ok: $STAMP (database $(du -h "$DB" | cut -f1), files $(du -h "$FILES" | cut -f1))"
