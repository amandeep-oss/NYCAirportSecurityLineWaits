"""Export the approved Soft Light +25% SVG for Android and Google Play.

Requires rsvg-convert and ImageMagick. Run from any working directory.
"""
from copy import deepcopy
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
NS = 'http://www.w3.org/2000/svg'
ET.register_namespace('', NS)
MASTER = ROOT / 'images/app_icon.svg'
RES = ROOT / 'app/src/main/res'


def run(*args):
    subprocess.run([str(arg) for arg in args], check=True)


def render(svg, output, size, temporary):
    source = temporary / 'render.svg'
    source.write_text(svg if isinstance(svg, str) else ET.tostring(svg, encoding='unicode'))
    run('rsvg-convert', '-w', size, '-h', size, source, '-o', output)


def layers(master):
    # The Android mask shows the central 72dp of a 108dp layer. Extend the
    # approved viewport by 25% on every side to preserve its exact framing.
    x, y, width, height = map(float, master.attrib['viewBox'].split())
    viewport = f'{x-width/4:g} {y-height/4:g} {width*1.5:g} {height*1.5:g}'
    foreground, background = deepcopy(master), deepcopy(master)
    for root in [foreground, background]:
        root.set('viewBox', viewport)
        root.set('width', '108')
        root.set('height', '108')
    aircraft = {'sl-closer-tail', 'sl-closer-aircraft-body'}
    for child in list(foreground):
        if child.tag not in {f'{{{NS}}}defs', f'{{{NS}}}title', f'{{{NS}}}desc'} and child.get('id') not in aircraft:
            foreground.remove(child)
    for child in list(background):
        if child.get('id') in aircraft:
            background.remove(child)
    # Extend the sky through Android's overscan area, keeping the original
    # gradient fixed in artwork coordinates so the visible colors do not shift.
    sky_gradient = background.find(f'.//*[@id="sl-closer-sky"]')
    sky_gradient.set('gradientUnits', 'userSpaceOnUse')
    sky_gradient.set('x2', '0')
    sky_gradient.set('y2', '512')
    sky = background.find(f'.//*[@id="sl-closer-atmosphere"]/{{{NS}}}rect')
    sky.attrib.update(x='-250', y='-250', width='1100', height='1100')
    # Water extends beyond the original art bounds underneath the visible harbor.
    harbor = background.find(f'.//*[@id="sl-closer-harbor"]')
    water = ET.Element(f'{{{NS}}}rect', x='-250', y='430', width='1100', height='400', fill='#c7ddd8')
    background.insert(list(background).index(harbor), water)
    return foreground, background


master = ET.parse(MASTER).getroot()
foreground, background = layers(master)
with tempfile.TemporaryDirectory(prefix='nyc-app-icon-') as directory:
    temporary = Path(directory)
    selected_png = temporary / 'selected.png'
    render(master, selected_png, 512, temporary)
    # Play requires a full square, sRGB, 32-bit PNG; it applies its own mask.
    run('magick', selected_png, '-colorspace', 'sRGB', 'PNG32:' + str(ROOT / 'images/play_store_512.png'))
    run('magick', selected_png, '-define', 'webp:lossless=true', ROOT / 'images/play_store_512.webp')
    # README/legacy preview only: system adaptive layers remain unmasked.
    rounded = f'<svg xmlns="{NS}" width="512" height="512" viewBox="0 0 512 512"><defs><clipPath id="legacy-mask"><rect width="512" height="512" rx="120"/></clipPath></defs><g clip-path="url(#legacy-mask)">{ET.tostring(master, encoding="unicode")}</g></svg>'
    preview = temporary / 'rounded.png'
    render(rounded, preview, 512, temporary)
    run('magick', preview, '-define', 'webp:lossless=true', ROOT / 'images/play_store_512_rounded.webp')
    for density, legacy_size, layer_size in [('mdpi',48,108),('hdpi',72,162),('xhdpi',96,216),('xxhdpi',144,324),('xxxhdpi',192,432)]:
        target = RES / f'mipmap-{density}'
        for name, svg, size in [('ic_launcher',rounded,legacy_size),('ic_launcher_foreground',foreground,layer_size),('ic_launcher_background',background,layer_size)]:
            png = temporary / f'{name}.png'
            render(svg, png, size, temporary)
            run('magick', png, '-define', 'webp:lossless=true', target / f'{name}.webp')
print('Updated all five launcher densities, adaptive layers, Play PNG, and README previews.')
