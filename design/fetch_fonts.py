"""Fetch the three Figma typefaces as static TTFs into composeResources/font.

The mockup uses Cinzel 700 (display), Plus Jakarta Sans 500/700 (UI) and
JetBrains Mono 600/700 (numerals). Google's CSS endpoint only serves EOT/WOFF,
and Android/Compose needs TTF, so pull the variable TTFs from the google/fonts
mirror and pin each weight with fontTools.
"""
import os
import urllib.request

from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

DEST = 'shared/src/commonMain/composeResources/font'
BASE = 'https://cdn.jsdelivr.net/gh/google/fonts@main/ofl'
JOBS = [
    ('cinzel/Cinzel[wght].ttf', 700, 'cinzel_bold.ttf'),
    ('plusjakartasans/PlusJakartaSans[wght].ttf', 500, 'jakarta_medium.ttf'),
    ('plusjakartasans/PlusJakartaSans[wght].ttf', 700, 'jakarta_bold.ttf'),
    ('jetbrainsmono/JetBrainsMono[wght].ttf', 600, 'jetbrains_semibold.ttf'),
    ('jetbrainsmono/JetBrainsMono[wght].ttf', 700, 'jetbrains_bold.ttf'),
]


def fetch(path):
    url = BASE + '/' + urllib.parse.quote(path)
    with urllib.request.urlopen(url, timeout=120) as r:
        return r.read()


def main():
    os.makedirs(DEST, exist_ok=True)
    cache = {}
    for src, weight, out in JOBS:
        if src not in cache:
            cache[src] = fetch(src)
            print('fetched', src, len(cache[src]), 'bytes')
        path = os.path.join(DEST, out)
        with open(path + '.var', 'wb') as fh:
            fh.write(cache[src])
        font = TTFont(path + '.var')
        try:
            inst = instantiateVariableFont(font, {'wght': weight}, updateFontNames=True)
        except ValueError:
            # Some STAT tables (JetBrains Mono) omit an axis value for 600.
            inst = instantiateVariableFont(font, {'wght': weight}, updateFontNames=False)
        inst.save(path)
        os.remove(path + '.var')
        with open(path, 'rb') as fh:
            magic = fh.read(4)
        print('%-24s %-4s %7d bytes  %s' % (out, weight, os.path.getsize(path), magic.hex()))


if __name__ == '__main__':
    import urllib.parse
    main()
