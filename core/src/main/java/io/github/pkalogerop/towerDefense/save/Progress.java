package io.github.pkalogerop.towerDefense.save;

import io.github.pkalogerop.towerDefense.data.LevelInfo;
import java.util.List;

/**
 * Which levels are unlocked and how many stars each one earned.
 *
 * <ul>
 *   <li>The first level is always unlocked; every other level unlocks once the previous one was won.</li>
 *   <li>Stars depend on lives left: 3 for at least {@value #THREE_STARS_PERCENT}% of the starting lives,
 *       2 for at least {@value #TWO_STARS_PERCENT}%, 1 for any win.</li>
 *   <li>Only the best result per level is kept.</li>
 * </ul>
 * Saved per level id as "stars.&lt;id&gt;" (0 = never won).
 */
public class Progress {

    public static final int THREE_STARS_PERCENT = 90;
    public static final int TWO_STARS_PERCENT = 50;

    private final KeyValueStore store;
    private final List<LevelInfo> levels;
    private final boolean unlockAll;

    public Progress(KeyValueStore store, List<LevelInfo> levels) {
        this(store, levels, false);
    }

    /** @param unlockAll every level is playable regardless of wins (while building and testing levels) */
    public Progress(KeyValueStore store, List<LevelInfo> levels, boolean unlockAll) {
        this.store = store;
        this.levels = List.copyOf(levels);
        this.unlockAll = unlockAll;
    }

    /** Stars for a win with {@code livesLeft} of {@code startingLives} (integer percent: no float rounding surprises). */
    public static int starsFor(int livesLeft, int startingLives) {
        if (livesLeft <= 0) return 0;
        int percent = livesLeft * 100 / startingLives;
        if (percent >= THREE_STARS_PERCENT) return 3;
        if (percent >= TWO_STARS_PERCENT) return 2;
        return 1;
    }

    /** Best stars so far, 0 if never won. */
    public int stars(String levelId) {
        return store.getInt(key(levelId), 0);
    }

    public boolean isUnlocked(int levelIndex) {
        if (levelIndex < 0 || levelIndex >= levels.size()) return false;
        if (levelIndex == 0 || unlockAll) return true;
        return stars(levels.get(levelIndex - 1).id()) > 0;
    }

    /**
     * Records a win and saves it. Returns the stars earned THIS time (which may be fewer than the saved best).
     */
    public int recordWin(String levelId, int livesLeft, int startingLives) {
        int earned = starsFor(livesLeft, startingLives);
        if (earned > stars(levelId)) {
            store.putInt(key(levelId), earned);
            store.flush();
        }
        return earned;
    }

    private static String key(String levelId) {
        return "stars." + levelId;
    }
}
