package View.game;

import Controller.GameController;
import Model.BoardFactory;
import Model.BotStyle;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import View.ui.Segmented;
import View.ui.Settings;
import View.ui.Words;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** "Computer" and the choice of its speed stand next to each other, in every language and text size. */
class SpeedRowTest {

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @AfterEach
    void asBefore() {
        Settings.setTextSize(Settings.TextSize.NORMAL);
        Settings.setLanguage(Settings.Language.ENGLISH);
    }

    private static void layOut(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container inside) {
                layOut(inside);
            }
        }
    }

    private static Component find(Container c, java.util.function.Predicate<Component> wanted) {
        for (Component child : c.getComponents()) {
            Component found = wanted.test(child) ? child : child instanceof Container inside ? find(inside, wanted) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void check(String where, Dimension window, List<String> problems) {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Aya", PlayerColor.RED, false, BotStyle.NORMAL)
                .seat("Lama", PlayerColor.BLUE, true, BotStyle.NORMAL).build();
        Game game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
        GameController controller = new GameController(game, new ComputerPlayer(new Random(1)), () -> { }, over -> { });
        GameScreen screen = new GameScreen(game, new BoardLight() {
            @Override
            public void updateBackdrop() { }

            @Override
            public void focusBackdrop(PlayerColor color) { }
        }, controller);
        screen.setSize(window);
        layOut(screen);
        Component speed = find(screen, c -> c instanceof Segmented<?>
                && Words.say("Computer speed").equals(c.getAccessibleContext().getAccessibleName()));
        Component name = find(speed.getParent(), c -> c instanceof JLabel l && Words.say("Computer").equals(l.getText()));
        Rectangle row = new Rectangle(speed.getParent().getSize());
        Rectangle word = SwingUtilities.convertRectangle(name.getParent(), name.getBounds(), speed.getParent());
        if (word.intersects(speed.getBounds())) {
            problems.add(where + "the choice lies on the word");
        }
        if (word.width < name.getPreferredSize().width || !row.contains(word) || !row.contains(speed.getBounds())) {
            problems.add(where + "something is cut off");
        }
        if (speed.getWidth() < 200) {
            problems.add(where + "the choice is too narrow");
        }
        screen.onHide();
    }

    @Test
    void theWordAndTheChoiceNeverLieOnEachOther() throws Exception {
        List<String> problems = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            for (Settings.Language language : Settings.Language.values()) {
                for (Settings.TextSize size : Settings.TextSize.values()) {
                    Settings.setLanguage(language);
                    Settings.setTextSize(size);
                    check(language + " " + size + " big window: ", new Dimension(1512, 949), problems);
                    check(language + " " + size + " small window: ", new Dimension(1120, 700), problems);
                }
            }
        });
        assertEquals(List.of(), problems);
    }
}
