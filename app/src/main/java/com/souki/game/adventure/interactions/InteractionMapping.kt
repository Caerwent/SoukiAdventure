package com.souki.game.adventure.interactions

import com.souki.game.adventure.serialization.PropertiesMapSerializer
import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// One entry of a data/interactions/<map>_interactions_mapping.json file: which template an object on a
// Tiled map uses, and what it overrides on that template.
//
// The property names are the JSON keys: kotlinx binds a key to the property name, so nothing here may be
// renamed, and the annotation never influenced which key was written (measured). Interaction reads them
// (mId = aMapping.id, aMapping.persistence, aMapping.properties, aMapping.eventsAction,
// aMapping.outputEvents, aMapping.questActions), and InteractionFactory and the fireball generator build
// one by hand and assign the same properties.
//
// properties is MutableMap<String, Any?>?, which javac sees as java.util.Map — and `new HashMap()` is
// assignable to a Map, so the fireball generator still compiles without change. It stays nullable
// rather than defaulting to an empty map, because Interaction tests `aMapping.properties != null`
// before merging, and gdx left it null for the ~40 mapping files that carry no "properties" key.
//
// There is no @SerialName anywhere: gdx matched a JSON key against the field name, so the properties
// take those names, and Kotlin generates getId()/getTemplate() for the callers that use them.
//
// The one key in the data this class does not declare is the stray "id" inside eventsAction of
// ortho_interactions_mapping.json ("id":"DIALOG", "value":...) — an unknown key for
// InteractionEventAction, which GameJson ignores exactly as gdx did with setIgnoreUnknownFields.
@Serializable
class InteractionMapping {

    var id: String? = null

    var template: String? = null

    var persistence: IInteraction.Persistence? = null

    var eventsAction: ArrayList<InteractionEventAction>? = null

    var outputEvents: ArrayList<InteractionEvent>? = null

    var questActions: ArrayList<InteractionQuestAction>? = null

    // kotlin.collections.HashMap, NOT java.util.HashMap — importing java.util.HashMap makes Kotlin erase
    // the property type to a raw HashMap in its public signature, and gdx's Json reads that as a raw map
    // and throws "Unable to convert value to required type: isDefaultStart: true (java.lang.Object)" on
    // every mapping file with a "properties" object. See InteractionDef.properties for the full story.
    @Serializable(with = PropertiesMapSerializer::class)
    var properties: HashMap<String, Any?>? = null
}
