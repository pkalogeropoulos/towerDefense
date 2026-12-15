package io.github.pkalogerop.towerDefense.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pkalogerop.towerDefense.data.LevelInfo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProgressTest {

    /** The test stand-in for Preferences: a map, plus a counter to prove that results get flushed. */
    static final class MemoryStore implements KeyValueStore {
        final Map<String, Object> values = new HashMap<>();
        int flushes;

        @Override public int getInt(String key, int def) { return (int) values.getOrDefault(key, def); }
        @Override public float getFloat(String key, float def) { return (float) values.getOrDefault(key, def); }
        @Override public boolean getBoolean(String key, boolean def) { return (boolean) values.getOrDefault(key, def); }
        @Override public void putInt(String key, int value) { values.put(key, value); }
        @Override public void putFloat(String key, float value) { values.put(key, value); }
        @Override public void putBoolean(String key, boolean value) { values.put(key, value); }
        @Override public void flush() { flushes++; }
    }

    private static final List<LevelInfo> LEVELS = List.of(
            new LevelInfo("a", "A", "a.json"), new LevelInfo("b", "B", "b.json"), new LevelInfo("c", "C", "c.json"));

    private final MemoryStore store = new MemoryStore();
    private final Progress progress = new Progress(store, LEVELS);

    @Test
    void onlyTheFirstLevelIsUnlockedAtTheStart() {
        assertTrue(progress.isUnlocked(0));
        assertFalse(progress.isUnlocked(1));
        assertFalse(progress.isUnlocked(2));
        assertFalse(progress.isUnlocked(3), "past the end");
        assertEquals(0, progress.stars("a"));
    }

    @Test
    void unlockAllOpensEveryLevelButNotPastTheEnd() {
        Progress all = new Progress(store, LEVELS, true);
        assertTrue(all.isUnlocked(1));
        assertTrue(all.isUnlocked(2));
        assertFalse(all.isUnlocked(3), "past the end");
        assertFalse(all.isUnlocked(-1));
    }

    @Test
    void winningUnlocksTheNextLevelOnly() {
        progress.recordWin("a", 10, 20);
        assertTrue(progress.isUnlocked(1));
        assertFalse(progress.isUnlocked(2));
    }

    @Test
    void starThresholdsAtTheirEdges() {
        assertEquals(3, Progress.starsFor(20, 20));
        assertEquals(3, Progress.starsFor(18, 20), "exactly 90%");
        assertEquals(2, Progress.starsFor(17, 20), "85%");
        assertEquals(2, Progress.starsFor(10, 20), "exactly 50%");
        assertEquals(1, Progress.starsFor(9, 20), "45%");
        assertEquals(1, Progress.starsFor(1, 20));
        assertEquals(0, Progress.starsFor(0, 20), "no lives = no win");
        assertEquals(3, Progress.starsFor(14, 15), "93%");
        assertEquals(2, Progress.starsFor(13, 15), "86%: integer percent, no rounding up");
    }

    @Test
    void onlyTheBestResultIsKept() {
        assertEquals(1, progress.recordWin("a", 5, 20));
        assertEquals(3, progress.recordWin("a", 20, 20));
        assertEquals(2, progress.recordWin("a", 12, 20), "returns this game's stars...");
        assertEquals(3, progress.stars("a"), "...but the saved best stays 3");
    }

    @Test
    void resultsAreSavedAndSurviveARestart() {
        progress.recordWin("a", 20, 20);
        assertTrue(store.flushes > 0, "written to disk immediately");

        Progress afterRestart = new Progress(store, LEVELS); // same store = same save file
        assertEquals(3, afterRestart.stars("a"));
        assertTrue(afterRestart.isUnlocked(1));
    }
}
