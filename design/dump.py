import json, sys, os

d = json.load(open('design/figma-nodes.json', encoding='utf-8'))
NODES = d['nodes']
ORDER = ['1:834', '1:513', '1:674', '1:174', '1:2', '1:353', '1:403', '1:458',
         '2:1061', '2:1062', '2:1077', '2:1078']


def hexc(c):
    if not c:
        return ''
    r = round(c['r'] * 255)
    g = round(c['g'] * 255)
    b = round(c['b'] * 255)
    a = c.get('a', 1)
    h = '#%02X%02X%02X' % (r, g, b)
    return h if a >= 0.999 else '%s@%.2f' % (h, a)


def paint(fills):
    out = []
    for f in fills or []:
        if not f.get('visible', True):
            continue
        t = f['type']
        if t == 'SOLID':
            out.append(hexc(f['color']))
        elif t.startswith('GRADIENT'):
            stops = ','.join(hexc(s['color']) for s in f.get('gradientStops', []))
            out.append('%s(%s)' % (t.replace('GRADIENT_', '').lower(), stops))
        elif t == 'IMAGE':
            out.append('IMAGE')
    return ' '.join(out)


def strokes(n):
    s = [paint([c]) for c in n.get('strokes', [])]
    if not s:
        return ''
    w = n.get('strokeWeight')
    return ' stroke:' + ' '.join(s) + ('/%s' % w if w else '')


def geom(n, parent):
    bb = n.get('absoluteBoundingBox') or {}
    if not bb:
        return ''
    x = bb['x'] - (parent or 0)
    y = bb['y'] - (parent or 0)
    return '%g,%g %gx%g' % (round(x), round(y), round(bb['width']), round(bb['height']))


def line(n, depth, px, py):
    pad = '  ' * depth
    bb = n.get('absoluteBoundingBox') or {}
    bits = ['%s%s' % (n['type'].lower(), ' ' + n.get('name', '') if n.get('name') else '')]
    if bb:
        bits.append('%gx%g@%g,%g' % (round(bb['width']), round(bb['height']),
                                    round(bb['x'] - px), round(bb['y'] - py)))
    f = paint(n.get('fills'))
    if f:
        bits.append('fill=' + f)
    bits.append(strokes(n))
    r = n.get('cornerRadius')
    if r:
        bits.append('r=%g' % r)
    for eff in n.get('effects', []) or []:
        if eff.get('visible', True):
            bits.append('effect=%s/%s' % (eff['type'], round(eff.get('radius', 0))))
    if n['type'] == 'TEXT':
        st = n.get('style', {})
        bits.append('"%s"' % n.get('characters', '').replace('\n', '\\n'))
        bits.append('font=%s %s %s' % (st.get('fontFamily'), st.get('fontWeight'),
                                       st.get('fontSize')))
        if st.get('lineHeightPx'):
            bits.append('lh=%g' % round(st['lineHeightPx'], 1))
        if st.get('letterSpacing'):
            bits.append('ls=%g' % round(st['letterSpacing'], 2))
        if st.get('textCase'):
            bits.append('case=' + st['textCase'])
        if st.get('textAlignHorizontal'):
            bits.append('align=' + st['textAlignHorizontal'])
    if n.get('layoutMode') and n['layoutMode'] != 'NONE':
        bits.append('auto=%s gap=%s pad=%s' % (n['layoutMode'], n.get('itemSpacing'),
                                               n.get('padding')))
    if n.get('opacity') is not None and n['opacity'] < 1:
        bits.append('op=%g' % round(n['opacity'], 2))
    return pad + ' '.join(b for b in bits if b)


def walk(n, depth, px, py, out):
    out.append(line(n, depth, px, py))
    bb = n.get('absoluteBoundingBox') or {}
    for c in n.get('children', []):
        walk(c, depth + 1, bb.get('x', px), bb.get('y', py), out)


def main():
    os.makedirs('design/dump', exist_ok=True)
    for key in ORDER:
        doc = NODES[key]['document']
        out = []
        walk(doc, 0, 0, 0, out)
        path = 'design/dump/%s.txt' % key.replace(':', '-')
        open(path, 'w', encoding='utf-8').write('\n'.join(out))
        print(path, len(out), 'nodes')


if __name__ == '__main__':
    main()
