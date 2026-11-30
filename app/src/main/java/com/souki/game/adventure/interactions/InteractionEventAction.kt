package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// An action and the set of events that must all have fired for it to run.
//
// Both fields are @JvmField: Interaction (still Java) reads eventAction.action, eventAction.inputEvents
// and action.inputEvents directly, and iterates inputEvents as an ArrayList.
@Serializable
class InteractionEventAction {

    @JvmField
    var action: InteractionActionType? = null

    @JvmField
    var inputEvents: ArrayList<InteractionEvent>? = null
}
