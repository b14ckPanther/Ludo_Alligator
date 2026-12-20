package View.ui;

import javax.swing.JPasswordField;
import javax.swing.plaf.basic.BasicPasswordFieldUI;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.PasswordView;
import javax.swing.text.Position;
import javax.swing.text.View;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;

/**
 * A password field that draws its own round dots, one per letter, all the
 * same distance apart. The cursor, a click and the selection use that same
 * distance, so the cursor always stands right after the last dot.
 *
 * <p>The normal password field draws the dot with the font but places the
 * cursor with the rounded width of the dot, and these don't match: after a
 * few letters the cursor stood a whole dot too early. While the letters are
 * shown (the eye button) the field is a normal text field again.
 */
public class SecretField extends JPasswordField {

    @Override
    public void updateUI() {
        setUI(new BasicPasswordFieldUI() {
            @Override
            public View create(Element elem) {
                return new Dots(elem);
            }
        });
    }

    /** How far one dot is from the next, for the field's font. */
    public int pitch() {
        return pitch(getFont().getSize2D());
    }

    static int pitch(float fontSize) {
        return Math.max(6, Math.round(fontSize * 0.68f));
    }

    /** How wide one dot is, for the field's font. */
    public double dotSize() {
        return dotSize(getFont().getSize2D());
    }

    static double dotSize(float fontSize) {
        return Math.max(4, fontSize * 0.42);
    }

    /** Where the {@code index}-th dot (from 0) is drawn, in the field; null while the letters are shown. */
    public Ellipse2D dotBounds(int index) {
        if (!echoCharIsSet() || getUI() == null) {
            return null;
        }
        View root = getUI().getRootView(this);
        if (root.getViewCount() == 0 || !(root.getView(0) instanceof Dots dots)) {
            return null;
        }
        Rectangle alloc = dots.allocation(new Rectangle(getInsets().left, getInsets().top,
                getWidth() - getInsets().left - getInsets().right, getHeight() - getInsets().top - getInsets().bottom));
        return dots.dot(alloc, index);
    }

    /** The view that draws the dots and puts the cursor between them. */
    private final class Dots extends PasswordView {
        /** Where the line was painted last, for the height of the dots. */
        private Rectangle lastAlloc;

        Dots(Element elem) {
            super(elem);
        }

        private boolean hidden() {
            return echoCharIsSet();
        }

        Rectangle allocation(Shape a) {
            Shape s = adjustAllocation(a);
            return s == null ? null : s.getBounds();
        }

        Ellipse2D dot(Rectangle alloc, int index) {
            int step = pitch();
            double d = dotSize();
            double cx = alloc.x + index * step + step / 2.0;
            double cy = alloc.y + alloc.height / 2.0;
            return new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d);
        }

        @Override
        public float getPreferredSpan(int axis) {
            if (axis == View.X_AXIS && hidden()) {
                return (float) getDocument().getLength() * pitch();
            }
            return super.getPreferredSpan(axis);
        }

        @Override
        protected float drawUnselectedText(Graphics2D g, float x, float y, int p0, int p1)
                throws BadLocationException {
            if (!hidden()) {
                return super.drawUnselectedText(g, x, y, p0, p1);
            }
            g.setColor(isEnabled() ? getForeground() : getDisabledTextColor());
            return drawDots(g, x, p0, p1);
        }

        @Override
        protected float drawSelectedText(Graphics2D g, float x, float y, int p0, int p1)
                throws BadLocationException {
            if (!hidden()) {
                return super.drawSelectedText(g, x, y, p0, p1);
            }
            g.setColor(getSelectedTextColor() != null ? getSelectedTextColor() : getForeground());
            return drawDots(g, x, p0, p1);
        }

        /** Draws the dots of letters p0 to p1, the first one starting at x; returns where the next one starts. */
        private float drawDots(Graphics2D g0, float x, int p0, int p1) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int step = pitch();
            double d = dotSize();
            // in the middle of the line; the text view only hands over the baseline
            double cy = lastAlloc != null ? lastAlloc.y + lastAlloc.height / 2.0 : 0;
            for (int i = p0; i < p1; i++) {
                double cx = x + step / 2.0;
                g.fill(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
                x += step;
            }
            g.dispose();
            return x;
        }

        @Override
        public void paint(java.awt.Graphics g, Shape a) {
            lastAlloc = allocation(a);
            super.paint(g, a);
        }

        @Override
        public Shape modelToView(int pos, Shape a, Position.Bias b) throws BadLocationException {
            if (!hidden()) {
                return super.modelToView(pos, a, b);
            }
            Rectangle alloc = allocation(a);
            alloc.x += (pos - getStartOffset()) * pitch();
            alloc.width = 1;
            return alloc;
        }

        @Override
        public int viewToModel(float fx, float fy, Shape a, Position.Bias[] bias) {
            if (!hidden()) {
                return super.viewToModel(fx, fy, a, bias);
            }
            bias[0] = Position.Bias.Forward;
            Rectangle alloc = allocation(a);
            // a click on the right half of a dot puts the cursor after it
            int n = Math.round((fx - alloc.x) / pitch());
            int length = getDocument().getLength();
            return getStartOffset() + Math.max(0, Math.min(length, n));
        }
    }
}
