package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// An action and the set of events that must all have fired for it to run.
//
// Both fields keep their @JvmField. Interaction read eventAction.action and eventAction.inputEvents as
// fields when it was still Java; it is Kotlin since wave 6b and no .java file reads this class, so the
// annotation is no longer needed for field access. It stays deliberately: these objects go through
// kotlinx serialization, the property name is the JSON key, and PersistenceProvider discards a save it
// cannot read, so the annotation is only removable together with a re-check that kotlinx still writes the
// same keys. That re-check is tracked by the save-key regression test, and until it is done the fields
// stay exactly as they are.
@Serializable
class InteractionEventAction {

    @JvmField
    var action: InteractionActionType? = null

    @JvmField
    var inputEvents: ArrayList<InteractionEvent>? = null
}
