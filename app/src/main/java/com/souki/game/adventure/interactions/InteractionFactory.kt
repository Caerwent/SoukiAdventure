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
import ktx.log.info

/**
 * Created by vincent on 08/02/2017.
 */

// Turns one data/interactions/<template>.json into the Interaction subclass its "type" names.
//
// Dispatch is a `when` on the type string. A missing or unknown "type" logs and yields null rather
// than failing (see createInteractionInstance).
object InteractionFactory {

    fun createInteractionHero(aMap: GameMap): InteractionHero {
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
        aMap: GameMap
    ): IInteraction? {
        if (aMapping == null) {
            return null
        }

        val def = loadDef(aMapping.template)
        // A `when` on the type string, compared with ==. Branch order and constructor arguments match
        // the class list below exactly. One deliberate behaviour choice: a template with no "type" key
        // and an unknown type both log and yield null — a data error is diagnosable, and a map still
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
        info("InteractionFactory") { "no interaction for template $template, type=$type" }
        return null
    }

    // A template file is one JSON object, not an array, so the DTO's own serializer is enough. GameJson
    // is a single shared instance used for every map (ignoreUnknownKeys is on, and template.json's
    // "isPersistent" is one of the keys it has to swallow).
    //
    // The template filename is concatenated without a separator check, as it was: aMapping.template
    // already carries ".json" in every mapping file and in both hand-built mappings.
    private fun loadDef(template: String?): InteractionDef =
        GameJson.decodeFromString(
            InteractionDef.serializer(),
            Gdx.files.internal("data/interactions/" + template).readUtf8()
        )
}
