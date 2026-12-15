package io.github.pkalogerop.towerDefense.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PagesTest {

    @Test
    void sixteenLevelsMakeSixSixFour() {
        Pages pages = new Pages(16, 6);
        assertEquals(3, pages.count());
        assertEquals(0, pages.first(0));
        assertEquals(6, pages.end(0));
        assertEquals(6, pages.first(1));
        assertEquals(12, pages.end(1));
        assertEquals(12, pages.first(2));
        assertEquals(16, pages.end(2), "last page is shorter");
    }

    @Test
    void exactMultipleHasNoEmptyLastPage() {
        assertEquals(2, new Pages(12, 6).count());
        assertEquals(1, new Pages(6, 6).count());
    }

    @Test
    void emptyListStillHasOnePage() {
        Pages pages = new Pages(0, 6);
        assertEquals(1, pages.count());
        assertEquals(0, pages.end(0));
    }

    @Test
    void pageOfAnItem() {
        Pages pages = new Pages(16, 6);
        assertEquals(0, pages.pageOf(5));
        assertEquals(1, pages.pageOf(6));
        assertEquals(2, pages.pageOf(15));
    }

    @Test
    void clampKeepsPagesInRange() {
        Pages pages = new Pages(16, 6);
        assertEquals(0, pages.clamp(-1));
        assertEquals(2, pages.clamp(3));
        assertEquals(1, pages.clamp(1));
    }

    @Test
    void invalidPagingIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Pages(5, 0));
        assertThrows(IllegalArgumentException.class, () -> new Pages(-1, 6));
    }
}
