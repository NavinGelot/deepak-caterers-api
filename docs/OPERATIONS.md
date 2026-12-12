# Operations – how the live system runs

Everything about the production setup, in one place. Start here in a new thread.
No secrets in this file (the repo is public): passwords and tokens live only in GitHub secrets and `~/caterers/.env` on the server.
Account-specific details (AWS account ID, IAM user, local key path) are in the owner's private project doc.

Live since **12-Dec-2026**.

## 1. What runs where

| URL | What | Hosted on | Deployed by |
|---|---|---|---|
| https://deepakcaterers.site (+ `www`) | React website | Cloudflare Workers Static Assets | push to `caterers-web` `master` |
| https://api.deepakcaterers.site/api/... | Spring Boot API | AWS EC2 (Mumbai), Docker Compose | push to `deepak-caterers-api` `main` |

```
Browser ──► Cloudflare (website files)
   │
   └──► api.deepakcaterers.site ──► EC2 :443 Caddy ──► backend :8080 ──► db (PostgreSQL 16)
                                                          └──────────► gotenberg (PDF)
```

- The website and API are on **different domains** → the API allows the site via CORS (`APP_CORS_ALLOWED_ORIGINS`),
  and exposes `Content-Disposition` so downloads keep their file name.
- The website's API address is fixed at build time: `caterers-web/.env.production` → `VITE_API_URL`.

## 2. Server

| | |
|---|---|
| Cloud | AWS, region **ap-south-1 (Mumbai)** |
| Instance | EC2 **t3.small** (2 vCPU, 2 GB, x86_64), CPU credits: set to **Standard** |
| OS | Ubuntu 26.04 LTS, 20 GB disk, 2 GB swap, clock **UTC** |
| Software | Docker + Docker Compose |
| Login | user `ubuntu`, SSH key only (owner's laptop shortcut: `ssh deepak`) |
| Open ports | 22 (SSH, needed by GitHub Actions), 80 and 443 (Caddy). Nothing else |
| Public IP | **changes on every start** (no Elastic IP) |
| Host name | `deepak-caterers.duckdns.org`, kept up to date by `~/duckdns.sh` (cron) |

### Working hours
The server is **stopped 11 PM – 7 AM IST** by EventBridge Scheduler (stop `0 23 * * ? *`, start `0 7 * * ? *`, Asia/Kolkata),
role `ec2-scheduler-role`. Containers have `restart: unless-stopped`, so everything comes back by itself after 7 AM.
At night the website still opens, but login says "server works 7 AM – 11 PM".

### Files on the server (`/home/ubuntu`)
| Path | What | Who writes it |
|---|---|---|
| `caterers/docker-compose.yml`, `caterers/Caddyfile`, `caterers/backup.sh` | copies of `deploy/*` | every API deploy |
| `caterers/.env` | secrets (DB password, JWT secret, first admin, domains) – `chmod 600` | owner, once (from `deploy/.env.example`) |
| `caterers/image.env` | image of the last deploy (`API_IMAGE=...:<sha>`) | every API deploy |
| `caterers/backups/` | 2 newest database dumps + `backup.log` | `backup.sh` |
| `duckdns.sh` | updates the DuckDNS IP | owner |
| `.config/rclone/rclone.conf` | Google Drive sign-in for backups | `rclone config` |

### Docker containers (`~/caterers/docker-compose.yml`)
| Service | Image | Ports | Data |
|---|---|---|---|
| `caddy` | `caddy:2-alpine` | 80, 443 | volume `caddy-data` (HTTPS certificates – keep it) |
| `backend` | `ghcr.io/navingelot/deepak-caterers-api:<sha>` | internal 8080 | – |
| `db` | `postgres:16-alpine` | none | volume `pgdata` (**all app data**) |
| `gotenberg` | `gotenberg/gotenberg:8` | internal 3000 | – |

`backend` runs with `-Xmx512m`, profile `prod`, `TZ=Asia/Kolkata`.

### Crontab (`crontab -l`)
```
@reboot sleep 30 && /home/ubuntu/duckdns.sh >/dev/null
*/5 * * * * /home/ubuntu/duckdns.sh >/dev/null
30 16 * * * $HOME/caterers/backup.sh >> $HOME/caterers/backups/backup.log 2>&1
```
16:30 UTC = 10:00 PM IST (server clock is UTC).

## 3. Domain and DNS

| | |
|---|---|
| Domain | `deepakcaterers.site`, bought at **Spaceship** (renew yearly; first year in the website price, then ≈ ₹1,000–2,000/yr) |
| DNS | **Cloudflare** (free plan), nameservers set at Spaceship |
| `api` | CNAME → `deepak-caterers.duckdns.org`, **DNS only** (grey cloud) so Caddy can get its certificate |
| `@` and `www` | created by `wrangler deploy` (custom domains of the Worker) – don't add them by hand |

## 4. Deploys (GitHub Actions)

### API – `deepak-caterers-api/.github/workflows/deploy.yml`, on push to `main` (or Run workflow)
1. `./gradlew build` (all tests) on GitHub.
2. Docker image → GHCR `ghcr.io/navingelot/deepak-caterers-api` (tags `<sha>` and `latest`).
3. SSH to the server, copy `deploy/docker-compose.yml`, `Caddyfile`, `backup.sh` to `~/caterers`.
4. Server logs in to GHCR with the run's short-lived token, `docker compose pull`, `up -d`.
5. Waits until https://api.deepakcaterers.site/api/actuator/health says UP.

Secrets (repo `deepak-caterers-api`): `SSH_HOST` (= DuckDNS name), `SSH_USER` (`ubuntu`),
`SSH_PRIVATE_KEY` (deploy-only key, `~/.ssh/caterers_deploy` on the owner's laptop), `SSH_KNOWN_HOSTS`.

### Website – `caterers-web/.github/workflows/deploy.yml`, on push to `master`
`npm ci` → `eslint` → `npm run build` → `wrangler deploy` (config `caterers-web/wrangler.jsonc`, SPA fallback).
Secrets (repo `caterers-web`): `CLOUDFLARE_API_TOKEN` (template "Edit Cloudflare Workers"), `CLOUDFLARE_ACCOUNT_ID`.

Deploy order when both change: API first (wait for green), then website.

## 5. Backup

- `~/caterers/backup.sh`, every night 10:00 PM IST (before the 11 PM stop).
- `pg_dump -Fc` of the whole database – orders, recipes, saved PDFs and constant pages are all in the database, so this is everything.
- Google Drive (rclone remote `gdrive`, scope `drive.file`): **one file** `DeepakCaterers/backups/caterers_latest.dump`, replaced every night
  (uploaded as `.new`, then swapped; old copy deleted without trash). Size ≈ 2.6 MB.
- Server: the **2 newest** dated dumps in `~/caterers/backups`.
- Check: `tail ~/caterers/backups/backup.log` → `backup ok: ...`.

**Restore** (replaces all current data):
```bash
cd ~/caterers
docker compose stop backend
docker compose exec -T db pg_restore -U caterers -d caterers --clean --if-exists < backups/caterers_latest.dump
docker compose start backend
```
(Download `caterers_latest.dump` from Drive first if the server copy is gone.)

**Move to a new server:** set it up as in [deploy/README.md](../deploy/README.md), create `.env` with the **same `APP_JWT_SECRET`**
(or everyone just logs in again) and any new `DB_PASSWORD`, deploy once, then restore the dump as above.

## 6. Costs (Dec 2026)

| Item | ≈ per month |
|---|---|
| EC2 t3.small, 16 h/day (≈ $0.0224/hr) | $10.75 |
| Public IPv4 while running ($0.005/hr) | $2.40 |
| 20 GB disk | $2 |
| Cloudflare, GitHub Actions, GHCR, Google Drive | $0 |
| **Total** | **≈ $15** (≈ ₹1,300) |

- New AWS account on the **Free plan with $120 credits** → covers ≈ 6 months.
- **The Free plan account closes after 6 months** (around June 2027). Before that: upgrade to the Paid plan, or move – the backup makes moving easy.
- Budget alert: $20/month, email at 80 %.

## 7. Everyday commands (server)
```bash
ssh deepak
cd ~/caterers
alias dc='docker compose --env-file .env --env-file image.env'
dc ps                       # what is running
dc logs -f backend          # API log (also: caddy, db, gotenberg)
dc restart backend
dc exec db psql -U caterers caterers
free -h; df -h /            # memory and disk
```

## 8. Problems seen and fixes

| Symptom | Cause | Fix |
|---|---|---|
| API deploy fails at "Check server is on" | server is off (11 PM – 7 AM) | re-run the workflow after 7 AM |
| API build fails, Maven `429 Too Many Requests` | Maven Central rate-limits GitHub runners | Re-run failed jobs (worked on 2nd try) |
| Website deploy: "necessary to set a CLOUDFLARE_API_TOKEN" | secret missing in **caterers-web** repo (secrets are per repo) | add both `CLOUDFLARE_*` as repository secrets there |
| Website deploy fails on custom domain | an old `@` / `www` DNS record exists | delete it in Cloudflare DNS, re-run |
| `backup.sh`: "empty token found … rclone config reconnect" | Google sign-in not finished | `rclone config reconnect gdrive:` → auto config `n` → run the shown `rclone authorize ...` on the laptop → paste token |
| "PDF service not available" | `gotenberg` container down | `dc ps`, `dc up -d gotenberg` |
| Site works, login says server not reachable (daytime) | API down or IP not updated | `ssh deepak` → `dc ps`; check `~/duckdns.sh` ran (`crontab -l`) |
| HTTPS error on api. | Caddy couldn't get a certificate | port 80 open? `api` record DNS only? `dc logs caddy` |

## 9. Open items
See [CHECKLIST.md](CHECKLIST.md) → Chunk 8.
