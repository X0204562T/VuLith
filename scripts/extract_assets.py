#!/usr/bin/env python3
"""Builds the app's artwork from the original files. Needs Pillow, numpy and scipy.

Put 98550.psd, 98529.jpg, 98530.jpg, 98515.png and 98516.png in art/source/ (or pass that folder).
"""
import json, sys
from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage
sys.path.insert(0, str(Path(__file__).parent))
import psd_parse

ROOT = Path(__file__).resolve().parent.parent
SRC = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'art' / 'source'
RES = ROOT / 'app' / 'src' / 'main' / 'res'
ART, FG = RES / 'drawable-nodpi', RES / 'drawable-nodpi'
CROP, HEIGHT = (280, 0, 1264, 1404), 900
# The PSD stores "front hair" near the bottom, so the face layer paints over the bangs.
# True re-adds the hair only where the face is opaque. Side locks and hands stay as drawn.
RESTORE_BANGS = True
# The PSD's eye whites are flat neutral grey (about 183) and look unlit next to the warm, bright skin.
# Re-tone them: near-white where lit, soft lavender in the shade under the lid. Set False to keep grey.
RELIGHT_EYES = True
EYES = ['eyewhite-r', 'eyewhite-l', 'irides-r', 'irides-l', 'eyelash-l', 'eyelash-r']
EFFECTS = {  # name: box inside 98530.jpg, "Effects & Extras" panel
    'fx_sparkle': (1283, 1142, 1409, 1292), 'fx_question': (1789, 1213, 1924, 1391),
    'fx_exclaim': (1354, 1307, 1437, 1480), 'fx_brokenheart': (1794, 1508, 1932, 1629),
    'fx_squiggle': (1483, 1339, 1612, 1497), 'fx_heart': (1674, 1510, 1749, 1622),
}
CLOSED_EYE_BOX = (2140, 60, 2330, 200)  # 98529.jpg, eyes panel, row 1, column 8

def keyed(rgb, low, high):
    """Turns a dark sheet background into transparency and keeps soft glows."""
    a = np.asarray(rgb, dtype=float)
    bg = np.median(np.concatenate([a[0], a[-1], a[:, 0], a[:, -1]]), axis=0)
    alpha = np.clip((a.max(axis=2) - bg.max() - low) / (high - low), 0, 1)
    colour = (a - bg * (1 - alpha[..., None])) / np.maximum(alpha[..., None], 1e-3)
    out = np.dstack([np.clip(colour, 0, 255), alpha * 255]).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')

def lash_sprite():
    rgb = np.asarray(Image.open(SRC / '98529.jpg').convert('RGB').crop(CLOSED_EYE_BOX), dtype=float)
    mask = ndimage.binary_fill_holes(ndimage.binary_closing(rgb.max(axis=2) > 22, iterations=2))
    labels, count = ndimage.label(mask)
    biggest = 1 + int(np.argmax(ndimage.sum(mask, labels, range(1, count + 1))))
    mask = ndimage.binary_dilation(labels == biggest)
    alpha = ndimage.gaussian_filter(mask.astype(float), 0.7) * 255
    sprite = Image.fromarray(np.dstack([rgb, alpha]).astype(np.uint8), 'RGBA')
    return sprite.crop(sprite.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox())

def main():
    ART.mkdir(parents=True, exist_ok=True)
    psd = psd_parse.parse(SRC / '98550.psd')
    layers = {l['name']: l for l in psd['layers']}
    names = [l['name'] for l in psd['layers']]  # bottom to top

    def relit(image):
        a = np.array(image).astype(float)
        t = np.clip((a[..., :3].mean(axis=2) - 128) / 56, 0, 1)[..., None]
        shade, light = np.array([193.0, 178.0, 218.0]), np.array([253.0, 249.0, 253.0])
        a[..., :3] = shade + (light - shade) * t
        return Image.fromarray(a.astype(np.uint8), 'RGBA')

    def full(name):
        canvas = Image.new('RGBA', psd['size'], (0, 0, 0, 0))
        image = layers[name]['image']
        if RELIGHT_EYES and name.startswith('eyewhite'):
            image = relit(image)
        canvas.paste(image, layers[name]['box'][:2])
        return canvas

    def bangs():
        hair, face = np.array(full('front hair')), np.array(full('face'))[..., 3]
        # Grown by a few pixels, so the face layer's outline does not ghost through the hair.
        hair[..., 3] = np.where(ndimage.binary_dilation(face > 8, iterations=7), hair[..., 3], 0)
        return Image.fromarray(hair, 'RGBA')

    def stack(selected):
        canvas = Image.new('RGBA', psd['size'], (0, 0, 0, 0))
        for name in names:
            if name in selected:
                canvas = Image.alpha_composite(canvas, full(name))
                if name == 'face' and RESTORE_BANGS:
                    canvas = Image.alpha_composite(canvas, bangs())
        return canvas

    def closed(flip):
        lash, canvas = lash_sprite(), Image.new('RGBA', psd['size'], (0, 0, 0, 0))
        for name, mirror in (('eyelash-l', False), ('eyelash-r', True)):
            left, top, right, _ = layers[name]['box']
            width = int((right - left) * 0.86)
            part = lash.resize((width, round(lash.height * width / lash.width)), Image.LANCZOS)
            if mirror: part = part.transpose(Image.FLIP_LEFT_RIGHT)
            if flip: part = part.transpose(Image.FLIP_TOP_BOTTOM)
            canvas.alpha_composite(part, ((left + right - width) // 2, 528 - part.height // 2))
        return canvas

    def save_figure(image, name):
        box = image.crop(CROP)
        box.resize((round(box.width * HEIGHT / box.height), HEIGHT), Image.LANCZOS).save(ART / f'{name}.png', optimize=True)

    save_figure(stack(set(names) - set(EYES)), 'mascot_base')
    save_figure(stack(set(EYES)), 'mascot_eyes_open')
    save_figure(closed(flip=True), 'mascot_eyes_blink')
    save_figure(closed(flip=False), 'mascot_eyes_happy')
    face = Image.alpha_composite(stack(set(names) - set(EYES)), stack(set(EYES)))
    face.crop((530, 150, 1050, 670)).resize((256, 256), Image.LANCZOS).save(ART / 'mascot_avatar.png', optimize=True)

    sheet = Image.open(SRC / '98530.jpg').convert('RGB')
    for name, box in EFFECTS.items():
        x0, y0, x1, y1 = box
        keyed(sheet.crop((x0 - 6, y0 - 6, x1 + 6, y1 + 6)), 6, 70).save(ART / f'{name}.png', optimize=True)

    icon = np.array(Image.open(SRC / '98515.png').convert('RGBA'))
    black = icon[..., :3].max(axis=2) < 12
    labels, _ = ndimage.label(black)
    corners = {labels[0, 0], labels[0, -1], labels[-1, 0], labels[-1, -1]} - {0}
    icon[np.isin(labels, list(corners)), 3] = 0
    art = Image.fromarray(icon, 'RGBA')
    art = art.crop(art.getchannel('A').getbbox())
    foreground = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
    foreground.alpha_composite(art.resize((340, 340), Image.LANCZOS), (46, 46))
    foreground.save(FG / 'ic_foreground.png', optimize=True)
    plugin = ROOT / 'plugin' / 'src' / 'main' / 'res' / 'mipmap-xxxhdpi'
    plugin.mkdir(parents=True, exist_ok=True)
    art.resize((192, 192), Image.LANCZOS).save(plugin / 'ic_launcher.png', optimize=True)

    docs = ROOT / 'docs'; docs.mkdir(exist_ok=True)
    banner = Image.open(SRC / '98516.png').convert('RGB')
    banner.resize((1280, round(banner.height * 1280 / banner.width)), Image.LANCZOS).save(docs / 'banner.jpg', quality=86)
    manifest = {
        'psd': {'file': '98550.psd', 'size': psd['size'], 'layersBottomToTop': [
            {'name': l['name'], 'box': l['box']} for l in psd['layers']]},
        'sheets': {f: Image.open(SRC / f).size for f in ('98529.jpg', '98530.jpg')},
        'generated': {p.name: Image.open(p).size for p in sorted(ART.glob('*.png'))},
        'restoreBangs': RESTORE_BANGS, 'relightEyes': RELIGHT_EYES,
    }
    (docs / 'assets-manifest.json').write_text(json.dumps(manifest, indent=1))
    print('generated', len(manifest['generated']), 'drawables')

if __name__ == '__main__':
    main()
