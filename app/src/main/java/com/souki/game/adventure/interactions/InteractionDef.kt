package com.souki.game.adventure.interactions

import com.souki.game.adventure.serialization.FlexBooleanSerializer
import com.souki.game.adventure.serialization.PropertiesMapSerializer
import kotlinx.serialization.Serializable

/**
 * Created by vincent on 08/02/2017.
 */

// The template of one kind of interaction, read from data/interactions/<template>.json by
// InteractionFactory. One instance is shared by every interaction of that kind on a map.
//
// Every field is @JvmField: Interaction (still Java) reads them directly — mDef.isRendable,
// mDef.atlas, mDef.states, aDef.persistence, aDef.eventsAction — and a Kotlin property would hide
// them behind accessors those call sites cannot see. kotlinx reads the field itself.
//
// The properties carry the JSON names and no @SerialName, because gdx resolved a JSON key against the
// *field* name; see Chest for the bug that naming them mType/mAtlas caused.
//
// The three booleans are quoted in all 69 def files ("isClickable": "false", "isRendable": "true",
// "isMovable": "false") — template.json, monster_slime.json, interaction_null.json — so they take
// FlexBooleanSerializer. "isPersistent" also appears in template.json but is not a field of this class:
// it is one of the unknown keys GameJson ignores, and InteractionDef declares "persistence" instead.
//
// states is an ArrayList rather than a MutableList because Interaction iterates mDef.states and
// InteractionActivator calls mDef.states.get(1); MutableList erases to java.util.List, which has no
// get() overload that javac accepts against the callers' declarations.
@Serializable
class InteractionDef {

    @JvmField
    var type: String? = null

    @JvmField
    var atlas: String? = null

    @JvmField
    var persistence: IInteraction.Persistence? = null

    @JvmField
    var defaultState: String? = null

    @JvmField
    @Serializable(with = FlexBooleanSerializer::class)
    var isClickable: Boolean = false

    @JvmField
    @Serializable(with = FlexBooleanSerializer::class)
    var isRendable: Boolean = false

    @JvmField
    @Serializable(with = FlexBooleanSerializer::class)
    var isMovable: Boolean = false

    @JvmField
    var states: ArrayList<InteractionState>? = null

    @JvmField
    var eventsAction: ArrayList<InteractionEventAction>? = null

    @JvmField
    var outputEvents: ArrayList<InteractionEvent>? = null

    // HashMap — kotlin.collections.HashMap, and specifically NOT java.util.HashMap. Adding
    // `import java.util.HashMap` here silently broke gdx: Kotlin erases that type to its raw form in a
    // public signature (the same reason it warns about a java.util.List property), so
    // com.badlogic.gdx.utils.Json reads the field's generic type as a raw HashMap and refuses to bind an
    // object onto it — "Unable to convert value to required type: hasCollisionWhenOpen: true
    // (java.lang.Object)", which is exactly what every barrier_wood_* / obstacle_* template hit.
    // kotlin.collections.HashMap maps to java.util.HashMap without erasing, which is what the raw
    // `public HashMap properties` of the Java class effectively was.
    //
    // It cannot be MutableMap either: Interaction.java does `mProperties = aDef.properties` into its own
    // raw HashMap field, and javac will not narrow java.util.Map back down to HashMap. javac is fine with
    // this declaration — InteractionMonsterFireballGenerator's `mapping.properties = new HashMap()` and
    // the raw assignment both still compile untouched.
    //
    // Values keep the runtime types gdx gave them (PropertiesMapSerializer), because each use site casts:
    // (Float) get("ZIndex"), (Boolean) get("hasLight"), (String) get("startState"). It stays nullable
    // because Interaction falls back to a fresh map when it is null, which is what the ~30 template files
    // with no "properties" key produced before.
    @JvmField
    @Serializable(with = PropertiesMapSerializer::class)
    var properties: HashMap<String, Any?>? = null
}
