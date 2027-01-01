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
écrans), port de fluide, emplacement de combustible, grappe de contrôle, modérateur en graphite et réflecteur de
neutrons. Et 4 objets : clé d'assemblage, relais réseau vierge, relais réseau encodé, assemblage de combustible.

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

## Combustible et grappes de contrôle

- **Emplacement de combustible** : un bloc à placer à l'intérieur de la cuve. Clic droit avec un assemblage de
  combustible pour le charger (la texture change), accroupi et main vide pour le décharger. Un emplacement vide ne
  produit rien. Le nombre d'emplacements chargés et leur enrichissement alimentent la simulation.
- **Grappe de contrôle** : cinq niveaux d'insertion (0, 25, 50, 75, 100 %), montrés par une jauge jaune sur le dessus.
  Un clic droit la fait avancer d'un cran, pour tester ; le pilotage depuis un pupitre ou par redstone viendra ensuite.
  Sans grappe, rien ne freine la réaction.

## Assemblage et relais réseau

1. Construire la structure (coque fermée, un contrôleur, composants à l'intérieur pour une cuve).
2. Tenir la **clé d'assemblage** et faire un clic droit sur n'importe quel bloc de la structure.
3. Si la structure est valide, elle est assemblée. Si le joueur a un **relais réseau vierge** (en main secondaire,
   sinon dans l'inventaire), il est remplacé par un **relais encodé** sur cette structure.
4. Sinon, un message indique le problème et la position du bloc fautif.

Un relais encodé garde en mémoire la dimension, la position du contrôleur et le type de structure (visibles dans
l'info-bulle). Il est prévu pour être placé dans un pupitre afin d'afficher la température, la pression, la puissance
et le fluide de la structure, et pour être dupliqué (`Relay.duplicate` dans `core`). Si la structure est cassée, le
relais perd le signal ; il le retrouve quand elle est réassemblée.

Voir « Pupitres fonctionnels » et « Persistance » plus bas pour ce qui est maintenant en place.

## Vérifier le cœur de simulation

```
gradle :core:selfTest
```

Ne nécessite que Java 17 ou plus, aucun téléchargement.

## Compiler et lancer le mod

```
./gradlew :core:selfTest      # vérifications du cœur, sans téléchargement
./gradlew :forge:build        # compile le mod (nécessite maven.minecraftforge.net et maven.createmod.net)
./gradlew :forge:runClient    # lance Minecraft avec le mod
```

Java 17 est requis pour le module `forge`.

**État** : le module `core` est testé (82 vérifications). Le module `forge` n'a **jamais été compilé** : il a été écrit
sans accès aux dépôts de Forge et de Create. Il faut s'attendre à quelques erreurs de compilation au premier build ;
la version de Forge dans `gradle.properties` (47.4.0) est aussi à confirmer. Les signaler telles quelles permet de les
corriger vite.

## Tutoriels Ponder

Scènes animées façon Create (touche W sur un bloc/objet) : cuve, matériaux mélangés, pressuriseur, générateur de vapeur,
condenseur, tour de refroidissement, assemblage + relais. Les schémas `.nbt` et les textes (fr/en) sont générés par
`tools/ponder_data.py` ; `PonderCatalog.java` est généré aussi. **Non vérifié** : le code Ponder suit la doc de la branche 1.21.1
et n'a jamais été compilé contre la version 1.20.1 (noms de paquets, clés de langue à confirmer en jeu).

## Combustible : consommation équilibrée

Le combustible brûle proportionnellement à la puissance (rien ne brûle barres insérées) : une charge de 8 assemblages
enrichis à 1, barres retirées et bien refroidie, dure environ **3 à 4 h réelles** (2 à 12 h vérifiées par les tests) ; la
puissance baisse peu à peu à mesure que le combustible s'use, puis tombe à zéro à l'épuisement. Moins enrichi = moins
longtemps. Tout se règle avec `BASE_LIFETIME_S` et `BURNUP_PENALTY` dans `ReactorSimulator` (valeurs à ajuster en jouant).

## Feuille de route (reste à faire)

Fait (cœur testé) : circuits, échangeurs, turbine, alternateur, arrêt d'urgence, sauvegarde, niveaux de combustible,
détection des tuyaux, centrale en marche. Fait (Forge, compile et charge sur serveur en CI) : persistance, pupitres, relais dupliquable, ressources,
recettes, tuyaux.

1. **Pompes sur énergie cinétique Create** (aujourd'hui : signal Redstone).
2. **Turbine et alternateur en jeu** : arbre cinétique Create, sortie d'énergie.
3. **Centrifugeuse d'enrichissement** (remplace le placeholder de craft), combustible usé, eau lourde.
4. **Radiations** (zone contaminée après une fusion), commande des barres depuis un pupitre.
5. **Ponder** : scènes pour la turbine, les tuyaux, les circuits (BWR, deux circuits), l'enrichissement ; JEI.
6. **Compilation et test en jeu du module Forge** (compile et démarre en CI ; reste à tester en jeu) ; équilibrage ; portage 1.19.2.

## Circuits et turbine (cœur de simulation)

`core/circuit` : `CircuitGraph` (structures + tuyaux par matériau) et `PlantSimulator`. Structures reliées par des tuyaux =
un circuit qui partage température, pression et fluide. Générateur de vapeur et condenseur sont des échangeurs à deux côtés
(seule la chaleur passe). Circuit fermé : pression = vapeur saturante ou consigne du pressuriseur ; circuit ouvert : 100 °C
max, 1 bar, le fluide part en vapeur. Le maillon le plus faible (structure ou tuyau) fixe la pression/température max ;
au-delà, fuite. La turbine (`TURBINE`, nouveau contrôleur) prélève la vapeur selon sa vanne et fournit une puissance d'arbre ;
`Alternator` la convertit en électricité. Pas encore branché dans les blocs Forge.

## Niveaux de combustible

Trois assemblages : naturel (enrichissement 0,2), enrichi (0,5), très enrichi (1,0), reconnaissables à la couleur des
pastilles (olive, vert, turquoise). Passer au niveau suivant coûte 3 assemblages du niveau courant (équilibre testé :
chaque étape rend 1,0 à 1,2 fois l'énergie consommée). L'emplacement de combustible a 4 états (vide + 3 niveaux).

## Ressources et recettes

- **Minerais** (génération dans le monde, données JSON) : uranium rare et profond (2 filons de 5 par chunk, y -64 à 16),
  plomb plus courant (6 filons de 9, y -48 à 64). Chaque minerai a une variante des abîmes ; Toucher de soie et Fortune
  fonctionnent.
- **Chaîne de l'uranium** : uranium brut -> concassage (Create) -> uranium concassé -> lavage au ventilateur (Create) ->
  yellowcake -> assemblage naturel. Plomb : fonderie / haut fourneau. Acier : mélangeur chauffé (Create), 2 fer + charbon.
- **Enrichissement** : *placeholder* (3 assemblages + 1 lingot d'acier pour 1 du niveau supérieur) en attendant la
  centrifugeuse, pas encore faite.
- **Recettes de craft** : coques, contrôleurs, ports, pupitres, intérieur de cuve, clé, relais vierge (33 recettes,
  `tools/recipes_data.py`). Les recettes Create (concassage, lavage, mélange) suivent le format de Create 0.5/6.0 :
  à confirmer en jeu. La duplication d'un relais (relais encodé + vierge, l'original reste) est une recette à code Java (`RelayDuplicationRecipe`).

## Persistance et simulation en jeu

`StructurePersistence` (Forge, compile et charge sur serveur en CI) sauvegarde les structures assemblées et l'état de la cuve dans le dossier du
monde (toutes les 30 s et à l'arrêt) et les réassemble au démarrage depuis les blocs. Les structures assemblées vivent
déjà : une cuve est simulée chaque seconde, chunk chargé uniquement, avec un refroidissement provisoire (débit nominal,
eau à 20 °C) en attendant que les circuits (`core/circuit`) soient branchés aux blocs. Arrêt d'urgence automatique et
sauvegarde de l'état des circuits : prêts dans le cœur de simulation.

## Pupitres fonctionnels

Les pupitres portent un relais : clic droit avec un relais encodé pour l'insérer, main vide pour lire les mesures
(température, pression, puissance, état, fluide) de la structure liée, accroupi main vide pour le reprendre ; il retombe
si le pupitre est cassé. Affichage provisoire en messages de chat (un écran en relief viendra plus tard).

## Tuyaux et centrale en jeu

Cinq blocs de tuyau (cuivre, laiton, acier, plomb, et le tuyau d'évacuation à l'air libre) : noyau + bras qui se raccordent
aux tuyaux et aux ports de fluide voisins. Chaque seconde (chunks chargés), `PlantRuntime` suit les tuyaux depuis les ports
des structures assemblées, construit les circuits (le tuyau le plus faible fixe la pression/température max ; un tuyau
d'évacuation ouvre le circuit), fait avancer la centrale et renvoie pression, température, puissance d'arbre et fluide aux
pupitres. Un tuyau cassé ou ajouté reconstruit la centrale (les circuits repartent à froid, la cuve garde son état).
Côtés d'un échangeur (générateur de vapeur, condenseur) : ports de la moitié basse = côté chaud (primaire/vapeur), moitié
haute = côté froid (secondaire/refroidissement). Arrêt d'urgence automatique des cuves activé ; vanne de turbine
grande ouverte (provisoire). Pompes et vannes (blocs pilotés par Redstone) : une pompe alimentée fait circuler le fluide (chacune assure le débit de
30 cases de circuit ; sans pompe, circulation naturelle à 15 %) ; une vanne alimentée se ferme et coupe le réseau. Pas encore :
pompes sur énergie cinétique Create, alternateur physique.
Cœur de simulation testé ; module Forge compilé et chargé sur un serveur de test en CI (pas encore testé en jeu).

## Barres de contrôle

Pilotées par signal Redstone, sûres par construction : sans signal la grappe est entièrement insérée (réacteur étouffé),
un signal de 15 la retire ; les intensités intermédiaires donnent les positions par quarts. La cuve lit l'insertion
moyenne de ses grappes. Clic droit : affiche l'insertion.

## Enrichissement, matériaux et incidents

La réactivité du cœur dépend de l'enrichissement : plus c'est enrichi, plus le cœur chauffe à l'équilibre (naturel ≈ 120 °C,
enrichi ≈ 190 °C, très enrichi ≈ 290 °C, soit environ 70 bar de vapeur saturante). Un combustible puissant exige donc une coque
solide (acier) : une cuve en cuivre (60 bar) chargée en très enrichi cède. Défaut non normal pendant 20 s = **fusion** :
explosion et structure détruite (`PlantRuntime.drainIncidents`). Un circuit qui dépasse la limite de son maillon faible (pression
ou température) **fuit** : vapeur brûlante autour du contrôleur, perte de fluide. Une charge dure 3 à 4 h réelles. Effets à tester en jeu.

## Intégration continue
Trois jobs GitHub Actions : tests du cœur (`selfTest`), compilation Forge (`:forge:build`) et démarrage d'un serveur de test
avec Create 6.0.8, Ponder 1.0.92, Flywheel 1.0.6 (le job vérifie la ligne `Done (`). Les logs se lisent dans l'onglet Actions.

## Formes des structures (cylindres, tours)
La détection ne se limite plus aux boîtes : la coque est lue **couche par couche**. Chaque couche doit former un anneau fermé
(carré, octogone, cercle en escalier…) autour de l'intérieur.
- **Cuve, pressuriseur, générateur de vapeur, condenseur, turbine** : structures *fermées*. Sol et plafond pleins (ronds si on veut),
  anneaux de n'importe quel rayon entre les deux. Un réacteur peut donc être un vrai cylindre, voire un dôme en escalier.
- **Tour aéroréfrigérante** : ouverte en haut et en bas (l'air entre par le bas, sort par le haut). Le rayon peut changer à chaque couche :
  on dessine le fût en sablier. Les blocs « Paroi de tour de refroidissement » (inclinés) lissent le profil.
- **Tailles** : le pouvoir de refroidissement d'une tour suit son volume intérieur, majoré par sa hauteur (tirage naturel :
  `volume × (0,7 + 0,3·√(hauteur/8))`). Petite tour d'appoint ou grande tour de centrale : on construit selon le débit à refroidir.
- Un bloc de coque en trop (qui ne touche pas l'intérieur) ou un trou signale toujours l'erreur à sa position.
