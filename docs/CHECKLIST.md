# Deepak Caterers – Project Checklist

Last updated: 05-12-2026

Repos: `deepak-caterers-api` (Spring Boot) · `caterers-web` (React)
Full requirements: project doc *Deepak_Caterers_Requirements.md* · How it is built: [IMPLEMENTATION_NOTES.md](IMPLEMENTATION_NOTES.md)

## Chunks

| # | Chunk | Status |
|---|---|---|
| 1 | Foundation & theme – login, Menu Builder / Admin switch, maroon & navy themes, EN/GU/HI UI | ✅ Done |
| 2 | Menu master data – users, categories, dishes, function types, times, 3-language names, transliteration | ✅ Done |
| 3 | Menu Builder – orders, functions, dishes, choices, live, status, templates, live preview | ✅ Done |
| 4 | PDF in Gujarati / Hindi / English – constant front & back pages, saved PDF history | ✅ Done |
| 5 | Raw materials, recipes & calculator – units, groups, suppliers, rates, cost per plate, kitchen sheet | ✅ Done |
| 6 | Purchase list PDF (with / without prices) – **stock keeping dropped** | ✅ Done |
| 7 | Reports – next 7/30 days, upcoming functions, month by month, most-ordered dishes | ✅ Done |
| 8 | Go-live on AWS | ⏳ Next |

## Decisions

- No roles: every user can do everything.
- No stock keeping; no consumption-factor reduction (always full quantity).
- Kitchen sheet in Gujarati by default.
- Reports kept simple (no charts, no exports).

## Chunk 8 – Go-live

Decided: domain **deepakcaterers.site**, server off 11 PM – 7 AM. Website on Cloudflare, API on EC2 with Docker.
Setup guide: [deploy/README.md](../deploy/README.md).

Done by the owner:
- [x] AWS account, EC2 t3.small (Mumbai) with Docker, 2 GB swap, key-only SSH
- [x] Domain bought, DNS on Cloudflare, `api` → DuckDNS name updated by the server
- [x] Night stop / morning start schedules (to verify)

In code (PRs):
- [x] Docker image + compose (Caddy HTTPS, API, PostgreSQL, Gotenberg)
- [x] GitHub Actions: API → GHCR → EC2; website → Cloudflare
- [x] CORS for the separate API domain; night message on login

Still to do:
- [ ] Security group: 22, 80, 443 only
- [ ] Deploy SSH key, GitHub secrets, `~/caterers/.env` on the server
- [ ] Cloudflare API token + account ID in the web repo secrets
- [ ] Stop/start test: IP updates, site works again after 7 AM
- [ ] Budget alert; check Free vs Paid plan (Free closes after 6 months)
- [x] First deploy of website and API (12-Dec-2026), tested
- [x] Daily database backup → Google Drive (one file, replaced nightly); rclone set up
- [ ] Backup cron on the server (16:30 UTC = 10 PM IST)
- [ ] Real data check with the client, then the short Gujarati user guide

## Ideas for later (not planned)

- Combined purchase list for several orders
- Count only one dish of an "A / B" choice in raw materials
- Cost-per-plate and rate-trend reports, Excel export
