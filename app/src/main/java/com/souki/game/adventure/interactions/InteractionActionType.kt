package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 01/05/2017.
 */

// The "action" of an eventsAction entry: what to do, and with what argument.
//
// @Serializable, so kotlinx generates the serializer and binds JSON fields by property name —
// which is why the property names below are load-bearing, see the next paragraph.
//
// The property names are the JSON keys and must not be renamed; the annotation never influenced which key
// kotlinx wrote (measured), and Interaction reads action.type, action.value and action.stopPropagation
// through the accessors. stopPropagation is only ever set by mines5_1_interactions_mapping.json data.
@Serializable
class InteractionActionType {

    enum class ActionType {
        DIALOG,
        SET_STATE,
        WAKEUP,
        SLEEP,
        OPEN,
        CLOSE,
        REMOVED,
        LAUNCH_EFFECT,
        ACTIVATE_QUEST,
        SET_PATH,
        SET_PATH_REVERSE,
        SET_LIGHT,
        REMOVE_LIGHT
    }

    var type: ActionType? = null

    var value: String? = null

    var stopPropagation: Boolean = false
}
