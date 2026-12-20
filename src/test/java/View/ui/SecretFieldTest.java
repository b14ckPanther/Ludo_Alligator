package View.ui;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The password field of the admin screens: the cursor stands right after the last dot, also at 2x. */
class SecretFieldTest {

    @BeforeAll
    static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    /** A password field laid out like on the sign-in screen, with n letters typed. */
    private static JPasswordField typed(int n) {
        IconField field = IconField.secret(Icons.Icon.LOCK, "Password");
        field.setSize(360, 54);
        field.doLayout();
        JPasswordField input = (JPasswordField) field.input();
        input.setText("p".repeat(n));
        input.setCaretPosition(n);
        return input;
    }

    /** The right edge of the last dot as it is really painted, found in the pixels of a 2x picture. */
    private static double paintedRightEdge(JPasswordField input) {
        int scale = 2;
        BufferedImage img = new BufferedImage(input.getWidth() * scale, input.getHeight() * scale,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.scale(scale, scale);
        input.getCaret().setVisible(false);
        input.paint(g);
        g.dispose();
        int right = -1;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if ((img.getRGB(x, y) >>> 24) > 40) {
                    right = Math.max(right, x);
                }
            }
        }
        return (right + 1) / (double) scale;
    }

    @Test
    void passwordFieldDrawsItsOwnDots() {
        assertInstanceOf(SecretField.class, typed(1));
    }

    @Test
    void caretStandsRightAfterTheLastDot() throws Exception {
        for (int n = 1; n <= 16; n++) {
            SecretField input = (SecretField) typed(n);
            double caret = input.modelToView2D(n).getX();
            Ellipse2D last = input.dotBounds(n - 1);
            double painted = paintedRightEdge(input);
            assertTrue(caret >= painted, n + " letters: the cursor at " + caret + " is inside the dot that ends at " + painted);
            assertTrue(caret >= last.getMaxX(), n + " letters: the cursor is before the end of the last dot");
            // and not a dot too far either: before the place where a next dot would start
            assertTrue(caret <= last.getMaxX() + input.pitch() - input.dotSize(),
                    n + " letters: the cursor is too far after the last dot");
        }
    }

    @Test
    void caretMovedWithTheArrowsStandsBetweenTwoDots() throws Exception {
        SecretField input = (SecretField) typed(8);
        for (int pos = 1; pos < 8; pos++) {
            input.setCaretPosition(pos);
            double caret = input.modelToView2D(pos).getX();
            assertTrue(caret >= input.dotBounds(pos - 1).getMaxX(), "after dot " + pos);
            assertTrue(caret <= input.dotBounds(pos).getMinX(), "before dot " + (pos + 1));
        }
    }

    @Test
    void clickOnADotPutsTheCursorOnTheNearSide() throws Exception {
        SecretField input = (SecretField) typed(6);
        Ellipse2D third = input.dotBounds(2);
        int y = (int) third.getCenterY();
        assertEquals(2, input.viewToModel2D(new java.awt.Point((int) third.getMinX(), y)));
        assertEquals(3, input.viewToModel2D(new java.awt.Point((int) Math.ceil(third.getMaxX()), y)));
        assertEquals(6, input.viewToModel2D(new java.awt.Point(input.getWidth() - 1, y)));
        assertEquals(0, input.viewToModel2D(new java.awt.Point(0, y)));
    }

    @Test
    void selectionCoversExactlyTheSelectedDots() throws Exception {
        SecretField input = (SecretField) typed(8);
        input.select(2, 5);
        double from = input.modelToView2D(input.getSelectionStart()).getX();
        double to = input.modelToView2D(input.getSelectionEnd()).getX();
        assertTrue(from <= input.dotBounds(2).getMinX() && from >= input.dotBounds(1).getMaxX());
        assertTrue(to >= input.dotBounds(4).getMaxX() && to <= input.dotBounds(5).getMinX());
    }

    @Test
    void shownLettersPutTheCursorLikeANormalField() throws Exception {
        SecretField input = (SecretField) typed(5);
        input.setEchoChar((char) 0);
        assertNull(input.dotBounds(0));
        JTextField plain = new JTextField();
        plain.setFont(input.getFont());
        plain.setBorder(input.getBorder());
        plain.setSize(input.getSize());
        plain.setText("ppppp");
        assertEquals(plain.modelToView2D(5).getX(), input.modelToView2D(5).getX(), 0.5);
        input.setEchoChar('\u2022');
        assertEquals(5 * input.pitch(), input.modelToView2D(5).getX() - input.modelToView2D(0).getX(), 0.01);
    }
}
