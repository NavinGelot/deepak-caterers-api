# PDF resources

- `menu.html` – the menu pages. Spring Boot puts the order (in one language) into it; Gotenberg
  (Chromium) runs its layout script and prints it. Two columns, a category that doesn't fit
  continues on the next page with its heading repeated.
- `front.pdf` / `back.pdf` – the fixed pages taken from the sample PDF (pages 1–3 and 10–11).
  Stored in the database on first start (`constant_page_set`); that copy is what is used.
- `fonts/` – Hind Vadodara (Gujarati), Hind (Hindi) and Poppins (English), from
  [@fontsource](https://fontsource.org), SIL Open Font License. `fonts.css` lists them.
