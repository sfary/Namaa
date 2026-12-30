# Store and marketing assets — Tadbeer Life

| Folder | Contents |
|--------|----------|
| `play/` | Google Play: `icon-512.png` (512×512), `ar|en/feature-graphic.png` (1024×500), `ar|en/screenshot-01…08.png` (1080×1920) |
| `facebook/` | `ar|en/fb-square-*.png` (1080×1080), `ar|en/fb-landscape.png` (1200×628) |
| `whatsapp/` | `ar|en/wa-status-*.png` (1080×1920, also fit Facebook and Instagram stories) |
| `PLAY-LISTING.md` | App name, short and full description (Arabic, English) within Google Play limits |
| `FACEBOOK-POST.md` | Facebook post, short WhatsApp text, English version |

## How they are made
1. `.github/workflows/store-screenshots.yml` runs `StoreScreenshotsTest` on a Pixel-size emulator: real screens of the app with
   sample data that exists only in the test (Arabic and English). The PNGs are pushed to the `store-screenshots` branch.
2. `tools/make_assets.py SCREENSHOTS_DIR OUT_DIR` frames them with headlines and builds every format (Playwright renders HTML
   at exact pixel sizes). It expects the IBM Plex Sans Arabic and Readex Pro fonts (Google Fonts, OFL) as `../fonts/local.css`.

Screenshots show the real app; headlines describe only what the app does. There is no download link yet: the images say
"coming soon to Google Play".
