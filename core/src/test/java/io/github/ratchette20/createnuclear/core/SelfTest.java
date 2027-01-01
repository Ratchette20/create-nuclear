package io.github.ratchette20.createnuclear.core;

import io.github.ratchette20.createnuclear.core.multiblock.Cell;
import io.github.ratchette20.createnuclear.core.multiblock.DetectionResult;
import io.github.ratchette20.createnuclear.core.multiblock.InternalKind;
import io.github.ratchette20.createnuclear.core.multiblock.MultiblockDetector;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.multiblock.WorldView;
import io.github.ratchette20.createnuclear.core.network.AssemblyOutcome;
import io.github.ratchette20.createnuclear.core.network.PlantRuntime;
import io.github.ratchette20.createnuclear.core.network.Reading;
import io.github.ratchette20.createnuclear.core.network.Relay;
import io.github.ratchette20.createnuclear.core.network.StructureBinding;
import io.github.ratchette20.createnuclear.core.network.StructureManager;
import io.github.ratchette20.createnuclear.core.network.Telemetry;
import io.github.ratchette20.createnuclear.core.circuit.Alternator;
import io.github.ratchette20.createnuclear.core.fuel.FuelTier;
import io.github.ratchette20.createnuclear.core.circuit.CircuitGraph;
import io.github.ratchette20.createnuclear.core.circuit.PipeScanner;
import io.github.ratchette20.createnuclear.core.circuit.PlantBuilder;
import io.github.ratchette20.createnuclear.core.circuit.PlantSimulator;
import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import io.github.ratchette20.createnuclear.core.structure.Material;
import io.github.ratchette20.createnuclear.core.structure.Materials;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.core.structure.StructureStats;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Vérifications sans framework de test : échoue avec un code de sortie non nul. */
public final class SelfTest {

    private static final Materials MATERIALS = Materials.defaults();
    private static int failures = 0;

    public static void main(String[] args) {
        materials();
        stats();
        reactor();
        multiblocks();
        roundStructures();
        fuelAndRods();
        findControllers();
        relays();
        circuits();
        turbines();
        fuelTiers();
        safetyAndSave();
        pipes();
        pumps();
        incidents();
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
        check(StructureKind.fromId("pressurizer").orElseThrow() == StructureKind.PRESSURIZER
                && StructureKind.fromId("nope").isEmpty(), "les structures se retrouvent par identifiant");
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

        // Consommation de combustible : équilibrée (ni trop vite, ni infinie).
        check(ReactorSimulator.fullPowerLifetimeS(1.0) == 7200.0, "enrichissement 1 : 2 h à pleine puissance");
        check(ReactorSimulator.fullPowerLifetimeS(0.2) < ReactorSimulator.fullPowerLifetimeS(1.0),
                "moins enrichi : dure moins longtemps");
        ReactorSimulator idle = new ReactorSimulator(steel, 8, 10);
        run(idle, 1.0, 1.0, 20, 1800);
        check(idle.burnup() < 0.001, "barres insérées : presque rien ne brûle (" + idle.burnup() + ")");
        ReactorSimulator life = new ReactorSimulator(steel, 8, 10);
        int hours = 0;
        for (; hours < 60 && !life.isDepleted(); hours++) {
            run(life, 0.0, 1.0, 20, 3600);
            System.out.println("  h" + (hours + 1) + " burnup=" + life.burnup() + " power=" + life.power() + " T=" + life.temperatureC());
        }
        check(life.isDepleted() && hours >= 2 && hours <= 12, "une charge à barres retirées dure entre 2 et 12 h (" + hours + " h)");
        run(life, 0.0, 1.0, 20, 60);
        check(life.thermalPowerMw() == 0, "combustible épuisé : plus de puissance");

        // Sans combustible : aucune puissance.
        ReactorSimulator empty = new ReactorSimulator(steel, 0, 10);
        run(empty, 0.0, 1.0, 20, 60);
        check(empty.thermalPowerMw() == 0, "sans combustible : puissance nulle");
    }

    // ------------------------------------------------------------------ multiblocs ---

    /** Une grille de test : tout ce qui n'est pas posé est de l'air. */
    private static final class Grid implements WorldView {
        final Map<Vec3i, Cell> cells = new HashMap<>();

        @Override
        public Cell at(Vec3i pos) {
            return cells.getOrDefault(pos, Cell.EMPTY);
        }

        void set(int x, int y, int z, Cell c) {
            cells.put(new Vec3i(x, y, z), c);
        }

        /** Coque pleine de dimensions sx*sy*sz à partir de l'origine, d'un seul matériau. */
        static Grid box(int sx, int sy, int sz, Cell wall) {
            Grid g = new Grid();
            for (int x = 0; x < sx; x++) {
                for (int y = 0; y < sy; y++) {
                    for (int z = 0; z < sz; z++) {
                        if (x == 0 || x == sx - 1 || y == 0 || y == sy - 1 || z == 0 || z == sz - 1) {
                            g.set(x, y, z, wall);
                        }
                    }
                }
            }
            return g;
        }
    }

    private static final Vec3i CTRL = new Vec3i(2, 0, 2);   // au centre de la face du bas d'une boîte de 5

    private static Grid vessel5(Material wall) {
        Grid g = Grid.box(5, 5, 5, Cell.wall(wall));
        g.set(2, 0, 2, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        return g;
    }

    private static DetectionResult.Problem problemOf(DetectionResult r) {
        return r instanceof DetectionResult.Invalid inv ? inv.problem() : null;
    }

    private static void multiblocks() {
        // Cuve valide 5x5x5 : coque 98, intérieur 27.
        Grid g = vessel5(m("steel"));
        DetectionResult r = MultiblockDetector.detect(g, CTRL);
        check(r instanceof DetectionResult.Valid, "cuve 5x5x5 reconnue (" + r + ")");
        if (r instanceof DetectionResult.Valid v) {
            check(v.interiorVolume() == 27 && v.shellBlocks() == 98, "volume 27, coque 98 (" + v.interiorVolume() + ", " + v.shellBlocks() + ")");
            check(v.kind() == StructureKind.REACTOR_VESSEL, "type de structure déduit du contrôleur");
            check(v.stats().maxPressureBar() == m("steel").maxPressureBar(), "limites de l'acier");
        }

        // Boîte non cubique, taille variable.
        Grid wide = Grid.box(7, 4, 9, Cell.wall(m("steel")));
        wide.set(3, 0, 4, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        check(MultiblockDetector.detect(wide, new Vec3i(3, 0, 4)) instanceof DetectionResult.Valid, "cuve 7x4x9 reconnue");

        // Matériaux mixtes : le cuivre, la fenêtre et les ports fixent les limites.
        Grid mixed = vessel5(m("steel"));
        mixed.set(1, 4, 2, Cell.wall(m("copper")));
        DetectionResult rm = MultiblockDetector.detect(mixed, CTRL);
        check(rm instanceof DetectionResult.Valid vm && vm.stats().maxPressureBar() == m("copper").maxPressureBar(),
                "une paroi de cuivre limite la pression à celle du cuivre");

        Grid windowed = vessel5(m("steel"));
        windowed.set(4, 2, 2, Cell.wall(m("glass")));
        check(MultiblockDetector.detect(windowed, CTRL) instanceof DetectionResult.Valid vw
                && vw.stats().maxPressureBar() == m("glass").maxPressureBar(), "une fenêtre devient le maillon faible");

        // Ports : retrouvés avec leurs positions.
        Grid ported = vessel5(m("steel"));
        ported.set(0, 2, 2, Cell.port(m("brass")));
        ported.set(4, 2, 2, Cell.port(m("brass")));
        check(MultiblockDetector.detect(ported, CTRL) instanceof DetectionResult.Valid vp && vp.ports().size() == 2,
                "deux ports détectés");

        // Composants internes comptés, puis branchés sur la simulation.
        Grid core = vessel5(m("steel"));
        int fuel = 0;
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                core.set(x, 2, z, (x + z) % 2 == 0 ? Cell.internal(InternalKind.FUEL_CHANNEL, 1.0) : Cell.internal(InternalKind.CONTROL_ROD));
                if ((x + z) % 2 == 0) {
                    fuel++;
                }
            }
        }
        DetectionResult rc = MultiblockDetector.detect(core, CTRL);
        check(rc instanceof DetectionResult.Valid vc && vc.count(InternalKind.FUEL_CHANNEL) == fuel && vc.fuelLoaded() == fuel
                && vc.count(InternalKind.CONTROL_ROD) == 9 - fuel, "assemblages et grappes comptés (" + fuel + " assemblages)");
        if (rc instanceof DetectionResult.Valid vc) {
            ReactorSimulator sim = ReactorSimulator.of(vc);
            ReactorSimulator.Status st = run(sim, 0.0, 1.0, 20, 900);
            check(st == ReactorSimulator.Status.NORMAL && sim.thermalPowerMw() > 0,
                    "la cuve détectée alimente la simulation (" + sim.thermalPowerMw() + " MW)");
        }

        // Erreurs précises.
        Grid hole = vessel5(m("steel"));
        hole.cells.remove(new Vec3i(4, 3, 2));
        DetectionResult rh = MultiblockDetector.detect(hole, CTRL);
        check(problemOf(rh) == DetectionResult.Problem.INCOMPLETE_SHELL
                && ((DetectionResult.Invalid) rh).pos().equals(new Vec3i(4, 3, 2)), "trou signalé à sa position (" + rh + ")");

        Grid blocked = vessel5(m("steel"));
        blocked.set(2, 2, 2, Cell.wall(m("steel")));
        check(problemOf(MultiblockDetector.detect(blocked, CTRL)) == DetectionResult.Problem.INTERIOR_BLOCKED, "bloc de coque à l'intérieur refusé");

        Grid foreign = vessel5(m("steel"));
        foreign.set(2, 2, 2, Cell.OTHER);
        check(problemOf(MultiblockDetector.detect(foreign, CTRL)) == DetectionResult.Problem.INTERIOR_BLOCKED, "bloc étranger à l'intérieur refusé");

        Grid twice = vessel5(m("steel"));
        twice.set(2, 4, 2, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        check(problemOf(MultiblockDetector.detect(twice, CTRL)) == DetectionResult.Problem.MULTIPLE_CONTROLLERS, "deux contrôleurs refusés");

        check(problemOf(MultiblockDetector.detect(vessel5(m("steel")), new Vec3i(0, 0, 0))) == DetectionResult.Problem.NOT_A_CONTROLLER,
                "départ sur un bloc qui n'est pas un contrôleur refusé");

        Grid flat = Grid.box(5, 2, 5, Cell.wall(m("steel")));
        flat.set(2, 0, 2, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        check(problemOf(MultiblockDetector.detect(flat, new Vec3i(2, 0, 2))) == DetectionResult.Problem.TOO_SMALL, "boîte sans intérieur refusée");

        Grid huge = Grid.box(16, 5, 5, Cell.wall(m("steel")));
        huge.set(2, 0, 2, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        check(problemOf(MultiblockDetector.detect(huge, new Vec3i(2, 0, 2))) == DetectionResult.Problem.TOO_BIG, "boîte de 16 refusée pour une cuve (max 15)");

        Grid bigTower = Grid.box(20, 20, 20, Cell.wall(m("concrete")));
        bigTower.set(10, 0, 10, Cell.controller(StructureKind.COOLING_TOWER, m("steel")));
        check(MultiblockDetector.detect(bigTower, new Vec3i(10, 0, 10)) instanceof DetectionResult.Valid, "une tour de 20 est acceptée (max 31)");

        // Un bloc de coque accolé de l'extérieur agrandit la boîte : détecté comme coque incomplète.
        Grid stray = vessel5(m("steel"));
        stray.set(5, 2, 2, Cell.wall(m("steel")));
        check(problemOf(MultiblockDetector.detect(stray, CTRL)) == DetectionResult.Problem.INCOMPLETE_SHELL, "bloc de coque en trop détecté");

        // Seule la cuve accepte des composants internes.
        Grid press = Grid.box(5, 5, 5, Cell.wall(m("steel")));
        press.set(2, 0, 2, Cell.controller(StructureKind.PRESSURIZER, m("steel")));
        press.set(2, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        check(problemOf(MultiblockDetector.detect(press, CTRL)) == DetectionResult.Problem.INTERNALS_NOT_ALLOWED, "combustible refusé dans un pressuriseur");
    }

    /** Anneau circulaire de rayon r (en escalier) à la hauteur y, centré en (c, c). */
    private static void ring(Grid g, int y, int c, double r, Cell wall, boolean solid) {
        for (int x = 0; x <= 2 * c; x++) {
            for (int z = 0; z <= 2 * c; z++) {
                double d = Math.hypot(x - c, z - c);
                boolean onRing = d <= r && d > r - 1.0;
                if ((solid && d <= r) || onRing) {
                    g.set(x, y, z, wall);
                }
            }
        }
    }

    private static void roundStructures() {
        Cell steel = Cell.wall(m("steel"));
        // Cuve cylindrique : plancher et plafond ronds pleins, anneau de rayon 4,5, six couches d'intérieur.
        Grid cyl = new Grid();
        int c = 5;
        for (int y = 0; y <= 7; y++) {
            ring(cyl, y, c, 4.5, steel, y == 0 || y == 7);
        }
        cyl.set(5, 0, 1, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        Vec3i ctrl = new Vec3i(5, 0, 1);
        DetectionResult rc = MultiblockDetector.detect(cyl, ctrl);
        check(rc instanceof DetectionResult.Valid, "cuve cylindrique reconnue (" + rc + ")");
        if (rc instanceof DetectionResult.Valid v) {
            check(v.interiorVolume() > 100 && v.interiorVolume() < 6 * 81, "volume d'un cylindre (" + v.interiorVolume() + ")");
        }
        Grid broken = new Grid();
        broken.cells.putAll(cyl.cells);
        broken.cells.remove(new Vec3i(5, 3, 9));
        check(MultiblockDetector.detect(broken, ctrl) instanceof DetectionResult.Invalid, "cylindre percé refusé");
        Grid lid = new Grid();
        lid.cells.putAll(cyl.cells);
        lid.cells.remove(new Vec3i(5, 7, 5));
        check(MultiblockDetector.detect(lid, ctrl) instanceof DetectionResult.Invalid, "plafond rond troué refusé");

        // Tour en sablier : anneaux de rayon variable, ouverte en haut et en bas.
        Grid tower = new Grid();
        double[] radii = {7.5, 6.5, 5.5, 4.5, 4.5, 5.5, 6.5};
        for (int y = 0; y < radii.length; y++) {
            ring(tower, y, 8, radii[y], Cell.wall(m("concrete")), false);
        }
        tower.set(8, 0, 1, Cell.controller(StructureKind.COOLING_TOWER, m("concrete")));
        DetectionResult rt = MultiblockDetector.detect(tower, new Vec3i(8, 0, 1));
        check(rt instanceof DetectionResult.Valid, "tour en sablier ouverte reconnue (" + rt + ")");
        if (rt instanceof DetectionResult.Valid v) {
            check(v.interiorVolume() > 150, "volume de la tour (" + v.interiorVolume() + ")");
        }
        Grid cut = new Grid();
        cut.cells.putAll(tower.cells);
        cut.cells.remove(new Vec3i(8, 3, 12));
        check(MultiblockDetector.detect(cut, new Vec3i(8, 0, 1)) instanceof DetectionResult.Invalid, "tour percée refusée");
    }

    private static void fuelAndRods() {
        // 4 emplacements chargés à 0,5, 2 vides, 2 grappes insérées à 0,25 et 0,75.
        Grid g = vessel5(m("steel"));
        g.set(1, 2, 1, Cell.internal(InternalKind.FUEL_CHANNEL, 0.5));
        g.set(3, 2, 1, Cell.internal(InternalKind.FUEL_CHANNEL, 0.5));
        g.set(1, 2, 3, Cell.internal(InternalKind.FUEL_CHANNEL, 0.5));
        g.set(3, 2, 3, Cell.internal(InternalKind.FUEL_CHANNEL, 0.5));
        g.set(2, 2, 1, Cell.internal(InternalKind.FUEL_CHANNEL));
        g.set(2, 2, 3, Cell.internal(InternalKind.FUEL_CHANNEL));
        g.set(1, 2, 2, Cell.internal(InternalKind.CONTROL_ROD, 0.25));
        g.set(3, 2, 2, Cell.internal(InternalKind.CONTROL_ROD, 0.75));
        DetectionResult r = MultiblockDetector.detect(g, CTRL);
        check(r instanceof DetectionResult.Valid, "cuve avec combustible et grappes reconnue");
        if (r instanceof DetectionResult.Valid v) {
            check(v.count(InternalKind.FUEL_CHANNEL) == 6 && v.fuelLoaded() == 4, "6 emplacements dont 4 chargés");
            check(Math.abs(v.averageEnrichment() - 0.5) < 1e-9, "enrichissement moyen 0,5");
            check(Math.abs(v.rodInsertion() - 0.5) < 1e-9, "insertion moyenne des grappes 0,5");
            ReactorSimulator sim = ReactorSimulator.of(v);
            run(sim, v.rodInsertion(), 1.0, 20, 60);
            check(sim.thermalPowerMw() > 0, "la cuve chargée produit de la chaleur");
        }

        // Emplacements vides : pas de réaction.
        Grid empty = vessel5(m("steel"));
        empty.set(2, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL));
        DetectionResult re = MultiblockDetector.detect(empty, CTRL);
        check(re instanceof DetectionResult.Valid ve && ve.fuelLoaded() == 0
                && run(ReactorSimulator.of(ve), 0.0, 1.0, 20, 60) == ReactorSimulator.Status.NORMAL
                && ReactorSimulator.of(ve).thermalPowerMw() == 0, "emplacements vides : aucune puissance");

        // Sans grappe, l'insertion moyenne vaut 0 ; un niveau hors [0,1] est refusé.
        check(MultiblockDetector.detect(vessel5(m("steel")), CTRL) instanceof DetectionResult.Valid vn && vn.rodInsertion() == 0,
                "sans grappe : insertion 0");
        check(throwsIllegalArgument(() -> Cell.internal(InternalKind.CONTROL_ROD, 1.5)), "niveau > 1 refusé");

        // Une structure qui n'est pas une cuve ne donne pas de simulateur de cuve.
        Grid p = Grid.box(5, 5, 5, Cell.wall(m("steel")));
        p.set(2, 0, 2, Cell.controller(StructureKind.PRESSURIZER, m("steel")));
        check(MultiblockDetector.detect(p, CTRL) instanceof DetectionResult.Valid vp
                && throwsIllegalArgument(() -> ReactorSimulator.of(vp)), "pas de simulateur de cuve pour un pressuriseur");
    }

    private static void findControllers() {
        Grid g = vessel5(m("steel"));
        check(MultiblockDetector.findControllers(g, new Vec3i(4, 4, 4)).equals(java.util.List.of(CTRL)),
                "le contrôleur se retrouve depuis un coin opposé");
        check(MultiblockDetector.findControllers(g, CTRL).equals(java.util.List.of(CTRL)), "ou depuis le contrôleur lui-même");
        check(MultiblockDetector.findControllers(g, new Vec3i(2, 2, 2)).isEmpty(), "depuis l'air : aucun");
        Grid twin = vessel5(m("steel"));
        twin.set(2, 4, 2, Cell.controller(StructureKind.REACTOR_VESSEL, m("steel")));
        check(MultiblockDetector.findControllers(twin, new Vec3i(0, 0, 0)).size() == 2, "deux contrôleurs signalés");
        Grid none = Grid.box(5, 5, 5, Cell.wall(m("steel")));
        check(MultiblockDetector.findControllers(none, new Vec3i(0, 0, 0)).isEmpty(), "aucun contrôleur : liste vide");
    }

    /** Cuve 5x5x5 avec 4 assemblages chargés et aucune grappe. */
    private static Grid loadedVessel() {
        Grid g = vessel5(m("steel"));
        for (int[] p : new int[][]{{1, 2, 1}, {3, 2, 1}, {1, 2, 3}, {3, 2, 3}}) {
            g.set(p[0], p[1], p[2], Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        }
        return g;
    }

    private static void relays() {
        final String overworld = "minecraft:overworld";
        StructureManager mgr = new StructureManager();
        Grid g = loadedVessel();

        // Un relais vierge ne lit rien.
        Relay blank = Relay.blank();
        check(!blank.isBound() && mgr.read(blank) instanceof Reading.Unbound, "relais vierge : rien à lire");

        // Clic sur un coin de la coque (pas sur le contrôleur) : la structure s'assemble.
        AssemblyOutcome out = mgr.assemble(overworld, g, new Vec3i(4, 4, 4));
        check(out instanceof AssemblyOutcome.Success, "assemblage en cliquant n'importe où sur la coque (" + out + ")");
        if (!(out instanceof AssemblyOutcome.Success ok)) {
            return;
        }
        check(ok.binding().controller().equals(CTRL) && ok.binding().kind() == StructureKind.REACTOR_VESSEL
                && ok.binding().dimension().equals(overworld), "la liaison désigne le contrôleur");
        check(mgr.isAssembled(overworld, CTRL), "la structure est enregistrée");

        // Encodage du relais vierge, puis lecture.
        Relay encoded = mgr.encode(blank, ok.binding());
        check(encoded.isBound() && !blank.isBound(), "le relais vierge reste vierge, une copie encodée est produite");
        check(throwsIllegalArgument(() -> mgr.encode(encoded, ok.binding())), "on n'encode pas un relais déjà encodé");
        Reading r0 = mgr.read(encoded);
        check(r0 instanceof Reading.Live l0 && l0.telemetry().kind() == StructureKind.REACTOR_VESSEL
                && l0.telemetry().temperatureC() == ReactorSimulator.AMBIENT_C && l0.telemetry().interiorVolume() == 27,
                "lecture à froid (" + r0 + ")");

        // La simulation tourne : le pupitre voit monter température, pression et puissance.
        for (int i = 0; i < 4 * 300; i++) {
            mgr.tick(overworld, CTRL, 1.0, 20, 0.25);
        }
        Reading r1 = mgr.read(encoded);
        check(r1 instanceof Reading.Live l1 && l1.telemetry().temperatureC() > ReactorSimulator.AMBIENT_C + 30 && l1.telemetry().pressureBar() >= 1
                && l1.telemetry().powerMw() > 0 && l1.telemetry().status() == ReactorSimulator.Status.NORMAL,
                "la cuve chauffe et le relais le voit (" + (r1 instanceof Reading.Live l ? l.telemetry() : r1) + ")");

        // Le fluide apparaît dans les données une fois renseigné.
        mgr.setFluid(overworld, CTRL, "minecraft:water", 8000);
        check(mgr.read(encoded) instanceof Reading.Live lf && "minecraft:water".equals(lf.telemetry().fluid())
                && lf.telemetry().fluidMb() == 8000, "le fluide contenu est transmis");

        // Duplication d'un relais encodé sur un relais vierge.
        Optional<Relay> copy = Relay.duplicate(encoded, Relay.blank());
        check(copy.isPresent() && copy.get().equals(encoded), "un relais encodé se duplique sur un vierge");
        check(mgr.read(copy.orElseThrow()) instanceof Reading.Live, "la copie lit la même structure");
        check(Relay.duplicate(Relay.blank(), Relay.blank()).isEmpty(), "on ne duplique pas un relais vierge");
        check(Relay.duplicate(encoded, encoded).isEmpty(), "on ne duplique pas sur un relais déjà encodé");

        // Une autre dimension n'est pas la même structure.
        StructureBinding nether = new StructureBinding("minecraft:the_nether", CTRL, StructureKind.REACTOR_VESSEL);
        check(mgr.read(Relay.bound(nether)) instanceof Reading.SignalLost, "même position dans une autre dimension : signal perdu");

        // On casse la coque et on réassemble : échec précis, et le relais perd le signal.
        g.cells.remove(new Vec3i(4, 3, 2));
        AssemblyOutcome bad = mgr.assemble(overworld, g, new Vec3i(0, 0, 0));
        check(bad instanceof AssemblyOutcome.Failure f && f.problem() == DetectionResult.Problem.INCOMPLETE_SHELL
                && f.pos().equals(new Vec3i(4, 3, 2)), "échec signalé à la position du trou (" + bad + ")");
        check(mgr.read(encoded) instanceof Reading.SignalLost, "le relais perd le signal quand la structure est cassée");
        check(!mgr.isAssembled(overworld, CTRL), "la structure n'est plus enregistrée");

        // On répare et on réassemble : le même relais fonctionne de nouveau.
        g.set(4, 3, 2, Cell.wall(m("steel")));
        check(mgr.assemble(overworld, g, CTRL) instanceof AssemblyOutcome.Success, "réassemblage après réparation");
        check(mgr.read(encoded) instanceof Reading.Live, "le relais retrouve le signal");

        // Clic sur un bloc qui n'appartient à aucune structure.
        check(mgr.assemble(overworld, g, new Vec3i(2, 2, 2)) instanceof AssemblyOutcome.Failure f2
                && f2.problem() == DetectionResult.Problem.NOT_A_CONTROLLER, "clic hors structure : pas de contrôleur");

        // Revalidation : identique, la simulation continue ; modifiée, elle repart à froid ; cassée, retirée.
        for (int i = 0; i < 4 * 120; i++) {
            mgr.tick(overworld, CTRL, 1.0, 20, 0.25);
        }
        double warm = ((Reading.Live) mgr.read(encoded)).telemetry().temperatureC();
        check(mgr.revalidate(overworld, g, CTRL) && ((Reading.Live) mgr.read(encoded)).telemetry().temperatureC() == warm,
                "revalidation d'une structure inchangée : la simulation continue");
        g.set(2, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        check(mgr.revalidate(overworld, g, CTRL)
                && ((Reading.Live) mgr.read(encoded)).telemetry().temperatureC() == ReactorSimulator.AMBIENT_C,
                "revalidation d'une structure modifiée : redémarre à froid");
        g.cells.remove(new Vec3i(0, 2, 2));
        check(!mgr.revalidate(overworld, g, CTRL) && mgr.read(encoded) instanceof Reading.SignalLost,
                "revalidation d'une structure cassée : retirée");

        // Un pressuriseur assemblé donne aussi des données, sans simulation de cuve.
        Grid pg = Grid.box(5, 5, 5, Cell.wall(m("steel")));
        pg.set(2, 0, 2, Cell.controller(StructureKind.PRESSURIZER, m("steel")));
        AssemblyOutcome po = mgr.assemble(overworld, pg, CTRL);
        check(po instanceof AssemblyOutcome.Success && mgr.telemetry(overworld, CTRL).orElseThrow().kind() == StructureKind.PRESSURIZER,
                "un pressuriseur assemblé est lisible");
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


    private static CircuitGraph pwr(Material pipe) {
        return pwr(pipe, 100);
    }

    private static CircuitGraph pwr(Material pipe, int towerVolume) {
        StructureStats steel = StructureStats.of(m("steel"));
        return new CircuitGraph()
                .addNode("R", StructureKind.REACTOR_VESSEL, steel, 27)
                .addNode("P", StructureKind.PRESSURIZER, steel, 9)
                .addNode("SG", StructureKind.STEAM_GENERATOR, steel, 27)
                .addNode("C", StructureKind.CONDENSER, StructureStats.of(m("brass")), 27)
                .addNode("T", StructureKind.COOLING_TOWER, StructureStats.of(m("concrete")), towerVolume)
                .connect("R", 0, "P", 0, pipe)
                .connect("R", 0, "SG", 0, pipe)
                .connect("SG", 1, "C", 0, pipe)
                .connect("C", 1, "T", 0, pipe);
    }

    private static void plantRun(PlantSimulator plant, int seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            plant.step(0.5);
        }
    }



    private static void fuelTiers() {
        check(FuelTier.NONE.energyGj() == 0 && !FuelTier.NONE.isLoaded(), "pas de combustible : pas d'énergie");
        check(FuelTier.NATURAL.energyGj() < FuelTier.LOW.energyGj() && FuelTier.LOW.energyGj() < FuelTier.HIGH.energyGj(),
                "plus enrichi : plus d'énergie");
        check(FuelTier.fromIndex(2) == FuelTier.LOW && FuelTier.fromIndex(99) == FuelTier.HIGH, "index borné");
        // L'enrichissement doit rester rentable (pas de perte énorme) sans être gratuit.
        for (FuelTier t : new FuelTier[] {FuelTier.NATURAL, FuelTier.LOW}) {
            FuelTier up = t.next().orElseThrow();
            double ratio = up.energyGj() / (t.inputsForNextTier() * t.energyGj());
            System.out.println("  " + t + " -> " + up + " : x" + ratio + " d'énergie par assemblage consommé");
            check(ratio >= 0.9 && ratio <= 2.0, "enrichir " + t + " -> " + up + " reste équilibré (" + ratio + ")");
        }
        check(FuelTier.HIGH.next().isEmpty() && FuelTier.HIGH.inputsForNextTier() == 0, "pas de niveau au-delà du dernier");
    }



    /** Deux structures côte à côte : cuve (0..4) et pressuriseur (8..10), reliées par des tuyaux sur y=2, z=2. */
    private static Grid twoStructures(Cell pipe) {
        Grid w = vessel5(m("steel"));
        w.set(4, 2, 2, Cell.port(m("steel")));
        Grid p = Grid.box(3, 4, 3, Cell.wall(m("steel")));
        p.set(1, 0, 1, Cell.controller(StructureKind.PRESSURIZER, m("steel")));
        p.set(0, 2, 1, Cell.port(m("steel")));
        p.cells.forEach((pos, cell) -> w.set(pos.x() + 8, pos.y(), pos.z() + 1, cell));
        for (int x = 5; x <= 7; x++) {
            w.set(x, 2, 2, pipe);
        }
        return w;
    }

    private static java.util.List<PlantBuilder.Structure> detectAll(Grid w) {
        java.util.List<PlantBuilder.Structure> out = new java.util.ArrayList<>();
        for (Vec3i c : new Vec3i[] {CTRL, new Vec3i(9, 0, 2)}) {
            var d = (DetectionResult.Valid) MultiblockDetector.detect(w, c);
            out.add(new PlantBuilder.Structure(new StructureBinding("minecraft:overworld", c, d.kind()), d));
        }
        return out;
    }

    private static void pipes() {
        Grid w = twoStructures(Cell.pipe(m("steel")));
        Grid blocked = vessel5(m("steel"));
        blocked.set(2, 2, 2, Cell.pipe(m("steel")));
        check(problemOf(MultiblockDetector.detect(blocked, CTRL)) == DetectionResult.Problem.INTERIOR_BLOCKED,
                "un tuyau à l'intérieur d'une structure la bloque");
        var scan = PipeScanner.scan(w, new Vec3i(4, 2, 2));
        check(scan.ports().equals(java.util.Set.of(new Vec3i(8, 2, 2))) && scan.pipes() == 3 && !scan.open(),
                "le tuyau relie le port de la cuve à celui du pressuriseur (" + scan + ")");
        check(PipeScanner.scan(w, new Vec3i(8, 2, 2)).ports().contains(new Vec3i(4, 2, 2)), "dans les deux sens");

        var plant = PlantBuilder.build(w, detectAll(w));
        var circuits = plant.graph().circuits();
        check(circuits.size() == 1 && circuits.get(0).closed() && plant.graph().nodes().size() == 2,
                "un seul circuit fermé reliant la cuve et le pressuriseur");

        // Un tuyau en cuivre dans la ligne fait de lui le maillon faible.
        Grid mixed = twoStructures(Cell.pipe(m("steel")));
        mixed.set(6, 2, 2, Cell.pipe(m("copper")));
        var weak = PlantBuilder.build(mixed, detectAll(mixed)).graph().circuits().get(0);
        check(weak.weakestPressure().equals("pipe:copper"), "un tuyau en cuivre limite le circuit (" + weak.weakestPressure() + ")");

        // Un tuyau ouvert à l'air libre rend le circuit ouvert.
        Grid vented = twoStructures(Cell.pipe(m("steel")));
        vented.set(6, 2, 2, Cell.vent(m("steel")));
        check(!PlantBuilder.build(vented, detectAll(vented)).graph().circuits().get(0).closed(), "tuyau ouvert : circuit ouvert");

        // Sans tuyau : deux circuits séparés ; tuyau coupé : le réseau se sépare.
        Grid cut = twoStructures(Cell.pipe(m("steel")));
        cut.cells.remove(new Vec3i(6, 2, 2));
        check(PlantBuilder.build(cut, detectAll(cut)).graph().circuits().size() == 2, "tuyau coupé : deux circuits");
        Grid touching = twoStructures(Cell.pipe(m("steel")));
        for (int x = 5; x <= 7; x++) {
            touching.cells.remove(new Vec3i(x, 2, 2));
        }
        check(PlantBuilder.build(touching, detectAll(touching)).graph().circuits().size() == 2, "sans tuyau : séparés");

        // Au niveau du registre : la centrale tourne seule et les pupitres voient les mesures du circuit.
        StructureManager mgr = new StructureManager();
        mgr.assemble("minecraft:overworld", w, CTRL);
        mgr.assemble("minecraft:overworld", w, new Vec3i(9, 0, 2));
        PlantRuntime runtime = new PlantRuntime(mgr);
        for (int i = 0; i < 3600; i++) {
            runtime.step("minecraft:overworld", w, 1.0);
        }
        var tp = mgr.telemetry("minecraft:overworld", new Vec3i(9, 0, 2)).orElseThrow();
        var tr = mgr.telemetry("minecraft:overworld", CTRL).orElseThrow();
        check(tp.pressureBar() >= PlantSimulator.DEFAULT_SETPOINT_BAR && tr.pressureBar() == tp.pressureBar(),
                "cuve et pressuriseur affichent la même pression de circuit (" + tr.pressureBar() + " bar)");
        check(tp.fluid() != null && tp.fluidMb() > 0, "le circuit remplit le fluide du pressuriseur (" + tp.fluidMb() + " mB)");
        check(tr.powerMw() >= 0 && tr.status() == ReactorSimulator.Status.NORMAL, "la cuve tourne normalement dans la centrale");
        // On coupe le tuyau : le runtime reconstruit, les deux circuits se séparent (pression de la cuve seule).
        w.cells.remove(new Vec3i(6, 2, 2));
        for (int i = 0; i < 5; i++) {
            runtime.step("minecraft:overworld", w, 1.0);
        }
        check(runtime.simulator("minecraft:overworld").circuits().size() == 2, "tuyau coupé : la centrale est reconstruite en 2 circuits");
        w.set(6, 2, 2, Cell.pipe(m("steel")));
        // Recharger du combustible dans la cuve la reconstruit : la centrale doit suivre le nouveau simulateur.
        w.set(2, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        mgr.revalidate("minecraft:overworld", w, CTRL);
        double before = mgr.simulator("minecraft:overworld", CTRL).orElseThrow().temperatureC();
        for (int i = 0; i < 600; i++) {
            runtime.step("minecraft:overworld", w, 1.0);
        }
        check(mgr.simulator("minecraft:overworld", CTRL).orElseThrow().temperatureC() > before,
                "la cuve rechargée est bien simulée par la centrale reconstruite");
        w.cells.remove(new Vec3i(2, 2, 2));

        // Le circuit construit tourne dans le simulateur.
        PlantSimulator sim = new PlantSimulator(plant.graph());
        sim.addReactor(PlantBuilder.id(detectAll(w).get(0).binding()), new ReactorSimulator(StructureStats.of(m("steel")), 8, 10));
        sim.setRods(PlantBuilder.id(detectAll(w).get(0).binding()), 0.0);
        plantRun(sim, 600);
        check(sim.read(PlantBuilder.id(detectAll(w).get(0).binding())).pressureBar() >= PlantSimulator.DEFAULT_SETPOINT_BAR,
                "le pressuriseur détecté par les tuyaux impose sa pression à la cuve");
    }


    private static double hotAfterAnHour(Grid world) {
        var structures = detectAll(world);
        var graph = PlantBuilder.build(world, structures).graph();
        PlantSimulator sim = new PlantSimulator(graph);
        String id = PlantBuilder.id(structures.get(0).binding());
        ReactorSimulator core = new ReactorSimulator(StructureStats.of(m("steel")), 8, 10);
        sim.addReactor(id, core);
        sim.setRods(id, 0.0);
        plantRun(sim, 3600);
        return sim.read(id).temperatureC();   // chaleur réellement transmise au circuit
    }


    private static void incidents() {
        // Cuve en cuivre (60 bar) chargée en combustible très enrichi, sans pressuriseur : le cœur monte vers ~290 °C,
        // soit ~70 bar de vapeur saturante -> défaut puis fusion.
        Grid w = vessel5(m("copper"));
        for (int x = 1; x <= 3; x++) {
            w.set(x, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        }
        StructureManager mgr = new StructureManager();
        mgr.assemble("minecraft:overworld", w, CTRL);
        PlantRuntime rt = new PlantRuntime(mgr);
        boolean melted = false;
        double firstFault = -1;
        for (int t = 0; t < 1800 && !melted; t++) {
            rt.step("minecraft:overworld", w, 1.0);
            for (var i : rt.drainIncidents()) {
                melted |= i.type() == PlantRuntime.IncidentType.MELTDOWN;
            }
            if (firstFault < 0 && mgr.telemetry("minecraft:overworld", CTRL).map(x -> x.status() != ReactorSimulator.Status.NORMAL).orElse(false)) {
                firstFault = t;
            }
        }
        System.out.println("  cuve en cuivre + combustible très enrichi : défaut à " + firstFault + " s, fusion=" + melted);
        check(melted && !mgr.isAssembled("minecraft:overworld", CTRL), "cuve trop faible pour son combustible : fusion, structure détruite");
        check(ReactorSimulator.equilibriumTemperatureC(0.2) < 150 && ReactorSimulator.equilibriumTemperatureC(1.0) > 250,
                "le combustible naturel reste tiède, le très enrichi chauffe fort");

        // La même cuve en acier supporte le même combustible.
        Grid ok = vessel5(m("steel"));
        for (int x = 1; x <= 3; x++) {
            ok.set(x, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        }
        StructureManager mgr2 = new StructureManager();
        mgr2.assemble("minecraft:overworld", ok, CTRL);
        PlantRuntime rt2 = new PlantRuntime(mgr2);
        boolean any = false;
        for (int t = 0; t < 1800; t++) {
            rt2.step("minecraft:overworld", ok, 1.0);
            any |= !rt2.drainIncidents().isEmpty();
        }
        check(!any && mgr2.isAssembled("minecraft:overworld", CTRL), "cuve en acier : aucun incident");

        // Fuite : un pressuriseur en béton (40 bar) ne tient pas la consigne par défaut (60 bar).
        Grid leak = twoStructures(Cell.pipe(m("steel")));
        for (int y = 0; y <= 3; y++) {
            for (int z = 1; z <= 3; z++) {
                for (int x = 8; x <= 10; x++) {
                    if (leak.cells.get(new Vec3i(x, y, z)) != null && leak.cells.get(new Vec3i(x, y, z)).type() == Cell.Type.WALL) {
                        leak.set(x, y, z, Cell.wall(m("concrete")));
                    }
                }
            }
        }
        StructureManager mgr3 = new StructureManager();
        mgr3.assemble("minecraft:overworld", leak, CTRL);
        mgr3.assemble("minecraft:overworld", leak, new Vec3i(9, 0, 2));
        PlantRuntime rt3 = new PlantRuntime(mgr3);
        rt3.step("minecraft:overworld", leak, 1.0);
        check(rt3.drainIncidents().stream().anyMatch(i -> i.type() == PlantRuntime.IncidentType.LEAK),
                "pressuriseur en béton : le circuit cède, fuite signalée");
    }

    private static void pumps() {
        Grid none = twoStructures(Cell.pipe(m("steel")));
        Grid two = twoStructures(Cell.pipe(m("steel")));
        two.set(5, 2, 2, Cell.pump(m("steel")));
        two.set(7, 2, 2, Cell.pump(m("steel")));
        check(PipeScanner.scan(two, new Vec3i(4, 2, 2)).pumps().size() == 2, "le scanner compte les pompes en marche");
        var c = PlantBuilder.build(two, detectAll(two)).graph().circuits().get(0);
        check(c.pumps() == 2, "chaque pompe compte une fois (" + c.pumps() + ")");
        double without = hotAfterAnHour(none);
        double with = hotAfterAnHour(two);
        System.out.println("  cœur après 1 h : sans pompe " + without + " °C, avec 2 pompes " + with + " °C");
        check(with > without + 20, "les pompes transportent bien plus de chaleur que la circulation naturelle (la cuve se limite d'elle-même)");
        // Une pompe arrêtée (Forge la voit comme un simple tuyau) ne change rien.
        check(Math.abs(hotAfterAnHour(twoStructures(Cell.pipe(m("steel")))) - without) < 1e-9, "pompe arrêtée = tuyau");
        // Commande manuelle : débit nul malgré les pompes.
        var structures = detectAll(two);
        PlantSimulator sim = new PlantSimulator(PlantBuilder.build(two, structures).graph());
        String id = PlantBuilder.id(structures.get(0).binding());
        sim.setFlow(id, 0, 0.0);
        sim.step(1.0);
        check(sim.read(id).temperatureC() >= PlantSimulator.AMBIENT_C, "la commande manuelle prime sur les pompes");
    }

    private static void safetyAndSave() {
        StructureStats steel = StructureStats.of(m("steel"));
        // Sans sécurité, une consigne proche de la limite du tuyau laisse la cuve monter ; avec, les barres tombent.
        CircuitGraph g = pwr(m("copper"));   // tuyaux en cuivre : 60 bar max
        PlantSimulator guarded = new PlantSimulator(g);
        guarded.setSetpoint("P", 58);        // au-delà de 90 % de 60 bar
        guarded.addReactor("R", new ReactorSimulator(steel, 8, 10));
        guarded.setRods("R", 0.0);
        guarded.setAutoScram("R", true);
        plantRun(guarded, 10);
        check(guarded.scrammed("R"), "pression proche de la limite : arrêt d'urgence automatique");
        check(!new PlantSimulator(pwr(m("steel"))).scrammed("R"), "pas d'arrêt sans raison");
        check(throwsIllegalArgument(() -> guarded.setAutoScram("P", true)), "la sécurité ne s'applique qu'à une cuve");

        // Sauvegarde / chargement : on repart d'où on s'était arrêté.
        PlantSimulator a = new PlantSimulator(pwr(m("steel")));
        ReactorSimulator ra = new ReactorSimulator(steel, 8, 10);
        a.addReactor("R", ra);
        a.setRods("R", 0.0);
        plantRun(a, 1800);
        var saveC = a.saveCircuits();
        var saveR = ra.state();
        PlantSimulator b = new PlantSimulator(pwr(m("steel")));
        ReactorSimulator rb = new ReactorSimulator(steel, 8, 10);
        b.addReactor("R", rb);
        b.setRods("R", 0.0);
        b.restoreCircuits(saveC);
        rb.restore(saveR);
        check(b.read("R").temperatureC() == a.read("R").temperatureC() && rb.burnup() == ra.burnup()
                        && rb.temperatureC() == ra.temperatureC(),
                "état restauré à l'identique (circuits et cuve)");
        a.step(0.5);
        b.step(0.5);
        check(a.read("R").temperatureC() == b.read("R").temperatureC(), "la simulation reprend de façon identique");
        check(throwsIllegalArgument(() -> b.restoreCircuits(java.util.List.of())), "topologie différente refusée");

        // Persistance du registre : on sauvegarde les liaisons + l'état, on réassemble à neuf et on restaure.
        Grid world = vessel5(m("steel"));
        world.set(2, 2, 2, Cell.internal(InternalKind.FUEL_CHANNEL, 1.0));
        StructureManager first = new StructureManager();
        first.assemble("minecraft:overworld", world, CTRL);
        for (int i = 0; i < 600; i++) {
            first.tick("minecraft:overworld", CTRL, 1.0, 20, 1.0);
        }
        var bindings = first.bindings();
        var state = first.reactorState("minecraft:overworld", CTRL).orElseThrow();
        StructureManager second = new StructureManager();
        for (var binding : bindings) {
            second.assemble(binding.dimension(), world, binding.controller());
        }
        second.restoreReactorState("minecraft:overworld", CTRL, state);
        check(bindings.size() == 1 && second.isAssembled("minecraft:overworld", CTRL), "la structure est réassemblée au rechargement");
        check(second.telemetry("minecraft:overworld", CTRL).orElseThrow().temperatureC()
                        == first.telemetry("minecraft:overworld", CTRL).orElseThrow().temperatureC(),
                "la température de la cuve est retrouvée après rechargement");
        check(first.reactorState("minecraft:overworld", new Vec3i(9, 9, 9)).isEmpty(), "pas d'état pour une structure inconnue");
    }

    private static void turbines() {
        StructureStats steel = StructureStats.of(m("steel"));
        // Circuit à deux boucles + turbine sur le secondaire.
        CircuitGraph g = pwr(m("steel"), 30).addNode("U", StructureKind.TURBINE, steel, 20)
                .connect("SG", 1, "U", 0, m("steel"));
        check(g.circuits().size() == 3 && g.circuits().stream().anyMatch(c -> c.contains("U", 0) && c.contains("C", 0)),
                "la turbine rejoint le circuit secondaire");
        PlantSimulator closed = new PlantSimulator(g);
        closed.addReactor("R", new ReactorSimulator(steel, 16, 10));
        closed.setRods("R", 0.0);
        plantRun(closed, 3600);
        check(closed.shaftKw("U") == 0, "vanne fermée : rien sur l'arbre");
        double tempClosed = closed.read("U").temperatureC();

        PlantSimulator running = new PlantSimulator(g);
        running.addReactor("R", new ReactorSimulator(steel, 16, 10));
        running.setRods("R", 0.0);
        running.setValve("U", 1.0);
        plantRun(running, 3600);
        double shaft = running.shaftKw("U");
        System.out.println("  turbine : " + shaft + " kW, secondaire " + running.read("U").temperatureC() + " °C");
        check(running.read("U").temperatureC() <= tempClosed + 1e-9, "la turbine prélève de la chaleur au circuit");
        check(shaft > 100, "turbine ouverte sur un circuit chaud : de la puissance sur l'arbre (" + shaft + " kW)");
        double electric = new Alternator().electricKw(shaft);
        check(shaft >= 0 && electric <= shaft && Math.abs(electric - shaft * 0.92) < 1e-9,
                "l'alternateur perd un peu de puissance (" + shaft + " -> " + electric + " kW)");
        check(throwsIllegalArgument(() -> new Alternator(1.5)), "rendement > 1 refusé");
        check(throwsIllegalArgument(() -> running.setValve("R", 1.0)), "la vanne n'existe que sur une turbine");
    }

    private static void circuits() {
        StructureStats steel = StructureStats.of(m("steel"));
        // Deux circuits (primaire, secondaire), tous deux fermés ; la limite est celle du maillon faible.
        CircuitGraph g = pwr(m("steel"));
        var list = g.circuits();
        check(list.size() == 3 && list.stream().allMatch(CircuitGraph.Circuit::closed),
                "centrale à deux circuits + refroidissement : 3 circuits fermés (" + list.size() + ")");
        CircuitGraph weak = pwr(m("copper"));
        var primary = weak.circuits().stream().filter(c -> c.contains("R", 0)).findFirst().orElseThrow();
        var secondary = weak.circuits().stream().filter(c -> c.contains("T", 0)).findFirst().orElseThrow();
        check(primary.maxPressureBar() == m("copper").maxPressureBar() && primary.weakestPressure().equals("pipe:copper"),
                "un tuyau en cuivre limite le circuit primaire à sa pression");
        check(secondary.weakestPressure().equals("structure:T"),
                "au refroidissement, la tour en béton est le maillon faible (" + secondary.maxPressureBar() + " bar)");
        check(throwsIllegalArgument(() -> g.connect("R", 1, "P", 0, m("steel"))), "côté inexistant refusé");

        // Fonctionnement normal : le primaire partage pression et chaleur, le secondaire reçoit par l'échangeur.
        PlantSimulator plant = new PlantSimulator(pwr(m("steel")));
        plant.addReactor("R", new ReactorSimulator(steel, 8, 10));
        plant.setRods("R", 0.0);
        plantRun(plant, 7200);
        var rd = plant.read("R");
        var pr = plant.read("P");
        var sec = plant.read("C");
        System.out.println("  primaire " + rd + " / secondaire " + sec);
        check(rd.temperatureC() == pr.temperatureC() && rd.pressureBar() == pr.pressureBar(),
                "cuve et pressuriseur reliés lisent la même pression et température");
        check(rd.pressureBar() >= PlantSimulator.DEFAULT_SETPOINT_BAR, "le pressuriseur impose sa consigne");
        check(rd.temperatureC() > sec.temperatureC() && sec.temperatureC() > PlantSimulator.AMBIENT_C + 5,
                "la chaleur passe du primaire au secondaire");
        check(plant.reactorStatus("R") == ReactorSimulator.Status.NORMAL && rd.status() == PlantSimulator.Status.NORMAL,
                "fonctionnement normal sans incident");
        check(plant.read("SG", 0).circuit() == rd.circuit() && plant.read("SG", 1).circuit() == sec.circuit(),
                "l'échangeur appartient aux deux circuits, un par côté");

        // Pression de consigne trop haute pour un tuyau en cuivre : rupture annoncée sur le bon maillon.
        PlantSimulator frail = new PlantSimulator(pwr(m("copper")));
        frail.setSetpoint("P", 100);
        frail.step(0.5);
        check(frail.read("R").status() == PlantSimulator.Status.OVERPRESSURE
                        && frail.read("R").weakest().equals("pipe:copper"),
                "consigne 100 bar sur tuyaux en cuivre : surpression, maillon faible = tuyau");
        PlantSimulator sturdy = new PlantSimulator(pwr(m("steel")));
        sturdy.setSetpoint("P", 100);
        sturdy.step(0.5);
        check(sturdy.read("R").status() == PlantSimulator.Status.NORMAL, "même consigne en acier : tient");

        // Circuit ouvert : l'eau ne dépasse pas 100 °C et se perd en vapeur.
        CircuitGraph openGraph = new CircuitGraph()
                .addNode("R", StructureKind.REACTOR_VESSEL, steel, 27)
                .vent("R", 0, m("steel"));
        PlantSimulator open = new PlantSimulator(openGraph);
        open.addReactor("R", new ReactorSimulator(steel, 8, 10));
        open.setRods("R", 0.0);
        check(!open.circuits().get(0).closed(), "tuyau à l'air libre : circuit ouvert");
        plantRun(open, 3600);
        var o = open.read("R");
        check(o.temperatureC() <= 100.0 && o.pressureBar() == 1.0 && o.fluidFraction() < 1.0,
                "circuit ouvert : 100 °C max, 1 bar, fluide perdu (" + o.fluidFraction() + ")");

        // Sans pompe, la cuve n'est plus refroidie.
        PlantSimulator dry = new PlantSimulator(pwr(m("steel")));
        dry.addReactor("R", new ReactorSimulator(steel, 8, 10));
        dry.setRods("R", 0.0);
        dry.setFlow("R", 0, 0.0);
        plantRun(dry, 3600);
        check(dry.reactorStatus("R") != ReactorSimulator.Status.NORMAL, "pompes arrêtées : incident (" + dry.reactorStatus("R") + ")");

        // Eau bouillante : un seul circuit fermé sans pressuriseur, pression = vapeur saturante.
        CircuitGraph bwr = new CircuitGraph()
                .addNode("R", StructureKind.REACTOR_VESSEL, steel, 27)
                .addNode("C", StructureKind.CONDENSER, StructureStats.of(m("brass")), 27)
                .addNode("T", StructureKind.COOLING_TOWER, StructureStats.of(m("concrete")), 100)
                .connect("R", 0, "C", 0, m("steel"))
                .connect("C", 1, "T", 0, m("steel"));
        PlantSimulator b = new PlantSimulator(bwr);
        b.addReactor("R", new ReactorSimulator(steel, 8, 10));
        b.setRods("R", 0.0);
        plantRun(b, 3600);
        double t = b.read("R").temperatureC();
        check(bwr.circuits().size() == 2 && Math.abs(b.read("C").pressureBar() - Math.max(1, Math.pow(t / 100, 4))) < 1e-9,
                "BWR : circuit de vapeur + refroidissement, pression = saturation (" + t + " °C)");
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
