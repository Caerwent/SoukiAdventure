package com.souki.game.adventure.persistence;

import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonValue;

import java.util.HashMap;
import java.util.Map;

/**
 * Created by vincent on 14/03/2017.
 */

public class GameSession {
    static private GameSession sSession;

    public static void createNewSession()
    {
        sSession = new GameSession();
    }
    public static GameSession getInstance() {

        if (sSession == null) {
            sSession = new GameSession();
        }
        return sSession;
    }

    /**
     * Values are heterogeneous (String, Boolean, int[][], ...): callers cast them back, so their
     * runtime type has to survive persistence. {@link com.badlogic.gdx.utils.Json} only resolves
     * element types from one level of generics, so the nested maps and the leaf types are handled
     * explicitly by {@link JsonSerializer}.
     */
    private HashMap<String, HashMap<String, HashMap<String, Object>>> mSessionData = new HashMap<>();

    public Object getSessionDataForMapAndEntity(String aMapId, String aEntity, String aKey)
    {
        HashMap<String, HashMap<String, Object>> mapData = mSessionData.get(aMapId);
        if (mapData == null) {
            return null;
        }
        HashMap<String, Object> entityData = mapData.get(aEntity);
        if (entityData == null) {
            return null;
        }
        return entityData.get(aKey);
    }


    public void putSessionDataForMapAndEntity(String aMapId, String aEntity, String aKey, Object aValue)
    {
        HashMap<String, HashMap<String, Object>> mapData = mSessionData.get(aMapId);
        if (mapData == null) {
            mapData = new HashMap<>();
            mSessionData.put(aMapId, mapData);
        }
        HashMap<String, Object> entityData = mapData.get(aEntity);
        if (entityData == null) {
            entityData = new HashMap<>();
            mapData.put(aEntity, entityData);
        }
        entityData.put(aKey, aValue);
    }

    /**
     * Reads and writes {@code mSessionData} level by level, tagging every leaf with its runtime
     * class name. Without the tag, a leaf declared as {@code Object} loses its type on the way back
     * (libGDX writes an {@code int[][]} as a plain array of arrays and reads it as something else),
     * and the nested maps come back as {@link JsonValue}, which broke the casts in the getters above.
     */
    public static class JsonSerializer implements Json.Serializer<GameSession> {

        private static final String FIELD_SESSION_DATA = "mSessionData";
        private static final String TAG_TYPE = "t";
        private static final String TAG_VALUE = "v";

        @Override
        public void write(Json json, GameSession aSession, Class aKnownType) {
            json.writeObjectStart();
            json.writeObjectStart(FIELD_SESSION_DATA);
            for (Map.Entry<String, HashMap<String, HashMap<String, Object>>> byMap
                    : aSession.mSessionData.entrySet()) {
                json.writeObjectStart(byMap.getKey());
                for (Map.Entry<String, HashMap<String, Object>> byEntity : byMap.getValue().entrySet()) {
                    json.writeObjectStart(byEntity.getKey());
                    for (Map.Entry<String, Object> leaf : byEntity.getValue().entrySet()) {
                        Object value = leaf.getValue();
                        if (value == null) {
                            json.writeValue(leaf.getKey(), (Object) null);
                            continue;
                        }
                        json.writeObjectStart(leaf.getKey());
                        json.writeValue(TAG_TYPE, value.getClass().getName());
                        json.writeValue(TAG_VALUE, value, value.getClass());
                        json.writeObjectEnd();
                    }
                    json.writeObjectEnd();
                }
                json.writeObjectEnd();
            }
            json.writeObjectEnd();
            json.writeObjectEnd();
        }

        @Override
        public GameSession read(Json json, JsonValue aRootNode, Class aKnownType) {
            GameSession session = new GameSession();
            JsonValue maps = aRootNode.get(FIELD_SESSION_DATA);
            if (maps == null) {
                return session;
            }
            for (JsonValue byMap = maps.child; byMap != null; byMap = byMap.next) {
                for (JsonValue byEntity = byMap.child; byEntity != null; byEntity = byEntity.next) {
                    for (JsonValue leaf = byEntity.child; leaf != null; leaf = leaf.next) {
                        if (leaf.isNull()) {
                            session.putSessionDataForMapAndEntity(byMap.name, byEntity.name, leaf.name, null);
                            continue;
                        }
                        JsonValue type = leaf.get(TAG_TYPE);
                        if (type == null) {
                            continue;
                        }
                        try {
                            Class<?> leafType = Class.forName(type.asString(), false,
                                    GameSession.class.getClassLoader());
                            // The (Class) cast picks readValue(name, type, elementType, node);
                            // an untyped null is ambiguous with readValue(name, type, object, node).
                            Object value = json.readValue(TAG_VALUE, leafType, (Class) null, leaf);
                            session.putSessionDataForMapAndEntity(byMap.name, byEntity.name, leaf.name, value);
                        } catch (ClassNotFoundException e) {
                            // A leaf written by an older build whose class no longer exists: skip it
                            // rather than failing the whole load.
                            e.printStackTrace();
                        }
                    }
                }
            }
            return session;
        }
    }
}
