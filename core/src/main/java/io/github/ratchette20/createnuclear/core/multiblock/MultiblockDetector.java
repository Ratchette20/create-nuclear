package io.github.ratchette20.createnuclear.core.multiblock;

import io.github.ratchette20.createnuclear.core.structure.Material;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.core.structure.StructureStats;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.ratchette20.createnuclear.core.multiblock.DetectionResult.Problem.*;

/**
 * Reconnaît une structure à partir de son contrôleur : une boîte rectangulaire de taille variable,
 * dont toute la surface (faces, arêtes et coins) est faite de blocs de coque, et dont l'intérieur ne
 * contient ni coque ni bloc étranger. Les matériaux de la coque peuvent être mélangés librement.
 */
public final class MultiblockDetector {

    /**
     * Voisinage de la coque : les 26 cases autour d'un bloc. La coque d'un cylindre ou d'une tour dessine un
     * cercle en escalier dont les blocs, et ceux des couches voisines de rayon différent, ne se touchent que par
     * une arête ou un coin.
     */
    private static final int[][] NEIGHBORS = neighbors26();

    private static int[][] neighbors26() {
        int[][] out = new int[26][];
        int i = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        out[i++] = new int[]{dx, dy, dz};
                    }
                }
            }
        }
        return out;
    }

    private MultiblockDetector() {
    }

    public static DetectionResult detect(WorldView world, Vec3i controllerPos) {
        Cell start = world.at(controllerPos);
        if (start.type() != Cell.Type.CONTROLLER) {
            return new DetectionResult.Invalid(NOT_A_CONTROLLER, controllerPos);
        }
        StructureKind kind = start.kind();

        // 1. Toute la coque connectée au contrôleur. Le plafond évite de parcourir un monde entier.
        int cap = 6 * kind.maxSide() * kind.maxSide();
        Set<Vec3i> shell = new HashSet<>();
        Deque<Vec3i> queue = new ArrayDeque<>();
        shell.add(controllerPos);
        queue.add(controllerPos);
        while (!queue.isEmpty()) {
            Vec3i p = queue.poll();
            for (int[] d : NEIGHBORS) {
                Vec3i n = p.offset(d[0], d[1], d[2]);
                if (!shell.contains(n) && world.at(n).isShell()) {
                    shell.add(n);
                    if (shell.size() > cap) {
                        return new DetectionResult.Invalid(TOO_BIG, controllerPos);
                    }
                    queue.add(n);
                }
            }
        }

        // 2. La boîte englobante.
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Vec3i p : shell) {
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            minY = Math.min(minY, p.y()); maxY = Math.max(maxY, p.y());
            minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
        }
        int[] sides = {maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1};
        for (int side : sides) {
            if (side < StructureKind.MIN_SIDE) {
                return new DetectionResult.Invalid(TOO_SMALL, controllerPos);
            }
            if (side > kind.maxSide()) {
                return new DetectionResult.Invalid(TOO_BIG, controllerPos);
            }
        }

        // 3. Couche par couche : la coque dessine un anneau fermé (carré, octogone, cercle…) ; l'intérieur est
        // ce que cet anneau enferme. Une structure fermée a un sol et un plafond pleins.
        Map<Material, Integer> materials = new LinkedHashMap<>();
        Map<InternalKind, Integer> internals = new EnumMap<>(InternalKind.class);
        List<Vec3i> ports = new ArrayList<>();
        int fuelLoaded = 0;
        double enrichmentSum = 0;
        double rodSum = 0;
        int controllers = 0;
        int interior = 0;
        Set<Vec3i> inside = new HashSet<>();
        Vec3i emptyLayer = null;
        int w = sides[0], d = sides[2];
        for (int y = minY; y <= maxY; y++) {
            // Cases libres atteignables depuis l'extérieur de la boîte (4-connexité : un anneau en escalier est étanche).
            boolean[][] outside = new boolean[w + 2][d + 2];
            Deque<int[]> flood = new ArrayDeque<>();
            flood.add(new int[]{0, 0});
            outside[0][0] = true;
            while (!flood.isEmpty()) {
                int[] c = flood.poll();
                for (int[] dd : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = c[0] + dd[0], nz = c[1] + dd[1];
                    if (nx < 0 || nz < 0 || nx > w + 1 || nz > d + 1 || outside[nx][nz]) {
                        continue;
                    }
                    Vec3i p = new Vec3i(minX + nx - 1, y, minZ + nz - 1);
                    if (!shell.contains(p)) {
                        outside[nx][nz] = true;
                        flood.add(new int[]{nx, nz});
                    }
                }
            }
            int layerInterior = 0;
            Vec3i firstInside = null;
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Vec3i p = new Vec3i(x, y, z);
                    Cell c = world.at(p);
                    if (shell.contains(p)) {
                        materials.merge(c.material(), 1, Integer::sum);
                        if (c.type() == Cell.Type.CONTROLLER) {
                            controllers++;
                        } else if (c.type() == Cell.Type.PORT) {
                            ports.add(p);
                        }
                        continue;
                    }
                    if (outside[x - minX + 1][z - minZ + 1]) {
                        continue;
                    }
                    layerInterior++;
                    interior++;
                    if (firstInside == null) {
                        firstInside = p;
                    }
                    inside.add(p);
                    switch (c.type()) {
                        case EMPTY -> {
                        }
                        case INTERNAL -> {
                            if (!kind.acceptsInternals()) {
                                return new DetectionResult.Invalid(INTERNALS_NOT_ALLOWED, p);
                            }
                            internals.merge(c.internal(), 1, Integer::sum);
                            if (c.internal() == InternalKind.FUEL_CHANNEL && c.level() > 0) {
                                fuelLoaded++;
                                enrichmentSum += c.level();
                            } else if (c.internal() == InternalKind.CONTROL_ROD) {
                                rodSum += c.level();
                            }
                        }
                        default -> {
                            return new DetectionResult.Invalid(INTERIOR_BLOCKED, p);
                        }
                    }
                }
            }
            boolean solidLayer = kind.closed() && (y == minY || y == maxY);
            if (solidLayer && layerInterior > 0) {
                return new DetectionResult.Invalid(INCOMPLETE_SHELL, firstInside);   // sol ou plafond troué
            }
            boolean endLayer = y == minY || y == maxY;
            if (layerInterior == 0 && !endLayer) {
                emptyLayer = new Vec3i(minX, y, minZ);                                // anneau ouvert ou absent
            }
        }
        if (kind.closed()) {
            // Au-dessus et au-dessous de chaque case intérieure, il y a de la coque ou de l'intérieur.
            for (Vec3i p : inside) {
                for (int dy : new int[]{1, -1}) {
                    Vec3i n = p.offset(0, dy, 0);
                    if (!shell.contains(n) && !inside.contains(n)) {
                        return new DetectionResult.Invalid(INCOMPLETE_SHELL, gapNear(n, shell, inside));
                    }
                }
            }
        }
        if (emptyLayer != null) {
            return new DetectionResult.Invalid(INCOMPLETE_SHELL, emptyLayer);
        }
        // Tout bloc de coque touche l'intérieur (même par un coin) : sinon c'est un bloc en trop, qui dépasse.
        for (Vec3i p : shell) {
            boolean touches = false;
            for (int dx = -1; dx <= 1 && !touches; dx++) {
                for (int dy = -1; dy <= 1 && !touches; dy++) {
                    for (int dz = -1; dz <= 1 && !touches; dz++) {
                        touches = inside.contains(p.offset(dx, dy, dz));
                    }
                }
            }
            if (!touches) {
                return new DetectionResult.Invalid(INCOMPLETE_SHELL, p);
            }
        }
        int shellCount = shell.size();
        if (controllers != 1) {
            return new DetectionResult.Invalid(MULTIPLE_CONTROLLERS, controllerPos);
        }

        StructureStats stats = StructureStats.of(materials);
        int rods = internals.getOrDefault(InternalKind.CONTROL_ROD, 0);
        return new DetectionResult.Valid(kind, new Vec3i(minX, minY, minZ), new Vec3i(maxX, maxY, maxZ),
                interior, shellCount, stats, internals, fuelLoaded, enrichmentSum,
                rods == 0 ? 0 : rodSum / rods, ports);
    }

    /**
     * Dans la couche qui fuit, retrouve le trou lui-même : les cases qui devraient être intérieures (celles dont le
     * voisin du dessus ou du dessous l'est) forment une région ; le trou est la case libre qui la borde.
     */
    private static Vec3i gapNear(Vec3i leaked, Set<Vec3i> shell, Set<Vec3i> inside) {
        Set<Vec3i> region = new HashSet<>();
        Deque<Vec3i> queue = new ArrayDeque<>();
        region.add(leaked);
        queue.add(leaked);
        while (!queue.isEmpty() && region.size() < 4096) {
            Vec3i p = queue.poll();
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) {
                Vec3i n = p.offset(d[0], 0, d[2]);
                if (shell.contains(n) || region.contains(n)) {
                    continue;
                }
                boolean shouldBeInside = inside.contains(n.offset(0, 1, 0)) || inside.contains(n.offset(0, -1, 0));
                if (shouldBeInside) {
                    region.add(n);
                    queue.add(n);
                } else {
                    return n;
                }
            }
        }
        return leaked;
    }

    /**
     * Retrouve les contrôleurs de la structure dont fait partie un bloc de coque quelconque : c'est ce qui permet
     * de cliquer n'importe où sur une structure. Renvoie au plus deux positions (assez pour distinguer
     * « aucun », « un seul » et « plusieurs »).
     */
    public static List<Vec3i> findControllers(WorldView world, Vec3i anyShellBlock) {
        List<Vec3i> found = new ArrayList<>();
        if (!world.at(anyShellBlock).isShell()) {
            return found;
        }
        int maxSide = 0;
        for (StructureKind k : StructureKind.values()) {
            maxSide = Math.max(maxSide, k.maxSide());
        }
        int cap = 6 * maxSide * maxSide;
        Set<Vec3i> seen = new HashSet<>();
        Deque<Vec3i> queue = new ArrayDeque<>();
        seen.add(anyShellBlock);
        queue.add(anyShellBlock);
        while (!queue.isEmpty() && seen.size() <= cap) {
            Vec3i p = queue.poll();
            if (world.at(p).type() == Cell.Type.CONTROLLER) {
                found.add(p);
                if (found.size() == 2) {
                    return found;
                }
            }
            for (int[] d : NEIGHBORS) {
                Vec3i n = p.offset(d[0], d[1], d[2]);
                if (!seen.contains(n) && world.at(n).isShell()) {
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        return found;
    }
}
