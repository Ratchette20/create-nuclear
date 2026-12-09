# Create Nuclear

Addon pour [Create](https://github.com/Creators-of-Create/Create) (Forge 1.20.1) : construisez votre centrale nucléaire
avec des structures indépendantes reliées par des tuyaux, chacune disponible en plusieurs variantes.

## Structure du projet

| Module | Contenu | Dépend de Minecraft |
| --- | --- | --- |
| `core` | Simulation (réactivité, chaleur, pression) et registre des variantes de structures | Non |
| `forge` | Le mod : enregistrement des blocs, ressources, intégration Create | Oui |

## Variantes

Chaque structure (cuve, pressuriseur, générateur de vapeur, condenseur, tour) existe en plusieurs variantes aux limites
et performances différentes (pression, température, inertie thermique, échange de chaleur, volume, blindage).
Voir `core/.../structure/StructureVariants.java`.

## Blocs et textures

21 blocs de construction : 11 carcasses (une par variante), 5 contrôleurs, un port de fluide et 4 internes de cuve
(assemblage de combustible, grappe de contrôle, modérateur en graphite, réflecteur de neutrons). Ils n'ont pas encore de
comportement.

Les textures (16x16) et tous les JSON (modèles, blockstates, loot, tags, traductions) ainsi que
`BlockCatalog.java` sont **générés** par `tools/generate_assets.py` (nécessite Pillow) :

```
python3 tools/generate_assets.py
```

Ajouter une variante dans `core` fait échouer le script tant qu'elle n'a pas sa texture dans le script. Direction
artistique : tôles rivetées et métaux patinés dans l'esprit de Create, avec des accents nucléaires (bandes de danger,
vert uranium, plomb, béton). Toutes les textures sont originales.

## Vérifier le cœur de simulation

```
gradle :core:selfTest
```

Ne nécessite que Java 17 ou plus, aucun téléchargement.

## Lancer le mod

```
gradle :forge:runClient
```

Nécessite un accès à `maven.minecraftforge.net` et `maven.createmod.net`.

**État** : le module `core` est testé. Le module `forge` n'a pas encore été compilé (pas d'accès réseau dans l'environnement
où il a été écrit) ; la version de Forge dans `gradle.properties` est à confirmer au premier build.
