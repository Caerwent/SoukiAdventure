package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// An action and the set of events that must all have fired for it to run.
//
// The property names are the JSON keys and must not be renamed — kotlinx binds a key to the property
// name, and Interaction reads action and inputEvents through the accessors. This class is read out of
// data/interactions/*.json and never written to a save, so a key drift would show up in GdxJsonParityTest,
// not in a player's progress.
@Serializable
class InteractionEventAction {

    var action: InteractionActionType? = null

    var inputEvents: ArrayList<InteractionEvent>? = null
}
