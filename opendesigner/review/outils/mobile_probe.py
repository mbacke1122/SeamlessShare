"""Sonde mobile : captures et mesures via adb (uiautomator) sur l'émulateur, au format des sondes desktop."""
import json, os, re, subprocess, sys, time, xml.etree.ElementTree as ET
from PIL import Image

ADB = r'C:\Users\mback\AppData\Local\Android\Sdk\platform-tools\adb.exe'
ROOT = r'C:\Users\mback\SeamlessShare\opendesigner\review'
SHOTS = os.path.join(ROOT, 'shots'); PROBES = os.path.join(ROOT, 'probes')
os.makedirs(SHOTS, exist_ok=True); os.makedirs(PROBES, exist_ok=True)
_wm = subprocess.run([ADB, "shell", "wm", "density"], capture_output=True).stdout.decode()
DENSITY = int((re.findall(r"Override density: (\d+)", _wm) or re.findall(r"Physical density: (\d+)", _wm) or ["420"])[0]) / 160.0


def adb(*args, binary=False):
    r = subprocess.run([ADB, *args], capture_output=True)
    return r.stdout if binary else r.stdout.decode('utf-8', 'replace')


def screenshot(path):
    data = adb('exec-out', 'screencap', '-p', binary=True)
    open(path, 'wb').write(data)
    return Image.open(path).convert('RGB')


def dump():
    for _ in range(3):
        adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
        xml = adb('exec-out', 'cat', '/sdcard/ui.xml')
        if '<hierarchy' in xml:
            return ET.fromstring(xml[xml.index('<hierarchy'):])
        time.sleep(1)
    raise RuntimeError('dump impossible')


def bounds(n):
    m = re.findall(r'\d+', n.get('bounds', '[0,0][0,0]'))
    x0, y0, x1, y1 = map(int, m)
    return x0, y0, x1, y1


def find(tree, text):
    for n in tree.iter('node'):
        if n.get('text') == text or n.get('content-desc') == text:
            return n
    return None


def tap(text, tree=None):
    tree = tree or dump()
    n = find(tree, text)
    if n is None:
        raise RuntimeError('introuvable : ' + text)
    x0, y0, x1, y1 = bounds(n)
    adb('shell', 'input', 'tap', str((x0 + x1) // 2), str((y0 + y1) // 2))
    time.sleep(1.2)


def lum(c):
    def ch(v):
        v = v / 255
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    return 0.2126 * ch(c[0]) + 0.7152 * ch(c[1]) + 0.0722 * ch(c[2])


def ratio(a, b):
    la, lb = lum(a), lum(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)


def contrast(img, b):
    x0, y0, x1, y1 = b
    if x1 - x0 < 4 or y1 - y0 < 4:
        return None
    crop = img.crop((x0, y0, x1, y1))
    counts = {}
    for c in crop.getdata():
        counts[c] = counts.get(c, 0) + 1
    bg = max(counts, key=counts.get)
    best, br = bg, 1.0
    for c, n in counts.items():
        if n >= 6:
            r = ratio(c, bg)
            if r > br:
                br, best = r, c
    return round(br, 2), '#%02X%02X%02X' % best, '#%02X%02X%02X' % bg


def label(n):
    parts = [n.get('text') or '', n.get('content-desc') or '']
    for d in n.iter('node'):
        if d is n:
            continue
        parts += [d.get('text') or '', d.get('content-desc') or '']
    return ' | '.join(p for p in parts if p) or None


def probe(name, font_scale=1.0):
    time.sleep(1.5)
    shot = os.path.join(SHOTS, name + '.png')
    img = screenshot(shot)
    tree = dump()
    texts, controls = [], []
    for n in tree.iter('node'):
        if n.get('package') != 'com.aistudio.seamlessshare':
            continue
        b = bounds(n)
        t = n.get('text') or ''
        if t.strip():
            c = contrast(img, b)
            texts.append({'text': t[:120], 'sp': 0, 'weight': 0, 'lines': 0, 'overflow': False, 'ellipsis': t.endswith('…'),
                          'x': b[0] / DENSITY, 'y': b[1] / DENSITY, 'w': (b[2] - b[0]) / DENSITY, 'h': (b[3] - b[1]) / DENSITY,
                          'contrast': c[0] if c else None, 'fg': c[1] if c else None, 'bg': c[2] if c else None})
        if n.get('clickable') == 'true':
            controls.append({'name': label(n), 'role': n.get('class'), 'x': b[0] / DENSITY, 'y': b[1] / DENSITY,
                             'w': (b[2] - b[0]) / DENSITY, 'h': (b[3] - b[1]) / DENSITY})
    json.dump({'cell': name, 'window': '411x914', 'fontScale': font_scale, 'shot': 'shots/' + name + '.png',
               'texts': texts, 'controls': controls}, open(os.path.join(PROBES, name + '.json'), 'w', encoding='utf-8'), ensure_ascii=False)
    print('cellule :', name, len(texts), 'textes,', len(controls), 'contrôles')
    return tree


def scroll_down():
    adb('shell', 'input', 'swipe', '540', '1800', '540', '700', '400')
    time.sleep(1)


if __name__ == '__main__':
    cmd = sys.argv[1]
    if cmd == 'probe':
        probe(sys.argv[2], float(sys.argv[3]) if len(sys.argv) > 3 else 1.0)
    elif cmd == 'tap':
        tap(sys.argv[2])
    elif cmd == 'scroll':
        scroll_down()
    elif cmd == 'texts':
        for n in dump().iter('node'):
            if n.get('text') or n.get('content-desc'):
                print(bounds(n), repr(n.get('text')), repr(n.get('content-desc')), n.get('clickable'))
