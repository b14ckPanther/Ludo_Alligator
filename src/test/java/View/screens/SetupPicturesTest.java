package View.screens;

import Model.PlayerColor;
import View.ui.Field;
import View.ui.Segmented;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JTextField;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The parts of the setup screen that stand still are kept as pictures.
 * A kept picture must be drawn again as soon as it would show something old.
 */
class SetupPicturesTest {

    @BeforeAll
    static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    private static int[] paint(JComponent c) {
        BufferedImage img = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        c.paint(g);
        g.dispose();
        return img.getRGB(0, 0, c.getWidth(), c.getHeight(), null, 0, c.getWidth());
    }

    private static void assertChanged(int[] before, int[] after, String what) {
        assertFalse(java.util.Arrays.equals(before, after), what);
    }

    @Test
    void aFieldShowsAndDropsItsErrorBorder() {
        JTextField field = Field.text("Name");
        field.setSize(200, 44);
        int[] fine = paint(field);
        assertArrayEquals(fine, paint(field));
        Field.flagError(field, true);
        assertChanged(fine, paint(field), "the error border is missing");
        Field.flagError(field, false);
        assertArrayEquals(fine, paint(field));
    }

    @Test
    void theHintOfAFieldGoesAwayWhenANameIsTyped() {
        JTextField field = Field.text("Name");
        field.setSize(200, 44);
        int[] hint = paint(field);
        field.setText(" ");
        assertChanged(hint, paint(field), "the hint is still there");
    }

    @Test
    void aSwitchTakesTheNewColorOfItsPlayer() {
        Color[] color = {new Color(0xC03030)};
        Segmented<String> kind = new Segmented<>(List.of("Person", "Computer"), s -> s, "Person").accent(s -> color[0]);
        kind.setSize(220, 42);
        int[] red = paint(kind);
        color[0] = new Color(0x3060C0);
        assertChanged(red, paint(kind), "the switch kept the old color");
    }

    @Test
    void aColorTakenByAPlayerIsCrossedOutForTheOthers() {
        SetupScreen screen = new SetupScreen(null, config -> { }, () -> { });
        SetupSeat first = screen.seats().get(0);
        SetupSeat second = screen.seats().get(1);
        SetupSwatches dots = second.swatches;
        dots.setSize(200, 30);
        int[] before = paint(dots);
        PlayerColor old = first.color;
        first.color = second.color == PlayerColor.values()[3] ? PlayerColor.values()[2] : second.color;
        assertChanged(before, paint(dots), "the color of the other player is not crossed out");
        first.color = old;
        assertArrayEquals(before, paint(dots));
    }
}
