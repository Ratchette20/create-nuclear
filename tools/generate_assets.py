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
IRON_DK = (50, 50, 56)          # métal sombre industriel (cadres)
IRON = (74, 76, 82)
IRON_LT = (108, 110, 116)
PANE = (60, 150, 210)
PANE_LT = (150, 222, 246)
PANE_DK = (30, 90, 150)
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
}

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
MAT_FR = {"copper": "cuivre", "brass": "laiton", "steel": "acier", "lead": "plomb", "concrete": "béton"}
MAT_EN = {"copper": "Copper", "brass": "Brass", "steel": "Steel", "lead": "Lead", "concrete": "Concrete"}


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")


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


def main():
    check_against_core()
    for sub in ("textures/block", "blockstates", "models", "lang"):
        shutil.rmtree(os.path.join(ASSETS, sub), ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, MOD), ignore_errors=True)
    shutil.rmtree(os.path.join(DATA, "minecraft"), ignore_errors=True)

    blocks = []   # (name, model_kind, hardness, fr, en)

    casing_fns = {"copper": casing_copper, "brass": casing_brass, "steel": casing_steel,
                  "lead": casing_lead, "concrete": casing_concrete}
    for mat, fn in casing_fns.items():
        name = f"{mat}_casing"
        fn().save(name)
        blocks.append((name, "all", 5.0 if mat != "concrete" else 4.0,
                       f"Carcasse en {MAT_FR[mat]}", f"{MAT_EN[mat]} Casing"))
    observation_window().save("observation_window")
    blocks.append(("observation_window", "all", 3.0, "Fenêtre d'observation", "Observation Window"))
    industrial_frame().save("industrial_frame")
    blocks.append(("industrial_frame", "all", 5.0, "Cadre industriel", "Industrial Frame"))
    brass_bracket().save("brass_bracket")
    blocks.append(("brass_bracket", "all", 5.0, "Joint en laiton", "Brass Bracket"))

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
             "    /**",
             "     * Un bloc simple du mod.",
             "     *",
             "     * @param wallMaterial identifiant du matériau de core que ce bloc représente comme paroi de",
             "     *                     structure, ou null si ce n'est pas une paroi",
             "     */",
             "    public record Entry(String name, float hardness, String wallMaterial) {",
             "    }", "",
             "    public static final List<Entry> BLOCKS = List.of("]
    for i, (n, _, h, _, _) in enumerate(blocks):
        mat = WALL_BLOCKS.get(n)
        mat_java = f'"{mat}"' if mat else "null"
        lines.append(f'            new Entry("{n}", {h}F, {mat_java}){"," if i < len(blocks) - 1 else ""}')
    lines += ["    );", "", "    private BlockCatalog() {", "    }", "}", ""]
    with open(java_path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print(f"{len(blocks)} blocs, {len(os.listdir(os.path.join(ASSETS, 'textures', 'block')))} textures")


if __name__ == "__main__":
    main()
