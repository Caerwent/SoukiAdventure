package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 02/04/2017.
 */

// What an interaction does when one of its quests changes state: the questActions array of a
// data/interactions/*_interactions_mapping.json entry.
//
// @JvmField stayed from when Interaction read questAction.questId, questAction.questState and
// questAction.action as fields; Interaction is Kotlin since wave 6b, so the annotation no longer guards a
// field access. It stays because these objects are serialised and the property name is the JSON key, so
// the annotation is only removable together with a re-check that kotlinx still writes the same keys — the
// same reasoning recorded for InteractionEventAction. QuestState is left unannotated: kotlinx serialises
// an enum by name, exactly as gdx did, and the data quotes the names ("questState": "NOT_COMPLETED").
@Serializable
class InteractionQuestAction {

    enum class QuestState {
        NOT_ACTIVATED,
        NOT_COMPLETED,
        COMPLETED,
        FINISHED
    }

    @JvmField
    var questId: String? = null

    @JvmField
    var questState: QuestState? = null

    @JvmField
    var action: InteractionActionType? = null
}
