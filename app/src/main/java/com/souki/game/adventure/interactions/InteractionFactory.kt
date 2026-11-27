package com.souki.game.adventure.interactions

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.interactions.monsters.InteractionMonster1
import com.souki.game.adventure.interactions.monsters.InteractionMonsterFireball
import com.souki.game.adventure.interactions.monsters.InteractionMonsterFireballGenerator
import com.souki.game.adventure.interactions.monsters.InteractionMonsterGhost1
import com.souki.game.adventure.interactions.monsters.InteractionMonsterSlime
import com.souki.game.adventure.interactions.monsters.InteractionMonsterTank
import com.souki.game.adventure.interactions.monsters.InteractionMovable
import com.souki.game.adventure.interactions.monsters.InteractionWalker
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.serialization.GameJson
import com.souki.game.adventure.serialization.readUtf8

/**
 * Created by vincent on 08/02/2017.
 */

// Turns one data/interactions/<template>.json into the Interaction subclass its "type" names.
//
// The if/else chain is translated literally: same order, same types, same `null` when nothing matches,
// and the same `def.type.compareTo(...)` — which NPEs on a template file with no "type" key, exactly as
// before.
class InteractionFactory {

    companion object {
        private val sInstance = InteractionFactory()

        @JvmStatic
        fun getInstance(): InteractionFactory {
            return sInstance
        }
    }

    fun createInteractionHero(aMap: GameMap?): InteractionHero {
        val mapping = InteractionMapping()
        mapping.template = "hero.json"
        mapping.id = "hero"
        val def = loadDef(mapping.template)
        return InteractionHero(def, 0f, 0f, mapping, null, aMap)
    }

    fun createInteractionInstance(
        x: Float,
        y: Float,
        aMapping: InteractionMapping?,
        aProperties: MapProperties?,
        aMap: GameMap?
    ): IInteraction? {
        if (aMapping == null) {
            return null
        }

        val def = loadDef(aMapping.template)
        if (def.type!!.compareTo("NULL") == 0) {
            return InteractionNull(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MONSTER1") == 0) {
            return InteractionMonster1(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MONSTER_GHOST1") == 0) {
            return InteractionMonsterGhost1(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MONSTER_SLIME") == 0) {
            return InteractionMonsterSlime(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MONSTER_TANK") == 0) {
            return InteractionMonsterTank(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("ACTIVATOR1") == 0) {
            return InteractionActivator(def, x, y, aMapping, aProperties, aMap, InteractionActivator.MODE.NORMAL)
        } else if (def.type!!.compareTo("ACTIVATOR_PUSH_PULL") == 0) {
            return InteractionActivator(def, x, y, aMapping, aProperties, aMap, InteractionActivator.MODE.PUSH_PULL)
        } else if (def.type!!.compareTo("ACTIVATOR_PUSH_ONLY") == 0) {
            return InteractionActivator(def, x, y, aMapping, aProperties, aMap, InteractionActivator.MODE.PUSH_ONLY)
        } else if (def.type!!.compareTo("CHEST") == 0) {
            return InteractionChest(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("PORTAL") == 0) {
            return InteractionPortal(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("NPC") == 0) {
            return InteractionNPC(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("OBSTACLE") == 0) {
            return InteractionObstacle(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("CHALLENGE") == 0) {
            return InteractionChallenge(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("WALKER") == 0) {
            return InteractionWalker(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MOVABLE") == 0) {
            return InteractionMovable(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("FOLLOW_PATH_ACTIVATOR") == 0) {
            return InteractionFollowPathWithActivationBehavior(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("TRIGGER") == 0) {
            return InteractionTrigger(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MONSTER_FIREBALL") == 0) {
            return InteractionMonsterFireball(def, x, y, aMapping, aProperties, aMap)
        } else if (def.type!!.compareTo("MONSTER_FIREBALL_GENERATOR") == 0) {
            return InteractionMonsterFireballGenerator(def, x, y, aMapping, aProperties, aMap)
        }
        return null
    }

    // A template file is one JSON object, not an array, so the DTO's own serializer is enough. The
    // Java version built a gdx Json with setIgnoreUnknownFields(true) once and reused it for every map;
    // GameJson is that same shared instance (ignoreUnknownKeys is on, and template.json's "isPersistent"
    // is one of the keys it has to swallow).
    //
    // The template filename is concatenated without a separator check, as it was: aMapping.template
    // already carries ".json" in every mapping file and in both hand-built mappings.
    private fun loadDef(template: String?): InteractionDef =
        GameJson.decodeFromString(
            InteractionDef.serializer(),
            Gdx.files.internal("data/interactions/" + template).readUtf8()
        )
}
