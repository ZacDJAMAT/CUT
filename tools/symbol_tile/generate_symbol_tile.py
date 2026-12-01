"""Génère la tuile de symboles du fond de révélation des cartes (bg_reveal_symbols.webp).

Le dessin du booster (bg_booster_cinema.webp) ne se répète pas : ses bords coupent des symboles. Ce script isole
chaque symbole entier du dessin, puis les redistribue sans chevauchement dans une tuile qui se répète sans raccord
(un symbole qui dépasse d'un bord réapparaît au bord opposé). Les symboles gardent exactement leur taille : affichée
à l'échelle du booster fermé, la tuile montre les mêmes symboles que le pack, sans zoom ni miroir.

Sortie : l'opacité des traits seule (RGB noir, alpha = trait), à demi-résolution comme le dessin décodé par l'app.
Le placement est tiré avec une graine fixe : relancer le script redonne la même tuile.

Usage : python generate_symbol_tile.py <bg_booster_cinema.webp> <bg_reveal_symbols.webp>
Dépendances : opencv-python, numpy.
"""
import sys

import cv2
import numpy as np

# Même neutralisation du dégradé que l'app : gris pondéré, seuil et transition des traits
NEUTRAL_WEIGHTS = (0.4, 0.2, 0.4)  # R, G, B
STROKE_GRAY_THRESHOLD = 0.19
STROKE_GRAY_RANGE = 0.06

# Taille de la tuile en pixels du dessin source (pleine résolution) : à l’échelle du pack, ~442 × 883 dp (plus haut qu’un écran)
TILE_WIDTH = 2400
TILE_HEIGHT = 4800

# Fusion des morceaux d'un même symbole, et taille minimale d'un symbole (en dessous : éclats, traits de mouvement)
MERGE_KERNEL = 31
MIN_SYMBOL_SIZE = 120

# Espace libre autour de chaque symbole, et distance minimale entre deux exemplaires du même symbole
MARGIN = 30
SAME_SYMBOL_MIN_DISTANCE = 1100

PLACEMENT_ROUNDS = 8
PLACEMENT_ATTEMPTS = 400
SEED = 7


def stroke_alpha(source):
    image = source.astype(np.float32) / 255.0
    blue, green, red = image[..., 0], image[..., 1], image[..., 2]
    wr, wg, wb = NEUTRAL_WEIGHTS
    gray = wr * red + wg * green + wb * blue
    return np.clip((STROKE_GRAY_THRESHOLD - gray) / STROKE_GRAY_RANGE, 0.0, 1.0)


def extract_symbols(alpha):
    """Symboles entiers du dessin (ceux coupés par un bord sont écartés), chacun sur fond transparent."""
    height, width = alpha.shape
    mask = (alpha > 0.05).astype(np.uint8)
    merged = cv2.dilate(mask, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (MERGE_KERNEL, MERGE_KERNEL)))
    count, labels, stats, _ = cv2.connectedComponentsWithStats(merged, 8)
    symbols = []
    for label in range(1, count):
        x, y, w, h, _ = stats[label]
        if x <= 2 or y <= 2 or x + w >= width - 2 or y + h >= height - 2:
            continue
        if max(w, h) < MIN_SYMBOL_SIZE:
            continue
        symbols.append(alpha[y:y + h, x:x + w] * (labels[y:y + h, x:x + w] == label))
    return symbols


def wrapped(y, x, h, w):
    return (np.arange(y, y + h) % TILE_HEIGHT)[:, None], (np.arange(x, x + w) % TILE_WIDTH)[None, :]


def wrapped_distance(p, q):
    dy, dx = abs(p[0] - q[0]), abs(p[1] - q[1])
    dy, dx = min(dy, TILE_HEIGHT - dy), min(dx, TILE_WIDTH - dx)
    return (dy * dy + dx * dx) ** 0.5


def build_tile(symbols):
    rng = np.random.default_rng(SEED)
    tile = np.zeros((TILE_HEIGHT, TILE_WIDTH), np.float32)
    occupied = np.zeros((TILE_HEIGHT, TILE_WIDTH), np.uint8)
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (MARGIN * 2 + 1, MARGIN * 2 + 1))
    footprints = [
        cv2.dilate(cv2.copyMakeBorder((s > 0.02).astype(np.uint8), MARGIN, MARGIN, MARGIN, MARGIN,
                                      cv2.BORDER_CONSTANT, 0), kernel)
        for s in symbols
    ]
    sizes = [s.shape[0] * s.shape[1] for s in symbols]
    # Les plus grands d'abord à chaque tour : les petits comblent ensuite les trous
    order = []
    for _ in range(PLACEMENT_ROUNDS):
        order += sorted(rng.permutation(len(symbols)).tolist(), key=lambda k: -sizes[k])
    positions = {k: [] for k in range(len(symbols))}
    for k in order:
        symbol, footprint = symbols[k], footprints[k]
        for _ in range(PLACEMENT_ATTEMPTS):
            y, x = int(rng.integers(0, TILE_HEIGHT)), int(rng.integers(0, TILE_WIDTH))
            center = (y + footprint.shape[0] // 2, x + footprint.shape[1] // 2)
            if any(wrapped_distance(center, q) < SAME_SYMBOL_MIN_DISTANCE for q in positions[k]):
                continue
            rows, cols = wrapped(y, x, *footprint.shape)
            if np.any(occupied[rows, cols] & footprint):
                continue
            occupied[rows, cols] |= footprint
            positions[k].append(center)
            rows, cols = wrapped(y + MARGIN, x + MARGIN, *symbol.shape)
            tile[rows, cols] = np.maximum(tile[rows, cols], symbol)
            break
    return tile


def main(source_path, output_path):
    alpha = stroke_alpha(cv2.imread(source_path))
    tile = build_tile(extract_symbols(alpha))
    half = cv2.resize(tile, (TILE_WIDTH // 2, TILE_HEIGHT // 2), interpolation=cv2.INTER_AREA)
    rgba = np.zeros((TILE_HEIGHT // 2, TILE_WIDTH // 2, 4), np.uint8)
    rgba[..., 3] = np.clip(half * 255.0 + 0.5, 0, 255).astype(np.uint8)
    cv2.imwrite(output_path, rgba, [cv2.IMWRITE_WEBP_QUALITY, 101])  # 101 = sans perte


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
