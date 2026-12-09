package io.github.ratchette20.createnuclear.core;

import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import io.github.ratchette20.createnuclear.core.structure.Material;
import io.github.ratchette20.createnuclear.core.structure.Materials;
import io.github.ratchette20.createnuclear.core.structure.StructureStats;

import java.util.LinkedHashMap;
import java.util.Map;

/** Vérifications sans framework de test : échoue avec un code de sortie non nul. */
public final class SelfTest {

    private static final Materials MATERIALS = Materials.defaults();
    private static int failures = 0;

    public static void main(String[] args) {
        materials();
        stats();
        reactor();
        if (failures > 0) {
            System.err.println(failures + " vérification(s) en échec");
            System.exit(1);
        }
        System.out.println("Toutes les vérifications passent.");
    }

    private static Material m(String id) {
        return MATERIALS.get(id).orElseThrow();
    }

    private static void materials() {
        check(MATERIALS.all().size() >= 5, "au moins 5 matériaux");
        check(MATERIALS.get("steel").isPresent(), "acier trouvé");
        check(MATERIALS.get("inconnu").isEmpty(), "matériau inconnu absent");
        check(m("steel").maxPressureBar() > m("copper").maxPressureBar(), "l'acier tient plus de pression que le cuivre");
        check(m("copper").heatTransfer() > m("steel").heatTransfer(), "le cuivre conduit mieux la chaleur que l'acier");
        check(m("lead").shielding() > m("steel").shielding(), "le plomb blinde mieux que l'acier");

        check(throwsIllegalState(() -> MATERIALS.register(m("steel"))), "un doublon est refusé");
        check(throwsIllegalArgument(() -> new Material("x", 10, 100, 10, 1.5, 0)), "heatTransfer > 1 est refusé");
    }

    private static void stats() {
        StructureStats steel = StructureStats.of(m("steel"));
        check(steel.maxPressureBar() == m("steel").maxPressureBar(), "un seul matériau : ses limites");

        // Une paroi en cuivre dans une cuve en acier : le maillon faible fixe la pression.
        Map<Material, Integer> mixed = new LinkedHashMap<>();
        mixed.put(m("steel"), 99);
        mixed.put(m("copper"), 1);
        StructureStats mix = StructureStats.of(mixed);
        check(mix.maxPressureBar() == m("copper").maxPressureBar(), "maillon faible : pression du cuivre");
        check(mix.maxTemperatureC() == m("copper").maxTemperatureC(), "maillon faible : température du cuivre");
        check(mix.heatTransfer() > steel.heatTransfer() && mix.heatTransfer() < m("copper").heatTransfer(),
                "l'échange de chaleur est une moyenne pondérée");

        // Le blindage dépend de la proportion de plomb.
        Map<Material, Integer> half = new LinkedHashMap<>();
        half.put(m("steel"), 5);
        half.put(m("lead"), 5);
        double s = StructureStats.of(half).shielding();
        check(s > m("steel").shielding() && s < m("lead").shielding(), "blindage intermédiaire pour un mélange");

        check(throwsIllegalArgument(() -> StructureStats.of(Map.of())), "structure sans paroi refusée");
    }

    private static void reactor() {
        StructureStats steel = StructureStats.of(m("steel"));

        // Barres insérées : la puissance s'éteint.
        ReactorSimulator off = new ReactorSimulator(steel, 8, 10);
        run(off, 1.0, 1.0, 20, 600);
        check(off.power() < 0.01, "barres insérées : puissance proche de zéro (" + off.power() + ")");
        check(off.temperatureC() < 40, "barres insérées : le cœur reste froid (" + off.temperatureC() + ")");

        // Barres retirées, bien refroidi : la température se stabilise sans dépasser les limites.
        ReactorSimulator on = new ReactorSimulator(steel, 8, 10);
        ReactorSimulator.Status status = run(on, 0.0, 1.0, 20, 1800);
        check(status == ReactorSimulator.Status.NORMAL, "refroidi : état normal (" + status + ")");
        check(on.power() > 0.05, "refroidi : la puissance monte (" + on.power() + ")");
        check(on.temperatureC() > 60, "refroidi : le cœur chauffe (" + on.temperatureC() + ")");

        // Auto-régulation : plus chaud, moins de réactivité.
        double cold = new ReactorSimulator(steel, 8, 10).reactivity(0.0);
        check(on.reactivity(0.0) < cold, "le coefficient de température est négatif");

        // Perte de refroidissement après arrêt : la chaleur résiduelle seule suffit à faire un incident.
        ReactorSimulator loca = new ReactorSimulator(steel, 8, 10);
        run(loca, 0.0, 1.0, 20, 1800);
        ReactorSimulator.Status lost = run(loca, 1.0, 0.0, 20, 7200);
        check(lost != ReactorSimulator.Status.NORMAL, "arrêt sans refroidissement : chaleur résiduelle fatale (" + lost + ")");

        // Arrêt avec refroidissement : le cœur redescend.
        ReactorSimulator scram = new ReactorSimulator(steel, 8, 10);
        run(scram, 0.0, 1.0, 20, 1800);
        double hot = scram.temperatureC();
        ReactorSimulator.Status cooled = run(scram, 1.0, 1.0, 20, 1800);
        check(cooled == ReactorSimulator.Status.NORMAL && scram.temperatureC() < hot,
                "arrêt avec refroidissement : le cœur redescend (" + hot + " -> " + scram.temperatureC() + ")");

        // Le matériau compte : à puissance égale, une cuve en cuivre lâche avant une cuve en acier.
        ReactorSimulator copperVessel = new ReactorSimulator(StructureStats.of(m("copper")), 8, 10);
        ReactorSimulator steelVessel = new ReactorSimulator(steel, 8, 10);
        int copperFails = secondsToFailure(copperVessel);
        int steelFails = secondsToFailure(steelVessel);
        check(copperFails > 0 && (steelFails < 0 || steelFails > copperFails),
                "sans refroidissement, la cuve en cuivre cède avant celle en acier (" + copperFails + " s / " + steelFails + " s)");

        // Sans combustible : aucune puissance.
        ReactorSimulator empty = new ReactorSimulator(steel, 0, 10);
        run(empty, 0.0, 1.0, 20, 60);
        check(empty.thermalPowerMw() == 0, "sans combustible : puissance nulle");
    }

    /** Secondes avant incident en fonctionnement sans refroidissement, ou -1 si aucun. */
    private static int secondsToFailure(ReactorSimulator sim) {
        for (int i = 0; i < 7200 * 4; i++) {
            if (sim.step(0.0, 0.0, 20, 0.25) != ReactorSimulator.Status.NORMAL) {
                return i / 4;
            }
        }
        return -1;
    }

    private static ReactorSimulator.Status run(ReactorSimulator sim, double rod, double flow, double coolantC, int seconds) {
        ReactorSimulator.Status status = ReactorSimulator.Status.NORMAL;
        for (int i = 0; i < seconds * 4; i++) {
            status = sim.step(rod, flow, coolantC, 0.25);
            if (status != ReactorSimulator.Status.NORMAL) {
                return status;
            }
        }
        return status;
    }

    private static boolean throwsIllegalState(Runnable r) {
        try {
            r.run();
        } catch (IllegalStateException e) {
            return true;
        }
        return false;
    }

    private static boolean throwsIllegalArgument(Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException e) {
            return true;
        }
        return false;
    }

    private static void check(boolean condition, String label) {
        if (condition) {
            System.out.println("  ok    " + label);
        } else {
            System.err.println("  ECHEC " + label);
            failures++;
        }
    }
}
