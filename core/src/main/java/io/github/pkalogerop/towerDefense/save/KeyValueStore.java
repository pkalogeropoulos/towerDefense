package io.github.pkalogerop.towerDefense.save;

/**
 * Where saved data lives. The game uses libGDX Preferences ({@link PreferencesStore}); tests use a HashMap.
 * Keeping the RULES (Progress, Settings) apart from the STORAGE means the rules can be tested without files,
 * and storage can change later (e.g. Steam Cloud) without touching the rules.
 */
public interface KeyValueStore {

    int getInt(String key, int defaultValue);

    float getFloat(String key, float defaultValue);

    boolean getBoolean(String key, boolean defaultValue);

    void putInt(String key, int value);

    void putFloat(String key, float value);

    void putBoolean(String key, boolean value);

    /** Writes pending changes to disk. Until then, a crash would lose them. */
    void flush();
}
