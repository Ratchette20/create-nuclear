#!/usr/bin/env python3
"""Génère les textures 16x16 et les fichiers JSON des blocs de Create Nuclear.

Direction artistique : l'industrie de Create (tôles rivetées, laiton et cuivre patinés,
contours brun sombre, lumière chaude) passée au nucléaire (bandes de danger, vert uranium,
plomb, béton). Toutes les textures sont dessinées ici, aucune n'est reprise de Create.

Usage : python3 tools/generate_assets.py     (nécessite Pillow)
Relancer le script régénère tout ; les fichiers générés ne s'éditent pas à la main.
"""
import json
import math
import os
import random
import shutil
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ponder_data  # noqa: E402  (schémas et textes Ponder)
import recipes_data  # noqa: E402  (recettes et génération des minerais)
import hd_textures as hd  # noqa: E402  (textures de blocs 32x32)

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "forge", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "createnuclear")
DATA = os.path.join(ROOT, "data")
MOD = "createnuclear"

# ---------------------------------------------------------------- palette ---
OUTLINE = (38, 31, 29)          # brun très sombre, jamais du noir pur (comme Create)
STEEL = (146, 150, 150)
STEEL_DK = (88, 92, 96)
STEEL_LT = (182, 185, 180)
COPPER = (184, 104, 68)
COPPER_DK = (118, 62, 44)
COPPER_LT = (222, 142, 96)
BRASS = (204, 164, 78)
BRASS_DK = (140, 104, 46)
BRASS_LT = (240, 208, 130)
LEAD = (86, 94, 106)
LEAD_DK = (54, 60, 70)
LEAD_LT = (122, 130, 140)
CONCRETE = (166, 160, 148)
CONCRETE_DK = (118, 113, 104)
CONCRETE_LT = (196, 190, 176)
HAZARD_Y = (226, 186, 44)
HAZARD_K = (44, 38, 34)
IRON_DK = (50, 50, 56)          # métal sombre industriel (cadres)
IRON = (74, 76, 82)
IRON_LT = (108, 110, 116)
PANE = (60, 150, 210)
PANE_LT = (150, 222, 246)
PANE_DK = (30, 90, 150)
URANIUM = (150, 214, 74)
URANIUM_LT = (208, 244, 128)
URANIUM_DK = (72, 118, 40)
# Pastilles par niveau : naturel (olive terne), enrichi (vert), très enrichi (turquoise lumineux)
PELLET = {1: ((142, 158, 84), (180, 192, 118), (84, 96, 48)),
          2: (URANIUM, URANIUM_LT, URANIUM_DK),
          3: ((96, 236, 196), (170, 252, 226), (40, 150, 126))}
TIER_LABEL = {0: "empty", 1: "natural", 2: "low", 3: "high"}
TIER_FR = {1: "naturel", 2: "enrichi", 3: "très enrichi"}
TIER_EN = {1: "Natural", 2: "Enriched", 3: "Highly Enriched"}
WATER = (74, 128, 148)
WATER_DK = (44, 84, 104)
WATER_LT = (122, 176, 190)
GLASS_DK = (22, 40, 34)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


class Tex:
    def __init__(self, seed):
        self.im = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        self.rng = random.Random(seed)

    def px(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.im.putpixel((x, y), tuple(c) + (255,))

    def get(self, x, y):
        return self.im.getpixel((x, y))[:3]

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def fill_noise(self, base, amp=0.07):
        for y in range(16):
            for x in range(16):
                self.px(x, y, shade(base, 1 + self.rng.uniform(-amp, amp)))

    def plate(self, base, light, dark, amp=0.06):
        """Tôle biseautée : contour sombre, arête claire en haut/gauche, ombre en bas/droite."""
        self.fill_noise(base, amp)
        for i in range(16):
            self.px(i, 0, OUTLINE); self.px(i, 15, OUTLINE)
            self.px(0, i, OUTLINE); self.px(15, i, OUTLINE)
        for i in range(1, 15):
            self.px(i, 1, light); self.px(1, i, light)
            self.px(i, 14, dark); self.px(14, i, dark)
        self.px(1, 14, base); self.px(14, 1, base)

    def rivet(self, x, y, c, dk):
        self.px(x, y, c); self.px(x + 1, y, shade(c, 0.85))
        self.px(x, y + 1, shade(c, 0.85)); self.px(x + 1, y + 1, dk)

    def corner_rivets(self, c, dk, pos=(2, 12)):
        for x in pos:
            for y in pos:
                self.rivet(x, y, c, dk)

    def disc(self, cx, cy, r, c, edge=None):
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if d <= r:
                    self.px(x, y, c)
                elif edge is not None and d <= r + 1:
                    self.px(x, y, edge)

    def ring(self, cx, cy, r_out, r_in, c):
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if r_in <= d <= r_out:
                    self.px(x, y, c)

    def hazard(self, y0, y1, x0=2, x1=13):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, HAZARD_Y if ((x + y) // 2) % 2 == 0 else HAZARD_K)

    def save(self, name):
        path = os.path.join(ASSETS, "textures", "block", name + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.im.save(path)


# --------------------------------------------------------------- carcasses ---
# Une carcasse par matériau, utilisable dans n'importe quelle structure (c'est le contrôleur qui
# fait la cuve ou le pressuriseur). Look : plaques biseautées comme sur les références.

def sheen(t, light, strength=0.10):
    """Reflet en diagonale sur une plaque métallique."""
    for i in range(3, 13):
        for j in (i, i + 1):
            x, y = j, 15 - i
            if 1 < x < 14 and 1 < y < 14:
                t.px(x, y, shade(t.get(x, y), 1 + strength))


def casing_copper():
    t = Tex(1)
    t.plate(COPPER, COPPER_LT, COPPER_DK)
    sheen(t, COPPER_LT, 0.12)
    t.corner_rivets(COPPER_LT, COPPER_DK)
    return t


def casing_brass():
    t = Tex(2)
    t.plate(BRASS, BRASS_LT, BRASS_DK)
    sheen(t, BRASS_LT, 0.10)
    t.corner_rivets(BRASS_LT, BRASS_DK)
    return t


def casing_steel():
    """Acier sombre très riveté, comme la cuve de la seconde référence."""
    t = Tex(3)
    t.plate((66, 68, 74), IRON_LT, IRON_DK, amp=0.05)
    for x, y in ((3, 3), (7, 3), (11, 3), (3, 7), (11, 7), (3, 11), (7, 11), (11, 11)):
        t.px(x, y, (128, 130, 136)); t.px(x + 1, y + 1, IRON_DK)
    sheen(t, IRON_LT, 0.10)
    return t


def casing_lead():
    t = Tex(4)
    t.plate(LEAD, LEAD_LT, LEAD_DK)
    t.rect(2, 7, 13, 8, LEAD_DK)
    t.hazard(7, 8, 2, 13)
    t.corner_rivets(BRASS, BRASS_DK)
    return t


def casing_concrete():
    t = Tex(5)
    t.plate(CONCRETE, CONCRETE_LT, CONCRETE_DK, amp=0.08)
    for x in (4, 9, 12):                         # coulures d'humidité
        for y in range(2, 14):
            if t.rng.random() < 0.7:
                t.px(x, y, shade(t.get(x, y), 0.88))
    t.rect(2, 7, 13, 7, CONCRETE_DK)             # joints de coffrage
    t.rect(8, 2, 8, 6, CONCRETE_DK); t.rect(5, 8, 5, 13, CONCRETE_DK); t.rect(11, 8, 11, 13, CONCRETE_DK)
    return t


def observation_window():
    """Vitre blindée : cadre d'acier sombre, verre bleu lumineux comme sur la cuve de référence."""
    t = Tex(6)
    t.plate(IRON, IRON_LT, IRON_DK)
    t.rect(2, 2, 13, 13, OUTLINE)
    for y in range(3, 13):                        # dégradé du verre
        f = (y - 3) / 9.0
        c = tuple(int(PANE_LT[i] * (1 - f) + PANE_DK[i] * f) for i in range(3))
        t.rect(3, y, 12, y, c)
    for x in (5, 9):                              # traînées de lumière
        t.rect(x, 3, x, 12, shade(PANE_LT, 0.92))
    t.rect(4, 3, 4, 5, (236, 250, 255))
    t.corner_rivets(BRASS, BRASS_DK, pos=(0, 14))
    return t


def industrial_frame():
    """Cadre en métal sombre : les poutres noires riveteuses qui ceinturent les cuves."""
    t = Tex(7)
    t.plate(IRON_DK, IRON, (30, 30, 34), amp=0.04)
    t.rect(5, 2, 10, 13, IRON)                    # âme de la poutre
    t.rect(5, 2, 5, 13, IRON_LT); t.rect(10, 2, 10, 13, (34, 34, 38))
    for y in (3, 7, 11):
        t.rivet(7, y, (140, 142, 148), OUTLINE)
    return t


def brass_bracket():
    """Joint en laiton qui assemble les plaques aux angles."""
    t = Tex(8)
    t.plate(BRASS, BRASS_LT, BRASS_DK)
    t.rect(3, 3, 12, 12, BRASS_DK)
    t.rect(4, 4, 11, 11, BRASS)
    t.rect(4, 4, 11, 4, BRASS_LT); t.rect(4, 4, 4, 11, BRASS_LT)
    t.disc(8, 8, 2.2, BRASS_DK, OUTLINE)
    t.px(7, 7, BRASS_LT)
    t.corner_rivets(BRASS_LT, BRASS_DK, pos=(2, 12))
    return t


# bloc -> (matériau de core que ce bloc représente comme paroi)
WALL_BLOCKS = {
    "copper_casing": "copper",
    "brass_casing": "brass",
    "steel_casing": "steel",
    "lead_casing": "lead",
    "concrete_casing": "concrete",
    "observation_window": "glass",
    "industrial_frame": "steel",    # le cadre compte comme de l'acier
    "brass_bracket": "brass",       # le joint compte comme du laiton
    "fluid_port": "brass",          # le port compte comme du laiton
    "reactor_vessel_controller": "steel",
    "pressurizer_controller": "steel",
    "steam_generator_controller": "steel",
    "condenser_controller": "steel",
    "cooling_tower_controller": "steel",
    "turbine_controller": "steel",
    "cooling_tower_wall": "concrete",
}

# --------------------------------------------------------------- contrôleurs ---
PLATE_BY_KIND = {                     # plaque d'identification : la couleur dit de quelle structure il s'agit
    "reactor_vessel": URANIUM,
    "pressurizer": (214, 96, 62),
    "steam_generator": (226, 228, 220),
    "condenser": WATER_LT,
    "cooling_tower": CONCRETE_LT,
    "turbine": (232, 168, 64),
}
CREAM = (226, 218, 188)


def dial(t, cx, cy, needle):
    """Cadran : lunette en laiton, face crème, aiguille."""
    t.disc(cx, cy, 3.0, BRASS_DK, OUTLINE)
    t.disc(cx, cy, 2.3, CREAM)
    t.ring(cx, cy, 3.0, 2.3, BRASS)
    t.px(int(cx) - 1, int(cy) - 1, BRASS_LT)
    x, y = needle
    t.px(x, y, (186, 50, 38)); t.px(int(cx), int(cy), OUTLINE)


def controller(kind, seed):
    t = Tex(seed)
    t.plate(IRON, IRON_LT, IRON_DK)
    dial(t, 5, 5, (6, 4))
    dial(t, 11, 5, (10, 6))
    for i, c in enumerate(((150, 214, 74), (244, 204, 96), (222, 98, 78))):   # voyants
        x = 3 + i * 3
        t.rect(x, 9, x + 1, 10, OUTLINE); t.px(x, 9, c); t.px(x + 1, 9, shade(c, 1.15))
    plate = PLATE_BY_KIND[kind]
    t.rect(3, 12, 12, 13, OUTLINE)                      # plaque colorée
    t.rect(4, 12, 11, 12, plate); t.rect(4, 13, 11, 13, shade(plate, 0.75))
    return t


def fluid_port():
    t = Tex(20)
    t.plate(STEEL, STEEL_LT, STEEL_DK)
    t.disc(8, 8, 6.0, BRASS_DK, OUTLINE)          # bride
    t.disc(8, 8, 5.0, BRASS)
    t.ring(8, 8, 5.0, 4.0, BRASS_LT)
    t.disc(8, 8, 2.8, GLASS_DK, OUTLINE)          # orifice
    t.px(7, 7, STEEL_DK); t.px(8, 7, STEEL_DK)
    for dx, dy in ((-4, -4), (3, -4), (-4, 3), (3, 3)):
        t.px(8 + dx, 8 + dy, OUTLINE)
        t.px(8 + dx - 1 if dx < 0 else 8 + dx + 1, 8 + dy, BRASS_LT)
    return t


# ----------------------------------------------------------------- pupitres ---
# Pupitre de contrôle : un bureau bas et une rehausse à l'arrière, comme celui du premier plan de la
# seconde référence. Les quatre variantes se juxtaposent pour composer une salle de contrôle.
# Texture du dessus : lignes 0-9 visibles (devant -> derrière). Face de la rehausse : lignes 0-7 visibles.

CONSOLE_BODY = (128, 96, 48)


def console_side():
    t = Tex(40)
    t.plate(BRASS, BRASS_LT, BRASS_DK)
    t.corner_rivets(BRASS_LT, BRASS_DK)
    return t


def console_front():
    t = Tex(41)
    t.plate(CONSOLE_BODY, BRASS, shade(CONSOLE_BODY, 0.7))
    for y in range(4, 12, 2):                            # fentes d'aération
        t.rect(4, y, 11, y, OUTLINE)
    t.rivet(2, 2, BRASS_LT, BRASS_DK); t.rivet(12, 2, BRASS_LT, BRASS_DK)
    return t


def console_top(variant):
    t = Tex(42)
    t.plate(IRON_DK, IRON, (30, 30, 34), amp=0.04)
    t.rect(0, 10, 15, 15, BRASS_DK)                      # partie cachée sous la rehausse
    t.rect(0, 0, 15, 0, BRASS_LT)                        # bord avant en laiton
    if variant == "gauges":                              # rangée de boutons et voyants
        for i in range(4):
            x = 2 + i * 3
            t.rect(x, 3, x + 1, 4, OUTLINE); t.px(x, 3, (214, 160, 40)); t.px(x + 1, 3, (244, 204, 96))
        for i in range(4):
            x = 2 + i * 3
            t.rect(x, 7, x + 1, 8, OUTLINE); t.px(x, 7, (150, 214, 74) if i % 2 else (176, 52, 40))
    elif variant == "levers":                            # quatre leviers
        for i in range(4):
            x = 2 + i * 3
            t.rect(x, 6, x + 1, 8, BRASS_DK); t.rect(x, 6, x + 1, 6, BRASS_LT)
            t.rect(x, 2 if i % 2 else 3, x, 5, STEEL_LT)  # manche
            t.px(x, 2 if i % 2 else 3, (186, 50, 38) if i % 2 else (150, 214, 74))
    elif variant == "screens":                           # clavier et gros bouton d'arrêt d'urgence
        for r in range(2):
            for c in range(3):
                x, y = 2 + c * 3, 2 + r * 3
                t.rect(x, y, x + 1, y + 1, STEEL_DK); t.px(x, y, STEEL_LT)
        t.disc(12, 5, 2.4, (140, 30, 26), OUTLINE)
        t.px(11, 4, (232, 92, 72)); t.px(12, 4, (214, 70, 54))
    return t


def console_riser(variant):
    t = Tex(43)
    t.plate(IRON, IRON_LT, IRON_DK)
    t.rect(0, 8, 15, 15, BRASS_DK)                       # hors de la face visible
    if variant == "gauges":                              # trois grands cadrans
        for i, cx in enumerate((3, 8, 13)):
            dial(t, cx, 4, (cx + (1 if i % 2 else 0), 3))
    elif variant == "levers":                            # grille d'interrupteurs et voyants
        for r in range(2):
            for c in range(4):
                x, y = 2 + c * 3, 1 + r * 3
                t.rect(x, y, x + 1, y + 1, OUTLINE)
                t.px(x, y, (150, 214, 74) if (r + c) % 2 else (244, 204, 96))
                t.px(x + 1, y + 1, STEEL_DK)
    elif variant == "screens":                           # deux écrans avec courbes
        for x0 in (1, 9):
            t.rect(x0, 1, x0 + 5, 6, OUTLINE); t.rect(x0 + 1, 2, x0 + 4, 5, GLASS_DK)
            for i, y in enumerate((5, 4, 4, 3)):
                t.px(x0 + 1 + i, y, URANIUM)
            t.px(x0 + 4, 2, URANIUM_LT)
    return t


CONSOLES = [
    ("console_blank", "blank", "Pupitre vierge", "Blank Control Console"),
    ("console_gauges", "gauges", "Pupitre à cadrans", "Gauge Control Console"),
    ("console_levers", "levers", "Pupitre à leviers", "Lever Control Console"),
    ("console_screens", "screens", "Pupitre à écrans", "Screen Control Console"),
]


# ------------------------------------------------------------ internes de cuve ---

def fuel_channel_side(tier):
    """Emplacement de combustible : un fourreau d'acier, vide (fentes sombres) ou chargé (crayons verts)."""
    loaded = tier > 0
    base, lt, dk = PELLET[tier] if loaded else (None, None, None)
    t = Tex(30 + tier if loaded else 36)
    t.fill_noise((46, 52, 44) if loaded else (40, 44, 42), 0.05)
    for x0 in (2, 6, 10):
        for y in range(16):
            if loaded:
                t.px(x0, y, STEEL_LT); t.px(x0 + 1, y, STEEL_DK)
            else:
                t.px(x0, y, GLASS_DK); t.px(x0 + 1, y, shade(GLASS_DK, 0.7))
        if loaded:                                    # pastilles de combustible
            for y in range(2, 14):
                if y % 3 != 0:
                    t.px(x0, y, lt if y % 2 else base)
                    t.px(x0 + 1, y, dk)
    for x in range(16):                               # grilles d'espacement
        for y in (0, 1, 7, 8, 14, 15):
            t.px(x, y, STEEL_DK if y in (1, 8, 15) else STEEL)
        t.px(x, 0, OUTLINE); t.px(x, 15, OUTLINE)
    for y in range(16):
        t.px(0, y, OUTLINE); t.px(15, y, OUTLINE)
        t.px(14, y, shade(STEEL_DK, 0.9))
    return t


def fuel_channel_top(tier):
    loaded = tier > 0
    base, lt, dk = PELLET[tier] if loaded else (None, None, None)
    t = Tex(31 + tier if loaded else 37)
    t.fill_noise(STEEL_DK, 0.05)
    for cx in range(4):
        for cy in range(4):
            x, y = cx * 4, cy * 4
            t.rect(x, y, x + 3, y + 3, STEEL_DK)
            t.rect(x, y, x + 3, y, OUTLINE); t.rect(x, y, x, y + 3, OUTLINE)
            if loaded:
                t.rect(x + 1, y + 1, x + 2, y + 2, base)
                t.px(x + 1, y + 1, lt)
                t.px(x + 2, y + 2, dk)
            else:
                t.rect(x + 1, y + 1, x + 2, y + 2, GLASS_DK)
    return t


def control_rod_side():
    t = Tex(32)
    t.fill_noise((52, 60, 70), 0.05)
    for x in (3, 7, 11):                           # cannelures
        t.rect(x, 0, x, 15, shade((52, 60, 70), 0.7))
        t.rect(x + 1, 0, x + 1, 15, shade((52, 60, 70), 1.25))
    t.hazard(0, 1, 0, 15); t.hazard(14, 15, 0, 15)
    t.rect(0, 7, 15, 8, BRASS_DK); t.rect(0, 7, 15, 7, BRASS)
    for y in range(16):
        t.px(0, y, OUTLINE); t.px(15, y, OUTLINE)
    return t


def control_rod_top(level):
    """Dessus de grappe : quatre voyants jaunes, autant d'allumés que de quarts d'insertion (0 à 4)."""
    t = Tex(33)
    t.plate((52, 60, 70), LEAD_LT, LEAD_DK)
    t.ring(8, 6, 4.6, 3.4, HAZARD_Y)
    t.ring(8, 6, 3.4, 2.6, HAZARD_K)
    t.disc(8, 6, 2.2, STEEL_DK, OUTLINE)
    t.rect(7, 5, 8, 7, STEEL_LT)
    for i in range(4):                                 # jauge d'insertion
        x = 2 + i * 3
        t.rect(x, 12, x + 2, 13, OUTLINE)
        t.rect(x, 12, x + 2, 12, HAZARD_Y if i < level else (70, 66, 56))
        t.rect(x, 13, x + 2, 13, shade(HAZARD_Y, 0.7) if i < level else (46, 44, 40))
    return t


def graphite_moderator():
    t = Tex(34)
    t.plate((52, 52, 56), (84, 84, 90), (30, 30, 34), amp=0.12)
    for i in (5, 10):                              # réseau d'usinage
        t.rect(2, i, 13, i, (30, 30, 34))
        t.rect(i, 2, i, 13, (30, 30, 34))
    for _ in range(14):                            # éclats de graphite
        x, y = t.rng.randint(2, 13), t.rng.randint(2, 13)
        t.px(x, y, (112, 112, 120))
    return t


def neutron_reflector():
    t = Tex(35)
    t.plate(BRASS, BRASS_LT, BRASS_DK)
    for i in range(3, 13):                         # reflet en diagonale
        t.px(i, 15 - i, BRASS_LT)
        t.px(i + 1, 15 - i, shade(BRASS_LT, 0.92))
    t.corner_rivets(COPPER, COPPER_DK)
    t.disc(8, 8, 2.4, BRASS_DK, OUTLINE)
    t.px(7, 7, BRASS_LT)
    return t


# ----------------------------------------------------------------------- objets ---
class ItemTex:
    """Texture d'objet 16x16 sur fond transparent, avec contour automatique."""

    def __init__(self):
        self.pixels = {}

    def set(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.pixels[(x, y)] = tuple(c)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, c)

    def erase(self, x0, y0, x1, y1):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.pixels.pop((x, y), None)

    def disc(self, cx, cy, r, c):
        for y in range(16):
            for x in range(16):
                if math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r:
                    self.set(x, y, c)

    def outline(self):
        for (x, y) in list(self.pixels):
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if (x + dx, y + dy) not in self.pixels:
                    self.set(x + dx, y + dy, OUTLINE)

    def save(self, name):
        self.outline()
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for (x, y), c in self.pixels.items():
            im.putpixel((x, y), c + (255,))
        path = os.path.join(ASSETS, "textures", "item", name + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        im.save(path)


def item_assembly_wrench():
    """Clé d'assemblage : manche en laiton, tête d'acier à bouche ouverte."""
    t = ItemTex()
    for i in range(8):                                  # manche en diagonale
        x, y = 2 + i, 13 - i
        t.set(x, y, BRASS_LT if i % 3 == 0 else BRASS)
        t.set(x + 1, y, BRASS_DK)
    t.disc(11, 5, 3.7, STEEL)                           # tête
    t.erase(10, 4, 11, 5)                               # orifice
    t.erase(12, 2, 14, 4)                               # bouche ouverte
    for (x, y) in list(t.pixels):
        if x >= 9 and y <= 8 and t.pixels[(x, y)] == STEEL:
            if (x, y) in ((9, 4), (10, 2), (11, 2), (9, 5)):
                t.set(x, y, STEEL_LT)
            elif x + y >= 17:
                t.set(x, y, STEEL_DK)
    t.set(9, 8, BRASS_LT); t.set(8, 9, BRASS_DK)       # bague de jonction
    return t


def item_network_relay(encoded):
    """Relais réseau : cartouche de données. Vierge, l'écran est éteint ; encodé, il affiche une courbe verte."""
    t = ItemTex()
    t.rect(4, 2, 11, 13, IRON)
    t.rect(4, 2, 11, 2, IRON_LT); t.rect(4, 2, 4, 13, IRON_LT)
    t.rect(11, 3, 11, 13, IRON_DK); t.rect(5, 13, 11, 13, IRON_DK)
    t.erase(4, 2, 4, 2)                                 # coin biseauté
    for i, x in enumerate(range(5, 11)):                # contacts en laiton
        t.set(x, 12, BRASS if i % 2 == 0 else BRASS_DK)
    t.rect(5, 4, 10, 8, OUTLINE); t.rect(6, 5, 9, 7, GLASS_DK)
    if encoded:
        for x, y in ((6, 7), (7, 6), (8, 6), (9, 5)):
            t.set(x, y, URANIUM)
        t.set(9, 5, URANIUM_LT)
        t.rect(6, 10, 7, 10, URANIUM_LT); t.set(8, 10, URANIUM)
        for x in range(5, 11):                          # halo de l'écran
            t.set(x, 3, URANIUM_DK)
    else:
        t.rect(6, 10, 7, 10, STEEL); t.set(8, 10, STEEL_DK)
    return t


def item_fuel_assembly(tier):
    """Assemblage de combustible : un faisceau de crayons à pastilles vertes entre deux embouts de laiton."""
    t = ItemTex()
    for x0 in (3, 6, 9):
        t.rect(x0, 3, x0 + 1, 13, STEEL_LT)
        t.rect(x0 + 1, 3, x0 + 1, 13, STEEL_DK)
        for y in range(5, 12):
            if y % 3 != 0:
                t.set(x0, y, PELLET[tier][1] if y % 2 else PELLET[tier][0])
                t.set(x0 + 1, y, PELLET[tier][2])
        t.rect(x0, 2, x0 + 1, 2, BRASS_LT); t.rect(x0, 14, x0 + 1, 14, BRASS_DK)
    t.rect(2, 8, 11, 8, STEEL_DK); t.rect(2, 9, 11, 9, STEEL)
    return t



# ----------------------------------------------------------------- tuyaux ---
PIPE_PALETTES = {"copper": (COPPER, COPPER_LT, COPPER_DK), "brass": (BRASS, BRASS_LT, BRASS_DK),
                 "steel": ((66, 68, 74), IRON_LT, IRON_DK), "lead": (LEAD, LEAD_LT, LEAD_DK)}


def pipe_tex(material, seed):
    """Tuyau : tôle du matériau avec un collier de laiton au milieu (visible sur les bras et le noyau)."""
    base, light, dark = PIPE_PALETTES[material]
    t = Tex(seed)
    t.plate(base, light, dark, amp=0.05)
    t.rect(0, 6, 15, 9, shade(dark, 0.9))
    t.rect(0, 6, 15, 6, BRASS_LT); t.rect(0, 7, 15, 8, BRASS); t.rect(0, 9, 15, 9, BRASS_DK)
    for x in (2, 6, 10, 13):
        t.px(x, 7, BRASS_LT); t.px(x, 8, BRASS_DK)
    return t


def machine_tex(light, seed, accent):
    """Pompe / vanne : tôle d'acier, grande bague de laiton et voyant coloré au centre."""
    t = Tex(seed)
    t.plate((66, 68, 74), IRON_LT, IRON_DK, amp=0.05)
    t.rect(1, 1, 14, 14, shade((66, 68, 74), 0.9))
    t.rect(2, 2, 13, 3, BRASS); t.rect(2, 12, 13, 13, BRASS_DK)
    t.rect(2, 2, 3, 13, BRASS); t.rect(12, 2, 13, 13, BRASS_DK)
    t.rect(5, 5, 10, 10, accent)
    t.rect(6, 6, 9, 9, light)
    return t


def machine_core(name_tex, lo, hi):
    box = {"from": [lo] * 3, "to": [hi] * 3,
           "faces": {d: {"texture": "#pipe"} for d in ("north", "south", "east", "west", "up", "down")}}
    tex = {"pipe": f"{MOD}:block/{name_tex}", "particle": f"{MOD}:block/{name_tex}"}
    return {"parent": "minecraft:block/block", "textures": tex, "elements": [box]}


def pipe_models(name):
    """Noyau 6x6x6, bras vers le nord, forme droite pour l'objet. Texture : block/<name>."""
    tex = {"pipe": f"{MOD}:block/{name}", "particle": f"{MOD}:block/{name}"}

    def box(frm, to):
        faces = {d: {"texture": "#pipe"} for d in ("north", "south", "east", "west", "up", "down")}
        return {"from": frm, "to": to, "faces": faces}
    return (
        {"parent": "minecraft:block/block", "textures": tex, "elements": [box([5, 5, 5], [11, 11, 11])]},
        {"parent": "minecraft:block/block", "textures": tex, "elements": [box([5, 5, 0], [11, 11, 5])]},
        {"parent": "minecraft:block/block", "textures": tex, "elements": [box([5, 5, 0], [11, 11, 16])]},
    )


# ------------------------------------------------------------- ressources ---
STONE = (126, 126, 122)
DEEPSLATE = (68, 68, 74)
YELLOWCAKE = (232, 204, 62)


def ore_tex(base, fleck, seed):
    """Minerai : pierre bruitée avec des amas de filons colorés."""
    t = Tex(seed)
    t.fill_noise(base, 0.06)
    for _ in range(5):
        cx, cy = t.rng.randrange(2, 14), t.rng.randrange(2, 14)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1), (-1, 0)):
            if t.rng.random() < 0.8:
                t.px(cx + dx, cy + dy, fleck[t.rng.randrange(len(fleck))])
    for x in range(16):
        t.px(x, 0, shade(base, 0.82)); t.px(x, 15, shade(base, 0.82))
    for y in range(16):
        t.px(0, y, shade(base, 0.82)); t.px(15, y, shade(base, 0.82))
    return t


URANIUM_FLECKS = [URANIUM, URANIUM_LT, URANIUM_DK]
LEAD_FLECKS = [(150, 160, 176), (112, 122, 138), (176, 184, 196)]


def item_chunk(base, light, dark):
    """Morceau de minerai brut : bloc irrégulier à facettes."""
    t = ItemTex()
    for (x0, y0, x1, y1) in ((4, 6, 11, 11), (5, 4, 10, 12), (3, 7, 12, 10)):
        t.rect(x0, y0, x1, y1, base)
    t.rect(5, 4, 8, 5, light); t.rect(4, 6, 6, 7, light)
    t.rect(9, 9, 11, 11, dark); t.rect(8, 11, 10, 12, dark); t.rect(11, 7, 12, 9, dark)
    t.set(7, 8, light); t.set(9, 6, dark)
    return t


def item_pile(base, light, dark):
    """Petit tas de poudre ou de gravillons."""
    t = ItemTex()
    rows = ((7, 8, 9), (6, 7, 8, 9, 10), (4, 5, 6, 7, 8, 9, 10, 11), (3, 4, 5, 6, 7, 8, 9, 10, 11, 12))
    for i, xs in enumerate(rows):
        for x in xs:
            t.set(x, 5 + i * 2, base); t.set(x, 6 + i * 2, base)
    for x in (6, 7, 8): t.set(x, 7, light)
    for x in (5, 6): t.set(x, 9, light)
    for x in (9, 10, 11, 12): t.set(x, 12, dark)
    for x in (4, 5, 6, 7, 8, 9, 10, 11): t.set(x, 13, dark)
    return t


def item_ingot(base, light, dark):
    t = ItemTex()
    t.rect(3, 6, 12, 10, base)
    t.rect(4, 5, 11, 5, light); t.rect(3, 6, 12, 6, light)
    t.rect(3, 10, 12, 10, dark); t.rect(12, 7, 12, 9, dark)
    t.erase(3, 5, 3, 5); t.erase(12, 5, 12, 5)
    t.set(4, 7, light); t.set(5, 7, light)
    return t


def item_yellowcake():
    t = item_pile(YELLOWCAKE, (248, 232, 128), (168, 140, 36))
    return t


ITEMS = [   # (nom, fonction, français, anglais)
    ("assembly_wrench", item_assembly_wrench, "Clé d'assemblage", "Assembly Wrench"),
    ("network_relay_blank", lambda: item_network_relay(False), "Relais réseau vierge", "Blank Network Relay"),
    ("network_relay", lambda: item_network_relay(True), "Relais réseau", "Network Relay"),
    ("raw_uranium", lambda: item_chunk((120, 168, 70), URANIUM_LT, (64, 98, 38)), "Uranium brut", "Raw Uranium"),
    ("crushed_uranium", lambda: item_pile((110, 150, 64), URANIUM_LT, (56, 84, 34)), "Uranium concassé", "Crushed Uranium"),
    ("yellowcake", item_yellowcake, "Yellowcake", "Yellowcake"),
    ("raw_lead", lambda: item_chunk(LEAD_LT, (168, 178, 192), LEAD_DK), "Plomb brut", "Raw Lead"),
    ("lead_ingot", lambda: item_ingot(LEAD, LEAD_LT, LEAD_DK), "Lingot de plomb", "Lead Ingot"),
    ("steel_ingot", lambda: item_ingot(STEEL, STEEL_LT, STEEL_DK), "Lingot d'acier", "Steel Ingot"),
    ("fuel_assembly_natural", lambda: item_fuel_assembly(1), "Assemblage de combustible naturel", "Natural Fuel Assembly"),
    ("fuel_assembly_low", lambda: item_fuel_assembly(2), "Assemblage de combustible enrichi", "Enriched Fuel Assembly"),
    ("fuel_assembly_high", lambda: item_fuel_assembly(3), "Assemblage de combustible très enrichi", "Highly Enriched Fuel Assembly"),
]

SIMPLE_ITEMS = {"raw_uranium", "crushed_uranium", "yellowcake", "raw_lead", "lead_ingot", "steel_ingot"}

MESSAGES_FR = {
    "message.createnuclear.meltdown": "Fusion du cœur en %s, %s, %s !",
    "message.createnuclear.console.inserted": "Relais réseau inséré dans le pupitre",
    "message.createnuclear.console.removed": "Relais réseau retiré",
    "message.createnuclear.console.has_relay": "Ce pupitre contient déjà un relais (accroupi, main vide : le reprendre)",
    "gui.createnuclear.console.title": "Pupitre de contrôle",
    "gui.createnuclear.console.no_relay": "Aucun relais réseau",
    "gui.createnuclear.console.signal_lost": "SIGNAL PERDU",
    "gui.createnuclear.console.temperature": "Température",
    "gui.createnuclear.console.pressure": "Pression",
    "gui.createnuclear.console.power": "Puissance",
    "gui.createnuclear.console.fluid": "Fluide : %s B",
    "gui.createnuclear.console.status.normal": "NORMAL",
    "gui.createnuclear.console.status.overpressure": "SURPRESSION",
    "gui.createnuclear.console.status.overheat": "SURCHAUFFE",
    "message.createnuclear.console.no_relay": "Aucun relais dans ce pupitre",
    "message.createnuclear.console.signal_lost": "Signal perdu : la structure n'est plus assemblée",
    "message.createnuclear.console.header": "— %s —",
    "message.createnuclear.console.temperature": "Température : %s °C",
    "message.createnuclear.console.pressure": "Pression : %s bar",
    "message.createnuclear.console.power": "Puissance thermique : %s MW",
    "message.createnuclear.console.status": "État : %s",
    "message.createnuclear.console.fluid": "Fluide : %s (%s mB)",
    "message.createnuclear.assembly.success": "Structure assemblée : %s (volume intérieur %s)",
    "message.createnuclear.assembly.relay_encoded": "Relais réseau encodé",
    "message.createnuclear.assembly.no_blank_relay": "Aucun relais vierge : la structure est assemblée mais rien n'a été encodé",
    "message.createnuclear.assembly.not_a_controller": "Aucun contrôleur sur cette structure",
    "message.createnuclear.assembly.multiple_controllers": "Plusieurs contrôleurs : une structure n'en a qu'un",
    "message.createnuclear.assembly.too_small": "Structure trop petite : il faut au moins 3 blocs de côté",
    "message.createnuclear.assembly.too_big": "Structure trop grande pour ce type",
    "message.createnuclear.assembly.incomplete_shell": "Coque incomplète ou bloc en trop en %s, %s, %s",
    "message.createnuclear.assembly.interior_blocked": "Bloc interdit à l'intérieur en %s, %s, %s",
    "message.createnuclear.assembly.internals_not_allowed": "Composants de cuve interdits dans cette structure (%s, %s, %s)",
    "message.createnuclear.control_rod": "Grappe insérée à %s %% (signal Redstone : 0 = insérée, 15 = retirée)",
    "tooltip.createnuclear.relay.bound": "Lié à : %s",
    "tooltip.createnuclear.relay.position": "%s en %s, %s, %s",
    "tooltip.createnuclear.relay.blank": "Utiliser la clé d'assemblage sur une structure pour l'encoder",
}
MESSAGES_EN = {
    "message.createnuclear.meltdown": "Core meltdown at %s, %s, %s!",
    "message.createnuclear.console.inserted": "Network relay inserted into the console",
    "message.createnuclear.console.removed": "Network relay removed",
    "message.createnuclear.console.has_relay": "This console already holds a relay (sneak with an empty hand to take it)",
    "gui.createnuclear.console.title": "Control console",
    "gui.createnuclear.console.no_relay": "No network relay",
    "gui.createnuclear.console.signal_lost": "SIGNAL LOST",
    "gui.createnuclear.console.temperature": "Temperature",
    "gui.createnuclear.console.pressure": "Pressure",
    "gui.createnuclear.console.power": "Power",
    "gui.createnuclear.console.fluid": "Fluid : %s B",
    "gui.createnuclear.console.status.normal": "NORMAL",
    "gui.createnuclear.console.status.overpressure": "OVERPRESSURE",
    "gui.createnuclear.console.status.overheat": "OVERHEAT",
    "message.createnuclear.console.no_relay": "No relay in this console",
    "message.createnuclear.console.signal_lost": "Signal lost: the structure is no longer assembled",
    "message.createnuclear.console.header": "— %s —",
    "message.createnuclear.console.temperature": "Temperature: %s °C",
    "message.createnuclear.console.pressure": "Pressure: %s bar",
    "message.createnuclear.console.power": "Thermal power: %s MW",
    "message.createnuclear.console.status": "Status: %s",
    "message.createnuclear.console.fluid": "Fluid: %s (%s mB)",
    "message.createnuclear.assembly.success": "Structure assembled: %s (interior volume %s)",
    "message.createnuclear.assembly.relay_encoded": "Network relay encoded",
    "message.createnuclear.assembly.no_blank_relay": "No blank relay: the structure is assembled but nothing was encoded",
    "message.createnuclear.assembly.not_a_controller": "No controller on this structure",
    "message.createnuclear.assembly.multiple_controllers": "Several controllers: a structure has only one",
    "message.createnuclear.assembly.too_small": "Structure too small: at least 3 blocks per side",
    "message.createnuclear.assembly.too_big": "Structure too big for this type",
    "message.createnuclear.assembly.incomplete_shell": "Incomplete shell or extra block at %s, %s, %s",
    "message.createnuclear.assembly.interior_blocked": "Forbidden block inside at %s, %s, %s",
    "message.createnuclear.assembly.internals_not_allowed": "Vessel internals not allowed in this structure (%s, %s, %s)",
    "message.createnuclear.control_rod": "Control rod inserted at %s %% (Redstone signal: 0 = inserted, 15 = withdrawn)",
    "tooltip.createnuclear.relay.bound": "Linked to: %s",
    "tooltip.createnuclear.relay.position": "%s at %s, %s, %s",
    "tooltip.createnuclear.relay.blank": "Use the assembly wrench on a structure to encode it",
}


# ------------------------------------------------------------------ catalogue ---
KIND_FR = {"reactor_vessel": "Cuve du réacteur", "pressurizer": "Pressuriseur",
           "steam_generator": "Générateur de vapeur", "condenser": "Condenseur",
           "cooling_tower": "Tour aéroréfrigérante", "turbine": "Turbine"}
KIND_EN = {"reactor_vessel": "Reactor Vessel", "pressurizer": "Pressurizer",
           "steam_generator": "Steam Generator", "condenser": "Condenser",
           "cooling_tower": "Cooling Tower", "turbine": "Turbine"}
MAT_FR = {"copper": "cuivre", "brass": "laiton", "steel": "acier", "lead": "plomb", "concrete": "béton"}
MAT_EN = {"copper": "Copper", "brass": "Brass", "steel": "Steel", "lead": "Lead", "concrete": "Concrete"}


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")


def write_loot(name):
    write_json(f"{DATA}/{MOD}/loot_tables/blocks/{name}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
                   "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


ORE_DROPS = {"uranium_ore": "raw_uranium", "deepslate_uranium_ore": "raw_uranium",
             "lead_ore": "raw_lead", "deepslate_lead_ore": "raw_lead"}


def write_ore_loot(name):
    """Minerai : lui-même avec Toucher de soie, sinon le minerai brut (Fortune compte)."""
    write_json(f"{DATA}/{MOD}/loot_tables/blocks/{name}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{
            "type": "minecraft:alternatives", "children": [
                {"type": "minecraft:item", "name": f"{MOD}:{name}", "conditions": [{
                    "condition": "minecraft:match_tool",
                    "predicate": {"enchantments": [{"enchantment": "minecraft:silk_touch", "levels": {"min": 1}}]}}]},
                {"type": "minecraft:item", "name": f"{MOD}:{ORE_DROPS[name]}", "functions": [
                    {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                    {"function": "minecraft:explosion_decay"}]}]}]}]})


def console_model(variant):
    """Bureau (y 0-8, toute la profondeur) + rehausse à l'arrière (y 8-16, z 10-16). Face avant = nord."""
    def face(tex, uv=None, cull=None):
        f = {"texture": f"#{tex}"}
        if uv:
            f["uv"] = uv
        if cull:
            f["cullface"] = cull
        return f
    return {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{MOD}:block/console_side",
            "side": f"{MOD}:block/console_side",
            "front": f"{MOD}:block/console_front",
            "top": f"{MOD}:block/console_top_{variant}",
            "riser": f"{MOD}:block/console_riser_{variant}",
        },
        "elements": [
            {"from": [0, 0, 0], "to": [16, 8, 16],
             "faces": {"north": face("front", cull="north"), "south": face("side", cull="south"),
                       "east": face("side", cull="east"), "west": face("side", cull="west"),
                       "up": face("top"), "down": face("side", cull="down")}},
            {"from": [0, 8, 10], "to": [16, 16, 16],
             "faces": {"north": face("riser", [0, 0, 16, 8]), "south": face("side", cull="south"),
                       "east": face("side", [10, 0, 16, 8], "east"), "west": face("side", [10, 0, 16, 8], "west"),
                       "up": face("side", [0, 10, 16, 16], "up")}},
        ],
    }


def check_against_core():
    """Chaque matériau déclaré dans :core doit avoir un bloc de paroi, et inversement."""
    import re
    path = os.path.join(ROOT, "..", "..", "..", "..", "core", "src", "main", "java", "io", "github", "ratchette20",
                        "createnuclear", "core", "structure", "Materials.java")
    with open(path, encoding="utf-8") as f:
        src = f.read()
    in_core = set(re.findall(r'new Material\("(\w+)"', src))
    here = set(WALL_BLOCKS.values())
    if in_core != here:
        raise SystemExit(f"Matériaux désynchronisés. Dans core seulement : {sorted(in_core - here)} ; "
                         f"ici seulement : {sorted(here - in_core)}")


def hsave(t, name):
    path = os.path.join(ASSETS, "textures", "block", name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    t.save(path)


def main():
    check_against_core()
    for sub in ("textures", "blockstates", "models", "lang", "ponder"):
        shutil.rmtree(os.path.join(ASSETS, sub), ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, MOD), ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, "minecraft"), ignore_errors=True)

    blocks = []   # (name, modèle, dureté, fr, en) ; modèle : all | console:<variante> | fuel_channel | control_rod
    hsave(hd.console_side(), "console_side"); hsave(hd.console_front(), "console_front")
    for name, variant, nfr, nen in CONSOLES:
        hsave(hd.console_top(variant), f"console_top_{variant}")
        hsave(hd.console_riser(variant), f"console_riser_{variant}")
        blocks.append((name, "console:" + variant, 4.0, nfr, nen))

    casing_fns = {"copper": hd.copper_wall, "brass": hd.brass_wall, "steel": hd.steel_wall,
                  "lead": hd.lead_wall, "concrete": hd.concrete_wall}
    for mat, fn in casing_fns.items():
        name = f"{mat}_casing"
        hsave(fn(), name)
        blocks.append((name, "all", 5.0 if mat != "concrete" else 4.0,
                       f"Carcasse en {MAT_FR[mat]}", f"{MAT_EN[mat]} Casing"))
    hsave(hd.window(), "observation_window")
    blocks.append(("observation_window", "all", 3.0, "Fenêtre d'observation", "Observation Window"))
    hsave(hd.frame_beam(), "industrial_frame")
    blocks.append(("industrial_frame", "all", 5.0, "Cadre industriel", "Industrial Frame"))
    hsave(hd.bracket(), "brass_bracket")
    blocks.append(("brass_bracket", "all", 5.0, "Joint en laiton", "Brass Bracket"))

    for i, kind in enumerate(PLATE_BY_KIND):
        name = f"{kind}_controller"
        hsave(hd.controller(kind, 100 + i), name)
        blocks.append((name, "all", 6.0, f"Contrôleur — {KIND_FR[kind]}", f"{KIND_EN[kind]} Controller"))

    hsave(hd.tower_wall(), "cooling_tower_wall")
    blocks.append(("cooling_tower_wall", "tower_wall", 4.0, "Paroi de tour de refroidissement", "Cooling Tower Wall"))
    hsave(hd.fluid_port(), "fluid_port")
    blocks.append(("fluid_port", "all", 5.0, "Port de fluide", "Fluid Port"))

    for tier, label in TIER_LABEL.items():
        hsave(hd.fuel_side(tier, 30 + tier), f"fuel_channel_{label}_side")
        hsave(hd.fuel_top(tier, 40 + tier), f"fuel_channel_{label}_top")
    blocks.append(("fuel_channel", "fuel_channel", 4.0, "Emplacement de combustible", "Fuel Channel"))
    hsave(hd.rod_side(), "control_rod_side")
    for level in range(5):
        hsave(hd.rod_top(level), f"control_rod_top_{level}")
    blocks.append(("control_rod", "control_rod", 4.0, "Grappe de contrôle", "Control Rod"))
    for oname, base, flecks, seed, nfr, nen in (
            ("uranium_ore", STONE, URANIUM_FLECKS, 200, "Minerai d'uranium", "Uranium Ore"),
            ("deepslate_uranium_ore", DEEPSLATE, URANIUM_FLECKS, 201, "Minerai d'uranium des abîmes", "Deepslate Uranium Ore"),
            ("lead_ore", STONE, LEAD_FLECKS, 202, "Minerai de plomb", "Lead Ore"),
            ("deepslate_lead_ore", DEEPSLATE, LEAD_FLECKS, 203, "Minerai de plomb des abîmes", "Deepslate Lead Ore")):
        hsave(hd.ore(base, flecks[0], seed, flecks[1]), oname)
        blocks.append((oname, "all", 3.0, nfr, nen))
    for i, (pm, nfr, nen) in enumerate((("copper", "cuivre", "Copper"), ("brass", "laiton", "Brass"),
                                         ("steel", "acier", "Steel"), ("lead", "plomb", "Lead"))):
        hsave(hd.pipe(pm, 300 + i), f"pipe_{pm}")
        blocks.append((f"pipe_{pm}", "pipe", 3.0, f"Tuyau en {nfr}", f"{nen} Pipe"))
    hsave(hd.machine((150, 154, 158), (44, 48, 54), 320), "pump_off")
    hsave(hd.machine((200, 250, 130), (70, 130, 40), 321), "pump_on")
    hsave(hd.machine((200, 250, 130), (60, 100, 40), 322), "valve_open")
    hsave(hd.machine((255, 120, 90), (130, 34, 26), 323), "valve_closed")
    blocks.append(("pump", "machine", 4.0, "Pompe", "Pump"))
    blocks.append(("valve", "machine", 4.0, "Vanne", "Valve"))
    hsave(hd.pipe("steel", 310), "vent_pipe")
    blocks.append(("vent_pipe", "pipe", 3.0, "Tuyau d'évacuation", "Vent Pipe"))
    hsave(hd.moderator(), "graphite_moderator")
    blocks.append(("graphite_moderator", "all", 3.0, "Modérateur en graphite", "Graphite Moderator"))
    hsave(hd.reflector(), "neutron_reflector")
    blocks.append(("neutron_reflector", "all", 4.0, "Réflecteur de neutrons", "Neutron Reflector"))

    fr = {f"itemGroup.{MOD}": "Create Nuclear", **MESSAGES_FR}
    en = {f"itemGroup.{MOD}": "Create Nuclear", **MESSAGES_EN}
    for kind in PLATE_BY_KIND:
        fr[f"structure.{MOD}.{kind}"] = KIND_FR[kind]
        en[f"structure.{MOD}.{kind}"] = KIND_EN[kind]
    for name, model, _, nfr, nen in blocks:
        fr[f"block.{MOD}.{name}"] = nfr
        en[f"block.{MOD}.{name}"] = nen
        item_parent = f"{MOD}:block/{name}"
        if model.startswith("console:"):
            write_json(f"{ASSETS}/blockstates/{name}.json", {"variants": {
                f"facing={d}": ({"model": f"{MOD}:block/{name}", "y": y} if y else {"model": f"{MOD}:block/{name}"})
                for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
            write_json(f"{ASSETS}/models/block/{name}.json", console_model(model.split(":")[1]))
        elif model == "tower_wall":
            tex = {"all": f"{MOD}:block/{name}", "particle": f"{MOD}:block/{name}"}
            faces = {d: {"texture": "#all"} for d in ("north", "south", "east", "west", "up", "down")}
            # Face extérieure au nord : la paroi recule de 2 px par palier, ce qui dessine le fût incliné de la tour.
            steps = [([0, 0, 0], [16, 5, 16]), ([0, 5, 1], [16, 11, 16]), ([0, 11, 2], [16, 16, 16])]
            write_json(f"{ASSETS}/models/block/{name}.json", {"parent": "minecraft:block/block", "textures": tex,
                       "elements": [{"from": a, "to": b, "faces": faces} for a, b in steps]})
            write_json(f"{ASSETS}/blockstates/{name}.json", {"variants": {
                f"facing={d}": ({"model": f"{MOD}:block/{name}", "y": y} if y else {"model": f"{MOD}:block/{name}"})
                for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
        elif model == "fuel_channel":
            for label in TIER_LABEL.values():
                write_json(f"{ASSETS}/models/block/fuel_channel_{label}.json",
                           {"parent": "minecraft:block/cube_column",
                            "textures": {"end": f"{MOD}:block/fuel_channel_{label}_top",
                                         "side": f"{MOD}:block/fuel_channel_{label}_side"}})
            write_json(f"{ASSETS}/blockstates/{name}.json", {"variants": {
                f"tier={tier}": {"model": f"{MOD}:block/fuel_channel_{label}"} for tier, label in TIER_LABEL.items()}})
            item_parent = f"{MOD}:block/fuel_channel_empty"
        elif model == "machine":
            off, on, size = ("pump_off", "pump_on", (3, 13)) if name == "pump" else ("valve_open", "valve_closed", (4, 12))
            write_json(f"{ASSETS}/models/block/{name}_idle.json", machine_core(off, *size))
            write_json(f"{ASSETS}/models/block/{name}_active.json", machine_core(on, *size))
            rotations = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270},
                         "up": {"x": 270}, "down": {"x": 90}}
            write_json(f"{ASSETS}/blockstates/{name}.json", {"multipart": [
                {"when": {"powered": "false"}, "apply": {"model": f"{MOD}:block/{name}_idle"}},
                {"when": {"powered": "true"}, "apply": {"model": f"{MOD}:block/{name}_active"}}] + [
                {"when": {d: "true"}, "apply": {"model": f"{MOD}:block/pipe_steel_arm", **rot}} for d, rot in rotations.items()]})
            item_parent = f"{MOD}:block/{name}_idle"
        elif model == "pipe":
            core, arm, straight = pipe_models(name)
            write_json(f"{ASSETS}/models/block/{name}_core.json", core)
            write_json(f"{ASSETS}/models/block/{name}_arm.json", arm)
            write_json(f"{ASSETS}/models/block/{name}_inventory.json", straight)
            arm_model = f"{MOD}:block/{name}_arm"
            rotations = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270},
                         "up": {"x": 270}, "down": {"x": 90}}
            write_json(f"{ASSETS}/blockstates/{name}.json", {"multipart": [
                {"apply": {"model": f"{MOD}:block/{name}_core"}}] + [
                {"when": {d: "true"}, "apply": {"model": arm_model, **rot}} for d, rot in rotations.items()]})
            item_parent = f"{MOD}:block/{name}_inventory"
        elif model == "control_rod":
            for level in range(5):
                write_json(f"{ASSETS}/models/block/control_rod_{level}.json",
                           {"parent": "minecraft:block/cube_column",
                            "textures": {"end": f"{MOD}:block/control_rod_top_{level}",
                                         "side": f"{MOD}:block/control_rod_side"}})
            write_json(f"{ASSETS}/blockstates/{name}.json", {"variants": {
                f"insertion={level}": {"model": f"{MOD}:block/control_rod_{level}"} for level in range(5)}})
            item_parent = f"{MOD}:block/control_rod_0"
        else:
            write_json(f"{ASSETS}/blockstates/{name}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
            write_json(f"{ASSETS}/models/block/{name}.json",
                       {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{name}"}})
        write_json(f"{ASSETS}/models/item/{name}.json", {"parent": item_parent})
        write_ore_loot(name) if name in ORE_DROPS else write_loot(name)

    for name, fn, nfr, nen in ITEMS:
        fn().save(name)
        fr[f"item.{MOD}.{name}"] = nfr
        en[f"item.{MOD}.{name}"] = nen
        write_json(f"{ASSETS}/models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})
    # Ponder : schémas .nbt + textes ; chaque bloc cité doit exister dans le mod.
    known = {b[0] for b in blocks}
    for name, (_, bl) in ponder_data.schematics().items():
        for spec in bl.values():
            ident = (spec if isinstance(spec, str) else spec[0]).split(":")[1]
            assert ident in known, f"schéma Ponder {name} : bloc inconnu {ident}"
    ponder_data.write_all(ASSETS)
    # Recettes : tout objet du mod cité doit exister (bloc ou objet).
    known_all = known | {i[0] for i in ITEMS}
    for rname, body in recipes_data.recipes().items():
        if body["type"] == f"{MOD}:relay_duplication":
            continue   # recette à code : aucun ingrédient à vérifier
        refs = [v["item"] for v in body.get("key", {}).values()] + [i["item"] for i in body.get("ingredients", [])]
        refs += [body["result"]["item"]] if isinstance(body.get("result"), dict) else [body["result"]] if "result" in body else []
        refs += [r["item"] for r in body.get("results", [])]
        for ref in refs:
            if ref.startswith(MOD + ":"):
                assert ref.split(":")[1] in known_all, f"recette {rname} : {ref} inconnu"
    print(recipes_data.write_all(DATA), "recettes")
    pdir = os.path.join(ROOT, "..", "java", "io", "github", "ratchette20", "createnuclear", "ponder")
    os.makedirs(pdir, exist_ok=True)
    with open(os.path.join(pdir, "PonderCatalog.java"), "w", encoding="utf-8") as f:
        f.write(ponder_data.java_catalog())
    fr.update(ponder_data.lang("fr"))
    en.update(ponder_data.lang("en"))
    write_json(f"{ASSETS}/lang/fr_fr.json", fr)
    write_json(f"{ASSETS}/lang/en_us.json", en)

    values = [f"{MOD}:{b[0]}" for b in blocks]
    write_json(f"{DATA}/minecraft/tags/blocks/mineable/pickaxe.json", {"replace": False, "values": values})
    write_json(f"{DATA}/minecraft/tags/blocks/needs_iron_tool.json", {"replace": False, "values": values})

    # Catalogues Java générés : gardent le code et les ressources alignés (aucune lecture de fichier au démarrage).
    java_dir = os.path.join(ROOT, "..", "java", "io", "github", "ratchette20", "createnuclear", "registry")
    lines = ["package io.github.ratchette20.createnuclear.registry;", "",
             "import java.util.List;", "",
             "/** Généré par tools/generate_assets.py : ne pas modifier à la main. */",
             "public final class BlockCatalog {", "",
             "    /**",
             "     * Un bloc du mod.",
             "     *",
             "     * @param wallMaterial identifiant du matériau de core que ce bloc représente comme paroi de",
             "     *                     structure, ou null si ce n'est pas une paroi",
             "     * @param kind         cube, console (pupitre orienté en gradins), fuel_channel ou control_rod",
             "     */",
             "    public record Entry(String name, float hardness, String wallMaterial, String kind) {",
             "    }", "",
             "    public static final List<Entry> BLOCKS = List.of("]
    for i, (n, model, h, _, _) in enumerate(blocks):
        mat = WALL_BLOCKS.get(n)
        mat_java = f'"{mat}"' if mat else "null"
        kind = model.split(":")[0] if model != "all" else "cube"
        lines.append(f'            new Entry("{n}", {h}F, {mat_java}, "{kind}"){"," if i < len(blocks) - 1 else ""}')
    lines += ["    );", "",
              "    /** Le bloc de ce nom, ou null s'il n'est pas dans le catalogue. */",
              "    public static Entry byName(String name) {",
              "        for (Entry entry : BLOCKS) {",
              "            if (entry.name().equals(name)) {",
              "                return entry;",
              "            }",
              "        }",
              "        return null;",
              "    }", "",
              "    private BlockCatalog() {", "    }", "}", ""]
    with open(os.path.join(java_dir, "BlockCatalog.java"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines))

    lines = ["package io.github.ratchette20.createnuclear.registry;", "",
             "/** Généré par tools/generate_assets.py : noms de registre des objets. */",
             "public final class ItemCatalog {", ""]
    lines += [f'    public static final String {n.upper()} = "{n}";' for n, _, _, _ in ITEMS]
    simple = [n for n, _, _, _ in ITEMS if n in SIMPLE_ITEMS]
    lines += ["", "    /** Objets sans comportement particulier : enregistrés en boucle. */",
              "    public static final java.util.List<String> SIMPLE = java.util.List.of("
              + ", ".join(f'"{n}"' for n in simple) + ");"]
    lines += ["", "    private ItemCatalog() {", "    }", "}", ""]
    with open(os.path.join(java_dir, "ItemCatalog.java"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print(f"{len(blocks)} blocs, {len(ITEMS)} objets, "
          f"{len(os.listdir(os.path.join(ASSETS, 'textures', 'block')))} textures de blocs")


if __name__ == "__main__":
    main()
