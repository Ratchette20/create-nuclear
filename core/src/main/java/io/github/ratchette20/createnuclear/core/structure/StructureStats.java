package io.github.ratchette20.createnuclear.core.structure;

import java.util.Map;

/**
 * Caractéristiques d'une structure construite, déduites des matériaux de ses parois.
 *
 * <ul>
 *   <li>Pression et température maximales : celles du matériau le plus faible présent
 *       (une seule paroi en cuivre limite toute une cuve en acier).</li>
 *   <li>Inertie thermique, échange de chaleur et blindage : moyenne pondérée par le nombre de blocs.</li>
 * </ul>
 */
public record StructureStats(
        double maxPressureBar,
        double maxTemperatureC,
        double heatCapacityKjK,
        double heatTransfer,
        double shielding) {

    /** @param walls nombre de blocs de paroi par matériau, doit contenir au moins un bloc */
    public static StructureStats of(Map<Material, Integer> walls) {
        double pressure = Double.MAX_VALUE;
        double temperature = Double.MAX_VALUE;
        double capacity = 0;
        double transfer = 0;
        double shielding = 0;
        int total = 0;
        for (Map.Entry<Material, Integer> e : walls.entrySet()) {
            int n = e.getValue();
            if (n <= 0) {
                continue;
            }
            Material m = e.getKey();
            pressure = Math.min(pressure, m.maxPressureBar());
            temperature = Math.min(temperature, m.maxTemperatureC());
            capacity += m.heatCapacityKjK() * n;
            transfer += m.heatTransfer() * n;
            shielding += m.shielding() * n;
            total += n;
        }
        if (total == 0) {
            throw new IllegalArgumentException("aucune paroi");
        }
        return new StructureStats(pressure, temperature, capacity / total, transfer / total, shielding / total);
    }

    /** Structure faite d'un seul matériau. */
    public static StructureStats of(Material material) {
        return of(Map.of(material, 1));
    }
}
