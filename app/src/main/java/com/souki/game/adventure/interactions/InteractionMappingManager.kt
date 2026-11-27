package com.souki.game.adventure.interactions

import com.badlogic.gdx.Gdx
import com.souki.game.adventure.serialization.GameJson
import com.souki.game.adventure.serialization.readUtf8
import kotlinx.serialization.builtins.ListSerializer

/**
 * Created by vincent on 13/02/2017.
 */

// Holds the interaction mappings of the map currently loaded; GameMap calls loadMappingFile() once per
// map and then getInterationMapping() (the typo is the published name) per Tiled object.
//
// The Java version read the file as ArrayList.class and pulled each entry out through
// Json.readValue(InteractionMapping.class, v). The file is a bare array, so kotlinx spells that same
// shape out as a ListSerializer over the element type — see DialogsManager for the same substitution.
//
// Note that mMappingList is never cleared between maps, exactly as before: a mapping id from a previous
// map stays reachable. Translated as-is rather than "fixed".
class InteractionMappingManager {

    private val mMappingList: HashMap<String?, InteractionMapping> = HashMap()

    fun loadMappingFile(aFilename: String?) {
        val list = GameJson.decodeFromString(
            ListSerializer(InteractionMapping.serializer()),
            Gdx.files.internal(aFilename).readUtf8()
        )
        for (mapping in list) {
            // HashMap accepts a null key, which is what a mapping entry with no "id" gave gdx too.
            mMappingList.put(mapping.id, mapping)
        }
    }

    fun getInterationMapping(aId: String?): InteractionMapping? {
        return mMappingList[aId]
    }
}
