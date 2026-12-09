package io.github.ratchette20.createnuclear.core.structure;

import java.util.Objects;

/**
 * Un matériau de carcasse. N'importe quelle structure peut être construite avec n'importe quel
 * matériau, et un même multibloc peut en mélanger plusieurs.
 *
 * @param id              identifiant, par exemple "steel"
 * @param maxPressureBar  pression maximale supportée (bar)
 * @param maxTemperatureC température maximale supportée (°C)
 * @param heatCapacityKjK inertie thermique par bloc (kJ/K)
 * @param heatTransfer    efficacité des échanges de chaleur, de 0 à 1
 * @param shielding       atténuation du rayonnement, de 0 (aucune) à 1 (totale)
 */
public record Material(
        String id,
        double maxPressureBar,
        double maxTemperatureC,
        double heatCapacityKjK,
        double heatTransfer,
        double shielding) {

    public Material {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id vide");
        }
        if (maxPressureBar <= 0 || maxTemperatureC <= 0 || heatCapacityKjK <= 0) {
            throw new IllegalArgumentException("limites physiques invalides pour " + id);
        }
        if (heatTransfer < 0 || heatTransfer > 1) {
            throw new IllegalArgumentException("heatTransfer hors [0,1] pour " + id);
        }
        if (shielding < 0 || shielding > 1) {
            throw new IllegalArgumentException("shielding hors [0,1] pour " + id);
        }
    }
}
