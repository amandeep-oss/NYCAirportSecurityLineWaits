"""Export the approved Soft Light +25% SVG for Android and Google Play.

Requires rsvg-convert and ImageMagick. Run from any working directory.
"""
import re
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


# Gradient endpoints in the master artwork's local coordinates. Android
# uses absolute coordinates, while the SVG uses each shape's bounding box.
GRADIENTS = {
    'sky': (0, 0, 0, 512),
    'water': (0, 390, 0, 512),
    # Project the diagonal onto the fin's non-square bounding box.
    'fin': (92, 79, 401, 418),
    'flame': (0, 137, 0, 269),
    'torch-rim': (0, 281, 0, 300),
    'torch-stem': (0, 309, 0, 399),
    'ivory': (0, 371, 0, 462),
    'wing': (0, 433, 0, 495),
}


def add_gradient(path, shape, gradient_id):
    definition = master.find(f'.//*[@id="{gradient_id}"]')
    attr = ET.SubElement(path, 'aapt:attr', name='android:fillColor')
    if definition.tag == f'{{{NS}}}radialGradient':
        gradient = ET.SubElement(attr, 'gradient', {
            'android:type': 'radial', 'android:centerX': shape.get('cx'),
            'android:centerY': shape.get('cy'), 'android:gradientRadius': shape.get('rx'),
        })
    else:
        key = gradient_id.removeprefix('sl-closer-')
        # The rim, stem and aircraft body each use the same ivory gradient.
        if key == 'ivory' and shape.get('id'):
            key = shape.get('id').removeprefix('sl-closer-')
        coordinates = zip(('startX', 'startY', 'endX', 'endY'), GRADIENTS[key])
        gradient = ET.SubElement(attr, 'gradient', {
            'android:' + name: str(value) for name, value in coordinates
        })
    for stop in definition:
        alpha = round(255 * float(stop.get('stop-opacity', '1')))
        ET.SubElement(gradient, 'item', {
            'android:offset': stop.get('offset', '0'),
            'android:color': f"#{alpha:02x}{stop.get('stop-color')[1:]}",
        })


def add_shape(parent, shape):
    kind = shape.tag.split('}')[-1]
    if kind == 'g':
        group = ET.SubElement(parent, 'group')
        if transform := shape.get('transform'):
            translation = re.fullmatch(r'translate\(([-.0-9]+) ([-.0-9]+)\)(?: scale\(1\))?', transform)
            if not translation:
                raise ValueError(f'Unsupported icon transform: {transform}')
            group.set('android:translateX', translation[1])
            group.set('android:translateY', translation[2])
        if clip := shape.get('clip-path'):
            outline = master.find(f'.//*[@id="{clip[5:-1]}"]/{{{NS}}}path')
            ET.SubElement(group, 'clip-path', {'android:pathData': outline.get('d')})
        for child in shape:
            add_shape(group, child)
        return

    if kind in ('ellipse', 'circle'):
        x, y = float(shape.get('cx')), float(shape.get('cy'))
        radius = float(shape.get('rx', shape.get('r')))
        if kind == 'ellipse':
            parent = ET.SubElement(parent, 'group', {
                'android:pivotY': str(y), 'android:scaleY': str(float(shape.get('ry')) / radius),
            })
        arc = f'A{radius},{radius} 0,1 0'
        data = f'M{x-radius},{y} {arc} {x+radius},{y} {arc} {x-radius},{y} Z'
    elif kind == 'rect':
        # The sky fills the overscan area behind the masked launcher icon.
        data = 'M-250,-250 H850 V850 H-250 Z'
    elif kind == 'path':
        data = shape.attrib['d']
    else:
        raise ValueError(f'Unsupported icon shape: {kind}')

    path = ET.SubElement(parent, 'path', {'android:pathData': data})
    fill = shape.get('fill')
    if fill.startswith('url('):
        add_gradient(path, shape, fill[5:-1])
    elif fill != 'none':
        path.set('android:fillColor', fill)
    if 'opacity' in shape.attrib:
        path.set('android:fillAlpha', shape.get('opacity'))
    if 'stroke' in shape.attrib:
        path.set('android:strokeColor', shape.get('stroke'))
        path.set('android:strokeWidth', shape.get('stroke-width'))
        path.set('android:strokeAlpha', shape.get('stroke-opacity', '1'))


def export_layer(name, ids):
    # The launcher shows the middle 72dp of the 108dp canvas.
    x, y, width, height = map(float, master.attrib['viewBox'].split())
    vector = ET.Element('vector', {
        'xmlns:android': 'http://schemas.android.com/apk/res/android',
        'xmlns:aapt': 'http://schemas.android.com/aapt',
        'android:width': '108dp', 'android:height': '108dp',
        'android:viewportWidth': f'{width * 1.5:g}', 'android:viewportHeight': f'{height * 1.5:g}',
    })
    layer = ET.SubElement(vector, 'group', {
        'android:translateX': f'{width / 4 - x:g}', 'android:translateY': f'{height / 4 - y:g}',
    })
    for part in ids:
        if part == 'harbor':
            ET.SubElement(layer, 'path', {
                'android:pathData': 'M-250,430 H850 V830 H-250 Z', 'android:fillColor': '#c7ddd8',
            })
        add_shape(layer, master.find(f'./*[@id="sl-closer-{part}"]'))
    ET.indent(vector, space='    ')
    target = RES / 'drawable' / f'ic_launcher_{name}.xml'
    target.write_text('<?xml version="1.0" encoding="utf-8"?>\n'
                      '<!-- Generated by scripts/generate_launcher_icons.py -->\n'
                      + ET.tostring(vector, encoding='unicode') + '\n')


master = ET.parse(MASTER).getroot()
export_layer('foreground', ['tail', 'aircraft-body'])
export_layer('background', ['atmosphere', 'clouds', 'harbor'])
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
    for density, size in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
        render(rounded, preview, size, temporary)
        run('magick', preview, '-define', 'webp:lossless=true', RES / f'mipmap-{density}/ic_launcher.webp')
print('Updated adaptive vectors, legacy launcher icons, Play PNG, and README previews.')
