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

Waiting for the client (see [Hosting_Proposal_GU.md](Hosting_Proposal_GU.md)):

- [ ] Hosting: Option 1 (24 hours) or Option 2 (off 11 PM – 7 AM, recommended)
- [ ] Domain: deepakcaterers.site or deepak-caterers.live
- [ ] New AWS account (email, mobile, card)

Then:

- [ ] Buy domain, DNS on Cloudflare
- [ ] EC2 (Mumbai): Spring Boot + PostgreSQL + Gotenberg
- [ ] React on S3 + CloudFront, HTTPS certificate, `/api` routed to EC2
- [ ] Nightly database backup to S3
- [ ] Night stop / morning start + "Service available 7 AM – 11 PM" message (Option 2 only)
- [ ] Budget alert on AWS
- [ ] Real data check with the client (UAT), fix issues
- [ ] Short user guide in Gujarati

## Ideas for later (not planned)

- Combined purchase list for several orders
- Count only one dish of an "A / B" choice in raw materials
- Cost-per-plate and rate-trend reports, Excel export
