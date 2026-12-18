"""Génère les stickers de monnaie : un SVG (source) et un VectorDrawable Android, depuis les mêmes tracés."""
import math, sys

OUT = sys.argv[1]  # dossier de sortie : écrit les .svg et les ic_currency_*.xml
CREAM = "#FFF6DF"
INK = "#2B1B0B"

def rounded_poly(pts, r):
    """Chemin d'un polygone convexe aux coins arrondis (rayon r)."""
    n = len(pts); d = []
    for i in range(n):
        p0, p1, p2 = pts[i - 1], pts[i], pts[(i + 1) % n]
        def toward(a, b, dist):
            dx, dy = b[0] - a[0], b[1] - a[1]; l = math.hypot(dx, dy)
            return (a[0] + dx / l * dist, a[1] + dy / l * dist)
        a = toward(p1, p0, r); b = toward(p1, p2, r)
        d.append(("M" if i == 0 else "L") + f"{a[0]:.2f},{a[1]:.2f}")
        d.append(f"Q{p1[0]:.2f},{p1[1]:.2f} {b[0]:.2f},{b[1]:.2f}")
    return "".join(d) + "Z"

def rect_pts(cx, cy, w, h, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    return [(cx + x * c - y * s, cy + x * s + y * c) for x, y in [(-w/2, -h/2), (w/2, -h/2), (w/2, h/2), (-w/2, h/2)]]

def circle(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0Z"

def star(cx, cy, ro, ri, deg=-90, n=5):
    pts = []
    for i in range(n * 2):
        a = math.radians(deg + i * 180 / n); r = ro if i % 2 == 0 else ri
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return "M" + "L".join(f"{x:.2f},{y:.2f}" for x, y in pts) + "Z"

def sparkle(cx, cy, r):
    k = r * 0.28
    return f"M{cx},{cy-r}Q{cx+k},{cy-k} {cx+r},{cy}Q{cx+k},{cy+k} {cx},{cy+r}Q{cx-k},{cy+k} {cx-r},{cy}Q{cx-k},{cy-k} {cx},{cy-r}Z"

# Une forme : tracé, remplissage (couleur ou dégradé vertical (y0, y1, [(offset, couleur)])), contour
def S(d, fill=None, stroke=None, sw=0, fa=1.0, sa=1.0, join="round"):
    return dict(d=d, fill=fill, stroke=stroke, sw=sw, fa=fa, sa=sa, join=join)

def sticker(silhouette, body, shadow=(1.6, 2.4), border=7):
    """Autocollant : ombre portée, liseré crème découpé (contour épais de la silhouette), puis le dessin."""
    dx, dy = shadow
    shapes = [
        S(silhouette, fill="#000000", stroke="#000000", sw=border, fa=0.28, sa=0.28),
    ]
    return shapes, (dx, dy)

def billet():
    back = rect_pts(33, 31, 38, 22, 8)
    front = rect_pts(31, 33, 40, 23, -7)
    rb, rf = rounded_poly(back, 2.2), rounded_poly(front, 2.2)
    sil = rb + rf
    green = (21, 45, [(0, "#2F8F5E"), (1, "#175A3A")])
    greenB = (20, 42, [(0, "#245F44"), (1, "#123E2B")])
    return [
        ("shadow", S(sil, fill="#000000", stroke="#000000", sw=1, fa=0.30, sa=0.30)),
        ("back", S(rb, fill=greenB, stroke="#0C2A1D", sw=1)),
        ("front", S(rf, fill=green, stroke="#0C2A1D", sw=1)),
        ("frame", S(rounded_poly(rect_pts(31, 33, 34, 17, -7), 1.6), stroke="#CFE9D9", sw=0.7, sa=0.55)),
        ("ring", S(circle(31, 33, 5.6), stroke="#E7D3A0", sw=1.0, sa=0.95)),
        ("ringIn", S(circle(31, 33, 3.2), stroke="#E7D3A0", sw=0.7, sa=0.7)),
        ("star", S(star(31, 33.1, 2.1, 0.9), fill="#E7D3A0")),
    ]

def statuette():
    head = circle(32, 11.4, 4.9)
    torso = "M28.2,47L28.9,37Q27,33.6 27.5,28.4Q26.6,24.6 27.6,21.8Q29.4,19 32,19Q34.6,19 36.4,21.8Q37.4,24.6 36.5,28.4Q37,33.6 35.1,37L35.8,47Z"
    armL = "M27.2,22.2Q22.6,27.4 24.8,34.6L30.6,33.4L29.6,30L27.6,30.8Q26.8,27.4 28.6,24.6Z"
    armR = "M36.8,22.2Q41.4,27.4 39.2,34.6L33.4,33.4L34.4,30L36.4,30.8Q37.2,27.4 35.4,24.6Z"
    ped = "M20.5,53L23,46.6H41L43.5,53Z"
    base = rounded_poly([(16, 53), (48, 53), (48, 58.4), (16, 58.4)], 1.8)
    sil = head + torso + armL + armR + ped + base
    gold = (8, 56, [(0, "#F3DC9A"), (0.35, "#D9B35C"), (0.75, "#B88A32"), (1, "#8A6322")])
    goldD = (46, 59, [(0, "#B88A32"), (1, "#6E4C18")])
    EDGE = "#5E4115"
    shapes = [
        ("shadow", S(sil, fill="#000000", stroke="#000000", sw=1, fa=0.30, sa=0.30)),
        ("base", S(base, fill=goldD, stroke=EDGE, sw=0.9)),
        ("ped", S(ped, fill=gold, stroke=EDGE, sw=0.9)),
        ("torso", S(torso, fill=gold, stroke=EDGE, sw=0.9)),
        ("blade", S("M31.2,34L32.8,34L32.8,46.6L31.2,46.6Z", fill="#EBD9A2", stroke=EDGE, sw=0.7)),
        ("armL", S(armL, fill=gold, stroke=EDGE, sw=0.9)),
        ("armR", S(armR, fill=gold, stroke=EDGE, sw=0.9)),
        ("guard", S(rounded_poly([(28.4, 31.2), (35.6, 31.2), (35.6, 33.2), (28.4, 33.2)], 0.8), fill="#E2C57A", stroke=EDGE, sw=1.1)),
        ("head", S(head, fill=gold, stroke=EDGE, sw=0.9)),
        ("plate", S(rounded_poly([(22, 55.5), (42, 55.5), (42, 56.7), (22, 56.7)], 0.4), fill="#FFF3B8", fa=0.75)),
        ("hl1", S("M29.8,11Q30.2,8.6 32.2,8.2", stroke="#FFF6D8", sw=1.1, sa=0.8)),
        ("hl2", S("M28.4,23.6Q28.2,27 29,29.4", stroke="#FFF6D8", sw=1.0, sa=0.55)),
    ]
    return shapes

def fmt_alpha(v): return f"{v:.2f}".rstrip("0").rstrip(".")

def svg(shapes, name):
    defs, body = [], []
    for i, (n, s) in enumerate(shapes):
        attrs = [f'd="{s["d"]}"']
        f = s["fill"]
        if isinstance(f, tuple):
            y0, y1, stops = f; gid = f"g{i}"
            st = "".join(f'<stop offset="{o}" stop-color="{c}"/>' for o, c in stops)
            defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="0" y1="{y0}" x2="0" y2="{y1}">{st}</linearGradient>')
            attrs.append(f'fill="url(#{gid})"')
        elif f: attrs.append(f'fill="{f}"' + (f' fill-opacity="{fmt_alpha(s["fa"])}"' if s["fa"] < 1 else ""))
        else: attrs.append('fill="none"')
        if s["stroke"]:
            attrs.append(f'stroke="{s["stroke"]}" stroke-width="{s["sw"]}" stroke-linejoin="{s["join"]}" stroke-linecap="round"' + (f' stroke-opacity="{fmt_alpha(s["sa"])}"' if s["sa"] < 1 else ""))
        tr = ' transform="translate(1.6 2.4)"' if n == "shadow" else ""
        body.append(f'  <path id="{n}"{tr} ' + " ".join(attrs) + "/>")
    return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" width="64" height="64">\n'
            f'  <title>{name}</title>\n  <defs>' + "".join(defs) + '</defs>\n' + "\n".join(body) + "\n</svg>\n")

def vd(shapes, comment):
    out = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- {comment} -->",
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    xmlns:aapt="http://schemas.android.com/aapt"',
           '    android:width="64dp" android:height="64dp" android:viewportWidth="64" android:viewportHeight="64">']
    def argb(c, a): return "#" + format(round(a * 255), "02X") + c[1:]
    for n, s in shapes:
        ind = "    "
        wrap = n == "shadow"
        if wrap: out.append('    <group android:translateX="1.6" android:translateY="2.4">'); ind = "        "
        a = [f'{ind}<path', f'{ind}    android:pathData="{s["d"]}"']
        f = s["fill"]
        grad = None
        if isinstance(f, tuple): grad = f
        elif f: a.append(f'{ind}    android:fillColor="{argb(f, s["fa"])}"')
        if s["stroke"]:
            a.append(f'{ind}    android:strokeColor="{argb(s["stroke"], s["sa"])}" android:strokeWidth="{s["sw"]}" android:strokeLineJoin="{s["join"]}" android:strokeLineCap="round"')
        if grad:
            y0, y1, stops = grad
            items = "".join(f'\n{ind}            <item android:offset="{o}" android:color="{c}"/>' for o, c in stops)
            out.append("\n".join(a) + ">")
            out.append(f'{ind}    <aapt:attr name="android:fillColor">\n{ind}        <gradient android:type="linear" android:startX="0" android:startY="{y0}" android:endX="0" android:endY="{y1}">{items}\n{ind}        </gradient>\n{ind}    </aapt:attr>\n{ind}</path>')
        else:
            out.append("\n".join(a) + " />")
        if wrap: out.append("    </group>")
    out.append("</vector>")
    return "\n".join(out) + "\n"

for key, shapes, title in [("billet", billet(), "Billet vert (sticker)"), ("statuette", statuette(), "Statuette dorée (sticker)")]:
    open(f"{OUT}/{key}.svg", "w").write(svg(shapes, title))
    open(f"{OUT}/ic_currency_{key}.xml", "w").write(vd(shapes, f"{title} : source SVG docs/monnaie/{key}.svg. Généré avec les mêmes tracés."))
print("ok")
