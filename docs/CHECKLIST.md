# Deepak Caterers – Project Checklist

Last updated: 12-12-2026

Repos: `deepak-caterers-api` (Spring Boot) · `caterers-web` (React)
Full requirements: project doc *Deepak_Caterers_Requirements.md*

**New thread? Read in this order:**
1. this checklist – status and what's left
2. [OPERATIONS.md](OPERATIONS.md) – live setup: server, DNS, deploys, backup, costs, fixes
3. [IMPLEMENTATION_NOTES.md](IMPLEMENTATION_NOTES.md) – how the code is built, per chunk
4. [../deploy/README.md](../deploy/README.md) – step-by-step server setup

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
| 8 | Go-live – website on Cloudflare, API on AWS EC2, auto-deploy, daily backup | 🟢 Live 12-12-2026, finishing |

## Decisions

- No roles: every user can do everything.
- No stock keeping; no consumption-factor reduction (always full quantity).
- Kitchen sheet in Gujarati by default.
- Reports kept simple (no charts, no exports).

## Chunk 8 – Go-live

Live since 12-12-2026: https://deepakcaterers.site (API: https://api.deepakcaterers.site). Details: [OPERATIONS.md](OPERATIONS.md).

Done:
- [x] Domain deepakcaterers.site (Spaceship), DNS on Cloudflare
- [x] AWS account (Free plan, $120 credits), EC2 t3.small Mumbai, Docker, swap, key-only SSH
- [x] Night stop 11 PM / start 7 AM (EventBridge), DuckDNS for the changing IP
- [x] Docker image + compose (Caddy HTTPS, API, PostgreSQL, Gotenberg)
- [x] GitHub Actions: API → GHCR → EC2; website → Cloudflare; secrets set
- [x] CORS for the API domain; night message on login
- [x] First deploy of both, tested by the owner
- [x] Daily backup 10 PM IST → Google Drive (1 file) + 2 copies on the server, cron set, tested
- [x] Action versions updated (no deprecation warnings)

Still to do:
- [ ] Security group: confirm only 22, 80, 443 open
- [ ] EC2 credit specification → Standard (no "Unlimited" extra charges)
- [ ] AWS budget alert ($20/month, email at 80 %)
- [ ] Stop/start test: after 7 AM the site and login work (IP updated)
- [ ] Before ~June 2027: Free plan account closes after 6 months → upgrade to Paid plan or move
- [ ] Real data check with the client, then the short Gujarati user guide

## After go-live

- [x] Public landing page with inquiry form, Inquiries page in the app
- [x] Suppliers hidden in the app and on the purchase list (table, `product.supplier_id` and `/suppliers` API kept)

## Ideas for later (not planned)

- SMS / WhatsApp alert for new inquiries
- Combined purchase list for several orders
- Count only one dish of an "A / B" choice in raw materials
- Cost-per-plate and rate-trend reports, Excel export
