# Rim — Logo Guidelines (compact)

## 1. The logo
- **Idea**: A single vertical pill sitting at the rim of the screen — our edge handle reduced to one shape. Quiet until touched.
- **Versions**: primary (horizontal lockup) · stacked · symbol-only · wordmark-only (parts of the lockups)
- **Files**: `variants/*.svg|png` for screens. SVG masters are `rim-symbol.svg` and `rim-lockup-*.svg`; lockup letterforms are outlined paths (Roboto Medium), not live text.

## 2. Clear space
Keep a clear zone of **1 × pill width** around the logo on all sides. The zone scales with the logo — never use a fixed distance. The pill may sit at the right rim of a tile (app icon) — that offset is part of the idea; do not re-centre the symbol master.

## 3. Minimum size
| Version | Screen | Print |
|---|---|---|
| Horizontal lockup | 96 px wide | 25 mm wide |
| Symbol | 16 px (use `rim-symbol-favicon.svg` / small-size cut) | 6 mm |

## 4. Colour
| Name | HEX | RGB | CMYK* | Role |
|---|---|---|---|---|
| Rim Blue | #0B57D0 | 11, 87, 208 | 94, 58, 0, 18 | Default accent (Material You fallback; tonal #A8C7FA on Ink) |
| Ink | #111318 | 17, 19, 24 | 29, 21, 0, 91 | App-icon tile, text on light |
| Mist | #E7EBF1 | 231, 235, 241 | 4, 3, 0, 5 | Light neutral surface |

\* CMYK values are naive conversions for guidance; get a proper profile conversion before print.

**Approved pairs**: black on white · white on Ink · Rim Blue on white · white on Rim Blue (app icon uses white pill on Ink).
On photos, use the white or black version on a calm area. Solid fills only — no gradients.

## 5. Typography
- Wordmark/logo: Roboto Medium, lowercase "rim", tight tracking (outlined in masters)
- Headlines/body (brand materials): Inter where available, Roboto Flex/system sans in-app
- Licences: Roboto (Apache/OFL via Android), Inter (OFL) — both allow logo use

## 6. Don'ts
Don't stretch or squash · don't recolour outside the palette · don't rotate · don't add shadows, outlines, gradients or effects (especially neon) · don't rearrange the parts of a lockup · don't add a speaker/waveform cliché · don't place on busy backgrounds without a container · don't recreate the wordmark by typing it · don't use the generic name "EdgeVol" in user-facing brand materials.

## 7. Handover notes & open items
- Master files: this kit (`rim-symbol.svg`, lockups, `variants/`, `presentation.html`, this guide)
- App icon: `variants/rim-symbol-app-icon.svg` (white pill centred on Ink tile by the exporter; adaptive-icon foreground should reuse the symbol shape)
- **Not legal clearance**: check trademark (utility/software class), domain, and social/GitHub handles for "Rim" before locking the name publicly
- Kit currently lives outside the repo because the workspace disk was full at build time; copy into `docs/branding/` in the repo once space is freed — nothing in the repo was changed by this kit build
- Contact: EdgeVol project maintainer
