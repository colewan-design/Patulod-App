#!/usr/bin/env bash
# Proves a backup loads. Installed as /usr/local/bin/patulod-restore-check by
# setup-server.sh; cron runs it weekly, and it can be run by hand (as root):
#
#   patulod-restore-check [stamp]     # default: the newest backup
#
# It checks the checksums, restores the database dump into a scratch database
# (patulod_restore_check, dropped again at the end), compares it table by table
# with the live database, and reads the whole files archive. It exits non-zero
# if anything fails to load or a live table is missing from the restore. Row
# counts that differ are only reported: the live site keeps changing after the
# backup was taken.
set -euo pipefail

DEST=/var/backups/patulod
STORAGE=/var/www/patulod/shared/storage
SCRATCH=patulod_restore_check

cd "$DEST"
STAMP=${1:-$(ls -1 patulod-*.sha256 2>/dev/null | sed -e 's/^patulod-//' -e 's/\.sha256$//' | sort | tail -1)}
[ -n "$STAMP" ] || { echo "No backups in $DEST" >&2; exit 1; }
DB="patulod-db-$STAMP.dump"
FILES="patulod-files-$STAMP.tar.zst"

as_postgres() { runuser -u postgres -- "$@"; }
drop_scratch() { as_postgres env PGOPTIONS='-c client_min_messages=warning' dropdb --if-exists "$SCRATCH"; }
trap drop_scratch EXIT

# Exact row counts of every table in a database, as "table|rows", in C order for join.
row_counts() {
    as_postgres psql -X -At -d "$1" -c "
        select table_name,
               (xpath('/row/n/text()', query_to_xml(format('select count(*) as n from %I.%I', table_schema, table_name), false, true, '')))[1]::text
        from information_schema.tables
        where table_schema = 'public' and table_type = 'BASE TABLE'" | LC_ALL=C sort
}

echo "== Backup $STAMP"
sha256sum --quiet -c "patulod-$STAMP.sha256"
echo "checksums ok"

echo "== Database"
drop_scratch
as_postgres createdb "$SCRATCH"
# pg_restore reads the dump from root's shell, so the postgres user never needs
# access to the backup folder.
as_postgres pg_restore --no-owner --no-privileges --exit-on-error --single-transaction -d "$SCRATCH" < "$DB"

LIVE=$(mktemp)
RESTORED=$(mktemp)
LISTING=$(mktemp)
trap 'rm -f "$LIVE" "$RESTORED" "$LISTING"; drop_scratch' EXIT
row_counts patulod > "$LIVE"
row_counts "$SCRATCH" > "$RESTORED"

printf '%-28s %10s %10s\n' table live restored
LC_ALL=C join -t '|' -a 1 -a 2 -e '-' -o 0,1.2,2.2 "$LIVE" "$RESTORED" |
    while IFS='|' read -r table live restored; do
        note=""
        [ "$live" = "$restored" ] || note="  (changed since the backup)"
        [ "$restored" != "-" ] || note="  MISSING FROM THE BACKUP"
        printf '%-28s %10s %10s%s\n' "$table" "$live" "$restored" "$note"
    done

MISSING=$(LC_ALL=C join -t '|' -v 1 "$LIVE" "$RESTORED" | cut -d '|' -f 1)
if [ -n "$MISSING" ]; then
    echo "Live tables missing from the backup: $MISSING" >&2
    exit 1
fi
echo "latest migration in the backup: $(as_postgres psql -X -At -d "$SCRATCH" -c 'select migration from migrations order by id desc limit 1')"

echo "== Files"
# Listing decompresses the whole archive, so a damaged one fails here.
tar --zstd -tf "$FILES" > "$LISTING"
IN_ARCHIVE=$(grep -vc '/$' "$LISTING" || true)
LIVE_FILES=$(find "$STORAGE/app" -type f | wc -l)
echo "files in the archive: $IN_ARCHIVE (live now: $LIVE_FILES)"

echo "$(date -Is) restore check ok: $STAMP"
