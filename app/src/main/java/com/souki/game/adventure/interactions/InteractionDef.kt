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
// The property names are the JSON keys: kotlinx binds a key to the property name, so nothing here may be
// renamed. The annotation does not influence which key is written (measured), and Interaction reaches
// these through the generated accessors — def.isRendable, def.atlas, def.states, aDef.persistence,
// aDef.eventsAction.
//
// The properties carry the JSON names and no @SerialName, because gdx resolved a JSON key against the
// *field* name; see Chest for the bug that renaming the *fields* (mType/mAtlas to type/atlas) caused —
// the JSON keys themselves never changed.
//
// The three booleans are quoted in all 69 def files ("isClickable": "false", "isRendable": "true",
// "isMovable": "false") — template.json, monster_slime.json, interaction_null.json — so they take
// FlexBooleanSerializer. "isPersistent" also appears in template.json but is not a field of this class:
// it is one of the unknown keys GameJson ignores, and InteractionDef declares "persistence" instead.
//
// states is an ArrayList rather than a MutableList because Interaction iterates def.states and
// InteractionActivator calls def.states.get(1); MutableList erases to java.util.List, which has no
// get() overload that javac accepts against the callers' declarations.
@Serializable
class InteractionDef {

    var type: String? = null

    var atlas: String? = null

    var persistence: IInteraction.Persistence? = null

    var defaultState: String? = null

    @Serializable(with = FlexBooleanSerializer::class)
    var isClickable: Boolean = false

    @Serializable(with = FlexBooleanSerializer::class)
    var isRendable: Boolean = false

    @Serializable(with = FlexBooleanSerializer::class)
    var isMovable: Boolean = false

    var states: ArrayList<InteractionState>? = null

    var eventsAction: ArrayList<InteractionEventAction>? = null

    var outputEvents: ArrayList<InteractionEvent>? = null

    // HashMap — kotlin.collections.HashMap, and specifically NOT java.util.HashMap. Adding
    // `import java.util.HashMap` here silently broke gdx: Kotlin erases that type to its raw form in a
    // public signature (the same reason it warns about a java.util.List property), so
    // com.badlogic.gdx.utils.Json reads the field's generic type as a raw HashMap and refuses to bind an
    // object onto it — "Unable to convert value to required type: hasCollisionWhenOpen: true
    // (java.lang.Object)", which is exactly what every barrier_wood_* / obstacle_* template hit.
    // It cannot be MutableMap either: Interaction's constructor does `properties = aDef.properties` into
    // its own HashMap field, and the narrow type is what that assignment wants.
    // kotlin.collections.HashMap maps to java.util.HashMap without erasing, which is what the raw
    // `public HashMap properties` of the Java class effectively was.
    //
    // Values keep the runtime types gdx gave them (PropertiesMapSerializer), because each use site casts:
    // (Float) get("ZIndex"), (Boolean) get("hasLight"), (String) get("startState"). It stays nullable
    // because Interaction falls back to a fresh map when it is null, which is what the ~30 template files
    // with no "properties" key produced before.
    @Serializable(with = PropertiesMapSerializer::class)
    var properties: HashMap<String, Any?>? = null
}
