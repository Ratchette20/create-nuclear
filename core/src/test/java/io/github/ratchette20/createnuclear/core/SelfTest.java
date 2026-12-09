package io.github.ratchette20.createnuclear.core;

import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.core.structure.StructureVariant;
import io.github.ratchette20.createnuclear.core.structure.StructureVariants;

/** Vérifications sans framework de test : échoue avec un code de sortie non nul. */
public final class SelfTest {

    private static int failures = 0;

    public static void main(String[] args) {
        variants();
        reactor();
        if (failures > 0) {
            System.err.println(failures + " vérification(s) en échec");
            System.exit(1);
        }
        System.out.println("Toutes les vérifications passent.");
    }

    private static void variants() {
        StructureVariants v = StructureVariants.defaults();
        for (StructureKind kind : StructureKind.values()) {
            check(v.of(kind).size() >= 2, "au moins 2 variantes pour " + kind);
        }
        check(v.get(StructureKind.REACTOR_VESSEL, "steel").isPresent(), "cuve en acier trouvée");
        check(v.get(StructureKind.REACTOR_VESSEL, "inconnue").isEmpty(), "variante inconnue absente");

        boolean threw = false;
        try {
            v.register(v.get(StructureKind.REACTOR_VESSEL, "steel").orElseThrow());
        } catch (IllegalStateException e) {
            threw = true;
        }
        check(threw, "un doublon est refusé");

        threw = false;
        try {
            new StructureVariant(StructureKind.CONDENSER, "x", 10, 100, 10, 1.5, 10, 0);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "heatTransfer > 1 est refusé");
    }

    private static void reactor() {
        StructureVariant steel = StructureVariants.defaults()
                .get(StructureKind.REACTOR_VESSEL, "steel").orElseThrow();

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

        // Sans combustible : aucune puissance.
        ReactorSimulator empty = new ReactorSimulator(steel, 0, 10);
        run(empty, 0.0, 1.0, 20, 60);
        check(empty.thermalPowerMw() == 0, "sans combustible : puissance nulle");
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

    private static void check(boolean condition, String label) {
        if (condition) {
            System.out.println("  ok    " + label);
        } else {
            System.err.println("  ECHEC " + label);
            failures++;
        }
    }
}
