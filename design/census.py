import json, collections

d = json.load(open('design/figma-nodes.json', encoding='utf-8'))
NODES = d['nodes']


def hx(c, a=1.0):
    r, g, b = round(c['r'] * 255), round(c['g'] * 255), round(c['b'] * 255)
    al = c.get('a', 1) * a
    s = '#%02X%02X%02X' % (r, g, b)
    return s if al >= 0.999 else '%s@%.2f' % (s, al)


colors = collections.Counter()
fonts = collections.Counter()
sizes = collections.Counter()
images = []
texts = 0


def walk(n, frame):
    global texts
    for f in n.get('fills') or []:
        if f.get('visible', True) and f['type'] == 'SOLID':
            colors[hx(f['color'])] += 1
        elif f.get('visible', True) and f['type'] == 'IMAGE':
            bb = n.get('absoluteBoundingBox') or {}
            images.append((frame, n['name'], '%gx%g' % (bb.get('width', 0), bb.get('height', 0))))
    for s in n.get('strokes') or []:
        if s.get('type') == 'SOLID':
            colors['stroke/' + hx(s['color'])] += 1
    if n['type'] == 'TEXT':
        texts += 1
        st = n.get('style', {})
        fonts['%s %s' % (st.get('fontFamily'), st.get('fontWeight'))] += 1
        sizes[round(st.get('fontSize', 0), 1)] += 1
    for c in n.get('children', []):
        walk(c, frame)


for k, v in NODES.items():
    walk(v['document'], v['document']['name'])

print('TEXT NODES:', texts)
print('\nFONTS:')
for f, c in fonts.most_common():
    print('  %-28s %d' % (f, c))
print('\nTYPE SCALE (px):')
for s, c in sorted(sizes.items()):
    print('  %-6s %d' % (s, c))
print('\nIMAGE FILLS:')
for f, name, size in images:
    print('  %-40s %-45s %s' % (f[:38], name[:44], size))
print('\nCOLORS:')
for col, c in colors.most_common():
    print('  %-16s %d' % (col, c))
