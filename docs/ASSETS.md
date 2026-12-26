# Assets

Originals are not committed (`art/source/` is ignored). Put them there and run `python3 scripts/extract_assets.py` to regenerate. Sizes and layer boxes: `assets-manifest.json`.

| Source | Content | Used for |
|---|---|---|
| `98550.psd` | 1536×1536, 18 layers: hair, face, eyes (whites, irises, lashes), brows, mouth, neck, clothes, hands, legs, clip | Mascot body and open eyes |
| `98529.jpg` | 2352×1568 part sheet. The top-left panel is painted over in red and is not used | Closed eyes (eyes panel, row 1, column 8): flipped to blink, as drawn when happy |
| `98530.jpg` | Labelled sheet: eyes, brows, mouths, blush, effects | Sparkle, question, exclamation, broken heart, heart, squiggle |
| `98550.psd` (face crop) | Generated `mascot_avatar.png` | Settings profile card |
| `98515.png` | App icon | Launcher and plugin icons |
| `98516.png` | Banner | README |

## Fonts
Inter (interface) and Poppins (titles, her speech bubbles), bundled as Latin subsets in `app/src/main/res/font`. SIL OFL; see `docs/licenses/`.

## Things to fix in the artwork
- **Eye whites:** painted flat grey (about 183) next to warm, bright skin, so they looked unlit. The app re-tones them to near-white with lavender shading (`RELIGHT_EYES`); your PSD is untouched.
- **Layer order in the PSD:** `front hair` sits near the bottom, so the face layer paints a pink patch over the bangs (Photoshop's own preview shows it). The app re-adds the hair only over the face; your PSD is untouched. Moving the whole layer to the top would put the side locks over her hands.
- The icon and banner say "Vulkan" and "Zalith Launcher", not VULITH.
- The PSD has a "Z" hair clip; the icon and banner show a creeper clip.
