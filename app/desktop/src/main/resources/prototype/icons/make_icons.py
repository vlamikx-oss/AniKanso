#!/usr/bin/env python3
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
# PROTOTYPE (wayfinder ticket 13, Design language): writes the three launcher-icon concepts as SVG, beside itself.
# Each concept has Android's adaptive layers (108x108, the 66 dp circle in the middle is the safe zone), a monochrome
# layer for themed icons, and a composite cut to the visible 72x72 for the desktop. Run: python3 make_icons.py
import math, os

HERE = os.path.dirname(os.path.abspath(__file__))
C = 54.0


def enso(cx, cy, radius, width, start=120.0, sweep=320.0, steps=160, tail_from=0.7, phase=0.6):
    """The same brush geometry as Common.kt's ensoPath: a thin entry, a full body, a tapering dry tail."""
    outer, inner = [], []
    for i in range(steps + 1):
        t = i / steps
        a = math.radians(start + sweep * t)
        entry = min(t / 0.12, 1.0) ** 0.6
        tail = (1 - (t - tail_from) / (1 - tail_from)) ** 1.4 if t > tail_from else 1.0
        w = width * (0.35 + 0.65 * entry) * (0.15 + 0.85 * tail) * (1 + 0.08 * math.sin(t * 9))
        r = radius * (1 + 0.025 * math.sin(t * 2 * math.pi * 1.3 + phase))
        outer.append((cx + (r + w / 2) * math.cos(a), cy + (r + w / 2) * math.sin(a)))
        inner.append((cx + (r - w / 2) * math.cos(a), cy + (r - w / 2) * math.sin(a)))
    pts = outer + inner[::-1]
    return "M" + " L".join(f"{x:.2f} {y:.2f}" for x, y in pts) + " Z"


def strands(cx, cy, radius, width, start=120.0, sweep=320.0):
    """Dry-brush bristles: two thin strokes that split off along the tail."""
    paths = []
    for off, w in ((-0.28, 0.22), (0.30, 0.18)):
        s = start + sweep * 0.62
        paths.append(enso(cx, cy, radius + width * off, width * w * 2.2, start=s, sweep=sweep * 0.38, steps=80,
                          tail_from=0.2, phase=1.1))
    return paths


def svg(view, body, size=108):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view}" width="{size}" height="{size}">\n'
            f'{body}\n</svg>\n')


def play(cx, cy, s):
    """A play triangle with softened corners, pointing right, centred optically."""
    x0, y0 = cx - s * 0.38, cy - s * 0.5
    x1, y1 = cx - s * 0.38, cy + s * 0.5
    x2, y2 = cx + s * 0.55, cy
    return (f'<path d="M{x0:.2f} {y0:.2f} L{x2:.2f} {y2:.2f} L{x1:.2f} {y1:.2f} Z" '
            f'stroke-linejoin="round" stroke-width="{s * 0.16:.2f}"/>')


CONCEPTS = {}

# 1. Progress ensō (variant A, Shelf): a faint full track and the brush stroke over three quarters, on the brand colour.
bg1 = ('<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#E8553A"/>'
       '<stop offset="1" stop-color="#B8291A"/></linearGradient></defs><rect width="108" height="108" fill="url(#g)"/>')
fg1_track = f'<circle cx="54" cy="54" r="22" fill="none" stroke="#FFFFFF" stroke-opacity="0.28" stroke-width="2.2"/>'
fg1_stroke = enso(C, C, 22, 8.5, start=-90, sweep=275)
CONCEPTS[1] = (bg1, f'{fg1_track}<path d="{fg1_stroke}" fill="#FFFFFF"/>',
               f'<circle cx="54" cy="54" r="22" fill="none" stroke="#000" stroke-opacity="0.35" stroke-width="2.2"/>'
               f'<path d="{fg1_stroke}" fill="#000"/>')

# 2. Sumi ensō (variant B, Ink): ink on washi, an open ring with dry bristles and a vermilion seal in its gap.
bg2 = '<rect width="108" height="108" fill="#F3ECDD"/>'
ring2 = enso(C, C, 21, 8.0)
seal = '<rect x="47.2" y="70.6" width="8.4" height="8.4" rx="1.4" transform="rotate(-6 51.4 74.8)"/>'
fg2 = (f'<path d="{ring2}" fill="#1D1B18"/>' + "".join(f'<path d="{p}" fill="#1D1B18"/>' for p in strands(C, C, 21, 8.0))
       + f'<g fill="#D9381E">{seal}</g>')
mono2 = (f'<path d="{ring2}" fill="#000"/>' + "".join(f'<path d="{p}" fill="#000"/>' for p in strands(C, C, 21, 8.0))
         + f'<g fill="#000">{seal}</g>')
CONCEPTS[2] = (bg2, fg2, mono2)

# 3. Ensō and play (variant C, Poster): a bold white ring around a play mark, on a vivid poster gradient.
bg3 = ('<defs><linearGradient id="g" x1="0" y1="1" x2="1" y2="0"><stop offset="0" stop-color="#5B2A86"/>'
       '<stop offset="0.55" stop-color="#C2185B"/><stop offset="1" stop-color="#FF7043"/></linearGradient></defs>'
       '<rect width="108" height="108" fill="url(#g)"/>')
ring3 = enso(C, C, 22, 9.5)
CONCEPTS[3] = (bg3,
               f'<path d="{ring3}" fill="#FFFFFF"/><g fill="#FFFFFF" stroke="#FFFFFF">{play(56, 54, 15)}</g>',
               f'<path d="{ring3}" fill="#000"/><g fill="#000" stroke="#000">{play(56, 54, 15)}</g>')

for n, (bg, fg, mono) in CONCEPTS.items():
    files = {
        f"icon{n}-background.svg": svg("0 0 108 108", bg),
        f"icon{n}-foreground.svg": svg("0 0 108 108", fg),
        f"icon{n}-monochrome.svg": svg("0 0 108 108", mono),
        # The desktop's icon: the visible 72x72, rounded like a launcher tile, same layers.
        f"icon{n}-desktop.svg": svg("18 18 72 72",
                                    '<clipPath id="tile"><rect x="18" y="18" width="72" height="72" rx="16"/></clipPath>'
                                    f'<g clip-path="url(#tile)">{bg}{fg}</g>', size=256),
    }
    for name, text in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(text)
print("wrote", len(CONCEPTS) * 4, "files to", HERE)
