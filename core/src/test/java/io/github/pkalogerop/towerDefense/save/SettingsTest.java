package io.github.pkalogerop.towerDefense.save;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SettingsTest {

    private final ProgressTest.MemoryStore store = new ProgressTest.MemoryStore();

    @Test
    void shopIsOpenByDefaultAndTheChoiceIsRemembered() {
        assertTrue(new Settings(store).shopOpen(), "new players see the shop");
        new Settings(store).setShopOpen(false);
        assertFalse(new Settings(store).shopOpen(), "a new Settings on the same store (= next game) reads it back");
    }
}
