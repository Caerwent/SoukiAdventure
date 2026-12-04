# Revue de vague 10 — consignée à part (le tableau du plan reste dans `2026-12-04-kotlin-modernisation.md`)

Date : 2026-12-04. Commits concernés : `7ca8ff0` (base) → `9869725`, correctifs de revue dans `9869725` et `0af708a`.

## Dispositif

Dix relectures par des reviewers frais, chacune sur un paquet de commits disjoint et écrit sur fichier (`.superpowers/sdd/2026-12-04-kotlin-modernisation/rev-*-report.md`) :

| Paquet | Périmètre |
|---|---|
| Phase A | tâches 1–4 (`when`/`==`, tris, `Hashtable`, `MapTownPortalInfo`) |
| Phase B | tâches 5–6 (`ListenerList`, singletons `object`) |
| Contrôle d'invariants | formats JSON, classes `@Serializable`, Gradle, compteurs, tests |
| Tâche 7 | `MyGame` |
| Tâche 8a1 + 8b | interfaces en propriétés, `@JvmField`, accesseurs |
| Tâche 8a2 | `Interaction` et renommage des 22 sous-classes |
| Tâche 10 | `sealed class ChallengeUI` |
| 9.1 | `Interaction.kt` (65 → 23 lignes avec `!!`) |
| 9.2–9.3 | `GameMap` (54 → 0) + composants et systèmes de collision |
| 9.4 | `map`/`id` non-null dans la famille `Interaction` |
| 9.5–9.8 | quêtes, rendu, coffres / PNJ / objet / héros /_follow-path_ |
| 9.9–9.10 | contrôleurs, `ShapeUtils`, audio, HUD et panneaux |

Un reviewer par paquet au-delà de ~200 Ko échouait sans réponse textuelle : les paquets ont été redécoupés entre 60 et 135 Ko et les rapports demandés **sur fichier** plutôt qu'en réponse. La consigne commune (`reviewer-context.md`) impose une section « Discipline des findings » : une finding sans citation recopiée mot pour mot depuis le commit épinglé n'existe pas. Un premier rapport a été écarté pour non-respect de cette règle ; les rapports retenus sont conformes.

## Résultat

**0 critique, 1 important, environ 30 mineurs.** L'unique important — `MyGame.onNewMapRequested` / `onMapReloadRequested` : deux `?: return` sur le chemin de changement de carte sans commentaire disant ce que le Java faisait — est traité. Deux findings ont été re-signalées indépendamment par deux reviewers (`ISystemEventListener.kt:15` et le commentaire `initialize()` d'`InteractionChallenge`) : les deux portaient sur des commentaires périmés, corrigés.

### Ce que la revue a prouvé, indépendamment de mes mesures

- Zéro fichier de `assets/` touché par la vague ; zéro changement de nom **ou de nullabilité** dans les 22 classes `@Serializable` ; zéro `@SerialName` ajouté ; diff Gradle vide.
- `override.*lateinit` → 0 (aucun `lateinit` sur une propriété exposée par une interface).
- Les 34 tests sont réellement exécutés (6 classes, variante debug seulement, aucun `testReleaseUnitTest`) ; `ListenerListTest` 3/3.
- Aucune allocation par frame nouvelle dans les trois chemins chauds (`CollisionObstacleSystem`, `MapAndSpritesRenderer2`, `Interaction.update`) ; les seules collections allouées du paquet sont sur du chargement de carte ou un geste utilisateur.
- Aucun `object` ne touche `Gdx.*` dans son initialiseur ; premier accès de chaque singleton converti = code de jeu après `Game.create()`.
- Les comparaisons d'identité Java sont devenues `===`/`!==` une par une, y compris le `!=` par référence du générateur de boules de feu (reproduit, pas « corrigé »).
- `createShapeRendering` n'a **aucun** override ; `InteractionNull` ne surcharge aucun hook de shape ; les constructeurs sans arguments supprimés des composants de collision n'avaient aucun appelant, et rien ne réassignait `mShape`/`mHandler` après construction — la non-nullabilité forcée est donc fermée par le compilateur, pas par une habitude.
- Les 20 valeurs de `type` des 69 templates sont couvertes par le `when` d'`InteractionFactory` ; `HERO` n'est référencé par aucun mapping de carte ; le `type` absent n'existe dans aucun fichier.
- Les 69 templates portent tous la clé `isRendable` (65 `true`, 4 `false`) : la mise en non-null de `VisualComponent.rendable` ne change le rendu d'aucun objet.
- Les 965 entrées de mapping ont un `id` ; les 26 quêtes ont un `id` et des `tasks` ; les `targetId` des tâches se résolvent tous (111 ids d'objets, 965 ids d'interactions, ids de dialogues).
- Aucune écriture perdue par une liste de repli : les seuls appelants qui mutent `phrases` passent par le champ (`step.phrases?.set(...)`), jamais par le local de `DialogTable`.
- `AudioManager` : aucune écriture structurelle pendant une itération, aucun callback audio enregistré sur un thread de chargement, les deux chemins itératifs (`MUSIC_STOP_ALL`, `dispose()`) sont du code mort.
- Correction factuelle d'une de mes affirmations de journal : `valueOf` des anciennes fabriques était évalué **au site d'appel**, hors du `try/catch` de la fabrique.

### Corrections de code issues de la revue (`0af708a`)

- `InteractionFollowPath` : un `SET_PATH` (ou `SET_PATH_REVERSE`) dont la valeur ne nomme aucune polygone de la carte **arrête l'action** au lieu de reprendre l'ancien chemin et de publier `START_PATH`. Le Java mourait sur `newPath!!` à cet exact point, donc ni la reprise ni l'événement n'avaient lieu — c'était le seul « cul-de-sac asymétrique » trouvé par la revue (elle faisait tourner l'entité sur le chemin précédent tout en annonçant un chemin inexistant).
- `GameMap.buildItems` : le nom de l'objet Tiled est relu **là où le Java le déréférençait**. La version précédente le lisait en `String` non-null avant le test de `type`, donc tout objet sans nom de la couche `items` — pas seulement les `ITEM` — devenait un NPE hors du constructeur de `GameMap`, donc un crash d'édition dès qu'un level designer pose un rectangle sans nom.
- `QuestManager.checkItemFoundTask` : l'id de quête est lu **avant** de compléter une tâche. Le Java faisait son `id!!` après, laissant la tâche faite en mémoire et absente de la sauvegarde jusqu'au rechargement.
- `InteractionNPC` : un `LAUNCH_EFFECT` qui ne nomme aucun effet chargé est **loggé** avant le saut (le crash Java était au moins bavard sur l'action cassée).
- `Interaction.doAction` sur `SET_LIGHT` : rend `true` sans couleur, comme le Java dont le `try/catch` avalait le NPE de son propre `Color.decode` ; le Kotlin rendait `false`.
- `MyGame.instance` en `private set` ; `InteractionHero.setMovable` relit `this.isMovable` (la propriété, donc ce que la base a réellement stocké) et non le paramètre homonyme ; gardes `?: return` de changement de carte documentés ; `ItemInteraction` : `addEntity` silencieux et `removeEntity` bruyant expliqués.
- Neuf commentaires réécrits parce que contredits par le code : overrides de `createShape*` ; écriteur de `camera` (`buildMapInteractions`, pas un `setCamera` qui n'existe pas) ; `AssetsUtility.getString` (lève sur clé inconnue — `exceptionOnMissingKey` de gdx vaut vrai, vérifié dans le bytecode — le garde ne couvre que la clé vide) ; `PersistenceProvider.settings` (un `Settings()` par défaut est créé et sauvé, `musicActivated` vaut vrai par défaut) ; `poygoneCollide` (et non `checkMove`) remplit `xAxis` ; cellule d'icône absente dans `EffectsPanel`/`MainHUD` (le Java posait une cellule vide de 68×68 / un drawable vide) ; le bug `Chest` (venait du renommage des **champs**, pas des clés JSON) ; `InteractionChallenge` (le constructeur de base n'appelle pas `initialize()`) ; les accesseurs de `map`/`id` de `Interaction`, plus écrits en `!!` ; `ChallengeUI.mClose` (n'a rien à voir avec `sealed`) ; `ISystemEventListener.onMapLoaded` (ne teste plus null).

### Constats de données, hors périmètre, fidèles au Java

- **Dépendances de tâches pendants** : `quest_tree_task4` attend `quest_task1/2/3` (ids réels : `quest_tree_task1/2/3`) ; `quest_crystals_task5` attend `quest_crystals_task3` alors que l'id réel porte un espace initial (`" quest_crystals_task3"`) ; `quest_return_ring_task1` attend `''`. `Quest.isTaskDependenciesCompleted` traite une dépendance qui ne matche aucune tâche comme **satisfaite** → le retour à l'elfe se valide sans les trois glyphes, la tâche 5 des cristaux n'attend pas la tâche 3. La récompense de quête part quand même à l'heure (`computeCompleted` exige toutes les tâches).
- **`ortho3.tmx`** déclare `music = "cave_theme.ogg"`, qui n'est pas une clé du bundle : le chargement de carte lève `MissingResourceException` quand la musique est activée (elle l'est par défaut). Avant comme après la vague — pas une régression, mais un contenu à corriger.
- Un `eventsAction` **sans clé `action`** existe en production : `npc1` de `ortho_interactions_mapping.json` (1 entrée sur 908). Le Java plantait là, en pleine notification : les `eventsAction` suivants et les écouteurs en aval ne recevaient jamais l'événement. Le Kotlin finit la boucle — amélioration sur un contenu qui aurait fait planter le jeu, commentée sur sa ligne.
- Les 24 interactions de type coffre instanciées sur les cartes ont toutes une entrée dans `items/chest.json` (ma crainte de coffres « forest3 » orphelins vient d'une lecture faite pendant que le checkout avait bougé : `forest3_chest1` n'existe dans aucun fichier de données).

### Suites non planifiées ajoutées par la revue

- Ressoudure des coupures `X` ↵ `.méthode()` héritées de la traduction Java (formatage ktlint, cf. outillage).
- `DialogTable` ne se désabonne jamais : après `MainHUD.destroy()`, `removePlayerListener`/`removeDialogListener` n'ont aucun appelant, donc le HUD d'une partie précédente reste abonné après `newProfile()` et se refabrique à chaque changement d'inventaire.
- `AudioManager.dispose()` et l'événement `MUSIC_STOP_ALL` n'ont aucun appelant : soit les brancher, soit les supprimer.
- `SaveRoundTripTest` valide le format des clés mais ne compare pas un `save.json` de référence réellement produit par l'appareil : un golden fichier demandé à un joueur est le filet manquant.
- `properties = aDef.properties ?: HashMap()` d'`Interaction` partage la map du template, donc le `putAll` qui suit mute le template pour toutes les instances suivantes (pré-existant, non aggravé par la vague).
- Deux gardes morts laissés par la non-nullabilité de `shapeRendering` sont désormais les seuls restants de leur famille ; le reste de la famille est supprimé. À reprendre si la machine à états est revue.

## Limite assumée

Le **smoke test device** demandé par le plan (ouvrir un défi de chaque famille, menu → partie → retour menu) n'a **jamais été exécuté** : aucun émulateur ni `adb` dans l'environnement. Tout ce qui précède est donc statique plus tests unitaires ; le comportement à l'écran n'est pas prouvé.
