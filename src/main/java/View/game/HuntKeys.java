package View.game;

import Model.AlligatorMove;
import Model.Question;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;

/** The keys of the hunt: which key does what. What happens then is decided by the screen and its choices. */
final class HuntKeys {
    private final HuntScreen screen;
    private final HuntChoices choices;

    HuntKeys(HuntScreen screen, HuntChoices choices) {
        this.screen = screen;
        this.choices = choices;
    }

    void bindAll(PauseMenu pauseMenu) {
        bind("SPACE", "goOn", screen::rollOrGoOn);
        bind("ENTER", "goOn", screen::rollOrGoOn);
        for (int i = 0; i < BetrayalCard.MOST; i++) {
            int number = i;
            bind(String.valueOf(i + 1), "number" + i, () -> screen.pickOrAnswer(number));
        }
        for (int i = 0; i < Question.ANSWERS; i++) {
            int number = i;
            String letter = String.valueOf(Question.letter(i));
            bind(letter, "answer" + letter, () -> screen.answer(number));
        }
        bind("0", "takeBite", () -> {
            choices.takeBite();
            choices.moveAlligator(AlligatorMove.STAY);
            choices.giveUp();
        });
        bind("T", "turnBack", choices::turnBack);
        bind("RIGHT", "nextPiece", () -> choices.next(1));
        bind("DOWN", "nextPiece", () -> choices.next(1));
        bind("LEFT", "pieceBefore", () -> choices.next(-1));
        bind("UP", "pieceBefore", () -> choices.next(-1));
        bind("ESCAPE", "pause", screen::pauseOrGoBack);
        bind("Q", "quit", () -> {
            if (screen.isPaused()) {
                pauseMenu.confirm(true);
            }
        });
        bind("Y", "quitYes", pauseMenu::quitIfAsked);
    }

    private void bind(String key, String name, Runnable action) {
        screen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        screen.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }
}
