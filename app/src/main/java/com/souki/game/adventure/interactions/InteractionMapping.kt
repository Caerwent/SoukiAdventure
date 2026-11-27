package com.souki.game.adventure.interactions

import com.souki.game.adventure.serialization.PropertiesMapSerializer
import kotlinx.serialization.Serializable

/**
 * Created by vincent on 13/02/2017.
 */

// One entry of a data/interactions/<map>_interactions_mapping.json file: which template an object on a
// Tiled map uses, and what it overrides on that template.
//
// Every field is @JvmField. Interaction reads them directly (mId = aMapping.id, aMapping.persistence,
// aMapping.properties, aMapping.eventsAction, aMapping.outputEvents, aMapping.questActions), and two
// Java callers build one by hand and assign its fields:
// InteractionMonsterFireballGenerator.launchFireball() (mapping.persistence / id / template /
// properties = new HashMap()) and InteractionFactory.createInteractionHero().
//
// properties is MutableMap<String, Any?>?, which javac sees as java.util.Map — and `new HashMap()` is
// assignable to a Map, so the fireball generator still compiles without change. It stays nullable
// rather than defaulting to an empty map, because Interaction tests `aMapping.properties != null`
// before merging, and gdx left it null for the ~40 mapping files that carry no "properties" key.
//
// There is no @SerialName anywhere: gdx matched a JSON key against the field name, so the properties
// take those names, and Kotlin then generates getId()/getTemplate() for the Java callers that use them.
//
// The one key in the data this class does not declare is the stray "id" inside eventsAction of
// ortho_interactions_mapping.json ("id":"DIALOG", "value":...) — an unknown key for
// InteractionEventAction, which GameJson ignores exactly as gdx did with setIgnoreUnknownFields.
@Serializable
class InteractionMapping {

    @JvmField
    var id: String? = null

    @JvmField
    var template: String? = null

    @JvmField
    var persistence: IInteraction.Persistence? = null

    @JvmField
    var eventsAction: ArrayList<InteractionEventAction>? = null

    @JvmField
    var outputEvents: ArrayList<InteractionEvent>? = null

    @JvmField
    var questActions: ArrayList<InteractionQuestAction>? = null

    // kotlin.collections.HashMap, NOT java.util.HashMap — importing java.util.HashMap makes Kotlin erase
    // the property type to a raw HashMap in its public signature, and gdx's Json reads that as a raw map
    // and throws "Unable to convert value to required type: isDefaultStart: true (java.lang.Object)" on
    // every mapping file with a "properties" object. See InteractionDef.properties for the full story.
    @JvmField
    @Serializable(with = PropertiesMapSerializer::class)
    var properties: HashMap<String, Any?>? = null
}
