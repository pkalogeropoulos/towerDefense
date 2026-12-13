package io.github.pkalogerop.towerDefense;

import com.badlogic.gdx.Game;

/** {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms. */
public class TowerDefenseGame extends Game {
    @Override
    public void create() {
        setScreen(new FirstScreen());
    }
}