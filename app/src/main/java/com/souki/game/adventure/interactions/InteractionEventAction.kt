package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// An action and the set of events that must all have fired for it to run.
//
// No @JvmField: it existed for Interaction's direct field reads while that class was Java. The property
// names are the JSON keys and must not be renamed, but the annotation is not what binds them — measured,
// kotlinx writes the same JSON with or without it. This class is read out of data/interactions/*.json and
// never written to a save, so a key drift would show up in GdxJsonParityTest, not in a player's progress.
@Serializable
class InteractionEventAction {

    var action: InteractionActionType? = null

    var inputEvents: ArrayList<InteractionEvent>? = null
}
