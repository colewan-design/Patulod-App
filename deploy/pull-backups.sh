#!/usr/bin/env bash
# Copies the server's nightly Patulod backups to this machine, so a copy lives
# off the server. Run from Git Bash; a Windows scheduled task ("Patulod backup
# copy") runs it daily:
#
#   deploy/pull-backups.sh [ssh-host] [folder]   # defaults: omaykan, ~/Backups/patulod
#
# Copies the nights that aren't here yet, checks each against its checksums
# before keeping it, and keeps 30 nights. The files hold personal data (rider
# documents, addresses, messages): keep the folder off shared or synced drives.
set -euo pipefail

# The scheduled task runs without a window, which leaves standard input closed;
# sha256sum then fails with "Bad file descriptor". Give everything an empty one.
exec </dev/null

# Windows records the task as successful whatever happens here, so a failure
# says so in the log and in a desktop notification.
failed() {
    echo "$(date -Is) FAILED (exit $1): no new backups were kept" >&2
    powershell.exe -NoProfile -Command "Add-Type -AssemblyName System.Windows.Forms, System.Drawing; \$n = New-Object System.Windows.Forms.NotifyIcon; \$n.Icon = [System.Drawing.SystemIcons]::Warning; \$n.Visible = \$true; \$n.ShowBalloonTip(10000, 'Komyuter backup copy failed', 'See pull.log in Backups\\patulod.', 'Warning'); Start-Sleep 10; \$n.Dispose()" >/dev/null 2>&1 || true
}
trap 'code=$?; [ "$code" -eq 0 ] || failed "$code"' EXIT

HOST=${1:-omaykan}
LOCAL=${2:-$HOME/Backups/patulod}
REMOTE=/var/backups/patulod
KEEP_DAYS=30

mkdir -p "$LOCAL/incoming"
cd "$LOCAL"

SUMS=$(ssh -o BatchMode=yes "$HOST" "cd $REMOTE && ls -1 | grep '^patulod-.*\.sha256\$' || true")
pulled=0
for sums in $SUMS; do
    [ -f "$sums" ] && continue
    stamp=${sums#patulod-}
    stamp=${stamp%.sha256}
    rm -f incoming/*
    scp -q -p -o BatchMode=yes \
        "$HOST:$REMOTE/patulod-db-$stamp.dump" \
        "$HOST:$REMOTE/patulod-files-$stamp.tar.zst" \
        "$HOST:$REMOTE/$sums" incoming/
    (cd incoming && sha256sum --quiet -c "$sums")
    # The checksum file goes last: its presence marks a complete night.
    mv "incoming/patulod-db-$stamp.dump" "incoming/patulod-files-$stamp.tar.zst" .
    mv "incoming/$sums" .
    pulled=$((pulled + 1))
done
rmdir incoming 2>/dev/null || true

# scp -p kept the server's times, so this counts from the night of the backup.
find . -maxdepth 1 -name 'patulod-*' -mtime "+$KEEP_DAYS" -delete

echo "$(date -Is) pulled $pulled new backup(s) into $LOCAL; newest: $(ls -1 patulod-*.sha256 2>/dev/null | tail -1)"
