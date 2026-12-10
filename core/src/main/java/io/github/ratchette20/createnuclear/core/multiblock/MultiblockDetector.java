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

    private static final int[][] NEIGHBORS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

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

        // 3. Parcours de la boîte : surface = coque, intérieur = libre ou composants internes.
        Map<Material, Integer> materials = new LinkedHashMap<>();
        Map<InternalKind, Integer> internals = new EnumMap<>(InternalKind.class);
        List<Vec3i> ports = new ArrayList<>();
        int controllers = 0;
        int interior = 0;
        int shellCount = 0;
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Vec3i p = new Vec3i(x, y, z);
                    Cell c = world.at(p);
                    boolean surface = x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ;
                    if (surface) {
                        if (!c.isShell() || !shell.contains(p)) {
                            return new DetectionResult.Invalid(INCOMPLETE_SHELL, p);
                        }
                        shellCount++;
                        materials.merge(c.material(), 1, Integer::sum);
                        if (c.type() == Cell.Type.CONTROLLER) {
                            controllers++;
                        } else if (c.type() == Cell.Type.PORT) {
                            ports.add(p);
                        }
                    } else {
                        interior++;
                        switch (c.type()) {
                            case EMPTY -> {
                            }
                            case INTERNAL -> {
                                if (!kind.acceptsInternals()) {
                                    return new DetectionResult.Invalid(INTERNALS_NOT_ALLOWED, p);
                                }
                                internals.merge(c.internal(), 1, Integer::sum);
                            }
                            default -> {
                                return new DetectionResult.Invalid(INTERIOR_BLOCKED, p);
                            }
                        }
                    }
                }
            }
        }
        if (controllers != 1) {
            return new DetectionResult.Invalid(MULTIPLE_CONTROLLERS, controllerPos);
        }

        StructureStats stats = StructureStats.of(materials);
        return new DetectionResult.Valid(kind, new Vec3i(minX, minY, minZ), new Vec3i(maxX, maxY, maxZ),
                interior, shellCount, stats, internals, ports);
    }
}
