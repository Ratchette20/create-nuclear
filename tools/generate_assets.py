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

from PIL import Image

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
URANIUM = (150, 214, 74)
URANIUM_LT = (208, 244, 128)
URANIUM_DK = (72, 118, 40)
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

def hatch(t, base_dk, lt, cx=8, cy=8):
    t.disc(cx, cy, 4.2, base_dk, OUTLINE)
    t.ring(cx, cy, 3.2, 2.2, lt)
    t.px(cx - 1, cy - 1, lt)


def casing_reactor_vessel_copper():
    t = Tex(1)
    t.plate(COPPER, COPPER_LT, COPPER_DK)
    t.corner_rivets(BRASS, BRASS_DK)
    hatch(t, COPPER_DK, BRASS)
    return t


def casing_reactor_vessel_steel():
    t = Tex(2)
    t.plate(STEEL, STEEL_LT, STEEL_DK)
    t.corner_rivets(BRASS, BRASS_DK)
    hatch(t, STEEL_DK, STEEL_LT)
    return t


def casing_reactor_vessel_reinforced():
    t = Tex(3)
    t.plate(LEAD, LEAD_LT, LEAD_DK)
    t.hazard(11, 12)
    t.corner_rivets(BRASS, BRASS_DK, pos=(2, 12))
    t.rect(2, 11, 3, 12, LEAD)  # les rivets bas passent sous la bande
    t.hazard(11, 12, 4, 11)
    t.rivet(2, 2, BRASS, BRASS_DK); t.rivet(12, 2, BRASS, BRASS_DK)
    t.rivet(2, 12, BRASS, BRASS_DK); t.rivet(12, 12, BRASS, BRASS_DK)
    t.disc(8, 6, 3.4, LEAD_DK, OUTLINE)
    t.ring(8, 6, 2.6, 1.8, HAZARD_Y)
    return t


def casing_pressurizer(variant):
    t = Tex(4 if variant == "steel" else 5)
    if variant == "steel":
        t.plate(STEEL, STEEL_LT, STEEL_DK)
        band, band_lt = STEEL_DK, STEEL
    else:
        t.plate(LEAD, LEAD_LT, LEAD_DK)
        band, band_lt = LEAD_DK, LEAD
    for y in (3, 11):                           # cordons de soudure
        if variant == "steel":
            t.rect(2, y, 13, y + 1, band)
            t.rect(2, y, 13, y, band_lt)
        else:                                   # version plomb : cordons à bandes de danger
            t.hazard(y, y + 1)
    t.disc(8, 8, 2.6, (226, 218, 188), OUTLINE)  # manomètre
    t.px(8, 7, (190, 52, 40)); t.px(8, 8, (190, 52, 40)); t.px(9, 9, OUTLINE)
    t.rivet(2, 2, BRASS, BRASS_DK); t.rivet(12, 2, BRASS, BRASS_DK)
    return t


def casing_steam_generator(variant):
    t = Tex(6 if variant == "copper_tubes" else 7)
    if variant == "copper_tubes":
        t.plate(COPPER, COPPER_LT, COPPER_DK)
        tube, tube_lt, tube_dk = BRASS, BRASS_LT, BRASS_DK
    else:
        t.plate(STEEL, STEEL_LT, STEEL_DK)
        tube, tube_lt, tube_dk = COPPER, COPPER_LT, COPPER_DK
    for x in (3, 7, 11):                         # trois tubes verticaux
        t.rect(x, 2, x + 1, 13, tube)
        t.rect(x, 2, x, 13, tube_lt)
        t.rect(x + 1, 2, x + 1, 13, tube_dk)
        t.rect(x - 1, 2, x + 2, 2, OUTLINE)      # brides
        t.rect(x - 1, 13, x + 2, 13, OUTLINE)
        t.rect(x - 1, 3, x + 2, 3, tube_dk)
        t.rect(x - 1, 12, x + 2, 12, tube_dk)
    return t


def casing_condenser(variant):
    t = Tex(8 if variant == "water_cooled" else 9)
    t.plate(STEEL, STEEL_LT, STEEL_DK)
    if variant == "water_cooled":
        for y in (3, 9):                         # deux tuyaux d'eau
            t.rect(2, y, 13, y + 3, WATER)
            t.rect(2, y, 13, y, WATER_LT)
            t.rect(2, y + 3, 13, y + 3, WATER_DK)
            t.rect(2, y - 1, 13, y - 1, OUTLINE)
            t.rect(2, y + 4, 13, y + 4, OUTLINE)
            for x in (3, 12):
                t.rect(x, y - 1, x, y + 4, BRASS_DK)
                t.px(x, y, BRASS_LT)
    else:
        for i, y in enumerate(range(2, 14, 2)):  # ailettes de refroidissement
            t.rect(2, y, 13, y, STEEL_DK if i % 2 == 0 else OUTLINE)
            t.rect(2, y + 1, 13, y + 1, STEEL_LT if i % 2 == 0 else STEEL)
    return t


def casing_cooling_tower(variant):
    t = Tex(10 if variant == "natural_draft" else 11)
    t.plate(CONCRETE, CONCRETE_LT, CONCRETE_DK, amp=0.08)
    for x in (4, 9, 12):                         # coulures d'humidité
        for y in range(2, 14):
            if t.rng.random() < 0.7:
                t.px(x, y, shade(t.get(x, y), 0.88))
    if variant == "natural_draft":
        t.rect(2, 7, 13, 7, CONCRETE_DK)         # joints de coffrage
        t.rect(8, 2, 8, 6, CONCRETE_DK); t.rect(5, 8, 5, 13, CONCRETE_DK); t.rect(11, 8, 11, 13, CONCRETE_DK)
    else:
        t.disc(8, 8, 5.2, STEEL_DK, OUTLINE)     # grille de ventilateur
        t.disc(8, 8, 4.2, GLASS_DK)
        t.rect(3, 7, 12, 8, STEEL_DK)
        t.rect(7, 3, 8, 12, STEEL_DK)
        t.rect(7, 7, 8, 8, BRASS)
    return t


CASINGS = [
    ("reactor_vessel", "copper", casing_reactor_vessel_copper),
    ("reactor_vessel", "steel", casing_reactor_vessel_steel),
    ("reactor_vessel", "reinforced", casing_reactor_vessel_reinforced),
    ("pressurizer", "steel", lambda: casing_pressurizer("steel")),
    ("pressurizer", "reinforced", lambda: casing_pressurizer("reinforced")),
    ("steam_generator", "copper_tubes", lambda: casing_steam_generator("copper_tubes")),
    ("steam_generator", "steel_tubes", lambda: casing_steam_generator("steel_tubes")),
    ("condenser", "water_cooled", lambda: casing_condenser("water_cooled")),
    ("condenser", "air_cooled", lambda: casing_condenser("air_cooled")),
    ("cooling_tower", "natural_draft", lambda: casing_cooling_tower("natural_draft")),
    ("cooling_tower", "forced_draft", lambda: casing_cooling_tower("forced_draft")),
]

# --------------------------------------------------------------- contrôleurs ---
FRAME_BY_KIND = {
    "reactor_vessel": (BRASS, BRASS_LT, BRASS_DK),
    "pressurizer": (COPPER, COPPER_LT, COPPER_DK),
    "steam_generator": (STEEL_LT, (222, 224, 218), STEEL),
    "condenser": (WATER, WATER_LT, WATER_DK),
    "cooling_tower": (CONCRETE, CONCRETE_LT, CONCRETE_DK),
}


def controller(kind, seed):
    base, lt, dk = FRAME_BY_KIND[kind]
    t = Tex(seed)
    t.plate(base, lt, dk)
    t.rect(3, 3, 12, 9, OUTLINE)                  # écran
    t.rect(4, 4, 11, 8, GLASS_DK)
    pts = [7, 7, 6, 6, 5, 6, 5, 4]               # courbe de mesure
    for i, y in enumerate(pts):
        t.px(4 + i, y, URANIUM)
        if i % 2 == 0:
            t.px(4 + i, y - 1, URANIUM_DK if y - 1 >= 4 else GLASS_DK)
    t.px(11, 4, URANIUM_LT)
    t.rect(3, 11, 4, 12, OUTLINE); t.px(3, 11, URANIUM); t.px(4, 11, URANIUM_LT)   # voyants
    t.rect(6, 11, 7, 12, OUTLINE); t.px(6, 11, (214, 160, 40)); t.px(7, 11, (244, 204, 96))
    t.rect(9, 11, 10, 12, OUTLINE); t.px(9, 11, (176, 52, 40)); t.px(10, 11, (222, 98, 78))
    t.rivet(12, 11, dk, OUTLINE)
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


# ------------------------------------------------------------ internes de cuve ---

def fuel_assembly_side():
    t = Tex(30)
    t.fill_noise((46, 52, 44), 0.05)
    for x0 in (2, 6, 10):                         # crayons de combustible
        for y in range(16):
            t.px(x0, y, STEEL_LT); t.px(x0 + 1, y, STEEL_DK)
        for y in range(2, 14):
            if y % 3 != 0:
                t.px(x0, y, URANIUM_LT if y % 2 else URANIUM)
                t.px(x0 + 1, y, URANIUM_DK)
    for x in range(16):                            # grilles d'espacement
        for y in (0, 1, 7, 8, 14, 15):
            t.px(x, y, STEEL_DK if y in (1, 8, 15) else STEEL)
        t.px(x, 0, OUTLINE); t.px(x, 15, OUTLINE)
    for y in range(16):
        t.px(0, y, OUTLINE); t.px(15, y, OUTLINE)
        t.px(14, y, shade(STEEL_DK, 0.9))
    return t


def fuel_assembly_top():
    t = Tex(31)
    t.fill_noise(STEEL_DK, 0.05)
    for cx in range(4):
        for cy in range(4):
            x, y = cx * 4, cy * 4
            t.rect(x, y, x + 3, y + 3, STEEL_DK)
            t.rect(x, y, x + 3, y, OUTLINE); t.rect(x, y, x, y + 3, OUTLINE)
            t.rect(x + 1, y + 1, x + 2, y + 2, URANIUM)
            t.px(x + 1, y + 1, URANIUM_LT)
            t.px(x + 2, y + 2, URANIUM_DK)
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


def control_rod_top():
    t = Tex(33)
    t.plate((52, 60, 70), LEAD_LT, LEAD_DK)
    t.ring(8, 8, 5.4, 4.0, HAZARD_Y)
    t.ring(8, 8, 4.0, 3.0, HAZARD_K)
    t.disc(8, 8, 2.6, STEEL_DK, OUTLINE)
    t.rect(7, 6, 8, 9, STEEL_LT)
    t.rect(6, 7, 9, 8, STEEL_LT)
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


# ------------------------------------------------------------------ catalogue ---
KIND_FR = {"reactor_vessel": "Cuve du réacteur", "pressurizer": "Pressuriseur",
           "steam_generator": "Générateur de vapeur", "condenser": "Condenseur",
           "cooling_tower": "Tour aéroréfrigérante"}
KIND_EN = {"reactor_vessel": "Reactor Vessel", "pressurizer": "Pressurizer",
           "steam_generator": "Steam Generator", "condenser": "Condenser",
           "cooling_tower": "Cooling Tower"}
VAR_FR = {"copper": "cuivre", "steel": "acier", "reinforced": "plomb renforcé",
          "copper_tubes": "tubes de cuivre", "steel_tubes": "tubes d'acier",
          "water_cooled": "refroidi par eau", "air_cooled": "refroidi par air",
          "natural_draft": "tirage naturel", "forced_draft": "tirage forcé"}
VAR_EN = {"copper": "Copper", "steel": "Steel", "reinforced": "Reinforced Lead",
          "copper_tubes": "Copper Tubes", "steel_tubes": "Steel Tubes",
          "water_cooled": "Water-Cooled", "air_cooled": "Air-Cooled",
          "natural_draft": "Natural Draft", "forced_draft": "Forced Draft"}


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")


def check_against_core():
    """Chaque variante déclarée dans :core doit avoir sa carcasse, et inversement."""
    import re
    path = os.path.join(ROOT, "..", "..", "..", "..", "core", "src", "main", "java", "io", "github", "ratchette20",
                        "createnuclear", "core", "structure", "StructureVariants.java")
    with open(path, encoding="utf-8") as f:
        src = f.read()
    in_core = {(k.lower(), v) for k, v in re.findall(r'new StructureVariant\((\w+),\s*"(\w+)"', src)}
    here = {(k, v) for k, v, _ in CASINGS}
    if in_core != here:
        raise SystemExit(f"Variantes désynchronisées. Dans core seulement : {sorted(in_core - here)} ; "
                         f"ici seulement : {sorted(here - in_core)}")


def main():
    check_against_core()
    for sub in ("textures/block", "blockstates", "models", "lang"):
        shutil.rmtree(os.path.join(ASSETS, sub), ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, MOD), ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, "minecraft"), ignore_errors=True)

    blocks = []   # (name, model_kind, hardness, fr, en)

    for kind, variant, fn in CASINGS:
        name = f"{kind}_{variant}_casing"
        fn().save(name)
        blocks.append((name, "all", 5.0, f"Carcasse — {KIND_FR[kind]} ({VAR_FR[variant]})",
                       f"{KIND_EN[kind]} Casing ({VAR_EN[variant]})"))

    for i, kind in enumerate(FRAME_BY_KIND):
        name = f"{kind}_controller"
        controller(kind, 100 + i).save(name)
        blocks.append((name, "all", 6.0, f"Contrôleur — {KIND_FR[kind]}", f"{KIND_EN[kind]} Controller"))

    fluid_port().save("fluid_port")
    blocks.append(("fluid_port", "all", 5.0, "Port de fluide", "Fluid Port"))

    fuel_assembly_side().save("fuel_assembly_side"); fuel_assembly_top().save("fuel_assembly_top")
    blocks.append(("fuel_assembly", "column", 4.0, "Assemblage de combustible", "Fuel Assembly"))
    control_rod_side().save("control_rod_side"); control_rod_top().save("control_rod_top")
    blocks.append(("control_rod", "column", 4.0, "Grappe de contrôle", "Control Rod"))
    graphite_moderator().save("graphite_moderator")
    blocks.append(("graphite_moderator", "all", 3.0, "Modérateur en graphite", "Graphite Moderator"))
    neutron_reflector().save("neutron_reflector")
    blocks.append(("neutron_reflector", "all", 4.0, "Réflecteur de neutrons", "Neutron Reflector"))

    fr = {f"itemGroup.{MOD}": "Create Nuclear"}
    en = {f"itemGroup.{MOD}": "Create Nuclear"}
    for name, model, _, nfr, nen in blocks:
        fr[f"block.{MOD}.{name}"] = nfr
        en[f"block.{MOD}.{name}"] = nen
        write_json(f"{ASSETS}/blockstates/{name}.json", {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
        if model == "all":
            write_json(f"{ASSETS}/models/block/{name}.json",
                       {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{name}"}})
        else:
            write_json(f"{ASSETS}/models/block/{name}.json",
                       {"parent": "minecraft:block/cube_column",
                        "textures": {"end": f"{MOD}:block/{name}_top", "side": f"{MOD}:block/{name}_side"}})
        write_json(f"{ASSETS}/models/item/{name}.json", {"parent": f"{MOD}:block/{name}"})
        write_json(f"{DATA}/{MOD}/loot_tables/blocks/{name}.json", {
            "type": "minecraft:block",
            "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
                       "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(f"{ASSETS}/lang/fr_fr.json", fr)
    write_json(f"{ASSETS}/lang/en_us.json", en)

    values = [f"{MOD}:{b[0]}" for b in blocks]
    write_json(f"{DATA}/minecraft/tags/blocks/mineable/pickaxe.json", {"replace": False, "values": values})
    write_json(f"{DATA}/minecraft/tags/blocks/needs_iron_tool.json", {"replace": False, "values": values})
    # Catalogue Java généré : garde le code et les ressources alignés (aucune lecture de fichier au démarrage).
    java_path = os.path.join(ROOT, "..", "java", "io", "github", "ratchette20", "createnuclear", "registry", "BlockCatalog.java")
    lines = ["package io.github.ratchette20.createnuclear.registry;", "",
             "import java.util.List;", "",
             "/** Généré par tools/generate_assets.py : ne pas modifier à la main. */",
             "public final class BlockCatalog {", "",
             "    /** Un bloc simple du mod : nom de registre et dureté. */",
             "    public record Entry(String name, float hardness) {", "    }", "",
             "    public static final List<Entry> BLOCKS = List.of("]
    lines += [f'            new Entry("{n}", {h}F){"," if i < len(blocks) - 1 else ""}' for i, (n, _, h, _, _) in enumerate(blocks)]
    lines += ["    );", "", "    private BlockCatalog() {", "    }", "}", ""]
    with open(java_path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print(f"{len(blocks)} blocs, {len(os.listdir(os.path.join(ASSETS, 'textures', 'block')))} textures")


if __name__ == "__main__":
    main()
