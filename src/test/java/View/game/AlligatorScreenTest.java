package View.game;

import Model.Alligator;
import Model.AlligatorMove;
import Model.GameConfig;
import Model.Hunt;
import Model.HuntPhase;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the player of the alligator sees: the card of its turn and the bite. */
class AlligatorScreenTest {
    private static Hunt itsTurn() {
        Random random = new Random(4);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        Hunt hunt = new Hunt(List.of(new GameConfig.Seat("Aya", PlayerColor.RED)), new QuestionDeck(() -> bank, random), random);
        hunt.playedBy(new Alligator("Sleeman", false));
        hunt.start();
        hunt.roll();
        hunt.move(hunt.movable().get(0));
        hunt.answer(1);
        assertEquals(HuntPhase.ALLIGATOR, hunt.phase());
        return hunt;
    }

    @Test
    void theCardShowsTheMovesAndUnderWaterTheSides() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Hunt hunt = itsTurn();
            AlligatorCard card = new AlligatorCard(move -> { }, side -> { });
            card.setSize(1280, 800);
            card.open(hunt);
            card.doLayout();
            assertTrue(card.isOpen());
            assertEquals(AlligatorCard.MOVES.size(), visible(card));
            assertEquals(hunt.alligatorMoves().size(), enabled(card));
            assertFalse(card.contains(200, 400), "the board stays free for clicks");
            hunt.dive();
            hunt.roll();
            hunt.move(hunt.movable().get(0));
            hunt.answer(1);
            card.open(hunt);
            assertEquals(Hunt.SIDES, visible(card));
            card.close();
            assertFalse(card.isOpen());
        });
    }

    private static long visible(AlligatorCard card) {
        return Arrays.stream(card.getComponents()).filter(java.awt.Component::isVisible).count();
    }

    private static long enabled(AlligatorCard card) {
        return Arrays.stream(card.getComponents()).filter(c -> c.isVisible() && c.isEnabled()).count();
    }

    @Test
    void everyMoveHasItsOwnButton() {
        assertEquals(AlligatorMove.values().length, AlligatorCard.MOVES.stream().map(AlligatorCard::label).distinct().count());
    }

    @Test
    void theTeethAreSeeThroughAndThePiecesAreThere() {
        for (String teeth : List.of("top", "bottom")) {
            BufferedImage picture = DamascusArt.read("hunt/jaws-" + teeth + ".png");
            assertEquals(0, picture.getRGB(picture.getWidth() / 2, picture.getHeight() / 2) >>> 24, teeth);
        }
        for (PlayerColor color : PlayerColor.values()) {
            BufferedImage picture = DamascusArt.read("hunt/jaws-" + color.name().toLowerCase(Locale.ROOT) + ".jpg");
            assertEquals(1360, picture.getWidth());
        }
    }

    @Test
    void theHuntGoesOnAfterTheBiteExactlyOnce() throws Exception {
        AtomicInteger went = new AtomicInteger();
        List<JawsCutIn> open = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            JawsCutIn jaws = new JawsCutIn();
            jaws.setSize(640, 400);
            jaws.behind(g -> { });
            jaws.play(PlayerColor.GREEN, went::incrementAndGet);
            assertTrue(jaws.isOpen());
            jaws.bite();
            jaws.bite();
            open.add(jaws);
        });
        for (int i = 0; i < 100 && went.get() == 0; i++) {
            Thread.sleep(30);
        }
        SwingUtilities.invokeAndWait(() -> assertFalse(open.get(0).isOpen()));
        assertEquals(1, went.get());
    }

    @Test
    void aClosedBiteForgetsTheHunt() throws Exception {
        AtomicInteger went = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> {
            JawsCutIn jaws = new JawsCutIn();
            jaws.setSize(640, 400);
            jaws.play(PlayerColor.RED, went::incrementAndGet);
            jaws.close();
            assertFalse(jaws.isOpen());
        });
        assertEquals(0, went.get());
    }

    @Test
    void itsHeadIsInTheRing() {
        BufferedImage image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        HuntArt.medallion(g, 40, 40, 34);
        g.dispose();
        assertEquals(0, image.getRGB(1, 1) >>> 24);
        assertNotEquals(new Color(0x5C130E).getRGB(), image.getRGB(40, 40), "not only the red ring");
    }
}
