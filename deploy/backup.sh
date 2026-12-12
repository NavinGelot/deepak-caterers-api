#!/usr/bin/env bash
# Daily database backup → Google Drive (rclone): one file, caterers_latest.dump, replaced every night. Run by cron on the server, see deploy/README.md.
# Everything (orders, recipes, saved PDFs, constant pages) is in the database, so one dump covers it all.
set -euo pipefail

cd "$(dirname "$0")"                                  # ~/caterers (docker-compose.yml lives here)
DIR="$HOME/caterers/backups"
REMOTE="${BACKUP_REMOTE:-gdrive:DeepakCaterers/backups}"
LATEST="caterers_latest.dump"   # only this one file is kept on Drive, replaced every night
KEEP_LOCAL=2                    # newest dated copies kept on the server (not on Drive)

mkdir -p "$DIR"
file="$DIR/caterers_$(TZ=Asia/Kolkata date +%Y-%m-%d_%H%M).dump"

# Custom format = already compressed; restore with pg_restore (see README)
docker compose exec -T db pg_dump -U caterers -Fc caterers > "$file.part"
[ -s "$file.part" ] || { echo "$(date -Is) backup FAILED: empty dump"; rm -f "$file.part"; exit 1; }
mv "$file.part" "$file"

# Replaced copies are deleted for good, not moved to Drive's trash (trash still uses storage)
export RCLONE_DRIVE_USE_TRASH=false

# Upload under a temporary name first, then swap: if the upload breaks, yesterday's copy is untouched
rclone copyto "$file" "$REMOTE/$LATEST.new"
rclone moveto "$REMOTE/$LATEST.new" "$REMOTE/$LATEST"
rclone delete --exclude "$LATEST" "$REMOTE"     # remove anything else (e.g. older dated copies)
# keep only the newest $KEEP_LOCAL copies on the server (names sort by date)
ls -1 "$DIR"/caterers_*.dump | sort -r | tail -n +"$((KEEP_LOCAL + 1))" | xargs -r rm -f

echo "$(date -Is) backup ok: $(basename "$file") ($(du -h "$file" | cut -f1))"
