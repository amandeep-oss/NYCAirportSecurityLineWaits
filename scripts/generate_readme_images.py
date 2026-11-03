"""Build the README app icon and branded, scannable Play QR badge.

Requires rsvg-convert, ImageMagick, qrencode, and zbarimg.
Uses the approved editable icon and existing Google Play badge template.
"""
from copy import deepcopy
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
IMAGES = ROOT / 'images'
NS = 'http://www.w3.org/2000/svg'
ET.register_namespace('', NS)
STORE_URL = 'https://play.google.com/store/apps/details?id=ca.amandeep.nycairportsecuritylinewaits'
CREAM = '#fff4dc'


def run(*args, **kwargs):
    return subprocess.run([str(arg) for arg in args], check=True, **kwargs)


def element(name, **attrs):
    return ET.Element(f'{{{NS}}}{name}', {key: str(value) for key, value in attrs.items()})


def render(source, target, width=None, height=None):
    args = ['rsvg-convert', source, '-o', target]
    if width is not None:
        args += ['-w', width, '-h', height or width]
    run(*args)


def webp(source, target):
    run('magick', source, '-define', 'webp:lossless=true', target)


master = ET.parse(IMAGES / 'app_icon.svg').getroot()
rounded = element('svg', width=512, height=512, viewBox='0 0 512 512')
defs = ET.SubElement(rounded, f'{{{NS}}}defs')
clip = ET.SubElement(defs, f'{{{NS}}}clipPath', id='readme-icon-mask')
clip.append(element('rect', width=512, height=512, rx=120))
group = ET.SubElement(rounded, f'{{{NS}}}g', {'clip-path': 'url(#readme-icon-mask)'})
group.append(deepcopy(master))

with tempfile.TemporaryDirectory(prefix='nyc-readme-') as directory:
    temporary = Path(directory)
    rounded_svg = temporary / 'icon.svg'
    ET.ElementTree(rounded).write(rounded_svg, encoding='unicode')
    rounded_png = temporary / 'icon.png'
    render(rounded_svg, rounded_png)
    webp(rounded_png, IMAGES / 'play_store_512_rounded.webp')

    qr_source = run('qrencode', '-t', 'SVG', '--inline', '--rle', '--svg-path',
                    '-s', 1, '-m', 4, '-l', 'H', '--foreground=245f5d',
                    '--background=fff4dc', '-o', '-', STORE_URL,
                    capture_output=True, text=True).stdout
    qr = ET.fromstring(qr_source)
    # qrencode's four-module quiet zone remains intact. The central icon uses
    # high error correction; decoding is checked on the final exported badge.
    width = float(qr.attrib['viewBox'].split()[2])
    qr.set('viewBox', f'0 0 {width:g} {width:g}')
    qr.set('width', '1083')
    qr.set('height', '1083')
    center = width / 2
    qr.append(element('rect', x=center-6, y=center-6, width=12, height=12, rx=1.8, fill=CREAM))
    # The QR badge represents the Play download destination; keep its central
    # Google Play triangle separate from the app icon shown beside the badge.
    icon = ET.parse(IMAGES / 'google_play_mark.svg').getroot()
    icon.attrib.update(x=str(center-5), y=str(center-5), width='10', height='10')
    qr.append(icon)
    qr_svg = IMAGES / 'play_store_qr_code_only.svg'
    ET.ElementTree(qr).write(qr_svg, encoding='unicode')
    qr_png = temporary / 'qr.png'
    render(qr_svg, qr_png)
    webp(qr_png, IMAGES / 'play_store_qr_code_only.webp')

    # Preserve the existing Google Play wordmark/header and surrounding frame.
    badge = element('svg', width=320, height=403, viewBox='0 0 320 403')
    badge.append(element('image', href='play_store_qr_code_template.webp', width=320, height=403))
    badge.append(element('rect', x=12, y=100, width=296, height=291, rx=10, fill=CREAM))
    badge_qr = deepcopy(qr)
    badge_qr.attrib.update(x='20', y='105', width='280', height='280')
    badge.append(badge_qr)
    badge_svg = IMAGES / 'play_store_qr_code.svg'
    ET.ElementTree(badge).write(badge_svg, encoding='unicode')
    badge_png = temporary / 'badge.png'
    render(badge_svg, badge_png)
    webp(badge_png, IMAGES / 'play_store_qr_code.webp')

    displayed = temporary / 'badge-readme-size.png'
    run('magick', badge_png, '-resize', 'x256', displayed)
    for image in [qr_png, badge_png, IMAGES / 'play_store_qr_code.webp', displayed]:
        decoded = run('zbarimg', '--quiet', '--raw', image, capture_output=True, text=True).stdout.strip()
        assert decoded == STORE_URL, f'QR did not decode to the app listing: {image}'
    for source, png in [(qr_svg, qr_png), (badge_svg, badge_png)]:
        assert source.stat().st_size <= png.stat().st_size
        print(f'{source.name}: SVG {source.stat().st_size:,} bytes; PNG {png.stat().st_size:,} bytes')
print('README icon and QR badge updated. QR scans correctly at native and README display sizes.')
