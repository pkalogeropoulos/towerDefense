package io.github.pkalogerop.towerDefense.ui;

/**
 * Splits a list of {@code itemCount} items into pages of {@code perPage} (the last page may be shorter).
 * Plain arithmetic, kept out of the screen so it can be unit tested. Pages and items count from 0.
 */
public record Pages(int itemCount, int perPage) {

    public Pages {
        if (itemCount < 0 || perPage <= 0) throw new IllegalArgumentException("invalid paging");
    }

    /** Number of pages; at least 1, so an empty list still shows one (empty) page. */
    public int count() {
        return Math.max(1, (itemCount + perPage - 1) / perPage);
    }

    /** Index of the first item on {@code page}. */
    public int first(int page) {
        return page * perPage;
    }

    /** One past the last item on {@code page}. */
    public int end(int page) {
        return Math.min(itemCount, first(page) + perPage);
    }

    /** The page that shows item {@code index}. */
    public int pageOf(int index) {
        return index / perPage;
    }

    /** {@code page} kept inside 0 .. count()-1. */
    public int clamp(int page) {
        return Math.max(0, Math.min(count() - 1, page));
    }
}
