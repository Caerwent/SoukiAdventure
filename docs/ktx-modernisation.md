# Moderniser le code avec KTX

Le code vient de passer de Java a Kotlin, mais c'est du Java traduit : les idiomes
libGDX (ComponentMapper, Gdx.app.log, Family, getComponent, MapProperties, anonymous
ClickListener) sont restes verbaux. KTX (io.github.libktx) est la surcouche Kotlin de
libGDX faite exactement pour cette etape.

## 1. Contrainte de version a trancher d'abord

- Projet : libGDX 1.13.5, Kotlin 2.4.10 (via AGP 9.4.1), kotlinx.serialization 1.13.0,
  Ashley 1.7.4, module unique :app, Android uniquement.
- Derniere release KTX publiee : 1.13.1-rc1, compilee contre libGDX 1.13.1 et Kotlin
  2.1.10. Aucun build KTX pour libGDX 1.13.5 n'existe sur Maven Central.

Decision proposee : tenter KTX 1.13.1-rc1 avec libGDX 1.13.5 tel quel. Les modules
concernes (log, collections, ashley, math, actors, tiled) ne dependent pas des
correctifs 1.13.2 a 1.13.5, la compatibilite binaire devrait tenir. A valider par un run
sur emulateur : les tests JVM existants ne couvrent pas le rendu. Sinon, retrograder
libGDX a 1.13.1 et relancer refreshGdxNatives.

Notes :
- Kotlin 2.4 consomme sans probleme une librairie compilee en 2.1 (metadata retrocompatible).
- KTX est versionne "-rc" mais considere pret pour la production par son projet (suite
  de tests complete, licence CC0).
- KTX est du Kotlin/JVM pur : aucun impact sur les .so de src/main/jniLibs.

## 2. Ce que KTX apporte, module par module, mesure dans le code

Comptages dans app/src/main (Kotlin uniquement).

| Module | Etat actuel | Apport KTX |
|---|---|---|
| ktx-log | 40 appels Gdx.app.log/error/debug, un champ TAG = X::class.java.simpleName par classe | info { } / error { } inlines, tag par defaut, message evalue seulement si le niveau est actif. Supprime les champs TAG et la concatenation systematique |
| ktx-ashley | 12 ComponentMapper.getFor(X::class.java), 57 getComponent(X::class.java), 15 Family.all(...).get(), 5 EntitySystem/IteratingSystem | operateur engine[X::class] pour les systemes, entity += composant, entity.get<T>() reifie, Mapper en companion object des composants, DSL engine { } |
| ktx-collections | 57 declarations/uses de com.badlogic.gdx.utils.Array, 9 ObjectMap/IntMap | operateurs [], +=, forEach/first/map/associate sur Array gdx (le type gdx reste, indispensable pour Ashley/Scene2D), isNotEmpty avec contrats |
| ktx-math | 60 Vector2(...), + 120 Vector2s dans le code de collision/chemin | operateurs + - * /= sur Vector2, destructuration (x, y) = v, vec4/vec2, lerp et random sur ranges. Remplace les temporaires Vector2() declares hors boucle (voir ShapeUtils, PathHero) |
| ktx-tiled | 14 get("cle", Type::class.java) dans GameMap, + MapProperties parseme a la main dans les interactions | property<T>() / propertyOrNull<T>() et operateur [] sur MapObject/TiledMap : enleve le passage explicite du Class |
| ktx-actors | 34 anonymous ClickListener/GestureListener/InputListener | onTouchDown { } / onClicked { } / onTouchUp { } inlines. Remplace les anonymous objects de SettingsScreen, MainHUD, InventoryTable |
| ktx-graphics | 8 paires batch.begin()/batch.end() | batch.use { } (avec camera optionnelle) : plus de desequilibre possible |
| ktx-app | 5 ecrans implements Screen, MyGame implements ApplicationListener, 26 methodes vides | interfaces a methodes par defaut : implementer seulement ce qui sert. clearScreen(...). KtxGame/KtxScreen. Attention : MyGame gere son propre cycle (voir le commentaire sur AndroidApplication.exit), a verifier avant de switcher |
| ktx-assets | AssetsUtility encapsule deja AssetManager (bon etat) | utile seulement pour le chargement asynchrone (assets-async + ktx-async, coroutines) ; a evaluer plus tard, pas un gain immediat |

Non retenu (pas de correspondance dans le code) : ktx-box2d (le "box2d" du projet est du
Collision/Shape maison, pas le moteur Box2D), ktx-json (le projet est passe a
kotlinx.serialization), ktx-vis / ktx-style (Skin charge depuis un atlas, pas de Skin DSL),
ktx-inject, ktx-script, ktx-ai, ktx-artemis, ktx-freetype.

## 3. Orden de passage propose (du plus sur, plus rentable, au plus risque)

Phase A - sans risque, gain de lisibilite immediat, aucun changement de comportement :
1. ktx-log partout. Suppression mecanique des champs TAG. Attention : le tag par defaut
   KTX n'est pas identique au TAG actuel ; les gens qui filtrent logcat par tag s'y
   habitent, sinon passer un tag explicite.
2. ktx-tiled dans GameMap : les 14 extractions de proprietes.
3. ktx-math : operateurs sur Vector2 dans ShapeUtils, PathHero, MovementSystem, les
   collisions. Supprime les temporaires devenus inutiles.
4. ktx-collections : operateurs sur les Array gdx (boucles for (i in 0 until size) ->
   forEach/for-each natif la ou la semantique d'index n'est pas requise).

Phase B - structurel, a faire un fichier a la fois, avec verification compile + run :
5. ktx-ashley : Mapper en companion object des composants ; supprimer les 12
   ComponentMapper.getFor et les getComponent repetes ; engine[MovementSystem::class].
   C'est le changement le plus visible du code ECS (9 fichiers).
6. ktx-actors : les listeners de Scene2D (SettingsScreen, MainHUD, InventoryTable,
   EffectsPanel, challenge/*).
7. ktx-graphics : batch.use { } dans MapAndSpritesRenderer2, ItemInteraction, PathRenderSystem.

Phase C - optionnel, plus tard, a evaluer separement :
8. ktx-app : KtxScreen/KtxGame pour les ecrans. Benefit modeste, touche au cycle de vie
   (le commentaire sur AndroidApplication.exit dans AndroidLauncher montre que ce cycle
   est delicat). A ne pas faire sans retester le demarrage/l'extinction.
9. ktx-assets-async + ktx-async : chargement asynchrone des assets par coroutines.
   Chantier a part (LoadingScreen, AssetsUtility, ordering de dependances atlas/Tiled).
   Gain reel (chargement non bloquant) mais le plus gros effort.

### Realisation de la phase C (item 8, 2026-12-28)

- Les 5 ecrans etendent ktx.app.KtxScreen (interface a methodes par defaut) : les
  stubs vides pause()/resume() disparaissent (11 lignes). resize() de GameScreen
  garde son override = Unit : son commentaire explique pourquoi la rotation n'a
  rien a faire ici (le bound de l'iris est recalcule chaque frame).
- MyGame reste un Game() brut, pas KtxGame : ses transitions sont differees
  (screenRequested applique dans render, GameScreen recree a chaque carte) et ne
  correspondent pas au screenMap persistant de KtxGame. Le risque cycle de vie
  (demarrage/extinction Android) n'est pas paye par le gain.
- Item 9 non commence : chantier a part, a decider separement.

### Realisation de la phase C (item 9, 2026-12-28)

- ktx-assets-async NON adopte : sa storage (AssetStorage) n'a pas de getter synchrone
  a la demande, et les 55 call sites d'AssetsUtility sont justement des getters
  synchrones paresseux (son/musique/atlas au premier usage). L'adopter signifierait
  reecrire le chargement de moities entieres du jeu (AudioManager, interactions,
  challenges) sans preuve de stabilité — le risque n'est pas paye.
- A la place, le gain vise (chargement non bloquant) est obtenu avec la fenetre
  existante : MyGame met la TMX de la carte cible en file (preloadMapAsset) a la
  demande de transition, et LoadingScreen — a l'ecran pendant la seconde de
  transition d'iris — la pompe via AssetManager.update() frame par frame. Quand
  GameMap se construit, loadMapAsset prend son chemin rapide isLoaded : plus d'IO
  fichier ni de parsing TMX sur la frame bloquante.
- Reste synchrone (documente) : la construction GameMap elle-meme (bodies Box2D,
  entites), les atlas d'interactions, et la toute premiere carte (chargee dans le
  click, aucun frame de pompage possible avant).

## 4. Risques et garde-fous

- Binarity : valider chaque module KTX par un run sur emulateur avant d'enchainer ;
  sauvegarder un commit par module.
- Les commentaires techniques recents (invariants, aliasing, quirks de serialisation)
  restent vrais apres passage a KTX : les garder, ne pas les reecrire en idiomatique
  qui masquerait la contrainte.
- ktx-math : les operateurs + - * retournent de nouvelles instances (allocation). Dans
  les boucles de rendu/collision chaudes (ShapeUtils, MapAndSpritesRenderer2), preferer
  les += *= mutants ou garder le code actuel. Ne pas remplacer mecaniquement.
- Ne pas toucher aux noms d'API pins par la serialisation ou les tests (getChest,
  getMapAsset, etc.) : KTX ne les concerne pas, mais une modernisation trop zelee le ferait.
- gdx Array reste le type de retour de beaucoup d'APIs (Ashley ImmutableArray, Scene2D).
  ktx-collections ajoute des operateurs, ne remplace pas le type. Les passages a
  List/Array kotlin doivent rester justifies (c'est deja le cas des commentaires actuels).
