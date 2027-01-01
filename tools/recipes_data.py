"""Recettes, fonderie et génération des minerais (JSON de données). Importé par generate_assets.py.

Les recettes vanilla (craft, fonderie) suivent le format 1.20.1. Les recettes Create (concassage, lavage, mélange)
suivent le format de Create 0.5/6.0 : à confirmer en jeu. L'enrichissement est un PLACEHOLDER (3 assemblages + un
lingot d'acier) en attendant la centrifugeuse, qui n'existe pas encore.
"""
import json
import os

MOD = "createnuclear"


def item(name):
    return {"item": name if ":" in name else f"{MOD}:{name}"}


def shaped(out, pattern, keys, count=1):
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
            "key": {k: item(v) for k, v in keys.items()},
            "result": {"item": f"{MOD}:{out}", "count": count}}


def shapeless(out, ingredients, count=1):
    return {"type": "minecraft:crafting_shapeless", "category": "misc",
            "ingredients": [item(i) for i in ingredients], "result": {"item": f"{MOD}:{out}", "count": count}}


def cook(kind, src, out, xp, time):
    return {"type": f"minecraft:{kind}", "category": "misc", "ingredient": item(src),
            "result": f"{MOD}:{out}", "experience": xp, "cookingtime": time}


def recipes():
    r = {}
    # --- Matières --------------------------------------------------------------
    for src in ("raw_lead",):
        r["lead_ingot_smelting"] = cook("smelting", src, "lead_ingot", 0.7, 200)
        r["lead_ingot_blasting"] = cook("blasting", src, "lead_ingot", 0.7, 100)
    r["steel_ingot_mixing"] = {   # Create : mélangeur chauffé
        "type": "create:mixing", "heatRequirement": "superheated",
        "ingredients": [item("minecraft:iron_ingot"), item("minecraft:iron_ingot"), item("minecraft:coal")],
        "results": [{"item": f"{MOD}:steel_ingot", "count": 2}]}
    r["crushed_uranium_crushing"] = {   # Create : meules
        "type": "create:crushing", "ingredients": [item("raw_uranium")], "processingTime": 350,
        "results": [{"item": f"{MOD}:crushed_uranium", "count": 1},
                    {"item": f"{MOD}:crushed_uranium", "count": 1, "chance": 0.5}]}
    r["yellowcake_splashing"] = {       # Create : lavage au ventilateur
        "type": "create:splashing", "ingredients": [item("crushed_uranium")],
        "results": [{"item": f"{MOD}:yellowcake", "count": 1}]}

    # --- Coques : 4 blocs pour 8 éléments -------------------------------------------
    ring = ["SSS", "S S", "SSS"]
    r["copper_casing"] = shaped("copper_casing", ring, {"S": "create:copper_sheet"}, 4)
    r["brass_casing"] = shaped("brass_casing", ring, {"S": "create:brass_sheet"}, 4)
    r["steel_casing"] = shaped("steel_casing", ring, {"S": "steel_ingot"}, 4)
    r["lead_casing"] = shaped("lead_casing", ring, {"S": "lead_ingot"}, 4)
    r["cooling_tower_wall"] = shaped("cooling_tower_wall", ["C C", "CCC"], {"C": "concrete_casing"}, 4)
    r["concrete_casing"] = shaped("concrete_casing", ["BBB", "BIB", "BBB"],
                                  {"B": "minecraft:stone_bricks", "I": "minecraft:iron_ingot"}, 4)
    r["observation_window"] = shapeless("observation_window", ["steel_casing", "minecraft:glass"])
    r["industrial_frame"] = shaped("industrial_frame", ["ISI", "S S", "ISI"],
                                   {"I": "create:iron_sheet", "S": "steel_ingot"}, 2)
    r["brass_bracket"] = shaped("brass_bracket", ["BB", "B "], {"B": "create:brass_sheet"}, 4)
    for mat, src in (("copper", "create:copper_sheet"), ("brass", "create:brass_sheet"),
                     ("steel", "steel_ingot"), ("lead", "lead_ingot")):
        r[f"pipe_{mat}"] = shaped(f"pipe_{mat}", ["SSS"], {"S": src}, 3)
    r["pump"] = shaped("pump", ["PIP", "ISI", "PIP"],
                       {"P": "pipe_steel", "I": "create:iron_sheet", "S": "create:shaft"})
    r["valve"] = shaped("valve", [" W ", "PIP"], {"W": "create:cogwheel", "P": "pipe_steel", "I": "create:iron_sheet"})
    r["vent_pipe"] = shapeless("vent_pipe", ["pipe_steel", "minecraft:iron_bars"])
    r["fluid_port"] = shapeless("fluid_port", ["steel_casing", "create:fluid_pipe"])

    # --- Contrôleurs : une coque d'acier, de l'électronique, et la pièce qui dit la structure -----
    keys = {"reactor_vessel": "yellowcake", "pressurizer": "minecraft:piston",
            "steam_generator": "minecraft:blaze_powder", "condenser": "minecraft:ice",
            "cooling_tower": "minecraft:water_bucket", "turbine": "create:propeller"}
    for kind, special in keys.items():
        r[f"{kind}_controller"] = shaped(f"{kind}_controller", ["ECE", "RSR", "BXB"],
                                         {"E": "create:electron_tube", "C": "minecraft:comparator",
                                          "R": "minecraft:redstone", "S": "steel_casing",
                                          "B": "create:brass_sheet", "X": special})

    # --- Pupitres -----------------------------------------------------------------
    r["console_blank"] = shaped("console_blank", ["BBB", "RSR", "SSS"],
                                {"B": "create:brass_sheet", "R": "minecraft:redstone", "S": "steel_ingot"})
    r["console_gauges"] = shapeless("console_gauges", ["console_blank", "minecraft:clock"])
    r["console_levers"] = shapeless("console_levers", ["console_blank", "minecraft:lever", "minecraft:lever"])
    r["console_screens"] = shapeless("console_screens", ["console_blank", "minecraft:glass_pane", "create:electron_tube"])

    # --- Intérieur de cuve -----------------------------------------------------------
    r["fuel_channel"] = shaped("fuel_channel", ["SIS", "S S", "SIS"],
                               {"S": "steel_ingot", "I": "create:iron_sheet"}, 2)
    r["control_rod"] = shaped("control_rod", ["S", "L", "S"], {"S": "steel_ingot", "L": "lead_ingot"})
    r["graphite_moderator"] = shaped("graphite_moderator", ["CCC", "CBC", "CCC"],
                                     {"C": "minecraft:charcoal", "B": "minecraft:clay_ball"}, 4)
    r["neutron_reflector"] = shaped("neutron_reflector", ["LSL", "SGS", "LSL"],
                                    {"L": "lead_ingot", "S": "steel_ingot", "G": "minecraft:glowstone_dust"})

    # --- Outils ---------------------------------------------------------------------
    r["assembly_wrench"] = shaped("assembly_wrench", ["BTB", " S ", " S "],
                                  {"B": "create:brass_sheet", "T": "create:electron_tube", "S": "steel_ingot"})
    r["network_relay_blank"] = shaped("network_relay_blank", ["RTR", "BBB"],
                                      {"R": "minecraft:redstone", "T": "create:electron_tube",
                                       "B": "create:brass_sheet"}, 2)

    r["network_relay_duplication"] = {"type": f"{MOD}:relay_duplication", "category": "misc"}   # recette à code (Java)

    # --- Combustible : 1 assemblage naturel, puis 3 pour 1 au niveau suivant (placeholder d'enrichissement)
    r["fuel_assembly_natural"] = shaped("fuel_assembly_natural", ["IYI", "IYI", "SYS"],
                                        {"I": "create:iron_sheet", "Y": "yellowcake", "S": "steel_ingot"})
    r["fuel_assembly_low"] = shapeless("fuel_assembly_low", ["fuel_assembly_natural"] * 3 + ["steel_ingot"])
    r["fuel_assembly_high"] = shapeless("fuel_assembly_high", ["fuel_assembly_low"] * 3 + ["steel_ingot"])
    return r


def worldgen():
    """(chemin relatif à data/createnuclear, contenu). Uranium rare et profond ; plomb plus courant."""
    def ore(name, size, stone, deepslate):
        return {"type": "minecraft:ore", "config": {
            "discard_chance_on_air_exposure": 0.0, "size": size, "targets": [
                {"state": {"Name": f"{MOD}:{stone}"},
                 "target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}},
                {"state": {"Name": f"{MOD}:{deepslate}"},
                 "target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}}]}}

    def placed(feature, count, height):
        return {"feature": f"{MOD}:{feature}", "placement": [
            {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": height}, {"type": "minecraft:biome"}]}

    def modifier(feature):
        return {"type": "forge:add_features", "biomes": "#minecraft:is_overworld",
                "features": f"{MOD}:{feature}", "step": "underground_ores"}

    out = {
        "worldgen/configured_feature/ore_uranium.json": ore("uranium", 5, "uranium_ore", "deepslate_uranium_ore"),
        "worldgen/configured_feature/ore_lead.json": ore("lead", 9, "lead_ore", "deepslate_lead_ore"),
        "worldgen/placed_feature/ore_uranium.json": placed("ore_uranium", 2, {
            "type": "minecraft:trapezoid", "min_inclusive": {"absolute": -64}, "max_inclusive": {"absolute": 16}}),
        "worldgen/placed_feature/ore_lead.json": placed("ore_lead", 6, {
            "type": "minecraft:uniform", "min_inclusive": {"absolute": -48}, "max_inclusive": {"absolute": 64}}),
        "forge/biome_modifier/add_uranium.json": modifier("ore_uranium"),
        "forge/biome_modifier/add_lead.json": modifier("ore_lead"),
    }
    return out


def write_all(data_dir):
    base = os.path.join(data_dir, MOD)
    for name, body in recipes().items():
        _write(os.path.join(base, "recipes", f"{name}.json"), body)
    for rel, body in worldgen().items():
        _write(os.path.join(base, rel), body)
    return len(recipes())


def _write(path, body):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(body, f, indent=2, ensure_ascii=False)
        f.write("\n")
