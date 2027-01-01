# OsraTube landing page

Static, dependency-free landing page for **OsraTube (أسرة تيوب)**, published with
GitHub Pages.

## Files

```
docs/
├── index.html            # everything: markup, inline CSS, inline JS
├── .nojekyll             # serve files as-is (no Jekyll processing)
├── robots.txt
├── sitemap.xml
└── assets/
    ├── icon.svg / icon.png
    ├── og-image.svg / og-image.png   # Open Graph / Twitter card (1200×630)
    └── screenshots/                  # add real screenshots here
```

## Enable GitHub Pages

1. Push this folder to `main`.
2. Repository → **Settings → Pages**.
3. **Source:** *Deploy from a branch* → **Branch:** `main` → **Folder:** `/docs`.
4. Save. The site appears at `https://osratube.github.io/`.

It also works by double-clicking `index.html` — no server or build step needed.

## Before the first release

- Download buttons point directly to `https://github.com/osratube/osratube/releases/latest/download/osratube-mobile.apk` and `osratube-tv.apk`.
- Replace the CSS-drawn screenshots with real images from
  `assets/screenshots/` (see `assets/screenshots/README.md`).
- Update `og-image.png` if the tagline changes.
- If you add a custom domain, add a `CNAME` file and update the canonical/OG
  URLs in `<head>`.

## Editing content

All copy lives in `data-en` / `data-ar` attributes (or `data-en-html` for the
headline). The language switch rewrites text, `<html dir>`, fonts and meta tags;
nothing is duplicated in JavaScript except page titles and descriptions.

No cookies, analytics or trackers. The only network requests are Google Fonts
and the links you click.
