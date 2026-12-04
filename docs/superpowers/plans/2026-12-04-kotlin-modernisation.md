# Modernisation Kotlin idiomatique — Plan (Vague 10 et suivantes)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. Cochez les cases au fur et à mesure et complétez la section « Journal d'avancement » à chaque tâche.

**Goal:** Rendre le code Kotlin idiomatique : supprimer les formes Java restantes (accesseurs `getX()`, `mXxx`, `@JvmField`, singletons `getInstance()`, `if/else if` sur chaînes, `Hashtable`, `!!` inutiles) sans changer ni le comportement du jeu, ni le format des sauvegardes.

**Architecture:** Refactoring en trois phases de risque croissant — A (mécanique, local), B (structure locale : événements, singletons, écrans), C (« vague 10 » : interfaces à propriétés, nullabilité resserrée, types scellés). Chaque tâche est une unité commitable, vérifiée par la compilation, la suite de tests existante et un garde-fou `grep`.

**Tech Stack:** Kotlin 2.4 (Kotlin intégré AGP 9), libGDX 1.13.5, Ashley 1.7.4, kotlinx.serialization 1.13.0, JUnit 4.

**Spec:** Pas de document de spec séparé — les décisions d'analyse (mesures 2026-12-04) sont intégrées ci-dessous, section « Mesures de référence ». Le contexte historique est dans les commentaires des fichiers eux-mêmes (vagues 1–9).

## Global Constraints

- `./gradlew :app:test` doit être **vert** après chaque tâche ; `./gradlew :app:assembleDebug` doit produire l'APK.
- **Format des fichiers JSON strictement inchangé** : sauvegardes (`save.json`) et données (`data/*.json`). Filets : `SaveRoundTripTest`, `GdxJsonParityTest`, `GdxJson` lit les mêmes fichiers avec les mêmes noms. Les classes lues par **gdx Json par nom de champ** (`InteractionDef`, `SessionValue`, `GameSession`) et les classes `@Serializable` dont les noms de propriétés sont les clés JSON (`Profile`, `InteractionMapping`, `Quest`, `Chest`, `GameDialog`…) **ne sont jamais renommées** ; un renommage éventuel passe par `@SerialName` + test de parité, et n'est pas dans ce plan.
- **Aucune nouvelle dépendance runtime.** Outillage (ktlint/detekt) reporté en suite (section « Suites non planifiées »).
- Le jeu est **mono-thread** (vérifié : aucun `Thread`, `Executor`, `Gdx.app.postRunnable` dans `app/src/main`) — toute synchronisation héritée de Java est supprimable, mais uniquement là où une tâche le décide explicitement.
- Un commit par tâche, message en français cohérent avec l'historique : `Vague 10 (n/N) : <description>`.
- Les commentaires de vague dans les fichiers sont une source de vérité partielle : **quand une tâche contredit un commentaire, réécrire le commentaire** dans le même commit (c'est la tradition du projet).
- Les noms `mXxx` et les `@JvmField` restants ne bougent qu'en **C1** (une seule passe de renommage, pour éviter de toucher deux fois les mêmes lignes), **sauf** champs `private` d'un fichier que la tâche A/B retravaille déjà intégralement.
- Chemin chaud (exécuté par frame : `CollisionObstacleSystem`, `MapAndSpritesRenderer2`, `Interaction.update`) : tri en place (`sortWith`/`sortBy` sur `Array`/`MutableList`), pas de copie allouée par frame (`sortedBy`, `toList` y sont interdits sauf si l'original allouait déjà pareil).

## Review Focus

Classes d'erreurs qu'aucun test existant n'attrape, à surveiller à la review de chaque vague :

1. **Clé JSON silencieusement perdue** — une propriété renommée ou un `@SerialName` oublié dans une classe persistée écrit un `save.json` qui semble valide mais dont les champs sont `null` au rechargement. Attendu : `GdxJsonParityTest`/`SaveRoundTripTest` verts ET diff des noms de champs des classes `@Serializable` vide en fin de vague (garde-fou grep de C1).
2. **Dispatch d'événements altéré** — un listener qui se désabonne pendant la notification, ou un doublon ajouté deux fois, ne doit ni concurrentModification, ni notifier deux fois. Attendu : instantané avant itération, `add` idempotent (test unitaire `ListenerListTest` de B1).
3. **NPE de `def.type` absent qu'on « corrige » trop** — le Java plantait (`!!`) sur un template sans `"type"` ; le `when` de A1 choisit explicitement `null` + log au lieu du crash. Attendu : ce changement de comportement est documenté dans le commentaire d'`InteractionFactory` et signalé dans le message de commit.
4. **Allocation par frame introduite** — remplacer une boucle par `map`/`filter` dans les systèmes Ashley alloue et fait grimper le GC. Attendu : les tâches ne touchent que les fabriques/initialisation ; si une tâche touche un chemin chaud, le diff ne doit contenir aucun `sorted(`, `map {`, `filter {` nouveau.
5. **`object` singleton initialisé trop tôt** — un `object` qui touche `Gdx.*` dans son initialiseur plante si on y touche avant `Game.create()`. Attendu : smoke test lancement (menu → partie → retour menu) après B2, et vérification liste-`init` de chaque `object` converti.

## Mesures de référence (2026-12-04)

À recopier/actualiser dans « Journal d'avancement » après chaque vague.

| Métrique | Commande | Début |
|---|---|---|
| `!!` | `grep -rc '!!' app/src/main --include='*.kt' \| awk -F: '{s+=$2} END {print s}'` | 561 |
| `fun get*` | `grep -rc 'fun get[A-Z]' app/src/main --include='*.kt' \| awk -F: '{s+=$2} END {print s}'` | 153 |
| `@JvmField` | `grep -rn '@JvmField' app/src/main --include='*.kt' \| wc -l` | 32 |
| `fun getInstance` | `grep -rn 'fun getInstance' app/src/main --include='*.kt' \| wc -l` | 15 |
| `else if` (total) | `grep -rc 'else if' app/src/main --include='*.kt' \| awk -F: '{s+=$2} END {print s}'` | ~90 |
| imports `java.util` hors test | `grep -rn '^import java\.util' app/src/main --include='*.kt' \| wc -l` | 10 |
| fichiers avec `when (` | `grep -rl 'when (' app/src/main --include='*.kt' \| wc -l` | 7 |

---

## Phase A — mécanique, sans changement de comportement

### Task 1: `when` + `==` dans InteractionFactory

**Files:**
- Modify: `app/src/main/java/com/souki/game/adventure/interactions/InteractionFactory.kt` (création ~l. 50-110, chaîne de 18 `else if` avec `def.type!!.compareTo(...) == 0`)

**Interfaces:**
- Consumes: `InteractionDef.type: String?`
- Produces: `createInteractionInstance(...): IInteraction?` — signature inchangée ; `null` quand type inconnu **ou absent** (changement assumé : l'ancien `def.type!!` NPE sur type absent ; logger via `Gdx.app.log` le type inconnu).

- [ ] **Step 1: Vérifier la base** — Run: `./gradlew :app:test` ; attendu : BUILD SUCCESSFUL.
- [ ] **Step 2: Convertir la chaîne** — `when (val type = def.type) { null -> log + null ; "NULL" -> InteractionNull(...) ; "MONSTER1" -> ... ; else -> log + null }`. Ordre des branches = ordre de l'ancienne chaîne ; arguments identiques. Mettre à jour le commentaire d'en-tête (remplacer « the if/else chain is translated literally … NPEs on a template file with no type key » par la nouvelle règle et la raison).
- [ ] **Step 3: Vérifier** — Run: `grep -c 'else if\|compareTo' …/InteractionFactory.kt` → 0 ; `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL.
- [ ] **Step 4: Commit** — `git commit -m "Vague 10 (1/N) : InteractionFactory — when + ==, plus de def.type!!"`.

### Task 2: Tris `java.util.Arrays` → tris Kotlin en place

**Files:**
- Modify: `app/src/main/java/com/souki/game/adventure/entity/systems/CollisionObstacleSystem.kt:16-17,59` (import `Arrays`, `Comparator`, `Arrays.sort(entities, velocityComparator)`)
- Modify: `app/src/main/java/com/souki/game/adventure/map/MapAndSpritesRenderer2.kt:50,91,459` (`Arrays.sort(mMapRendables) { l, r -> }`)
- Modify: `app/src/main/java/com/souki/game/adventure/map/GameMap.kt:64,604` (`Arrays.sort(sortedShapes) { l, r -> }`)

**Interfaces:**
- Consumes: tableaux Kotlin existants (`Array<…>`).
- Produces: tris en place stables — `entities.sortWith(Comparator { l, r -> … })` ou `array.sortBy { … }` ; le `velocityComparator` membre devient un `private val velocityComparator = Comparator { … }` construit par `compareBy` (ou disparaît, inliné dans `sortWith`). Ordre de tri et comparaisons **identiques** (TimSort Java = tri stable = `sortWith`/`sortBy` Kotlin).

- [ ] **Step 1: Identifier le type réel** des trois collections triées (`Array` Kotlin, `MutableList`, ou gdx `Array` — ce dernier garde son propre `sort(Comparator)`). Noter la réponse dans le commit.
- [ ] **Step 2: Remplacer les trois appels** par le tri en place Kotlin équivalent ; supprimer les imports `java.util.Arrays` / `java.util.Comparator` devenus morts ; mettre à jour le commentaire `MapAndSpritesRenderer2.kt:91` qui mentionne `java.util.Arrays.sort`.
- [ ] **Step 3: Vérifier** — `grep -rn 'java.util.Arrays\|java.util.Comparator' app/src/main` → 0 résultat ; `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL (le rendu des calques de `PathRenderSystem`/renderer dépend de ces tris : fumer l'ordre en commentaire si doute).
- [ ] **Step 4: Commit** — `"Vague 10 (2/N) : tris Kotlin en place à la place de java.util.Arrays"`.

### Task 3: `Hashtable` → `MutableMap`

**Files:**
- Modify: `app/src/main/java/com/souki/game/adventure/audio/AudioManager.kt:9,27-28`
- Modify: `app/src/main/java/com/souki/game/adventure/items/ItemFactory.kt:10,21`

**Interfaces:**
- Consumes: rien.
- Produces: `private val queuedMusic: MutableMap<String, Music> = mutableMapOf()` (id. sounds, chestList) ; suppressions d'imports. Les callbacks audio libGDX (`OnCompletionListener`) sont exécutés sur le thread de rendu par la backend — pas de concurrence réelle, la synchronisation interne de `Hashtable` ne protègegeait rien.

- [ ] **Step 1: Remplacer** les trois `Hashtable` par `mutableMapOf()`, renommer `mQueuedMusic`/`mQueuedSounds`/`mChestList` en `queuedMusic`/`queuedSounds`/`chestList` (tous `private`, hors champ de la contrainte de renommage C1) et adapter les accès (`mQueuedMusic[x] = y` inchangé de forme).
- [ ] **Step 2: Mettre à jour** les commentaires « Hashtable, not HashMap: kept exactly as in Java » par la raison actuelle (mono-thread, prouvé par grep).
- [ ] **Step 3: Vérifier** — `grep -rn 'Hashtable' app/src/main` → 0 ; `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL.
- [ ] **Step 4: Commit** — `"Vague 10 (3/N) : Hashtable -> MutableMap (mono-thread prouvé)"`.

### Task 4: `MapTownPortalInfo` en `data class`

**Files:**
- Modify: `app/src/main/java/com/souki/game/adventure/map/MapTownPortalInfo.kt`
- Appels (à laisser compilables sans changement si possible) : `ChallengePortalCheckpoint`, `InteractionHero`, `GameMap`, `ISystemEventListener.onNewMapRequested`.

**Interfaces:**
- Produces: `data class MapTownPortalInfo(var x: Float = 0f, var y: Float = 0f, var originMap: String? = null, var isCheckpoint: Boolean = false)`. `var` conservés (les appelants construisent en deux étapes, cf. commentaire existant) ; `equals`/`hashCode`/`copy` gratuits. Non sérialisé — pas de contrainte JSON.

- [ ] **Step 1: Convertir** la classe en `data class` à 4 paramètres avec valeurs par défaut ci-dessus ; supprimer les corps de propriétés.
- [ ] **Step 2: Vérifier** — `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL (les appelants qui font `MapTownPortalInfo()` puis assignent continuent de compiler).
- [ ] **Step 3: Commit** — `"Vague 10 (4/N) : MapTownPortalInfo en data class"`.

## Phase B — structure locale

### Task 5: EventDispatcher — `ListenerList<T>` + instantanés Kotlin

**Files:**
- Create: `app/src/main/java/com/souki/game/adventure/events/ListenerList.kt`
- Modify: `app/src/main/java/com/souki/game/adventure/events/EventDispatcher.kt` (presque tout le fichier : 7 trio add/remove/fire × `synchronized` + `arrayOfNulls`/`toArray`)
- Create: `app/src/test/java/com/souki/game/adventure/events/ListenerListTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  internal class ListenerList<T> {
      fun add(listener: T)      // idempotent
      fun remove(listener: T)
      inline fun forEach(action: (T) -> Unit)  // itère un instantané: listeners.toList()
      val size: Int
  }
  ```
  `EventDispatcher` garde **exactement** ses signatures publiques (`addDialogListener`, `onStartDialog`, …) ; les paramètres `String?`/`GameDialog?`/`Item?`… **restent nullables dans cette tâche** (resserrage = C2). Import `java.util.ArrayList` supprimé. Les `synchronized(...)` tombent (mono-thread, cf. contrainte globale ; le commentaire l'expliquait déjà comme un héritage).

- [ ] **Step 1: Écrire le test qui échoue** `ListenerListTest` : `add` deux fois la même instance → `size == 1` ; `forEach` avec un listener qui appelle `remove(lui-même)` → pas de `ConcurrentModificationException`, l'instance n'apparaît plus au `forEach` suivant ; `remove` d'un inconnu → sans effet. Run: `./gradlew :app:test --tests '*ListenerListTest*'` → FAIL (classe inexistante).
- [ ] **Step 2: Implémenter** `ListenerList` (MutableList + `toList()` dans `forEach`). Run même commande → PASS.
- [ ] **Step 3: Réécrire `EventDispatcher`** sur 7 `ListenerList` + `forEach` ; les 7 méthodes `fire` deviennent une ligne chacune. Les méthodes `add*/remove*` publiques gardent leur nom.
- [ ] **Step 4: Vérifier** — `grep -c 'synchronized\|arrayOfNulls' …/EventDispatcher.kt` → 0 ; fichier ≤ ~120 lignes ; `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL.
- [ ] **Step 5: Commit** — `"Vague 10 (5/N) : EventDispatcher — ListenerList<T> générique, suppression du boilerplate synchronized/toArray"`.

### Task 6: Singletons → `object`

**Files:**
- Modify (conversion `class + companion getInstance()` → `object`): `EventDispatcher.kt`, `QuestManager.kt`, `InteractionFactory.kt`, `EffectFactory.kt`, `ItemFactory.kt`, `DialogsManager.kt`, `AudioManager.kt`, `UIStage.kt`, `GenericUI.kt`
- **Non convertis** (décision, à justifier en commentaire) : `Profile`, `GameSession`, `PersistenceProvider` (sémantique d'instance + sérialisation — vérifier `Profile()` construit ailleurs que le singleton, notamment dans les tests ; si instance indépendante trouvée → `class` conservée, nettoyer seulement `!!`), `EntityEngine` (`getInstance(): Engine?` nullable → rendre le `object` porteur d'un `lateinit var engine`, voir step 2), `MyGame` (tâche 7).
- Modify: tous les sites d'appel `X.getInstance().foo()` → `X.foo()` (le compilateur les trouve tous).

**Interfaces:**
- Produces: `object EventDispatcher : IDialogListener, …` etc. — mêmes membres publics ; `@JvmStatic fun getInstance()` supprimé partout (plus d'appelant Java). Un `object` ne s'initialise qu'au premier contact : vérifier pour chacun qu'aucun initialiseur de propriété ne touche `Gdx.files/Gdx.audio/…` avant `Game.create()` (les usages actuels sont identiques au lazy `getInstance()`, donc a priori sûr — le noter).

- [ ] **Step 1: Vérifier les exceptions** — grep `Profile(`, `GameSession(` dans `app/src` (main + test) : si des instances hors singleton existent, statuer « classe conservée » et le consigner dans le commentaire de la classe.
- [ ] **Step 2: Convertir** les 9 `object` un par un, en compilant entre chacun (`./gradlew :app:compileDebugKotlin`) pour que les erreurs d'appels restent localisées. Pour `EntityEngine` : `object EntityEngine { lateinit var engine: Engine }` ; les appelants `getInstance()?.engine` deviennent `engine` (initialisé dans `MyGame.create()` — vérifier l'ordre).
- [ ] **Step 3: Vérifier** — `grep -rn 'fun getInstance' app/src/main` ne reste que `Profile`/`GameSession`/`PersistenceProvider` (+ `MyGame` si gardé) ; `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL ; **smoke test** : lancer (`./gradlew :app:installDebug` ou run desktop s'il existe) — menu → nouvelle partie → mouvement → retour menu, sans crash au démarrage des écrans.
- [ ] **Step 4: Commit** — `"Vague 10 (6/N) : 9 singletons getInstance() -> object Kotlin"`.

### Task 7: MyGame — instance + écrans

**Files:**
- Modify: `app/src/main/java/com/souki/game/adventure/MyGame.kt` (champs `mMainMenuScreen`… l. 59-63, `setScreen(ScreenType?)` l. 143-165, `getScreenType` l. 170+, `companion object`/`s_instance`/`getInstance()` l. ~295-298)
- Modify: sites d'appel de `MyGame.getInstance()` (une vingtaine, compilateur-guidé).

**Interfaces:**
- Produces:
  - `companion object { lateinit var instance: MyGame }` assigné dans `create()`; `getInstance()` supprimé ; les appelants `.instance` plantent avec `UninitializedPropertyAccessException` au lieu de `KotlinNullPointerException` — comportement équitablement diagnostic, à noter en commentaire.
  - Les 5 champs écrans : `private var gameScreen: GameScreen? = null` restent nullables (créé à la demande, `loadingScreen` etc. créés dans `create()`) mais renommés sans `m` (private) ; `setScreen(screenType: ScreenType?)` garde `when (screenType)` **exhaustif sur les 5** `ScreenType` (le `else -> mScreenRequested = mMainMenuScreen` actuel devient la branche `null` explicite).

- [ ] **Step 1: Renommer + `when` exhaustif** (étapes 1-2 ci-dessus sur les champs et `setScreen`/`getScreenType`).
- [ ] **Step 2: `lateinit var instance`** dans le companion, `create()` affecte `instance = this`, supprimer `getInstance()` et réécrire les appelants.
- [ ] **Step 3: Vérifier** — `grep -n 's_instance\|!!' …/MyGame.kt` → 0 ; `./gradlew :app:test :app:assembleDebug` → SUCCESSFUL.
- [ ] **Step 4: Commit** — `"Vague 10 (7/N) : MyGame — instance lateinit, écrans renommés, when exhaustif"`.

## Phase C — Vague 10 structurelle

### Task 8 (C1): Interfaces à propriétés — la grande bascule

**Files:**
- Modify: `app/src/main/java/com/souki/game/adventure/interactions/IInteraction.kt` (tout : `fun getId()` → `val id: String?`, `setCamera(aCamera: Camera?)` → `var camera: Camera?`, `getShapeInteraction()` → `val shapeInteraction: Shape<*>?`, `isMovable()`/`isClickable()` → `val isMovable: Boolean` / `val isClickable: Boolean`, `getType`/`getPersistence` → propriétés)
- Modify: `app/src/main/java/com/souki/game/adventure/map/IMapRendable.kt` (même traitement : `getZIndex` → `val zIndex: Int`, `isRended`/`getShapeRendering` → propriétés)
- Modify: `app/src/main/java/com/souki/game/adventure/interactions/Interaction.kt` (propriétés renommées `id`, `type`, `camera`, `shapeCollision`, `shapeInteraction`, `shapeRendering`, `zIndex`, `isRended`, `currentState`, `persistence`, `map`, `atlasFilename`, `movable`… ; suppression des **32 `@JvmField`** et des accesseurs `fun getX()` manuscrits de la famille Interaction/IMapRendable)
- Modify: les 9 sous-classes de `Interaction` (`monsters/`, `InteractionHero`, `InteractionPortal`, `InteractionChest`, `InteractionNPC`, `InteractionObstacle`, `InteractionActivator`, `InteractionChallenge`, `InteractionTrigger`, `InteractionNull`, `InteractionFollowPath*`) : affectations `mType = Type.CHEST` → `type = Type.CHEST` dans le constructeur, `override` ajustés.
- Modify: tous les appelants — `GameMap.kt`, `CharacterMoveController5.kt`, `OrthoCamController.kt`, `MapAndSpritesRenderer2.kt`, les `Challenge*`, `entity/systems/*` (le compilateur liste tout ; `getId()` → `id`, `setCamera(c)` → `camera = c`).
- **Toucher**: les commentaires-patrimoine d'`Interaction.kt` (l. 56-98) et d'`IInteraction.kt` (l. 11-24) : les remplacer par un paragraphe « vagues 10 : interfaces à propriétés, l'obstacle des noms JVM est tombé puisque plus aucun code Java ni gdx-Json ne lit ces classes ».

**Interfaces:**
- Produces: `IInteraction`/`IMapRendable` en propriétés ; **garde-fou JSON** : rien de renommé dans `InteractionDef`, `InteractionMapping`, `SessionValue`, `GameSession`, `InteractionEvent*`, `Quest*`, `Profile*` (classes sérialisées, lues par nom). `Interaction` n'est pas sérialisé (prouvé par le commentaire existant l. 63-64 — le revérifier par grep `@Serializable`/`GameJson` sur la famille Interaction avant d'attaquer).

- [ ] **Step 1: Vérifier le prérequis** — `grep -rln 'Serializable\|GameJson' app/src/main/java/com/souki/game/adventure/interactions/ app/src/main/java/com/souki/game/adventure/map/` : confirmer qu'aucune des classes/instances renommées n'est écrite en JSON par nom de champ. Consigner la liste des classes vérifiées dans le commit.
- [ ] **Step 2: Convertir les deux interfaces** en propriétés (sans changer les nullabilités — c'est la tâche 9).
- [ ] **Step 3: Convertir `Interaction`** (propriétés + suppression `@JvmField` + suppression des accesseurs redondants), sous-classes et appelants, en compilant par grappes (`./gradlew :app:compileDebugKotlin` itératif).
- [ ] **Step 4: Garde-fou JSON** — pour chaque classe `@Serializable` du projet, lister les noms de propriétés (`grep -A2 'var \|val ' <fichier>`) et les comparer au baseline (lancer `SaveRoundTripTest` et `GdxJsonParityTest`, ajouter au besoin un test qui sérialise un `Profile` de référence et compare l'ensemble des clés JSON écrites à une liste de clés attendues figée dans le test avant la bascule). Run: `./gradlew :app:test` → PASS.
- [ ] **Step 5: Vérifier les compteurs** — `@JvmField` → 0 ; `fun get[A-Z]` dans `interactions/`+`map/` → 0 ou justifié fichier par fichier ; `grep -rn 'm[A-Z]' app/src/main --include='*.kt' -l` ne liste plus que les `private` survivants documentés.
- [ ] **Step 6: Smoke test** complet (menu → partie → coffre → portail → sauvegarde → chargement) + `assembleDebug`.
- [ ] **Step 7: Commit** — `"Vague 10 (8/N) : IInteraction/IMapRendable en propriétés — chute des @JvmField, des accesseurs et des mXxx"`.

### Task 9 (C2): Resserrage de nullabilité — cible `!!` < 250

**Files (par ordre de densité de `!!`, une session par fichier) :**
- Modify: `interactions/Interaction.kt` (65) → `map/GameMap.kt` (54) → `entity/systems/CollisionObstacleSystem.kt` (23) → `interactions/InteractionPortal.kt` (22) → `interactions/InteractionChest.kt` (20) → `map/MapAndSpritesRenderer2.kt` (19) → `interactions/InteractionFactory.kt` (19) → reste à l'avise.
- Modify en support: `interactions/InteractionDef.kt` (`type: String?` → `String` avec `""` par défaut **seulement si** le test de parité JSON passe : le défaut change la lecture des fichiers sans clé — sinon garder nullable et utiliser `when (def.type)` comme en tâche 1), constructeurs `Interaction`, `GameMap`.

**Interfaces:**
- Produces: paramètres de constructeurs et propriétés qui passent non-null quand tous les chemins d'appel le garantissent (`aMap: GameMap` de `Interaction` si le héros et les monstres passent toujours non-null — **vérifier les appelants avant**), `val type = def.type ?: return null` en tête de méthode à la place des `!!` répétés, `requireNotNull(...) { message }` aux frontières. **Interdit** : `lateinit` sur une propriété exposée par une interface publique non-null (piège d'initialisation).

- [ ] **Step 1: Par fichier** — lister chaque `!!` restant, le classer : (a) prouvé non-null par le constructeur → rendre la source non-null ; (b) « pas encore initialisé » → `lateinit` (interne) ou réorganisation ; (c) réellement optionnel → `?.`/`?:` avec comportement identique ou consciously amélioré (le dire en commentaire).
- [ ] **Step 2: `./gradlew :app:test`** vert après **chaque** fichier, commit par fichier : `"Vague 10 (9.x/N) : nullabilité — Interaction (-25 !!)"` etc.
- [ ] **Step 3: Finir sous la cible** — compteur global `!!` < 250, le chiffre exact va dans le Journal.

### Task 10 (C3): Challenges en types scellés

**Files:**
- Modify: `gui/challenge/ChallengeUI.kt` (dispatch `if/else if` ou `when` non exhaustif sur les types de défi), `gui/challenge/Challenge*.kt` (8 classes)
- Create éventuellement: `gui/challenge/ChallengeKind.kt` (si le sélecteur vit aujourd'hui dans des constantes chaîne).

**Interfaces:**
- Produces: `sealed interface ChallengeKind` (ou `sealed class ChallengeUI` si l'arborescence s'y prête mieux après lecture) avec les 8 implémentations en `object`/`class` filles ; le point de création passe par un `when (kind)` **exhaustif** — la compilation devient la preuve que tous les défis sont câblés.

- [ ] **Step 1: Lire ChallengeUI + ses 8 appelants** et décider sealed-interface-vs-sealed-class ; l'écrire dans le commentaire de tête.
- [ ] **Step 2: Introduire le type scellé et le `when` exhaustif** ; supprimer les branches `else` devenues inutiles.
- [ ] **Step 3: Vérifier** — `./gradlew :app:test :app:assembleDebug` ; smoke test : ouvrir un défi de chaque famille accessible depuis la carte de démo. Commit — `"Vague 10 (10/N) : défis en sealed interface, dispatch exhaustif"`.

---

## Suites non planifiées (pistes, à re-planifier séparément)

- `sealed` pour les 9 sous-classes d'`Interaction` et pour `InteractionEvent`/les 7 interfaces `I…Listener` (subscription typée façon flux — éventuellement Kotlix plutôt que coroutines).
- Migration des dernières lectures **gdx Json** (`InteractionDef`, `SessionValue`, `GameSession`) vers kotlinx.serialization + `@SerialName`, puis suppression de `GdxJsonParityTest`.
- Outillage : ktlint/detekt en CI avec un jeu de règles progressif (commencer par `no-consecutive-blank-lines`, `optional-unit`, `unused-import`).
- Artefacts `ktx-*` de libGDX (DSL scene2d pour `MainHUD`/`DialogTable`, `ktx-ashley`).
- Les `!!` restants (< 250 en sortie de C2) : cible long terme < 50.
- `Profile`/`GameDialogStep`/`ItemCombinaison` : `ArrayList` → `MutableList` (le commentaire de `Profile` attend explicitement la preuve — `arrayListSerialisesLikeAList` la fournit déjà — à refaire vague par vague avec `SaveRoundTripTest`).
- Centralisation `Disposable` : les écrans et `MyGame` chaînent les `dispose()` à la main → liste de `Disposable` (ou extensions `use`) pour un `dispose()` sans oubli.

## Journal d'avancement

| Tâche | Statut | Compteurs après tâche (`!!` / `@JvmField` / `fun getX` / `getInstance`) | Notes |
|---|---|---|---|
| 1 InteractionFactory | ⬜ | | |
| 2 Tris Kotlin | ⬜ | | |
| 3 Hashtable | ⬜ | | |
| 4 MapTownPortalInfo | ⬜ | | |
| 5 ListenerList | ⬜ | | |
| 6 Singletons → object | ⬜ | | |
| 7 MyGame | ⬜ | | |
| 8 C1 propriétés | ⬜ | | |
| 9 C2 nullabilité | ⬜ | | |
| 10 C3 sealed | ⬜ | | |
