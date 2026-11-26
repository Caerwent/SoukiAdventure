package com.souki.game.adventure.persistence;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;
import com.souki.game.adventure.Settings;
import com.souki.game.adventure.effects.Effect;

import java.util.ArrayList;

/**
 * Created by vincent on 20/01/2017.
 */

public class PersistenceProvider {
    private static final String SAVE_FILE = "save.json";
    private static final String SETTINGS_FILE = "settings.json";
    private static PersistenceProvider _instance = null;

    private final Json mJson = createJson();

    private Settings mSettings;

    public static PersistenceProvider getInstance() {
        if (_instance == null) {
            _instance = new PersistenceProvider();
        }

        return _instance;
    }

    /**
     * Saves are plain libGDX Json since the Kryo removal. Unknown fields are tolerated so that an
     * older save still loads after fields are renamed or dropped by a future release.
     */
    private static Json createJson() {
        Json json = new Json();
        json.setIgnoreUnknownFields(true);
        json.setSerializer(GameSession.class, new GameSession.JsonSerializer());
        return json;
    }

    private PersistenceProvider() {
        loadSettings();
    }

    public static boolean isProfileExist() {
        String filename = SAVE_FILE;
        if (Gdx.files.isLocalStorageAvailable()) {
            return Gdx.files.local(filename).exists();
        } else {
            return false;
        }
    }


    public void saveSettings() {

        if (mSettings == null) {
            loadSettings();
        }
        if (Gdx.files.isLocalStorageAvailable()) {
            try {
                Gdx.files.local(SETTINGS_FILE).writeString(mJson.prettyPrint(mSettings), false);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public void loadSettings() {

        if (Gdx.files.isLocalStorageAvailable()) {
            FileHandle settingsFile = Gdx.files.local(SETTINGS_FILE);
            if (!settingsFile.exists()) {
                mSettings = new Settings();
                saveSettings();
            } else {
                try {
                    mSettings = mJson.fromJson(Settings.class, settingsFile);
                } catch (Exception e) {
                    // A file written by another format (or truncated) cannot be read: drop it and
                    // start from defaults, instead of crashing on launch.
                    e.printStackTrace();
                    mSettings = null;
                }
                if (mSettings == null) {
                    settingsFile.delete();
                    mSettings = new Settings();
                    saveSettings();
                }
            }

        }

    }

    public Settings getSettings() {
        return mSettings;
    }


    public void save(Profile aProfile) {
        if (Gdx.files.isLocalStorageAvailable()) {
            try {
                Gdx.files.local(SAVE_FILE).writeString(mJson.prettyPrint(aProfile), false);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public boolean hasProfile() {
        if (Gdx.files.isLocalStorageAvailable()) {
            boolean doesProfileFileExist = Gdx.files.local(SAVE_FILE).exists();
            if (doesProfileFileExist) {
                return true;
            }
        }
        return false;
    }

    public Profile loadProfile() {
        Profile profile = null;
        if (Gdx.files.isLocalStorageAvailable()) {
            FileHandle saveFile = Gdx.files.local(SAVE_FILE);
            if (!saveFile.exists()) {
                profile = new Profile();
                save(profile);
            } else {
                try {
                    profile = mJson.fromJson(Profile.class, saveFile);
                } catch (Exception e) {
                    // A save written by another format (or truncated) cannot be read: drop it and
                    // start a new game, instead of crashing on launch. Profile.getInstance()
                    // expects a non-null profile, so a fresh one is always returned.
                    e.printStackTrace();
                    profile = null;
                }
                if (profile == null) {
                    saveFile.delete();
                    profile = new Profile();
                    save(profile);
                }
            }

        }
        return profile;

    }

    public void saveMapProfile(String aMapName, MapProfile aMapProfile) {
        save(Profile.getInstance());
    }

    public void saveQuestProfile(String aQuestId, QuestProfile aQuestProfile) {
        save(Profile.getInstance());
    }

    public void saveInventory(ArrayList<String> aInventory) {
        save(Profile.getInstance());
    }
    public void saveFoundScrolls(ArrayList<String> aFoundScrolls) {
        save(Profile.getInstance());
    }

    public void saveLocationProfile(LocationProfile aLocationProfile) {
        save(Profile.getInstance());
    }

    public void saveSelectedEffect(Effect.Type aSelectedEffect) {
        save(Profile.getInstance());
    }

    public void saveEffectsList(ArrayList<Effect.Type> aList) {
        save(Profile.getInstance());
    }

    public void saveGameSession(GameSession aGameSession) {
        save(Profile.getInstance());
    }

    public void savePortalCheckpoints(ArrayList<String> PortalCheckpoints) {
        save(Profile.getInstance());
    }

    public void saveGameMode(Profile.GAME_MODE aGameMode)
    {
        save(Profile.getInstance());
    }
}
