# Deploy (EC2 + GitHub Actions)

Setup steps. For how the live system runs (server, DNS, costs, known problems) see [docs/OPERATIONS.md](../docs/OPERATIONS.md).

A push to `main` runs `.github/workflows/deploy.yml`:
1. GitHub runs all tests and builds the jar, then a Docker image → `ghcr.io/navingelot/deepak-caterers-api` (tags `latest` and the commit).
2. It copies `docker-compose.yml` + `Caddyfile` to `~/caterers` on the server, pulls the image and restarts.
3. It waits until `https://api.deepakcaterers.site/api/actuator/health` says UP.

The server is **off 11 PM – 7 AM IST**. A deploy then fails at "Check server is on" – re-run it after 7 AM (Actions → Deploy API → Re-run).

| Container | Job | Reachable from |
|---|---|---|
| `caddy` | HTTPS (Let's Encrypt, automatic) → backend | internet, ports 80 / 443 |
| `backend` | Spring Boot (port 8080) | caddy only |
| `db` | PostgreSQL 16, volume `pgdata` | backend only |
| `gotenberg` | Chromium for menu PDFs | backend only |

## One-time setup

### 1. Security group (EC2 → instance → Security)
Inbound: **22, 80, 443** from anywhere. Nothing else (no 8080, 5432, 3000).
22 stays open because GitHub's runners have changing addresses; login is key-only.
Port 80 is needed by Caddy to get the certificate.

### 2. Docker without sudo
```bash
ssh deepak
sudo usermod -aG docker ubuntu     # then log out and in again
docker ps                          # must work without sudo
```

### 3. A deploy-only SSH key (on your laptop, not the personal .pem)
```bash
ssh-keygen -t ed25519 -N "" -C github-deploy -f ~/.ssh/deepak_deploy
ssh deepak 'cat >> ~/.ssh/authorized_keys' < ~/.ssh/deepak_deploy.pub
ssh-keyscan -t ed25519 deepak-caterers.duckdns.org      # output = SSH_KNOWN_HOSTS
```

### 4. GitHub secrets (repo → Settings → Secrets and variables → Actions)
| Secret | Value |
|---|---|
| `SSH_HOST` | `deepak-caterers.duckdns.org` |
| `SSH_USER` | `ubuntu` |
| `SSH_PRIVATE_KEY` | whole content of `~/.ssh/deepak_deploy` |
| `SSH_KNOWN_HOSTS` | the `ssh-keyscan` line |

No registry secret is needed: the workflow logs the server in to GHCR with its own short-lived token for each pull.

### 5. Server secrets
```bash
ssh deepak
mkdir -p ~/caterers && cd ~/caterers
nano .env          # paste deploy/.env.example and fill in
chmod 600 .env
```
Use `openssl rand -base64 24` for `DB_PASSWORD` and `openssl rand -base64 48` for `APP_JWT_SECRET`.
**Never change `DB_PASSWORD` after the first start** – the database keeps the first one.

### 6. DNS (Cloudflare)
`api` CNAME → `deepak-caterers.duckdns.org`, **DNS only** (grey cloud), so Caddy can get its certificate.
The DuckDNS cron on the server must also run at boot: `@reboot sleep 30 && ~/duckdns.sh`.

### 7. First deploy
GitHub → Actions → **Deploy API** → Run workflow. The first start creates the login from `APP_ADMIN_*`.

## Daily backup to Google Drive

`backup.sh` (copied to `~/caterers` by every deploy) dumps the whole database (orders, recipes, saved PDFs,
constant pages) and uploads it to Google Drive → `DeepakCaterers/backups/caterers_latest.dump`. **Only that one file
is kept on Drive** and it is replaced every night, so Drive does not grow. The server keeps only the
**2 newest** dated copies in `~/caterers/backups`.
Runs at **10:00 PM IST**, before the 11 PM shutdown.

### One-time setup
1. **Install rclone** on the server and on your laptop (the laptop is only needed once, to sign in to Google):
   ```bash
   sudo apt install -y rclone
   ```
2. **On the server**, create the Google Drive connection:
   ```bash
   ssh deepak
   rclone config
   ```
   Answer: `n` (new remote) → name **`gdrive`** → storage **`drive`** → client_id / client_secret: Enter (empty) →
   scope: **`drive.file`** (only files rclone creates; it can't see the rest of your Drive) →
   service_account_file: Enter → advanced config: `n` → **use web browser / auto config: `n`** (the server has no browser).
   It prints a command like `rclone authorize "drive" "eyJ..."`.
3. **On your laptop**, run that exact command. A browser opens: sign in to the Google account that should keep the backups
   and allow access. The laptop prints a token – copy it and paste it into the server at `config_token>`.
   Then: shared drive `n` → keep this remote `y` → quit `q`.
4. **Test** (on the server):
   ```bash
   ~/caterers/backup.sh            # prints "backup ok: caterers_….dump"
   rclone ls gdrive:DeepakCaterers/backups
   ```
   You should also see the file in Google Drive → DeepakCaterers → backups.
5. **Schedule it daily.** The server clock is UTC, so 10:00 PM IST = 16:30 UTC:
   ```bash
   crontab -e
   # add this line:
   30 16 * * * $HOME/caterers/backup.sh >> $HOME/caterers/backups/backup.log 2>&1
   ```
   Check later with `tail ~/caterers/backups/backup.log`.

### Restore (only when needed)
Use `caterers_latest.dump` from Drive, or an older dated copy from `~/caterers/backups`, then on the server:
```bash
cd ~/caterers
docker compose stop backend
docker compose exec -T db pg_restore -U caterers -d caterers --clean --if-exists < backups/caterers_YYYY-MM-DD_HHMM.dump
docker compose start backend
```
This replaces **all** current data with the backup.

## Everyday commands (on the server)
```bash
cd ~/caterers
alias dc='docker compose --env-file .env --env-file image.env'
dc ps                      # what is running
dc logs -f backend         # API log
dc restart backend
dc exec db psql -U caterers caterers
```
`image.env` holds the image of the last deploy, so a manual `dc up -d` keeps that version.
