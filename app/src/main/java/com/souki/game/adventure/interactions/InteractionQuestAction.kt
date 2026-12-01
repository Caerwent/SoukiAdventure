package com.souki.game.adventure.interactions

import kotlinx.serialization.Serializable

/**
 * Created by vincent on 02/04/2017.
 */

// What an interaction does when one of its quests changes state: the questActions array of a
// data/interactions/*_interactions_mapping.json entry.
//
// No @JvmField: it stayed from when Interaction read questAction.questId, questAction.questState and
// questAction.action as fields while that class was Java. The property names are the JSON keys and stay
// as they are; the annotation is not what binds them (measured — same JSON either way). QuestState is left
// unannotated: kotlinx serialises an enum by name, exactly as gdx did, and the data quotes the names
// ("questState": "NOT_COMPLETED").
@Serializable
class InteractionQuestAction {

    enum class QuestState {
        NOT_ACTIVATED,
        NOT_COMPLETED,
        COMPLETED,
        FINISHED
    }

    var questId: String? = null

    var questState: QuestState? = null

    var action: InteractionActionType? = null
}
