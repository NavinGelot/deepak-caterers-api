# Deploy (EC2 + GitHub Actions)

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
