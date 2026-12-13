package io.github.pkalogerop.towerDefense.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import io.github.pkalogerop.towerDefense.TowerDefenseGame;
import io.github.pkalogerop.towerDefense.audio.SoundBank;

/**
 * Volume, fullscreen and FPS-overlay settings. An overlay PANEL rather than a screen: it opens from the main
 * menu and from the in-game pause menu, and leaving a running game for another screen would destroy it
 * ({@code changeScreen} disposes the old screen). Every change is applied and saved immediately.
 */
public class SettingsPanel extends Table {

    private final TowerDefenseGame game;
    private final Slider volume;
    private final Label volumeValue;
    private final CheckBox fullscreen;
    private final CheckBox showFps;

    public SettingsPanel(TowerDefenseGame game, Runnable onClose) {
        super(game.skin);
        this.game = game;
        setBackground("panel");
        UiSkin.blockClicksThrough(this);
        pad(24, 36, 24, 36);
        setVisible(false);

        volume = new Slider(0f, 1f, 0.05f, false, game.skin);
        volumeValue = new Label("", game.skin);
        fullscreen = new CheckBox("  Fullscreen", game.skin);
        showFps = new CheckBox("  Show performance overlay (F3)", game.skin);
        TextButton close = new TextButton("Close  [Esc]", game.skin);

        volume.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                game.settings.setVolume(volume.getValue());
                game.sounds.setMasterVolume(volume.getValue());
                volumeValue.setText(Math.round(volume.getValue() * 100) + "%");
            }
        });
        // A test sound when the knob is released (not on every step of the drag).
        volume.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                return true; // needed to receive touchUp
            }

            @Override
            public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                game.sounds.playPlain(SoundBank.Sfx.BUILD);
            }
        });
        fullscreen.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                game.settings.setFullscreen(fullscreen.isChecked());
                game.applyDisplayMode();
            }
        });
        showFps.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                game.settings.setShowFps(showFps.isChecked());
            }
        });
        close.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onClose.run();
            }
        });

        add(new Label("Settings", game.skin, "heading")).colspan(3).padBottom(20).row();
        add(new Label("Volume", game.skin)).left().padRight(16);
        add(volume).width(260);
        add(volumeValue).width(70).right().row();
        add(fullscreen).colspan(3).left().padTop(18).row();
        add(showFps).colspan(3).left().padTop(10).row();
        add(close).colspan(3).height(48).padTop(24);
    }

    /** Shows the panel centred, with the controls reflecting the saved settings. */
    public void open() {
        // Programmatic changes would fire the listeners (and save/apply again): harmless, but switch them off.
        volume.setProgrammaticChangeEvents(false);
        fullscreen.setProgrammaticChangeEvents(false);
        showFps.setProgrammaticChangeEvents(false);
        volume.setValue(game.settings.volume());
        fullscreen.setChecked(Gdx.graphics.isFullscreen());
        showFps.setChecked(game.settings.showFps());
        volumeValue.setText(Math.round(volume.getValue() * 100) + "%");

        pack();
        setPosition((TowerDefenseGame.WORLD_WIDTH - getWidth()) / 2, (TowerDefenseGame.WORLD_HEIGHT - getHeight()) / 2);
        setVisible(true);
        toFront(); // above every other actor on the stage
    }

    public void close() {
        setVisible(false);
    }

    public boolean isOpen() {
        return isVisible();
    }
}
