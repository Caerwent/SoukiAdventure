package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// An action and the set of events that must all have fired for it to run.
//
// Both fields stayed @JvmField: Interaction read eventAction.action and eventAction.inputEvents as
// fields when it was still Java. It is Kotlin since wave 6b and no .java file reads this class, so the
// annotation is no longer load-bearing — it and the ArrayList both stay for wave 9 to drop together,
// after re-checking that kotlinx still writes the same keys.
@Serializable
class InteractionEventAction {

    @JvmField
    var action: InteractionActionType? = null

    @JvmField
    var inputEvents: ArrayList<InteractionEvent>? = null
}
