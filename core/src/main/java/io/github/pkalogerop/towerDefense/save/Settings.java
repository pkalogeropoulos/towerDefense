package io.github.pkalogerop.towerDefense.save;

import com.badlogic.gdx.math.MathUtils;

/** Player settings, saved immediately on every change. */
public class Settings {

    private static final String VOLUME = "volume";
    private static final String FULLSCREEN = "fullscreen";
    private static final String SHOW_FPS = "showFps";
    private static final String SHOP_OPEN = "shopOpen";

    private final KeyValueStore store;

    public Settings(KeyValueStore store) {
        this.store = store;
    }

    /** Sound volume, 0..1. */
    public float volume() {
        return store.getFloat(VOLUME, 0.7f);
    }

    public void setVolume(float volume) {
        store.putFloat(VOLUME, MathUtils.clamp(volume, 0f, 1f));
        store.flush();
    }

    public boolean fullscreen() {
        return store.getBoolean(FULLSCREEN, false);
    }

    public void setFullscreen(boolean fullscreen) {
        store.putBoolean(FULLSCREEN, fullscreen);
        store.flush();
    }

    /** Show the F3 performance overlay when a game starts. */
    public boolean showFps() {
        return store.getBoolean(SHOW_FPS, false);
    }

    public void setShowFps(boolean showFps) {
        store.putBoolean(SHOW_FPS, showFps);
        store.flush();
    }

    /** The in-game tower shop panel is open (default) or collapsed to its tab. */
    public boolean shopOpen() {
        return store.getBoolean(SHOP_OPEN, true);
    }

    public void setShopOpen(boolean open) {
        store.putBoolean(SHOP_OPEN, open);
        store.flush();
    }
}
