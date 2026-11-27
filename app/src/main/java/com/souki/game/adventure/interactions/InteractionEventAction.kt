package com.souki.game.adventure.interactions

import com.souki.game.adventure.serialization.InteractionActionTypeSerializer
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

    // InteractionActionType is still a Java class, so there is no generated serializer for the plugin to
    // find; InteractionActionTypeSerializer reads it by field name, as gdx did. Delete the annotation
    // when that class becomes Kotlin.
    @JvmField
    @Serializable(with = InteractionActionTypeSerializer::class)
    var action: InteractionActionType? = null

    @JvmField
    var inputEvents: ArrayList<InteractionEvent>? = null
}
