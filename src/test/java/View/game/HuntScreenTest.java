package View.game;

import Model.GameConfig;
import Model.Hunt;
import Model.HuntPhase;
import Model.HuntStage;
import Model.Piece;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The board of The Hunt changes with every stage, and the screen warns before a hunt is lost. */
class HuntScreenTest {
    private static final BoardLight LIGHT = new BoardLight() {
        @Override
        public void updateBackdrop() { }

        @Override
        public void focusBackdrop(PlayerColor color) { }
    };

    private static final HuntScreen.Actions NOTHING = new HuntScreen.Actions() {
        @Override
        public void roll() { }

        @Override
        public void pick(Piece piece) { }

        @Override
        public void answer(int chosen) { }

        @Override
        public void pause() { }

        @Override
        public void resume() { }

        @Override
        public void quit() { }

        @Override
        public void again() { }
    };

    private static Hunt hunt(long seed) {
        Random random = new Random(seed);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        return new Hunt(Arrays.stream(PlayerColor.values()).map(c -> new GameConfig.Seat(c.name(), c)).toList(),
                new QuestionDeck(() -> bank, random), random);
    }

    private static int picture(HuntLayer layer) {
        BufferedImage image = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        layer.paintUnder(g);
        layer.paintStanding(g);
        layer.paintOver(g);
        g.dispose();
        return Arrays.hashCode(image.getRGB(0, 0, 1280, 800, null, 0, 1280));
    }

    @Test
    void everyStageLooksDifferent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Hunt hunt = hunt(5);
            hunt.start();
            BoardView view = new BoardView(new HuntTableForTest(hunt));
            view.setSize(1280, 800);
            HuntLayer layer = new HuntLayer(view, hunt);
            view.setLayer(layer);
            int calm = picture(layer);
            layer.flood(java.util.Set.of(3, 4, 5), () -> { });
            int flooded = picture(layer);
            layer.breakSquares(java.util.Set.of(20, 30), () -> { });
            int broken = picture(layer);
            assertNotEquals(calm, flooded);
            assertNotEquals(flooded, broken);
        });
    }

    @Test
    void aHuntWarnsBeforeLeavingUntilItIsOver() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Hunt hunt = hunt(6);
            HuntScreen screen = new HuntScreen(hunt, LIGHT, NOTHING);
            assertEquals("A hunt is not kept.", screen.leaveWarning());
            hunt.start();
            while (hunt.phase() != HuntPhase.OVER) {
                if (hunt.phase() == HuntPhase.ROLL) {
                    hunt.roll();
                } else if (hunt.phase() == HuntPhase.MOVE) {
                    hunt.move(hunt.movable().get(0));
                } else {
                    hunt.answer(0);
                }
            }
            assertEquals(HuntStage.FURIOUS, hunt.stage());
            assertNull(screen.leaveWarning());
            screen.showPhase();
            screen.onHide();
        });
    }

    /** The same table as on the screen, without its pieces being eaten. */
    private record HuntTableForTest(Hunt hunt) implements Table {
        @Override
        public Model.Board board() {
            return hunt.board();
        }

        @Override
        public List<Piece> pieces() {
            return hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream()).toList();
        }

        @Override
        public Model.Square square(Piece piece, int at) {
            return hunt.ring().get(at);
        }

        @Override
        public boolean isBlocked(Model.Square square) {
            return false;
        }

        @Override
        public boolean showsBlocks() {
            return false;
        }
    }
}
