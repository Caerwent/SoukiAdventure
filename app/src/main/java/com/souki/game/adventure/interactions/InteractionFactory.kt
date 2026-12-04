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
// Wave 10 dispatches with a when on the type string: same branch order and same subclasses as the
// original if/else chain, same `null` when nothing matches — but a missing or unknown "type" now logs
// and yields null instead of NPE-ing on def.type!! (see createInteractionInstance).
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
        // Wave 10: the Java if/else chain (translated literally through wave 9) became a when on the
        // type string, compared with == — String.compareTo(x) == 0 was the Java spelling of equality.
        // Branch order and constructor arguments are unchanged. One deliberate behaviour change: a
        // template with no "type" key used to NPE on def.type!!, and an unknown type fell through to
        // null silently. Both now log and yield null — a data error is diagnosable, and a map still
        // loads.
        return when (val type = def.type) {
            null -> unknownType(aMapping.template, def.type)
            "NULL" -> InteractionNull(def, x, y, aMapping, aProperties, aMap)
            "MONSTER1" -> InteractionMonster1(def, x, y, aMapping, aProperties, aMap)
            "MONSTER_GHOST1" -> InteractionMonsterGhost1(def, x, y, aMapping, aProperties, aMap)
            "MONSTER_SLIME" -> InteractionMonsterSlime(def, x, y, aMapping, aProperties, aMap)
            "MONSTER_TANK" -> InteractionMonsterTank(def, x, y, aMapping, aProperties, aMap)
            "ACTIVATOR1" -> InteractionActivator(def, x, y, aMapping, aProperties, aMap, InteractionActivator.MODE.NORMAL)
            "ACTIVATOR_PUSH_PULL" -> InteractionActivator(def, x, y, aMapping, aProperties, aMap, InteractionActivator.MODE.PUSH_PULL)
            "ACTIVATOR_PUSH_ONLY" -> InteractionActivator(def, x, y, aMapping, aProperties, aMap, InteractionActivator.MODE.PUSH_ONLY)
            "CHEST" -> InteractionChest(def, x, y, aMapping, aProperties, aMap)
            "PORTAL" -> InteractionPortal(def, x, y, aMapping, aProperties, aMap)
            "NPC" -> InteractionNPC(def, x, y, aMapping, aProperties, aMap)
            "OBSTACLE" -> InteractionObstacle(def, x, y, aMapping, aProperties, aMap)
            "CHALLENGE" -> InteractionChallenge(def, x, y, aMapping, aProperties, aMap)
            "WALKER" -> InteractionWalker(def, x, y, aMapping, aProperties, aMap)
            "MOVABLE" -> InteractionMovable(def, x, y, aMapping, aProperties, aMap)
            "FOLLOW_PATH_ACTIVATOR" -> InteractionFollowPathWithActivationBehavior(def, x, y, aMapping, aProperties, aMap)
            "TRIGGER" -> InteractionTrigger(def, x, y, aMapping, aProperties, aMap)
            "MONSTER_FIREBALL" -> InteractionMonsterFireball(def, x, y, aMapping, aProperties, aMap)
            "MONSTER_FIREBALL_GENERATOR" -> InteractionMonsterFireballGenerator(def, x, y, aMapping, aProperties, aMap)
            else -> unknownType(aMapping.template, type)
        }
    }

    private fun unknownType(template: String?, type: String?): IInteraction? {
        Gdx.app.log("InteractionFactory", "no interaction for template $template, type=$type")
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
