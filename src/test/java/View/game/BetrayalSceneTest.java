package View.game;

import Model.GameConfig;
import Model.Hunt;
import Model.HuntPhase;
import Model.Piece;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The card that asks for a betrayal, and the scene of each traitor. */
class BetrayalSceneTest {
    private static Hunt threatened() {
        Random random = new Random(4);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        Hunt hunt = new Hunt(Arrays.stream(PlayerColor.values()).map(c -> new GameConfig.Seat(c.name(), c)).toList(),
                new QuestionDeck(() -> bank, random), random);
        hunt.allowBetrayal();
        hunt.start();
        while (hunt.phase() != HuntPhase.BETRAY) {
            switch (hunt.phase()) {
                case ROLL -> hunt.roll();
                case MOVE -> hunt.move(hunt.movable().get(0));
                default -> hunt.answer(1);
            }
        }
        return hunt;
    }

    @Test
    void everyTraitorHasADrawingALineAndAVoice() {
        for (PlayerColor color : PlayerColor.values()) {
            assertTrue(BetrayalCutIn.picture(color).getWidth() >= 1280, color.name());
            assertFalse(BetrayalCutIn.line(color).isBlank());
            assertNotNull(getClass().getResource("/sounds/" + BetrayalCutIn.voice(color) + ".wav"), color.name());
        }
    }

    @Test
    void skippingGoesOnOnceAndLeavingForgetsTheRest() {
        for (PlayerColor color : PlayerColor.values()) {
            BetrayalCutIn scene = new BetrayalCutIn();
            scene.setSize(400, 250);
            AtomicInteger done = new AtomicInteger();
            scene.play(color, done::incrementAndGet);
            scene.paint(new BufferedImage(400, 250, BufferedImage.TYPE_INT_RGB).createGraphics());
            scene.skip();
            scene.skip();
            assertEquals(1, done.get());
            assertFalse(scene.isOpen());
        }
    }

    @Test
    void theCardOffersEveryFriendAndLeavesTheBoardFree() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Hunt hunt = threatened();
            List<Piece> pushed = new ArrayList<>();
            AtomicInteger taken = new AtomicInteger();
            BetrayalCard card = new BetrayalCard(pushed::add, taken::incrementAndGet);
            card.setSize(1280, 800);
            card.open(hunt, new BoardView(new Pieces(hunt)));
            card.doLayout();
            card.paint(new BufferedImage(1280, 800, BufferedImage.TYPE_INT_RGB).createGraphics());
            assertTrue(card.isOpen());
            assertFalse(card.contains(300, 400));
            assertTrue(card.contains(1100, 400));
            for (int i = 0; i < card.getComponentCount(); i++) {
                assertTrue(card.contains(card.getComponent(i).getX(), card.getComponent(i).getY()));
                ((View.ui.GameButton) card.getComponent(i)).press();
            }
            card.close();
            assertFalse(card.isOpen());
        });
    }

    private record Pieces(Hunt hunt) implements Table {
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
