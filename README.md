# Create Nuclear

Addon pour [Create](https://github.com/Creators-of-Create/Create) (Forge 1.20.1) : construisez votre centrale nucléaire
avec des structures indépendantes reliées par des tuyaux, dans les matériaux de votre choix.

## Structure du projet

| Module | Contenu | Dépend de Minecraft |
| --- | --- | --- |
| `core` | Simulation (réactivité, chaleur, pression) et matériaux de structures | Non |
| `forge` | Le mod : enregistrement des blocs, ressources, intégration Create | Oui |

## Matériaux libres

Une structure n'est pas liée à un matériau : n'importe quelle structure (cuve, pressuriseur, générateur de vapeur,
condenseur, tour) se construit avec n'importe quelle carcasse, et on peut en mélanger plusieurs dans un même multibloc.
C'est le **contrôleur** qui dit ce qu'est la structure, pas les parois.

| Matériau | Pression max | Température max | Échange de chaleur | Blindage |
| --- | --- | --- | --- | --- |
| Cuivre | 60 bar | 350 °C | 0,95 | 0,15 |
| Laiton | 90 bar | 380 °C | 0,85 | 0,20 |
| Acier | 170 bar | 500 °C | 0,70 | 0,50 |
| Plomb | 120 bar | 450 °C | 0,50 | 0,95 |
| Béton | 40 bar | 300 °C | 0,25 | 0,80 |
| Verre blindé (fenêtre) | 80 bar | 400 °C | 0,30 | 0,30 |

Règle de calcul (`StructureStats`) : pression et température maximales = celles du matériau **le plus faible** de la
structure (une paroi en cuivre limite toute une cuve en acier) ; inertie thermique, échange de chaleur et blindage =
moyenne pondérée par le nombre de blocs. Les valeurs sont à équilibrer.

Le cadre industriel compte comme de l'acier, le joint en laiton comme du laiton. Références visuelles : `docs/references/`.

## Structures (multiblocs)

Une structure est reconnue à partir de son **contrôleur** (`MultiblockDetector`, dans `core`) : une boîte rectangulaire
de taille variable dont toute la surface, faces, arêtes et coins compris, est faite de blocs de coque (carcasses,
fenêtres, cadres, joints, ports, contrôleur). L'intérieur ne contient rien d'autre que de l'air ou, pour la cuve,
des composants internes. Les erreurs sont précises et portent la position fautive (trou dans la coque, bloc en trop,
intérieur bloqué, deux contrôleurs, trop petit, trop grand).

| Structure | Côté max (parois comprises) | Composants internes |
| --- | --- | --- |
| Cuve du réacteur | 15 | oui |
| Pressuriseur | 9 | non |
| Générateur de vapeur | 13 | non |
| Condenseur | 13 | non |
| Tour aéroréfrigérante | 31 | non |

La détection est branchée sur la simulation : une cuve reconnue fournit ses matériaux et son nombre d'assemblages.
Le côté Minecraft (lire le monde, afficher l'erreur au joueur) reste à écrire.

## Blocs et textures

22 blocs : 5 carcasses (cuivre, laiton, acier, plomb, béton), fenêtre d'observation, cadre industriel, joint en laiton,
5 contrôleurs (cadrans, voyants, plaque colorée par structure), 4 pupitres de contrôle (vierge, cadrans, leviers,
écrans), port de fluide et 4 internes de cuve (assemblage de combustible, grappe de contrôle, modérateur en graphite,
réflecteur de neutrons). Ils n'ont pas encore de comportement.

Les pupitres sont des blocs orientés en gradins (bureau bas et rehausse à l'arrière) à juxtaposer pour composer une salle
de contrôle.

Les textures (16x16) et tous les JSON (modèles, blockstates, loot, tags, traductions) ainsi que
`BlockCatalog.java` sont **générés** par `tools/generate_assets.py` (nécessite Pillow) :

```
python3 tools/generate_assets.py
```

Ajouter un matériau dans `core` fait échouer le script tant qu'il n'a pas son bloc. Direction artistique : tôles
rivetées et métaux patinés dans l'esprit de Create, accents nucléaires (bandes de danger, vert uranium, plomb, béton).
Toutes les textures sont originales.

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
