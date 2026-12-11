"""Schémas Ponder (.nbt) et textes des scènes. Importé par generate_assets.py.

Les schémas suivent le format "structure" vanilla (gzip NBT : size, palette, blocks, DataVersion).
Le calque y=0 est laissé vide : Ponder dessine lui-même la plaque de base.
"""
import gzip
import io
import os
import struct

MOD = "createnuclear"
DATA_VERSION = 3465  # 1.20.1

# --- Écriture NBT minimale -------------------------------------------------
TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND, TAG_END = 3, 8, 9, 10, 0


def _s(b, text):
    raw = text.encode("utf-8")
    b.write(struct.pack(">H", len(raw)))
    b.write(raw)


def _named(b, tag, name):
    b.write(struct.pack(">B", tag))
    _s(b, name)


def _int(b, name, v):
    _named(b, TAG_INT, name)
    b.write(struct.pack(">i", v))


def _int_list(b, name, values):
    _named(b, TAG_LIST, name)
    b.write(struct.pack(">Bi", TAG_INT, len(values)))
    for v in values:
        b.write(struct.pack(">i", v))


def _compound_list(b, name, items, writer):
    _named(b, TAG_LIST, name)
    b.write(struct.pack(">Bi", TAG_COMPOUND, len(items)))
    for it in items:
        writer(b, it)
        b.write(struct.pack(">B", TAG_END))


def write_structure(path, size, blocks):
    """blocks : dict {(x, y, z): 'namespace:block' ou ('namespace:block', {prop: valeur})}"""
    palette = []
    index = {}
    entries = []
    for pos, spec in sorted(blocks.items()):
        name, props = (spec, {}) if isinstance(spec, str) else spec
        key = (name, tuple(sorted(props.items())))
        if key not in index:
            index[key] = len(palette)
            palette.append(key)
        entries.append((pos, index[key]))

    def write_block(b, item):
        pos, state = item
        _int_list(b, "pos", list(pos))
        _int(b, "state", state)

    def write_palette(b, key):
        _named(b, TAG_STRING, "Name")
        _s(b, key[0])
        if key[1]:
            _named(b, TAG_COMPOUND, "Properties")
            for k, v in key[1]:
                _named(b, TAG_STRING, k)
                _s(b, v)
            b.write(struct.pack(">B", TAG_END))

    buf = io.BytesIO()
    buf.write(struct.pack(">B", TAG_COMPOUND))
    _s(buf, "")
    _int_list(buf, "size", list(size))
    _compound_list(buf, "palette", palette, write_palette)
    _compound_list(buf, "blocks", entries, write_block)
    _int(buf, "DataVersion", DATA_VERSION)
    buf.write(struct.pack(">B", TAG_END))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.GzipFile(path, "wb", mtime=0) as f:  # mtime=0 : sortie reproductible
        f.write(buf.getvalue())


# --- Géométrie -------------------------------------------------------------
def box(x0, y0, z0, w, h, d, wall, controller=None, ports=(), interior=None, overrides=None):
    """Boîte creuse. wall : fonction (x,y,z) -> bloc, ou chaîne. controller/ports : positions absolues."""
    blocks = {}
    for x in range(x0, x0 + w):
        for y in range(y0, y0 + h):
            for z in range(z0, z0 + d):
                edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1) or z in (z0, z0 + d - 1)
                if edge:
                    blocks[(x, y, z)] = wall(x, y, z) if callable(wall) else wall
    if controller:
        blocks[controller[0]] = controller[1]
    for pos in ports:
        blocks[pos] = f"{MOD}:fluid_port"
    for pos, spec in (interior or {}).items():
        blocks[pos] = spec
    for pos, spec in (overrides or {}).items():
        blocks[pos] = spec
    return blocks


def b(name):
    return f"{MOD}:{name}"


def schematics():
    """nom -> (taille, blocs). Plus la liste des scènes plus bas."""
    out = {}
    steel = b("steel_casing")

    # Cuve 5x5x5 acier : contrôleur en façade (z=1). Intérieur : x 1..3, y 2..4, z 2..4.
    interior = {}
    for y in (2, 3, 4):
        interior[(2, y, 3)] = b("fuel_channel")
        interior[(1, y, 3)] = b("graphite_moderator")
        interior[(3, y, 3)] = b("graphite_moderator")
    interior[(2, 4, 2)] = b("control_rod")
    out["reactor_vessel"] = ((5, 6, 7), box(
        0, 1, 1, 5, 5, 5, steel,
        controller=((2, 3, 1), b("reactor_vessel_controller")),
        ports=[(0, 2, 3), (4, 2, 3)],
        interior=interior))
    # Variante : matériaux mélangés (cuivre bas, acier milieu, laiton en haut, fenêtre, ossature, équerres)
    def mixed(x, y, z):
        if y == 1:
            return b("copper_casing")
        if y == 5:
            return b("brass_casing")
        return steel
    out["mixed_materials"] = ((5, 6, 7), box(
        0, 1, 1, 5, 5, 5, mixed,
        controller=((2, 3, 1), b("reactor_vessel_controller")),
        ports=[(0, 2, 3)],
        overrides={(2, 2, 1): b("observation_window"), (1, 3, 1): b("observation_window"), (3, 3, 1): b("observation_window"),
                   (0, 1, 1): b("industrial_frame"), (4, 1, 1): b("industrial_frame"),
                   (0, 5, 1): b("brass_bracket"), (4, 5, 1): b("brass_bracket")},
        interior={(2, 2, 3): b("fuel_channel"), (2, 3, 3): b("fuel_channel")}))
    # Pressuriseur 3x6x3 (acier renforcé = plomb en bas pour montrer le mélange)
    out["pressurizer"] = ((3, 7, 3), box(
        0, 1, 0, 3, 6, 3, steel,
        controller=((1, 3, 0), b("pressurizer_controller")),
        ports=[(1, 1, 0), (1, 6, 1)]))
    out["steam_generator"] = ((5, 6, 5), box(
        0, 1, 0, 3, 5, 5, steel,
        controller=((1, 3, 0), b("steam_generator_controller")),
        ports=[(0, 2, 2), (2, 2, 2), (0, 4, 2), (2, 4, 2)]))
    out["condenser"] = ((5, 4, 5), box(
        0, 1, 0, 5, 3, 3, b("brass_casing"),
        controller=((2, 2, 0), b("condenser_controller")),
        ports=[(0, 2, 1), (4, 2, 1), (2, 3, 1)]))
    out["cooling_tower"] = ((7, 9, 7), box(
        0, 1, 0, 7, 7, 7, b("concrete_casing"),
        controller=((3, 3, 0), b("cooling_tower_controller")),
        ports=[(3, 1, 0), (3, 7, 6)]))
    # Assemblage : cuve + pupitre en façade
    base = box(0, 1, 2, 3, 3, 3, steel, controller=((1, 2, 2), b("reactor_vessel_controller")))
    base[(1, 1, 0)] = (b("console_screens"), {"facing": "south"})
    out["assembly"] = ((5, 5, 5), base)
    return out


# --- Scènes : id, schéma, article cible, titre FR/EN, textes FR/EN -------------
SCENES = [
    # id, schéma, cible (nom d'item/bloc), taille de plaque, textes
    dict(id="reactor_vessel", schematic="reactor_vessel", target="reactor_vessel_controller", plate=7,
         fr=("La cuve du réacteur",
             ["Une cuve est une boîte creuse : toute sa surface doit être faite de blocs de coque.",
              "Place le contrôleur sur une des faces. Un seul contrôleur par structure.",
              "À l'intérieur, tu peux ranger canaux de combustible, barres de contrôle et modérateur.",
              "La pression et la température max sont celles du maillon le plus faible de la coque."]),
         en=("The reactor vessel",
             ["A vessel is a hollow box: its whole surface must be made of shell blocks.",
              "Place the controller on one face. Only one controller per structure.",
              "Inside you can arrange fuel channels, control rods and moderator.",
              "Max pressure and temperature are set by the weakest link of the shell."])),
    dict(id="mixed_materials", schematic="mixed_materials", target="observation_window", plate=7,
         fr=("Mélanger les matériaux",
             ["Cuivre, laiton, acier, plomb, béton : choisis ce que tu veux, même mélangé.",
              "Le plus faible des matériaux limite la pression et la température.",
              "Chaleur, transfert et blindage sont une moyenne pondérée par le nombre de blocs.",
              "Fenêtres, ossature et équerres sont décoratives : elles comptent comme leur matériau."]),
         en=("Mixing materials",
             ["Copper, brass, steel, lead, concrete: pick what you like, even mixed.",
              "The weakest material limits pressure and temperature.",
              "Heat capacity, transfer and shielding are block-weighted averages.",
              "Windows, frames and brackets are decorative: they count as their material."])),
    dict(id="pressurizer", schematic="pressurizer", target="pressurizer_controller", plate=5,
         fr=("Le pressuriseur",
             ["Le pressuriseur est une structure séparée, plus petite que la cuve.",
              "Relie-le à la cuve par des tuyaux branchés sur ses ports de fluide.",
              "Il maintient le circuit sous pression pour que l'eau ne bouille pas."]),
         en=("The pressurizer",
             ["The pressurizer is a separate structure, smaller than the vessel.",
              "Connect it to the vessel with pipes plugged into its fluid ports.",
              "It keeps the loop pressurized so the water does not boil."])),
    dict(id="steam_generator", schematic="steam_generator", target="steam_generator_controller", plate=5,
         fr=("Le générateur de vapeur",
             ["Dans une centrale à deux circuits, il sépare le circuit primaire du secondaire.",
              "Le primaire chaud arrive d'un côté ; l'eau du secondaire y devient vapeur.",
              "La vapeur part vers les turbines, sans jamais toucher le primaire."]),
         en=("The steam generator",
             ["In a two-loop plant it separates the primary from the secondary loop.",
              "Hot primary water enters on one side; secondary water turns to steam.",
              "Steam goes on to the turbines, never touching the primary loop."])),
    dict(id="condenser", schematic="condenser", target="condenser_controller", plate=5,
         fr=("Le condenseur",
             ["Après la turbine, la vapeur est reconvertie en eau liquide.",
              "L'eau repart vers le générateur de vapeur ou la cuve.",
              "Il évacue sa chaleur vers une tour de refroidissement."]),
         en=("The condenser",
             ["After the turbine, steam is turned back into liquid water.",
              "The water returns to the steam generator or the vessel.",
              "It rejects its heat to a cooling tower."])),
    dict(id="cooling_tower", schematic="cooling_tower", target="cooling_tower_controller", plate=7,
         fr=("La tour de refroidissement",
             ["La plus grande structure : béton conseillé pour sa capacité thermique.",
              "Elle reçoit l'eau chaude du condenseur par un port et la renvoie refroidie."]),
         en=("The cooling tower",
             ["The biggest structure: concrete is recommended for its thermal capacity.",
              "It takes hot water from the condenser through a port and returns it cooled."])),
    dict(id="assembly", schematic="assembly", target="assembly_wrench", plate=5,
         fr=("Assembler et encoder un relais",
             ["Construis ta structure, puis clic droit avec la clé d'assemblage sur le contrôleur.",
              "Tiens un relais réseau vierge : il est consommé et remplacé par un relais encodé.",
              "Place le relais encodé dans un pupitre pour lire température, pression et fluide.",
              "Tu peux dupliquer le relais pour transmettre les infos à plusieurs pupitres."]),
         en=("Assembling and encoding a relay",
             ["Build your structure, then right-click the controller with the assembly wrench.",
              "Hold a blank network relay: it is consumed and replaced by an encoded relay.",
              "Place the encoded relay in a console to read temperature, pressure and fluid.",
              "You can duplicate the relay to feed several consoles."])),
]

# Plusieurs cibles pour la même scène (clé d'item -> scène), p. ex. la fenêtre d'observation.
EXTRA_TARGETS = {"assembly": ["network_relay", "network_relay_blank"]}


def lang(locale):
    """Clés de langue des scènes, format Create : <mod>.ponder.<scène>.header / .text_N."""
    idx = 0 if locale == "fr" else 1
    out = {f"{MOD}.ponder.tag.nuclear": "Centrale nucléaire" if idx == 0 else "Nuclear plant",
           f"{MOD}.ponder.tag.nuclear.description":
               "Structures pour bâtir une centrale" if idx == 0 else "Structures for building a plant"}
    for s in SCENES:
        title, texts = (s["fr"], s["en"])[idx]
        out[f"{MOD}.ponder.{s['id']}.header"] = title
        for i, t in enumerate(texts, 1):
            out[f"{MOD}.ponder.{s['id']}.text_{i}"] = t
    return out


def write_all(assets_dir):
    sch = schematics()
    for name, (size, blocks) in sch.items():
        write_structure(os.path.join(assets_dir, "ponder", f"{name}.nbt"), size, blocks)
    return len(sch)


def focus(name):
    """Position pointée par les textes : le contrôleur du schéma, sinon son centre."""
    size, blocks = schematics()[name]
    for pos, spec in blocks.items():
        if (spec if isinstance(spec, str) else spec[0]).endswith("_controller"):
            return pos
    return (size[0] // 2, size[1] // 2, size[2] // 2)


def java_catalog():
    """Source Java de PonderCatalog (textes anglais : clé par défaut, la langue vient des fichiers lang)."""
    def q(t):
        return '"' + t.replace("\\", "\\\\").replace('"', '\\"') + '"'
    rows = []
    for s in SCENES:
        size, _ = schematics()[s["schematic"]]
        title, texts = s["en"]
        targets = [s["target"]] + EXTRA_TARGETS.get(s["id"], [])
        fx, fy, fz = focus(s["schematic"])
        rows.append(
            f'        new Scene({q(s["id"])}, {q(s["schematic"])}, List.of({", ".join(q(t) for t in targets)}), '
            f'{s["plate"]}, {size[1]}, {fx}, {fy}, {fz}, {q(title)}, List.of({", ".join(q(t) for t in texts)}))')
    return "\n".join([
        "package io.github.ratchette20.createnuclear.ponder;", "",
        "import java.util.List;", "",
        "/** Généré par tools/generate_assets.py (tools/ponder_data.py) : ne pas modifier à la main. */",
        "public final class PonderCatalog {", "",
        "    /** Une scène Ponder : schéma, articles qui l'ouvrent, plaque de base, hauteur, point visé, textes. */",
        "    public record Scene(String id, String schematic, List<String> targets, int plate, int height,",
        "                        int focusX, int focusY, int focusZ, String title, List<String> texts) {}", "",
        "    public static final List<Scene> SCENES = List.of(",
        ",\n".join(rows), "    );", "",
        "    private PonderCatalog() {}", "}", ""])
