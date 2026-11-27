package com.souki.game.adventure.events

import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestTask

/**
 * Created by vincent on 13/01/2017.
 */

interface IQuestListener {
    fun onQuestActivated(aQuest: Quest?)
    fun onQuestCompleted(aQuest: Quest?)
    fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?)
}
