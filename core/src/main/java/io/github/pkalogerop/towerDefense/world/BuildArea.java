package io.github.pkalogerop.towerDefense.world;

/**
 * Answers "may a tower stand on this tile?". The game passes the real {@link Level}; tests pass a lambda
 * such as {@code (col, row) -> col != 3}, so they don't need a Tiled map or a texture.
 */
@FunctionalInterface
public interface BuildArea {
    boolean isBuildable(int col, int row);
}
