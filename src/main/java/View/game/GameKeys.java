package View.game;

import Model.Question;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;

/** The keys of the game (SRS 3.1.1): which key does what. What happens then is decided by the screen. */
final class GameKeys {
    private final GameScreen screen;

    GameKeys(GameScreen screen) {
        this.screen = screen;
    }

    void bindAll() {
        // Q in the pause menu asks, Y quits
        bind("Q", "quit", () -> {
            if (screen.isPaused()) {
                screen.pauseMenu().confirm(true);
            }
        });
        bind("Y", "quitYes", screen.pauseMenu()::quitIfAsked);
        bind("SPACE", "roll", screen::rollOrGoOn);
        bind("ENTER", "roll", screen::rollOrGoOn);
        // keys 1-4 pick the current player's piece with that number, or answer A-D
        // while a question is open; A-D answer too
        for (int i = 1; i <= 4; i++) {
            int number = i - 1;
            bind(String.valueOf(i), "piece" + i, () -> screen.pickOrAnswer(number));
            String letter = String.valueOf(Question.letter(number));
            bind(letter, "answer" + letter, () -> screen.answer(number));
        }
        // the keys of the right player in the last duel, also on the number pad
        for (int i = 0; i < DuelScene.RIGHT_KEYS.length; i++) {
            int number = i;
            Runnable answer = () -> screen.scenes().pressDuel(number, true);
            bind(DuelScene.RIGHT_KEYS[i], "duel" + i, answer);
            bind("NUMPAD" + DuelScene.RIGHT_KEYS[i], "duel" + i, answer);
        }
        // the arrows go through the pieces that can be picked, Space or Enter picks
        bind("RIGHT", "nextPiece", () -> screen.choosePiece(1));
        bind("DOWN", "nextPiece", () -> screen.choosePiece(1));
        bind("LEFT", "pieceBefore", () -> screen.choosePiece(-1));
        bind("UP", "pieceBefore", () -> screen.choosePiece(-1));
        bind("P", "power", screen::onPower);
        bind("X", "xray", screen::pressXray);
        bind("L", "oldLook", screen::onOldLook);
        bind("ESCAPE", "pause", screen::pauseOrGoBack);
    }

    /** The key does nothing while the look of the screen changes. */
    void bind(String key, String name, Runnable action) {
        screen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        screen.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!screen.isChangingLook()) {
                    action.run();
                }
            }
        });
    }
}
