#!/usr/bin/env bash
# Daily database backup → Google Drive (rclone). Run by cron on the server, see deploy/README.md.
# Everything (orders, recipes, saved PDFs, constant pages) is in the database, so one dump covers it all.
set -euo pipefail

cd "$(dirname "$0")"                                  # ~/caterers (docker-compose.yml lives here)
DIR="$HOME/caterers/backups"
REMOTE="${BACKUP_REMOTE:-gdrive:DeepakCaterers/backups}"
KEEP_LOCAL_DAYS=7
KEEP_REMOTE_DAYS=30

mkdir -p "$DIR"
file="$DIR/caterers_$(TZ=Asia/Kolkata date +%Y-%m-%d_%H%M).dump"

# Custom format = already compressed; restore with pg_restore (see README)
docker compose exec -T db pg_dump -U caterers -Fc caterers > "$file.part"
[ -s "$file.part" ] || { echo "$(date -Is) backup FAILED: empty dump"; rm -f "$file.part"; exit 1; }
mv "$file.part" "$file"

rclone copy "$file" "$REMOTE"
rclone delete --min-age "${KEEP_REMOTE_DAYS}d" "$REMOTE"
find "$DIR" -name 'caterers_*.dump' -mtime +"$KEEP_LOCAL_DAYS" -delete

echo "$(date -Is) backup ok: $(basename "$file") ($(du -h "$file" | cut -f1))"
