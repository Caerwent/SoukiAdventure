package com.souki.game.adventure.interactions

import com.souki.game.adventure.serialization.InteractionActionTypeSerializer
import kotlinx.serialization.Serializable

/**
 * Created by vincent on 02/04/2017.
 */

// What an interaction does when one of its quests changes state: the questActions array of a
// data/interactions/*_interactions_mapping.json entry.
//
// @JvmField because Interaction (still Java) reads questAction.questId, questAction.questState and
// questAction.action directly. QuestState is left unannotated: kotlinx serialises an enum by name,
// exactly as gdx did, and the data quotes the names ("questState": "NOT_COMPLETED").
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

    // Still a Java class, hence the explicit serializer (see InteractionEventAction).
    @JvmField
    @Serializable(with = InteractionActionTypeSerializer::class)
    var action: InteractionActionType? = null
}
