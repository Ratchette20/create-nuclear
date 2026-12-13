package io.github.ratchette20.createnuclear.core.circuit;

import io.github.ratchette20.createnuclear.core.structure.Material;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.core.structure.StructureStats;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Structures assemblées et tuyaux qui les relient. Aucune dépendance Minecraft.
 *
 * <p>Un <em>circuit</em> est un ensemble de structures reliées par des tuyaux : elles partagent pression et
 * température du fluide. Le générateur de vapeur est un échangeur : il a deux côtés (0 = primaire,
 * 1 = secondaire) qui appartiennent à deux circuits distincts et n'échangent que de la chaleur.
 * Un circuit est <em>fermé</em> si aucun tuyau ne débouche à l'air libre.
 */
public final class CircuitGraph {

    public record Node(String id, StructureKind kind, StructureStats stats, int volume) {}

    /** Extrémité d'un tuyau : un côté d'une structure, ou l'air libre (node == null). */
    public record End(String node, int side) {
        public static End open() {
            return new End(null, 0);
        }

        public boolean isOpen() {
            return node == null;
        }
    }

    public record Pipe(End a, End b, Material material) {}

    /** Un circuit hydraulique. Les limites sont celles du maillon le plus faible (structures et tuyaux). */
    public record Circuit(int index, Set<String> endpoints, List<Pipe> pipes, boolean closed,
                          double maxPressureBar, double maxTemperatureC,
                          String weakestPressure, String weakestTemperature, int volume, int pumps) {
        public boolean contains(String node, int side) {
            return endpoints.contains(key(node, side));
        }
    }

    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final List<Pipe> pipes = new ArrayList<>();
    private final Map<String, Integer> pumpsAt = new HashMap<>();
    private boolean pumpsModelled;

    public CircuitGraph addNode(String id, StructureKind kind, StructureStats stats, int volume) {
        if (nodes.putIfAbsent(id, new Node(id, kind, stats, Math.max(1, volume))) != null) {
            throw new IllegalArgumentException("structure déjà présente : " + id);
        }
        return this;
    }

    /** Relie deux côtés de structures par un tuyau du matériau donné. */
    public CircuitGraph connect(String a, int sideA, String b, int sideB, Material material) {
        check(a, sideA);
        check(b, sideB);
        pipes.add(new Pipe(new End(a, sideA), new End(b, sideB), material));
        return this;
    }

    /** Tuyau dont une extrémité est à l'air libre : le circuit devient ouvert. */
    public CircuitGraph vent(String a, int side, Material material) {
        check(a, side);
        pipes.add(new Pipe(new End(a, side), End.open(), material));
        return this;
    }

    /**
     * Active le modèle des pompes : sans pompe, un circuit n'a que sa circulation naturelle (faible). Désactivé,
     * tous les circuits ont leur débit nominal (graphes écrits à la main, tests).
     */
    public CircuitGraph modelPumps() {
        this.pumpsModelled = true;
        return this;
    }

    public boolean pumpsModelled() {
        return pumpsModelled;
    }

    /** Ajoute des pompes en marche au circuit qui contient ce côté de structure. */
    public CircuitGraph addPumps(String node, int side, int count) {
        check(node, side);
        pumpsAt.merge(key(node, side), count, Integer::sum);
        return this;
    }

    Map<String, Integer> pumpsAt() {
        return pumpsAt;
    }

    public Node node(String id) {
        return nodes.get(id);
    }

    public Map<String, Node> nodes() {
        return nodes;
    }

    private void check(String id, int side) {
        Node n = nodes.get(id);
        if (n == null) {
            throw new IllegalArgumentException("structure inconnue : " + id);
        }
        int sides = isExchanger(n.kind()) ? 2 : 1;
        if (side < 0 || side >= sides) {
            throw new IllegalArgumentException(id + " n'a pas de côté " + side);
        }
    }

    /** Générateur de vapeur et condenseur : deux côtés, deux circuits, seule la chaleur passe. */
    public static boolean isExchanger(StructureKind kind) {
        return kind == StructureKind.STEAM_GENERATOR || kind == StructureKind.CONDENSER;
    }

    static String key(String node, int side) {
        return node + "#" + side;
    }

    /** Calcule les circuits (composantes connexes). Chaque côté de structure appartient à exactement un circuit. */
    public List<Circuit> circuits() {
        Map<String, String> parent = new HashMap<>();
        for (Node n : nodes.values()) {
            parent.put(key(n.id(), 0), key(n.id(), 0));
            if (isExchanger(n.kind())) {
                parent.put(key(n.id(), 1), key(n.id(), 1));
            }
        }
        for (Pipe p : pipes) {
            if (!p.b().isOpen()) {
                union(parent, key(p.a().node(), p.a().side()), key(p.b().node(), p.b().side()));
            }
        }
        Map<String, List<String>> groups = new LinkedHashMap<>();
        for (String k : parent.keySet()) {
            groups.computeIfAbsent(find(parent, k), x -> new ArrayList<>()).add(k);
        }
        List<Circuit> out = new ArrayList<>();
        for (List<String> members : groups.values()) {
            Set<String> endpoints = new LinkedHashSet<>(members);
            List<Pipe> mine = new ArrayList<>();
            boolean closed = true;
            for (Pipe p : pipes) {
                if (endpoints.contains(key(p.a().node(), p.a().side()))) {
                    mine.add(p);
                    closed &= !p.b().isOpen();
                }
            }
            double pMax = Double.MAX_VALUE;
            double tMax = Double.MAX_VALUE;
            String pWeak = "";
            String tWeak = "";
            int volume = 0;
            Set<String> counted = new LinkedHashSet<>();
            for (String k : members) {
                Node n = nodes.get(k.substring(0, k.lastIndexOf('#')));
                if (n.stats().maxPressureBar() < pMax) {
                    pMax = n.stats().maxPressureBar();
                    pWeak = "structure:" + n.id();
                }
                if (n.stats().maxTemperatureC() < tMax) {
                    tMax = n.stats().maxTemperatureC();
                    tWeak = "structure:" + n.id();
                }
                if (counted.add(n.id()) || isExchanger(n.kind())) {
                    volume += isExchanger(n.kind()) ? Math.max(1, n.volume() / 2) : n.volume();
                }
            }
            for (Pipe p : mine) {
                if (p.material().maxPressureBar() < pMax) {
                    pMax = p.material().maxPressureBar();
                    pWeak = "pipe:" + p.material().id();
                }
                if (p.material().maxTemperatureC() < tMax) {
                    tMax = p.material().maxTemperatureC();
                    tWeak = "pipe:" + p.material().id();
                }
            }
            int pumps = 0;
            for (String k : members) {
                pumps += pumpsAt.getOrDefault(k, 0);
            }
            out.add(new Circuit(out.size(), endpoints, List.copyOf(mine), closed, pMax, tMax, pWeak, tWeak, volume, pumps));
        }
        return out;
    }

    private static String find(Map<String, String> parent, String k) {
        while (!parent.get(k).equals(k)) {
            parent.put(k, parent.get(parent.get(k)));
            k = parent.get(k);
        }
        return k;
    }

    private static void union(Map<String, String> parent, String a, String b) {
        parent.put(find(parent, a), find(parent, b));
    }
}
