package io.github.pkalogerop.towerDefense.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.TimeUtils;
import java.util.HashMap;
import java.util.Map;

/**
 * Plays short sound effects.
 *
 * <p>{@link Sound} (not {@code Music}) is right for effects: the whole clip is decoded into memory once and
 * can play many times at once. {@code Music} streams long tracks from disk instead.
 *
 * <p>Two tricks keep many towers from sounding awful:
 * <ul>
 *   <li><b>Throttling:</b> the same sound never starts twice within {@link #MIN_GAP_MS}. Ten guns firing four
 *       shots a second would otherwise stack 40 copies per second, clipping into noise.</li>
 *   <li><b>Pitch variation:</b> each play is slightly higher or lower (±{@link #PITCH_VARIATION}), so repeated
 *       shots sound like several guns rather than one recording on loop.</li>
 * </ul>
 * Sounds are loaded the first time they are played and kept, so a new file named in towers.json just works.
 */
public class SoundBank implements Disposable {

    /** Sounds that aren't tied to data (tower fire sounds come from towers.json instead). */
    public enum Sfx {
        HIT("sounds/hit.ogg", 0.35f),
        EXPLOSION("sounds/explosion.ogg", 0.5f),
        ROCKET_EXPLOSION("sounds/rocket_explosion.ogg", 0.55f),
        PUSH("sounds/push.ogg", 0.6f),
        ZAP("sounds/zap.ogg", 0.35f),
        NET_HIT("sounds/net_hit.ogg", 0.7f),
        AIR_BURST("sounds/air_burst.ogg", 0.4f),
        ESCAPED("sounds/escaped.ogg", 0.6f),
        BUILD("sounds/build.ogg", 0.7f),
        UPGRADE("sounds/upgrade.ogg", 0.7f),
        SELL("sounds/sell.ogg", 0.7f),
        WAVE_START("sounds/wave_start.ogg", 0.8f),
        CLICK("sounds/click.ogg", 0.6f),
        ERROR("sounds/error.ogg", 0.6f),
        VICTORY("sounds/victory.ogg", 0.8f),
        DEFEAT("sounds/defeat.ogg", 0.8f);

        public final String file;
        public final float volume;

        Sfx(String file, float volume) {
            this.file = file;
            this.volume = volume;
        }
    }

    private static final long MIN_GAP_MS = 60;
    private static final float PITCH_VARIATION = 0.08f;

    private final Map<String, Sound> sounds = new HashMap<>();
    private final Map<String, Long> lastPlayed = new HashMap<>();
    /** Multiplies every volume. Step 8B adds a settings screen for it. */
    private float masterVolume = 0.7f;

    public void play(Sfx sfx) {
        play(sfx.file, sfx.volume, true);
    }

    /** UI and jingles: exact pitch. */
    public void playPlain(Sfx sfx) {
        play(sfx.file, sfx.volume, false);
    }

    /** Plays any sound file (e.g. a tower's fireSound) at {@code volume} (0..1). */
    public void play(String file, float volume) {
        play(file, volume, true);
    }

    private void play(String file, float volume, boolean varyPitch) {
        long now = TimeUtils.millis();
        Long last = lastPlayed.get(file);
        if (last != null && now - last < MIN_GAP_MS) return; // throttled
        lastPlayed.put(file, now);

        float pitch = varyPitch ? 1f + MathUtils.random(-PITCH_VARIATION, PITCH_VARIATION) : 1f;
        sound(file).play(volume * masterVolume, pitch, 0f); // pan 0 = centre
    }

    private Sound sound(String file) {
        // computeIfAbsent: load on first use, then reuse the same Sound.
        return sounds.computeIfAbsent(file, f -> Gdx.audio.newSound(Gdx.files.internal(f)));
    }

    public void setMasterVolume(float masterVolume) {
        this.masterVolume = MathUtils.clamp(masterVolume, 0f, 1f);
    }

    public float getMasterVolume() {
        return masterVolume;
    }

    @Override
    public void dispose() {
        for (Sound sound : sounds.values()) sound.dispose();
        sounds.clear();
    }
}
