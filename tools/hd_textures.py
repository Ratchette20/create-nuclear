"""Textures 32x32 « industrie moderne » : acier sombre riveté, bandes de laiton, cuivre, vitres lumineuses.

Palette et ambiance tirées des images de référence : cuves d'acier noir cerclées de laiton, panneaux de cuivre
rivetés, hublots bleu cyan. Tout est dessiné ici (Pillow), rien n'est repris d'un autre mod."""
import math
import random

from PIL import Image

N = 32


def sh(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


def mix(a, b, f):
    return tuple(int(a[i] * (1 - f) + b[i] * f) for i in range(3))


GUN = (58, 63, 70)        # acier sombre
GUN_LT = (96, 104, 112)
GUN_DK = (30, 33, 38)
BLACK = (20, 22, 25)
BRASS = (201, 158, 66)
BRASS_LT = (244, 214, 128)
BRASS_DK = (122, 88, 34)
COPPER = (196, 104, 66)
COPPER_LT = (236, 150, 104)
COPPER_DK = (112, 56, 36)
LEADC = (84, 96, 112)
CONC = (150, 148, 142)
CYAN = (70, 200, 240)
CYAN_LT = (200, 246, 255)
CYAN_DK = (24, 90, 150)
RED = (200, 56, 44)
GREEN = (110, 226, 96)
AMBER = (246, 180, 56)
URAN = (150, 230, 80)
HAZ_Y = (232, 188, 40)


class H:
    def __init__(self, seed=0):
        self.im = Image.new("RGBA", (N, N), (0, 0, 0, 255))
        self.rng = random.Random(seed)

    def px(self, x, y, c):
        if 0 <= x < N and 0 <= y < N:
            self.im.putpixel((x, y), tuple(c[:3]) + (255,))

    def get(self, x, y):
        return self.im.getpixel((x, y))[:3]

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def noise(self, base, amp=0.05, streak=0.0):
        col = [self.rng.uniform(-streak, streak) for _ in range(N)]
        for y in range(N):
            for x in range(N):
                self.px(x, y, sh(base, 1 + self.rng.uniform(-amp, amp) + col[x]))

    def bevel(self, x0, y0, x1, y1, lt, dk, d=1):
        """Arête claire en haut/gauche, sombre en bas/droite (relief d'une plaque)."""
        for i in range(d):
            for x in range(x0 + i, x1 - i + 1):
                self.px(x, y0 + i, lt); self.px(x, y1 - i, dk)
            for y in range(y0 + i, y1 - i + 1):
                self.px(x0 + i, y, lt); self.px(x1 - i, y, dk)

    def frame(self, x0, y0, x1, y1, c=BLACK):
        for x in range(x0, x1 + 1):
            self.px(x, y0, c); self.px(x, y1, c)
        for y in range(y0, y1 + 1):
            self.px(x0, y, c); self.px(x1, y, c)

    def plate(self, x0, y0, x1, y1, base, amp=0.04, lt=None, dk=None):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                g = 1 + (0.06 - 0.12 * (y - y0) / max(1, y1 - y0))      # léger dégradé vertical
                self.px(x, y, sh(base, g + self.rng.uniform(-amp, amp)))
        self.frame(x0, y0, x1, y1, sh(base, 0.35))
        self.bevel(x0 + 1, y0 + 1, x1 - 1, y1 - 1, lt or sh(base, 1.3), dk or sh(base, 0.7))

    def rivet(self, x, y, c=GUN_LT):
        self.px(x, y, sh(c, 1.25)); self.px(x + 1, y, c)
        self.px(x, y + 1, c); self.px(x + 1, y + 1, sh(c, 0.45))
        self.px(x + 2, y + 1, sh(c, 0.3)); self.px(x + 1, y + 2, sh(c, 0.3))

    def disc(self, cx, cy, r, base, edge=None):
        for y in range(N):
            for x in range(N):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if d <= r:
                    light = 1.25 - 0.6 * ((x - cx + r) + (y - cy + r)) / (4 * r)
                    self.px(x, y, sh(base, light))
                elif edge is not None and d <= r + 1:
                    self.px(x, y, edge)

    def ring(self, cx, cy, ro, ri, c):
        for y in range(N):
            for x in range(N):
                if ri <= math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= ro:
                    self.px(x, y, c)

    def scratches(self, n=5):
        for _ in range(n):
            x, y = self.rng.randrange(2, 28), self.rng.randrange(2, 30)
            for i in range(self.rng.randrange(2, 5)):
                self.px(x + i, y, sh(self.get(min(31, x + i), y), 1.18))

    def band(self, y0, y1, base=BRASS, lt=BRASS_LT, dk=BRASS_DK, bolts=True):
        """Bande horizontale de laiton boulonnée, comme les ceintures des cuves de référence."""
        self.rect(0, y0, 31, y1, base)
        for x in range(32):
            self.px(x, y0, lt); self.px(x, y1, dk)
            self.px(x, y0 + 1, sh(base, 1.1))
        if bolts:
            for x in (3, 12, 21, 29 - 3):
                self.rivet(x, (y0 + y1) // 2 - 1, lt)

    def hazard(self, y0, y1):
        for y in range(y0, y1 + 1):
            for x in range(N):
                self.px(x, y, HAZ_Y if ((x + y) // 3) % 2 == 0 else BLACK)

    def save(self, path):
        self.im.save(path)


# ------------------------------------------------------------- carcasses ---
def steel_wall(seed=3):
    """Acier noir : quatre plaques rivetées séparées par des joints, reflet métallique."""
    t = H(seed)
    t.noise(GUN, 0.03, streak=0.015)
    for (x0, y0) in ((0, 0), (16, 0), (0, 16), (16, 16)):
        t.plate(x0, y0, x0 + 15, y0 + 15, GUN, lt=GUN_LT, dk=GUN_DK)
        t.rivet(x0 + 2, y0 + 2); t.rivet(x0 + 11, y0 + 2); t.rivet(x0 + 2, y0 + 11); t.rivet(x0 + 11, y0 + 11)
    t.scratches(6)
    return t


def copper_wall(seed=1):
    """Cuivre : tuiles carrées séparées par des joints noirs, chacune avec son léger dégradé."""
    t = H(seed)
    t.noise(COPPER_DK, 0.02)
    for (x0, y0) in ((0, 0), (16, 0), (0, 16), (16, 16)):
        t.plate(x0, y0, x0 + 15, y0 + 15, COPPER, amp=0.05, lt=COPPER_LT, dk=COPPER_DK)
        t.rivet(x0 + 6, y0 + 6, COPPER_LT)
    t.scratches(4)
    return t


def brass_wall(seed=2):
    t = H(seed)
    t.noise(BRASS_DK, 0.02)
    for (x0, y0) in ((0, 0), (16, 0), (0, 16), (16, 16)):
        t.plate(x0, y0, x0 + 15, y0 + 15, BRASS, amp=0.05, lt=BRASS_LT, dk=BRASS_DK)
        t.rivet(x0 + 2, y0 + 2, BRASS_LT); t.rivet(x0 + 11, y0 + 11, BRASS_LT)
    return t


def lead_wall(seed=4):
    t = H(seed)
    t.noise(LEADC, 0.03, streak=0.01)
    t.plate(0, 0, 31, 31, LEADC, lt=sh(LEADC, 1.4), dk=sh(LEADC, 0.6))
    t.hazard(13, 18)
    t.frame(0, 12, 31, 19, BLACK)
    for x in (3, 13, 23):
        t.rivet(x, 4); t.rivet(x, 25)
    return t


def concrete_wall(seed=5):
    """Béton banché : joints de coffrage, trous de banche, coulures."""
    t = H(seed)
    t.noise(CONC, 0.06)
    for y in (0, 15, 31):
        t.rect(0, y, 31, y, sh(CONC, 0.6))
    t.rect(15, 0, 15, 15, sh(CONC, 0.7)); t.rect(7, 16, 7, 30, sh(CONC, 0.7)); t.rect(23, 16, 23, 30, sh(CONC, 0.7))
    for x, y in ((4, 4), (26, 4), (11, 22), (28, 22)):
        t.disc(x, y, 1.6, sh(CONC, 0.5))
    for x in (6, 19, 27):
        for y in range(1, 30):
            if t.rng.random() < 0.6:
                t.px(x, y, sh(t.get(x, y), 0.9))
    return t


def window(seed=6):
    """Hublot blindé : cadre d'acier boulonné, verre cyan qui brille."""
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    t.frame(4, 4, 27, 27, BLACK)
    for y in range(5, 27):
        f = (y - 5) / 21.0
        for x in range(5, 27):
            c = mix(CYAN_LT, CYAN_DK, f)
            glow = max(0.0, 1.0 - math.hypot(x - 16, y - 14) / 13.0)
            t.px(x, y, mix(c, CYAN_LT, glow * 0.5))
    for x in (9, 14, 19):                           # reflets verticaux
        for y in range(6, 26):
            t.px(x, y, sh(t.get(x, y), 1.12))
    for i in range(7):
        t.px(7 + i, 12 - i, (240, 252, 255))
    for x, y in ((1, 1), (28, 1), (1, 28), (28, 28)):
        t.rivet(x, y, BRASS_LT)
    return t


def frame_beam(seed=7):
    """Poutre noire à ailes, boulonnée."""
    t = H(seed)
    t.noise(GUN_DK, 0.03)
    t.plate(0, 0, 31, 31, GUN_DK, lt=GUN, dk=BLACK)
    t.rect(11, 3, 20, 28, GUN)
    t.bevel(11, 3, 20, 28, GUN_LT, GUN_DK)
    for y in (6, 14, 22):
        t.rivet(14, y)
    for y in (3, 27):
        t.rect(5, y, 26, y + 1, GUN_LT)
    return t


def bracket(seed=8):
    """Collier de laiton boulonné : l'anneau doré qui ceinture les cuves."""
    t = H(seed)
    t.noise(BRASS, 0.04)
    t.plate(0, 0, 31, 31, BRASS, lt=BRASS_LT, dk=BRASS_DK)
    t.rect(4, 4, 27, 27, sh(BRASS, 0.82)); t.frame(4, 4, 27, 27, BRASS_DK)
    t.bevel(5, 5, 26, 26, BRASS_LT, BRASS_DK)
    t.disc(16, 16, 5.5, BRASS_DK, BLACK); t.disc(16, 16, 3.8, BRASS, BRASS_LT)
    for x, y in ((2, 2), (27, 2), (2, 27), (27, 27)):
        t.rivet(x, y, BRASS_LT)
    return t


# ------------------------------------------------------------ contrôleurs ---
PLATES = {"reactor_vessel": URAN, "pressurizer": (230, 100, 60), "steam_generator": (230, 232, 224),
          "condenser": (130, 200, 230), "cooling_tower": (200, 196, 180), "turbine": (240, 170, 60)}


def gauge(t, cx, cy, r, needle_deg):
    t.disc(cx, cy, r + 2, BRASS_DK, BLACK)
    t.disc(cx, cy, r, (14, 18, 22))
    for i in range(9):                               # graduations sur 240°
        a = math.radians(210 - i * 30)
        for k in (r - 1, r - 2):
            t.px(int(cx + math.cos(a) * k), int(cy - math.sin(a) * k), (210, 214, 200) if i < 7 else RED)
    a = math.radians(needle_deg)
    for k in range(1, r - 1):
        t.px(int(cx + math.cos(a) * k), int(cy - math.sin(a) * k), (250, 120, 90))
    t.px(cx, cy, BRASS_LT)


def controller(kind, seed):
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    t.rect(3, 3, 28, 17, (24, 27, 31)); t.frame(3, 3, 28, 17, BLACK); t.bevel(4, 4, 27, 16, GUN_DK, GUN_LT)
    gauge(t, 10, 10, 5, 120)                          # un cadran et un afficheur à barres
    for i in range(6):
        x = 18 + i * 2
        t.rect(x, 12 - i, x + 1, 14, (GREEN, GREEN, GREEN, AMBER, AMBER, RED)[i])
    for i, c in enumerate((GREEN, AMBER, RED)):       # voyants lumineux
        x = 6 + i * 6
        t.disc(x + 1, 22, 2, c, BLACK)
        t.px(x, 21, sh(c, 1.5))
    col = PLATES[kind]
    t.rect(3, 26, 28, 29, BLACK); t.rect(4, 27, 27, 28, col)
    t.rect(4, 28, 27, 28, sh(col, 0.7))
    return t


def fluid_port(seed=20):
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    t.disc(16, 16, 13, BRASS_DK, BLACK); t.disc(16, 16, 11.5, BRASS)
    t.ring(16, 16, 11.5, 10.2, BRASS_LT)
    t.disc(16, 16, 6.5, (12, 14, 16), BRASS_DK)
    t.ring(16, 16, 6.5, 5.6, (40, 60, 70))
    for k in range(8):                               # boulons de bride
        a = k * math.pi / 4 + math.pi / 8
        t.rivet(int(16 + math.cos(a) * 8.8) - 1, int(16 + math.sin(a) * 8.8) - 1, BRASS_LT)
    return t


# --------------------------------------------------------------- pupitres ---
def console_side(seed=40):
    t = H(seed)
    t.noise(BRASS, 0.03)
    t.plate(0, 0, 31, 31, sh(BRASS, 0.8), lt=BRASS_LT, dk=BRASS_DK)
    t.rect(4, 4, 27, 27, GUN); t.frame(4, 4, 27, 27, BLACK); t.bevel(5, 5, 26, 26, GUN_LT, GUN_DK)
    t.rivet(7, 7); t.rivet(22, 7); t.rivet(7, 22); t.rivet(22, 22)
    return t


def console_front(seed=41):
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    for y in range(8, 24, 3):                        # grille d'aération
        t.rect(6, y, 25, y + 1, BLACK); t.rect(6, y + 2, 25, y + 2, GUN_LT)
    t.band(0, 3, bolts=False)
    t.rivet(3, 25); t.rivet(26, 25)
    return t


def console_top(variant, seed=42):
    """Dessus : lignes 0-19 visibles (devant -> derrière), le reste est sous la rehausse."""
    t = H(seed)
    t.noise(GUN_DK, 0.03)
    t.plate(0, 0, 31, 31, GUN_DK, lt=GUN, dk=BLACK)
    t.band(0, 2, bolts=False)
    t.rect(0, 20, 31, 31, BRASS_DK)
    if variant == "gauges":
        for r, y in enumerate((6, 13)):
            for i in range(5):
                x = 3 + i * 5
                t.rect(x, y, x + 3, y + 3, BLACK)
                c = (AMBER, GREEN, RED, GREEN, AMBER)[(i + r) % 5]
                t.rect(x + 1, y + 1, x + 2, y + 2, c); t.px(x + 1, y + 1, sh(c, 1.5))
    elif variant == "levers":
        for i in range(5):
            x = 3 + i * 5
            t.rect(x, 12, x + 3, 17, BRASS_DK); t.rect(x, 12, x + 3, 12, BRASS_LT)
            top = 4 if i % 2 else 7
            t.rect(x + 1, top, x + 2, 12, GUN_LT)
            t.disc(x + 1.5, top + 1, 2, RED if i % 2 else GREEN, BLACK)
    elif variant == "screens":
        for r in range(3):
            for c in range(4):
                x, y = 3 + c * 4, 5 + r * 5
                t.rect(x, y, x + 2, y + 3, GUN); t.rect(x, y, x + 2, y, GUN_LT); t.rect(x, y + 3, x + 2, y + 3, BLACK)
        t.disc(24, 10, 4.5, (150, 28, 24), BLACK)
        t.disc(24, 9.5, 3, (230, 70, 56), (150, 28, 24))
        t.px(23, 8, (255, 190, 170))
    return t


def console_riser(variant, seed=43):
    """Face de la rehausse : lignes 0-15 visibles."""
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    t.rect(0, 16, 31, 31, BRASS_DK)
    if variant == "gauges":
        for cx in (6, 16, 26):
            gauge(t, cx, 8, 4, 160 - (cx - 6) * 4)
    elif variant == "levers":
        for r in range(2):
            for c in range(6):
                x, y = 2 + c * 5, 2 + r * 7
                t.rect(x, y, x + 3, y + 4, BLACK)
                col = GREEN if (r + c) % 2 else AMBER
                t.rect(x + 1, y + 1, x + 2, y + 3, col); t.px(x + 1, y + 1, sh(col, 1.5))
    elif variant == "screens":
        for x0 in (2, 17):
            t.rect(x0, 2, x0 + 12, 12, BLACK); t.rect(x0 + 1, 3, x0 + 11, 11, (8, 28, 24))
            pts = [9, 7, 8, 5, 6, 4, 5, 3, 4, 5, 3, 4, 6]
            for i, y in enumerate(pts):
                t.px(x0 + 1 + i if i < 11 else x0 + 11, 3 + y if y < 8 else 10, URAN)
            t.px(x0 + 1, 3, CYAN)
            t.bevel(x0, 2, x0 + 12, 12, GUN_LT, BLACK)
    return t


# ----------------------------------------------------------- internes de cuve ---
PELLET = {1: ((150, 164, 90), (196, 208, 130)), 2: ((130, 220, 70), (200, 250, 130)), 3: ((90, 240, 200), (190, 255, 236))}


def fuel_side(tier, seed):
    t = H(seed)
    t.noise((34, 38, 40), 0.03)
    for x0 in (3, 12, 21):
        t.rect(x0, 0, x0 + 6, 31, (22, 25, 27))
        t.rect(x0, 0, x0, 31, GUN_LT); t.rect(x0 + 6, 0, x0 + 6, 31, BLACK)
        if tier:
            base, lt = PELLET[tier]
            for y in range(2, 30):
                if y % 4 != 3:
                    t.rect(x0 + 2, y, x0 + 4, y, lt if y % 2 else base)
        else:
            t.rect(x0 + 2, 1, x0 + 4, 30, (10, 12, 13))
    for y in (0, 15, 30):                            # grilles d'espacement
        t.rect(0, y, 31, y + 1, GUN)
        t.rect(0, y, 31, y, GUN_LT)
    t.rect(0, 0, 0, 31, BLACK); t.rect(31, 0, 31, 31, BLACK)
    return t


def fuel_top(tier, seed):
    t = H(seed)
    t.noise(GUN, 0.03)
    for cx in range(4):
        for cy in range(4):
            x, y = cx * 8, cy * 8
            t.plate(x, y, x + 7, y + 7, GUN_DK, lt=GUN, dk=BLACK)
            if tier:
                base, lt = PELLET[tier]
                t.disc(x + 4, y + 4, 2.4, base, BLACK); t.px(x + 3, y + 3, lt)
            else:
                t.disc(x + 4, y + 4, 2.4, (8, 10, 11), GUN)
    return t


def rod_side(seed=32):
    t = H(seed)
    t.noise((52, 58, 66), 0.03)
    for x in range(0, 32, 4):
        t.rect(x, 0, x, 31, sh((52, 58, 66), 0.7)); t.rect(x + 1, 0, x + 1, 31, sh((52, 58, 66), 1.3))
    t.hazard(0, 3); t.hazard(28, 31)
    t.band(14, 17, bolts=False)
    t.rect(0, 0, 0, 31, BLACK); t.rect(31, 0, 31, 31, BLACK)
    return t


def rod_top(level, seed=33):
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    t.disc(16, 12, 9, HAZ_Y, BLACK); t.disc(16, 12, 7, BLACK); t.disc(16, 12, 5.5, GUN_LT, GUN_DK)
    t.rect(14, 8, 17, 16, BRASS)
    for i in range(4):
        x = 3 + i * 7
        t.rect(x, 24, x + 5, 28, BLACK)
        on = i < level
        t.rect(x + 1, 25, x + 4, 27, HAZ_Y if on else (60, 56, 48))
        if on:
            t.rect(x + 1, 25, x + 4, 25, BRASS_LT)
    return t


def moderator(seed=34):
    t = H(seed)
    t.noise((44, 44, 48), 0.1)
    t.plate(0, 0, 31, 31, (44, 44, 48), amp=0.1, lt=(90, 90, 96), dk=(22, 22, 26))
    for i in (10, 21):
        t.rect(3, i, 28, i, (20, 20, 24)); t.rect(i, 3, i, 28, (20, 20, 24))
    for _ in range(26):
        x, y = t.rng.randint(3, 28), t.rng.randint(3, 28)
        t.px(x, y, (120, 120, 130))
    return t


def reflector(seed=35):
    t = brass_wall(seed)
    t.disc(16, 16, 5, BRASS_DK, BLACK); t.disc(16, 16, 3.2, BRASS_LT, BRASS)
    return t


# ------------------------------------------------------- tuyaux et machines ---
PIPE = {"copper": (COPPER, COPPER_LT, COPPER_DK), "brass": (BRASS, BRASS_LT, BRASS_DK),
        "steel": (GUN, GUN_LT, GUN_DK), "lead": (LEADC, sh(LEADC, 1.4), sh(LEADC, 0.6))}


def pipe(material, seed):
    base, lt, dk = PIPE[material]
    t = H(seed)
    for y in range(N):                                # cylindre : éclairé au centre-haut, sombre aux bords
        f = 1.25 - 0.9 * abs((y - 11) / 20.0)
        for x in range(N):
            t.px(x, y, sh(base, f + t.rng.uniform(-0.03, 0.03)))
    t.band(12, 19, base=BRASS, lt=BRASS_LT, dk=BRASS_DK, bolts=False)
    for x in (5, 14, 23):
        t.rivet(x, 14, BRASS_LT)
    return t


def machine(light, accent, seed):
    t = H(seed)
    t.noise(GUN, 0.03)
    t.plate(0, 0, 31, 31, GUN, lt=GUN_LT, dk=GUN_DK)
    t.rect(3, 3, 28, 28, GUN_DK); t.bevel(3, 3, 28, 28, BRASS_LT, BRASS_DK, 2)
    t.disc(16, 16, 8, accent, BLACK); t.disc(16, 16, 5.5, light, accent)
    for x, y in ((5, 5), (24, 5), (5, 24), (24, 24)):
        t.rivet(x, y, BRASS_LT)
    return t


# ------------------------------------------------------------- minerais ---
def ore(base, fleck, seed, lt):
    t = H(seed)
    t.noise(base, 0.07)
    for _ in range(9):
        cx, cy = t.rng.randrange(3, 29), t.rng.randrange(3, 29)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1), (-1, 0), (2, 1), (0, -1)):
            if t.rng.random() < 0.8:
                t.px(cx + dx, cy + dy, fleck if t.rng.random() < 0.7 else lt)
        t.px(cx - 1, cy - 1, sh(base, 0.6))
    return t


def tower_wall(seed=9):
    """Béton de tour aéroréfrigérante : nervures horizontales et traînées de condensation."""
    t = concrete_wall(seed)
    for y in (5, 15, 25):
        t.rect(0, y, 31, y + 1, sh(CONC, 1.12)); t.rect(0, y + 2, 31, y + 2, sh(CONC, 0.55))
    for x in range(1, 31):
        if t.rng.random() < 0.5:
            for y in range(7, 14):
                t.px(x, y, sh(t.get(x, y), 0.86))
    return t
