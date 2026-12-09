package io.github.ratchette20.createnuclear.core.structure;

import java.util.Objects;

/**
 * Une variante d'une structure : mêmes règles de construction, limites et
 * performances différentes.
 *
 * @param kind             la structure concernée
 * @param id               identifiant unique de la variante, par exemple "steel"
 * @param maxPressureBar   pression maximale supportée avant rupture (bar)
 * @param maxTemperatureC  température maximale supportée (°C)
 * @param heatCapacityKjK  inertie thermique par bloc de volume (kJ/K)
 * @param heatTransfer     efficacité des échanges de chaleur, de 0 à 1
 * @param maxVolume        volume maximal (en blocs) que la variante accepte de former
 * @param shielding        atténuation du rayonnement, de 0 (aucune) à 1 (totale)
 */
public record StructureVariant(
        StructureKind kind,
        String id,
        double maxPressureBar,
        double maxTemperatureC,
        double heatCapacityKjK,
        double heatTransfer,
        int maxVolume,
        double shielding) {

    public StructureVariant {
        Objects.requireNonNull(kind, "kind");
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
        if (maxVolume <= 0) {
            throw new IllegalArgumentException("maxVolume invalide pour " + id);
        }
    }

    /** Identifiant complet, utilisé pour les noms de blocs : "reactor_vessel/steel". */
    public String fullId() {
        return kind.id() + "/" + id;
    }
}
