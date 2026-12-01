package com.souki.game.adventure.interactions

import com.souki.game.adventure.serialization.FlexBooleanSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Created by vincent on 13/02/2017.
 */

// One event an interaction emits (outputEvents) or waits for (the inputEvents of an
// InteractionEventAction). Read from data/interactions/, and also built in code by Interaction,
// DialogTable, ChallengeUI, InteractionFollowPath and PathMap.
//
// The four telescoping Java constructors collapse into one with defaults. Their parameter order was
// (sourceId, type, value, isNotValue, isPersistent, isVolatile) and every existing caller — Java and
// Kotlin — used the three-argument form only, so 3/4/5/6 arguments all still resolve, in the same
// order, from the same call sites.
//
// Note that the Java 5-argument constructor assigned isNotValue and isPersistent but *not* isVolatile,
// which stayed false. The defaults reproduce that exactly: an omitted isVolatile is false.
//
// `type` stays a String even though EventType exists: the callers pass EventType.X.name and the JSON
// carries a string, so making it an enum would change what the JSON has to say. EventType is left
// unannotated — kotlinx writes enums by name, which is what gdx did.
//
// @JvmOverloads used to be what put the four Java constructors back for the eight sites that wrote the
// three-argument form. Wave 7 took the last of them (DialogTable, ChallengeUI), and no .java file
// mentions this class any more, so neither annotation guards a Java access any longer. @JvmOverloads is
// gone. @JvmField was gone too until it was briefly reinstated on the theory that kotlinx might bind keys
// differently without a backing Java field — that theory is wrong, measured directly: the same JSON comes
// out with and without the annotation. The property *names* are what bind to the JSON, and this class is
// only ever read out of data/interactions/*.json, never written to a save. GdxJsonParityTest is the oracle
// that would notice a key drift.
//
// isPersistent and isVolatile are quoted in most of the data ("isPersistent": "true" in template.json
// — where it is an unknown key for InteractionDef, but "isPersistent":"true" on an outputEvents entry
// in caves1_interactions_mapping.json — and "isVolatile": "true" in village_interactions_mapping.json)
// but bare in five mapping files ("isPersistent":true in caves3, caves5, elves_forest2, elves_forest7,
// mines5_4). FlexBooleanSerializer takes both; a plain Boolean would throw on the quoted ones.
// isNotValue is bare in 19 files and quoted in 2 ("isNotValue": "true",
// elves_forest2_interactions_mapping.json), so it too takes the Flex serializer.
@Serializable
class InteractionEvent @JvmOverloads constructor(

    var sourceId: String? = null,

    var type: String? = null,

    var value: String? = null,

    @Serializable(with = FlexBooleanSerializer::class)
    var isNotValue: Boolean = false,

    @Serializable(with = FlexBooleanSerializer::class)
    var isPersistent: Boolean = false,

    @Serializable(with = FlexBooleanSerializer::class)
    var isVolatile: Boolean = false
) {

    companion object {
        const val THIS = "THIS"
    }

    enum class EventType {
        STATE,
        END_STATE,
        DIALOG,
        EFFECT_START,
        EFFECT_STOP,
        CHALLENGE_COMPLETED,
        END_PATH,
        START_PATH,
        COLLISION
    }

    // Runtime-only bookkeeping of whether an expected event has fired yet; Interaction drives it
    // through isPerformed()/setPerformed() and those keep their Java names.
    @Transient
    private var mIsPerformed: Boolean = false

    fun isPerformed(): Boolean = mIsPerformed

    fun setPerformed(isPerformed: Boolean) {
        mIsPerformed = isPerformed
    }

    fun clone(): InteractionEvent {
        return InteractionEvent(sourceId, type, value, isNotValue, isPersistent, isVolatile)
    }
}
