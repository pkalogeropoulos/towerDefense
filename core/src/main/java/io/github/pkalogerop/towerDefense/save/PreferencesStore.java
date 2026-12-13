package io.github.pkalogerop.towerDefense.save;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * {@link KeyValueStore} backed by libGDX {@link Preferences}: a small XML file of key/value pairs. On desktop it
 * is stored in the user's home folder, e.g. {@code C:\Users\<you>\.prefs\<name>} on Windows.
 */
public class PreferencesStore implements KeyValueStore {

    private final Preferences prefs;

    /** @param name file name; make it unique to this game, e.g. "io.github.pkalogerop.towerDefense.progress" */
    public PreferencesStore(String name) {
        this.prefs = Gdx.app.getPreferences(name);
    }

    @Override public int getInt(String key, int defaultValue) { return prefs.getInteger(key, defaultValue); }
    @Override public float getFloat(String key, float defaultValue) { return prefs.getFloat(key, defaultValue); }
    @Override public boolean getBoolean(String key, boolean defaultValue) { return prefs.getBoolean(key, defaultValue); }
    @Override public void putInt(String key, int value) { prefs.putInteger(key, value); }
    @Override public void putFloat(String key, float value) { prefs.putFloat(key, value); }
    @Override public void putBoolean(String key, boolean value) { prefs.putBoolean(key, value); }
    @Override public void flush() { prefs.flush(); }
}
