package com.souki.game.adventure.persistence

import com.badlogic.gdx.utils.Array
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestTask

// Everything that survives a process restart, persisted as save.json.
//
// The property names below are what kotlinx writes into the JSON, so renaming one silently strands
// that field in existing saves. They deliberately keep the Java accessor names rather than the old
// m-prefixed field names: callers all go through getSelectedEffect(), setGameMode() and friends, so a
// property named after the accessor keeps every Java caller compiling untouched. `locationProfile`
// follows the same rule, matching getLocationProfile()/setLocationProfile().
//
// The collection properties stay ArrayList rather than MutableList. That used to be forced: the Java
// callers read them into declared ArrayLists, and the last was MyGame doing
// `getAvailableEffects().add(...)` (MutableList erases to java.util.List, which has no add). Wave 8
// converted MyGame, so no caller needs ArrayList any more — but the type stays rather than switching to
// MutableList, because these are @Serializable and the swap touches the save shape. That change is wave
// 9's, done together with a re-run of SaveRoundTripTest (arrayListSerialisesLikeAList already shows
// ArrayList and MutableList write the same JSON array).
@Serializable
class Profile {

    @Serializable
    enum class GAME_MODE {
        MODE_NORMAL,
        MODE_FINAL,
        MODE_ENDED
    }

    @SerialName("maps")
    var mapProfiles: MutableMap<String, MapProfile> = mutableMapOf()

    var inventory: ArrayList<String> = arrayListOf()

    var foundScrolls: ArrayList<String> = arrayListOf()

    @SerialName("quests")
    var questProfiles: MutableMap<String, QuestProfile> = mutableMapOf()

    // Renamed from the old `location` field to match getLocationProfile()/setLocationProfile(), which
    // is what the Java callers use; the JSON key stays "location" via @SerialName.
    @SerialName("location")
    var locationProfile: LocationProfile = LocationProfile()

    var selectedEffect: Effect.Type? = null

    var availableEffects: ArrayList<Effect.Type> = arrayListOf()

    var persistentGameSession: GameSession = GameSession()

    var portalCheckpoints: ArrayList<String> = arrayListOf()

    var gameMode: GAME_MODE = GAME_MODE.MODE_NORMAL

    fun getMapProfile(aMapKey: String): MapProfile? = mapProfiles[aMapKey]

    fun updateMapProfile(aMapName: String, aMapProfile: MapProfile) {
        mapProfiles[aMapName] = aMapProfile
        PersistenceProvider.getInstance().saveMapProfile(aMapName, aMapProfile)
    }

    fun getQuestProfile(aQuestKey: String): QuestProfile? = questProfiles[aQuestKey]

    fun updateQuestProfile(aQuestKey: String, aQuest: Quest) {
        val questProfile = QuestProfile().apply {
            // Called with parentheses: on a Kotlin class `isActivated()` is just a function, so the
            // property-syntax read that worked while Quest was Java no longer resolves here.
            isActivated = aQuest.isActivated()
            isCompleted = aQuest.isCompleted()
            aQuest.tasks?.forEach { task ->
                tasks.add(QuestTaskProfile().apply {
                    id = task.id
                    isCompleted = task.isCompleted()
                })
            }
        }
        questProfiles[aQuestKey] = questProfile
        PersistenceProvider.getInstance().saveQuestProfile(aQuestKey, questProfile)
    }

    fun updateInventory(aInventory: Array<Item>) {
        inventory.clear()
        for (item in aInventory) {
            inventory.add(item.itemTypeID!!.name)
        }
        PersistenceProvider.getInstance().saveInventory(inventory)
    }

    fun updateFoundScrolls(aFoundScrolls: ArrayList<String>?) {
        if (aFoundScrolls !== foundScrolls) {
            foundScrolls.clear()
            aFoundScrolls?.let { foundScrolls.addAll(it) }
        }
        PersistenceProvider.getInstance().saveFoundScrolls(foundScrolls)
    }

    fun updateAvailableEffects(aEffectsList: ArrayList<Effect.Type>) {
        availableEffects = aEffectsList
        PersistenceProvider.getInstance().saveEffectsList(availableEffects)
    }

    fun updatePersistentGameSession(aGameSession: GameSession) {
        persistentGameSession = aGameSession
        PersistenceProvider.getInstance().saveGameSession(persistentGameSession)
    }

    fun updatePortalCheckpoints(aPortalCheckpoints: ArrayList<String>) {
        portalCheckpoints = aPortalCheckpoints
        PersistenceProvider.getInstance().savePortalCheckpoints(portalCheckpoints)
    }

    companion object {

        private var sProfile: Profile? = null

        // A function rather than a property, so the name is getInstance() on both sides of the
        // language boundary: a `val instance` would make Kotlin callers write `.instance` while the 40
        // existing Java callers keep using getInstance().
        @JvmStatic
        fun getInstance(): Profile {
            var profile = sProfile
            if (profile == null) {
                profile = PersistenceProvider.getInstance().loadProfile()
                sProfile = profile
                GameSession.createNewSession()
            }
            return profile
        }

        @JvmStatic
        @Synchronized
        fun newProfile() {
            val fresh = Profile()
            sProfile = fresh
            GameSession.createNewSession()
            PersistenceProvider.getInstance().save(fresh)
        }
    }
}
