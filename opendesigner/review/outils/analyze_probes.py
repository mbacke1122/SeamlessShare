"""Résume les mesures de la sonde (desktop ou mobile) : contraste, cibles, noms, textes coupés, échelle typographique."""
import json, sys, glob, os, collections

root = sys.argv[1]  # dossier opendesigner/review
pattern = sys.argv[2] if len(sys.argv) > 2 else '*'

low_contrast = collections.defaultdict(list)   # (texte, fg, bg, ratio, seuil) -> cellules
clipped = collections.defaultdict(list)
small_targets = collections.defaultdict(list)
unnamed = collections.defaultdict(list)
sizes = collections.Counter()
weights = collections.Counter()
long_headings = collections.defaultdict(list)

for path in sorted(glob.glob(os.path.join(root, 'probes', pattern + '.json'))):
    d = json.load(open(path, encoding='utf-8'))
    cell = d['cell']
    stress = d.get('fontScale', 1) != 1
    for t in d['texts']:
        if not t['text'].strip():
            continue
        if not stress:
            sizes[round(t['sp'], 1)] += 1
            weights[t['weight']] += 1
        large = t['sp'] >= 24 or (t['sp'] >= 18.66 and t['weight'] >= 700)
        need = 3.0 if large else 4.5
        c = t.get('contrast')
        # Ignore les zones trop petites pour être lues (glyphes isolés, icônes texte).
        if c is not None and c < need and t['w'] > 6 and t['h'] > 6:
            low_contrast[(t['text'][:60], t['fg'], t['bg'], round(c, 2), need)].append(cell)
        if t['overflow'] or t['ellipsis']:
            clipped[(t['text'][:80], 'ellipsis' if t['ellipsis'] else 'débordement')].append(cell)
    for c in d['controls']:
        if c['w'] < 24 or c['h'] < 24:
            small_targets[(c['name'], round(c['w']), round(c['h']))].append(cell)
        if not c['name']:
            unnamed[(c['role'], round(c['x']), round(c['y']))].append(cell)

def show(title, dic, limit=25):
    print(f'\n## {title} ({len(dic)})')
    for k, cells in sorted(dic.items(), key=lambda kv: -len(kv[1]))[:limit]:
        print(' ', k, '->', len(cells), 'cellule(s), ex.', cells[0])

show('Contraste sous le seuil', low_contrast)
show('Textes coupés', clipped)
show('Cibles < 24 dp', small_targets)
show('Contrôles sans nom', unnamed)
print('\n## Tailles de texte (sp):', sorted(sizes.items()))
print('## Graisses:', sorted(weights.items()))

for path in sorted(glob.glob(os.path.join(root, 'focus', '*.json'))):
    d = json.load(open(path, encoding='utf-8'))
    stops = d['stops']
    names = [s.get('focused') for s in stops]
    weak = [s for s in stops if s.get('focused') and s['area'] and s['changedPixels'] / s['area'] < 0.02]
    first_cycle = []
    for n in names:
        if n in first_cycle:
            break
        first_cycle.append(n)
    print(f"\n## Focus {d['cell']}: {len(first_cycle)} arrêts avant de reboucler; sans changement visible: {len(weak)}")
    for s in stops[:len(first_cycle)]:
        ratio = s['changedPixels'] / s['area'] if s.get('area') else None
        print('   ', s['step'], s.get('focused'), f"{ratio:.3f}" if ratio is not None else '')
