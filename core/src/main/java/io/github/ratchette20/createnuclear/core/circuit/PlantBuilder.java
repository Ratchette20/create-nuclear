package io.github.ratchette20.createnuclear.core.circuit;

import io.github.ratchette20.createnuclear.core.circuit.CircuitGraph.Node;
import io.github.ratchette20.createnuclear.core.multiblock.DetectionResult;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.multiblock.WorldView;
import io.github.ratchette20.createnuclear.core.network.StructureBinding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Construit le graphe de circuits à partir des structures assemblées et des tuyaux du monde.
 *
 * <p>Règle des côtés d'un échangeur (générateur de vapeur, condenseur) : les ports de la moitié basse
 * sont le côté 0 (chaud : primaire, vapeur), ceux de la moitié haute le côté 1 (froid : secondaire, refroidissement).
 */
public final class PlantBuilder {

    public record Structure(StructureBinding binding, DetectionResult.Valid detection) {}

    /** @param ids identifiant de nœud de chaque structure (« x,y,z » du contrôleur) */
    public record Plant(CircuitGraph graph, Map<StructureBinding, String> ids) {}

    private PlantBuilder() {}

    public static String id(StructureBinding b) {
        return b.controller().x() + "," + b.controller().y() + "," + b.controller().z();
    }

    public static Plant build(WorldView world, List<Structure> structures) {
        CircuitGraph graph = new CircuitGraph().modelPumps();
        Set<Vec3i> countedPumps = new HashSet<>();
        Map<StructureBinding, String> ids = new HashMap<>();
        record PortRef(String node, int side) {}
        Map<Vec3i, PortRef> portOwner = new HashMap<>();
        for (Structure s : structures) {
            String id = id(s.binding());
            ids.put(s.binding(), id);
            graph.addNode(id, s.detection().kind(), s.detection().stats(), effectiveVolume(s.detection()));
            double midY = (s.detection().min().y() + s.detection().max().y()) / 2.0;
            for (Vec3i port : s.detection().ports()) {
                int side = CircuitGraph.isExchanger(s.detection().kind()) && port.y() >= midY ? 1 : 0;
                portOwner.put(port, new PortRef(id, side));
            }
        }
        Set<String> done = new HashSet<>();
        for (Map.Entry<Vec3i, PortRef> e : portOwner.entrySet()) {
            PortRef a = e.getValue();
            PipeScanner.Scan scan = PipeScanner.scan(world, e.getKey());
            if (scan.pipes() == 0) {
                continue;   // port non raccordé
            }
            for (Vec3i pump : scan.pumps()) {
                if (countedPumps.add(pump)) {
                    graph.addPumps(a.node(), a.side(), 1);   // chaque pompe compte une fois, pour le premier port qui la voit
                }
            }
            if (scan.open()) {
                graph.vent(a.node(), a.side(), scan.material());
            }
            List<PortRef> targets = new ArrayList<>();
            for (Vec3i port : scan.ports()) {
                PortRef b = portOwner.get(port);
                if (b != null && !(b.node().equals(a.node()) && b.side() == a.side())) {
                    targets.add(b);
                }
            }
            for (PortRef b : targets) {
                String key = a.node().compareTo(b.node()) <= 0
                        ? a.node() + "#" + a.side() + "|" + b.node() + "#" + b.side()
                        : b.node() + "#" + b.side() + "|" + a.node() + "#" + a.side();
                if (done.add(key)) {
                    graph.connect(a.node(), a.side(), b.node(), b.side(), scan.material());
                }
            }
        }
        return new Plant(graph, ids);
    }

    /**
     * Volume qui compte pour les échanges. Une tour aéroréfrigérante tire d'autant mieux que sa cheminée est haute
     * (tirage naturel) : à volume égal, une tour haute refroidit plus qu'une tour trapue.
     */
    static int effectiveVolume(DetectionResult.Valid d) {
        if (d.kind() != io.github.ratchette20.createnuclear.core.structure.StructureKind.COOLING_TOWER) {
            return d.interiorVolume();
        }
        int height = d.max().y() - d.min().y() + 1;
        return (int) Math.round(d.interiorVolume() * (0.7 + 0.3 * Math.sqrt(height / 8.0)));
    }
}
