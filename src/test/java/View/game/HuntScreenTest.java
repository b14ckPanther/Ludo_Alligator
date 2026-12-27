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
import View.ui.Anim;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    private static int[] picture(HuntLayer layer) {
        BufferedImage image = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        layer.paintUnder(g);
        layer.paintStanding(g);
        layer.paintOver(g);
        g.dispose();
        return image.getRGB(0, 0, 1280, 800, null, 0, 1280);
    }

    /** The part of these squares, from 0 to 1, that looks clearly different. The alligator moves elsewhere. */
    private static double changed(Shape squares, int[] before, int[] after) {
        int all = 0;
        int different = 0;
        for (int i = 0; i < before.length; i++) {
            if (squares.contains(i % 1280, i / 1280)) {
                int at = i;
                all++;
                different += IntStream.of(0, 8, 16, 24)
                        .anyMatch(b -> Math.abs((before[at] >> b & 255) - (after[at] >> b & 255)) > 40) ? 1 : 0;
            }
        }
        return different / (double) all;
    }

    private static Shape squares(BoardView view, Hunt hunt, Set<Integer> numbers) {
        Area area = new Area();
        for (int number : numbers) {
            Model.Square square = hunt.ring().get(number);
            area.add(new Area(view.lay(new Rectangle2D.Double(square.col(), square.row(), 1, 1))));
        }
        return area;
    }

    /** Starts a change and takes the picture when it is over. */
    private static int[] after(HuntLayer layer, Consumer<Runnable> change) throws Exception {
        CountDownLatch over = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> change.accept(over::countDown));
        assertTrue(over.await(20, TimeUnit.SECONDS));
        int[][] picture = new int[1][];
        SwingUtilities.invokeAndWait(() -> picture[0] = picture(layer));
        return picture[0];
    }

    @Test
    void everyStageLooksDifferent() throws Exception {
        Hunt hunt = hunt(5);
        BoardView view = new BoardView(new HuntTableForTest(hunt));
        HuntLayer layer = new HuntLayer(view, hunt);
        SwingUtilities.invokeAndWait(() -> {
            hunt.start();
            JPanel screen = new JPanel(null);
            screen.setSize(1280, 800);
            screen.add(view);
            view.setSize(1280, 800);
            view.setLayer(layer);
            // the board finds its place in the window when the mouse moves over it
            view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0, 0, 600, 400, 0, false));
        });
        Shape low = squares(view, hunt, Set.of(3, 4, 5));
        Shape weak = squares(view, hunt, Set.of(20, 30));
        int[] calm = after(layer, Runnable::run);
        int[] later = after(layer, done -> Anim.delay(300, done));
        int[] flooded = after(layer, done -> layer.flood(Set.of(3, 4, 5), done));
        int[] broken = after(layer, done -> layer.breakSquares(Set.of(20, 30), done));
        assertEquals(0, changed(low, calm, later), 0.05);
        assertTrue(changed(low, later, flooded) > 0.8);
        assertEquals(0, changed(weak, later, flooded), 0.05);
        assertTrue(changed(weak, flooded, broken) > 0.8);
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
