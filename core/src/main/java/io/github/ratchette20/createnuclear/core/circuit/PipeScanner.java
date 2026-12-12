package io.github.ratchette20.createnuclear.core.circuit;

import io.github.ratchette20.createnuclear.core.multiblock.Cell;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.multiblock.WorldView;
import io.github.ratchette20.createnuclear.core.structure.Material;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Suit un réseau de tuyaux depuis un port jusqu'aux autres ports qu'il atteint. */
public final class PipeScanner {

    /** Longueur maximale explorée (garde-fou contre un réseau gigantesque). */
    public static final int MAX_PIPES = 4096;

    /**
     * @param ports    les autres ports atteints (hors le port de départ), dans l'ordre de découverte
     * @param material le tuyau le plus faible rencontré (pression max) ; null si aucun tuyau (ports collés)
     * @param open     vrai si un tuyau du réseau débouche à l'air libre
     * @param pipes    nombre de blocs de tuyau parcourus
     * @param pumps    positions des pompes en marche du réseau
     */
    public record Scan(Set<Vec3i> ports, Material material, boolean open, int pipes, Set<Vec3i> pumps) {}

    private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private PipeScanner() {}

    public static Scan scan(WorldView world, Vec3i start) {
        Set<Vec3i> seen = new HashSet<>();
        Set<Vec3i> ports = new LinkedHashSet<>();
        Set<Vec3i> pumps = new LinkedHashSet<>();
        Deque<Vec3i> queue = new ArrayDeque<>();
        Material weakest = null;
        boolean open = false;
        int pipes = 0;
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            Vec3i p = queue.poll();
            Cell here = world.at(p);
            for (int[] d : DIRS) {
                Vec3i n = new Vec3i(p.x() + d[0], p.y() + d[1], p.z() + d[2]);
                Cell c = world.at(n);
                if (c.isPipe()) {
                    if (pipes >= MAX_PIPES || !seen.add(n)) {
                        continue;
                    }
                    pipes++;
                    open |= c.type() == Cell.Type.VENT;
                    if (c.type() == Cell.Type.PUMP) {
                        pumps.add(n);
                    }
                    if (weakest == null || c.material().maxPressureBar() < weakest.maxPressureBar()) {
                        weakest = c.material();
                    }
                    queue.add(n);
                } else if (c.type() == Cell.Type.PORT && here.isPipe() && !n.equals(start)) {
                    ports.add(n);   // un port n'est atteint qu'à travers un tuyau : des ports voisins ne se relient pas
                }
            }
        }
        return new Scan(ports, weakest, open, pipes, pumps);
    }
}
