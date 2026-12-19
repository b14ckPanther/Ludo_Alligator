package View.screens;

import View.MainFrame;
import View.Screen;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.LockEmblem;
import View.ui.Text;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * The look the admin sign-in and the new password screen share: the game
 * room at night behind a glass card, the round emblem on the card's top
 * edge, a Back button in the corner and one line of help under the card.
 * Esc does the same as the Back button.
 */
abstract class AuthScreen extends Screen {
    private static final int CARD_W = 460;
    private static final int PAD_X = 36;
    /** How much of the emblem's ring stands out above the card. */
    private static final int EMBLEM_ABOVE = 62;
    /** The width the rows inside the card get. */
    protected static final int ROW_W = CARD_W - 2 * PAD_X;

    protected final LockEmblem emblem;
    /** Only the layer with the room is painted again for a new frame, not the window's own background. */
    private final NightRoom room = new NightRoom(this::repaintRoom);
    private final Card card = new Card();
    private final JPanel body = new JPanel();
    private final GameButton back;
    private final Hint hint;
    private final JPanel layer;
    /** Where the card stands when it is not shaking; the room keeps its shadow and glass for this place. */
    private Rectangle cardHome = new Rectangle();
    private double shake;
    private boolean closed;

    /**
     * @param hintParts the help line under the card; every second part is shown stronger
     */
    protected AuthScreen(String backText, Runnable onBack, LockEmblem.Glyph glyph, String title, String subtitle,
                         Icon hintIcon, String... hintParts) {
        emblem = new LockEmblem(glyph);
        back = new GameButton(backText, Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(() -> goBack(onBack));
        hint = new Hint(hintIcon, hintParts);

        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel heading = Text.label(title, Theme.display(900, 25f), Theme.CHALK);
        heading.setBorder(BorderFactory.createEmptyBorder());
        heading.setHorizontalAlignment(SwingConstants.CENTER);
        addRow(heading);
        addGap(8);
        Note sub = new Note(Theme.ui(500, 15f));
        sub.say(Note.Kind.PLAIN, subtitle);
        addRow(sub);
        addGap(22);
        card.add(body, BorderLayout.CENTER);

        layer = new JPanel(null) {
            @Override
            public void doLayout() {
                place();
            }

            @Override
            protected void paintComponent(Graphics g) {
                room.paint((Graphics2D) g, getWidth(), getHeight(), cardHome);
            }

            @Override
            public boolean isOptimizedDrawingEnabled() {
                return false; // the emblem lies on top of the card
            }
        };
        layer.setOpaque(true);
        layer.setBackground(Theme.INK);
        layer.add(emblem);
        layer.add(card);
        layer.add(hint);
        layer.add(back);
        add(layer, BorderLayout.CENTER);

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "back");
        getActionMap().put("back", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                goBack(onBack);
            }
        });
    }

    private void repaintRoom() {
        layer.repaint();
    }

    private void goBack(Runnable onBack) {
        if (!closed) {
            onBack.run();
        }
    }

    /** Puts the card in the middle, the emblem on its top edge and the help line under it. */
    private void place() {
        int w = layer.getWidth();
        int h = layer.getHeight();
        int top = MainFrame.titleBarInset();
        Dimension b = back.getPreferredSize();
        back.setBounds(48, top + 22, b.width, b.height);

        int cardW = Math.min(CARD_W, w - 40);
        int cardH = card.getPreferredSize().height;
        Dimension hintSize = hint.getPreferredSize();
        int block = EMBLEM_ABOVE + cardH + 16 + hintSize.height;
        int cardY = top + (int) Math.max(8, (h - top - block) * 0.45) + EMBLEM_ABOVE;
        int cardX = (w - cardW) / 2;
        cardHome = new Rectangle(cardX, cardY, cardW, cardH);
        card.setBounds(cardX + (int) Math.round(shake * 7), cardY, cardW, cardH);

        Dimension e = emblem.getPreferredSize();
        int ringTop = (int) (e.height / 2.0 - 57);
        emblem.setBounds((w - e.width) / 2, cardY - EMBLEM_ABOVE - ringTop, e.width, e.height);
        int hintW = Math.min(hintSize.width, w - 40);
        hint.setBounds((w - hintW) / 2, cardY + cardH + 16, hintW, hintSize.height);
    }

    protected final void addRow(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        body.add(c);
    }

    protected final void addGap(int height) {
        body.add(Box.createVerticalStrut(height));
    }

    /** A wrong try: the card shakes from side to side, together with the emblem. */
    protected final void shakeCard() {
        emblem.wrong();
        if (Anim.reducedMotion()) {
            return;
        }
        Anim.run(560, Anim.Ease.LINEAR, t -> {
            shake = Math.sin(t * Math.PI * 5) * (1 - t);
            place();
            layer.repaint();
        }, () -> {
            shake = 0;
            place();
            layer.repaint();
        });
    }

    /** After the sign-in or the save worked: Back and Esc do nothing any more, the next screen is on its way. */
    protected final void close() {
        closed = true;
        back.setEnabled(false);
        back.setFocusable(false);
    }

    protected final boolean isClosed() {
        return closed;
    }

    /**
     * Puts the cursor in a field when the screen opens. It is done a moment
     * later, after the window has given the focus to the new screen itself.
     */
    protected final void focusFirst(JComponent field) {
        SwingUtilities.invokeLater(() -> {
            if (isShowing()) {
                field.requestFocusInWindow();
            }
        });
    }

    @Override
    public boolean coversBackdrop() {
        return true; // the night room fills the window
    }

    @Override
    public void onShow() {
        room.start();
        emblem.start();
        emblem.enter();
    }

    @Override
    public void onHide() {
        room.stop();
        emblem.stop();
    }

    /** The glass card. Its glass comes from the room, so it shows what is behind it, blurred. */
    private final class Card extends JPanel {
        Card() {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(EMBLEM_ABOVE + 6, PAD_X, 30, PAD_X));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            room.paintGlass(g, layer.getWidth(), layer.getHeight(), cardHome);
            // the light of the emblem falls on the top of the card
            Color mood = emblem.mood();
            g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, 0), 200f, new float[]{0f, 1f},
                    new Color[]{Theme.alpha(mood, 0.20f), Theme.alpha(mood, 0f)}));
            g.fillRect(2, 2, w - 4, 200);
            g.dispose();
        }
    }

    /**
     * One or more lines of text in the middle of the card, with a small sign
     * in front for errors and notices. The text wraps to the width it gets.
     */
    protected static final class Note extends A11yComponent {
        /** What kind of text it is; the kind gives the color and the sign. */
        public enum Kind { PLAIN, ERROR, NOTICE, GOOD }

        private final Font font;
        private Kind kind = Kind.PLAIN;
        private String text = "";
        private List<String> lines = List.of();
        private int wrappedFor = -1;
        private double shown = 1;

        Note(Font font) {
            super(AccessibleRole.LABEL);
            this.font = font;
            setOpaque(false);
            setFocusable(false);
        }

        /** Changes the text; an empty text keeps the room of one line, so the card does not jump. */
        void say(Kind kind, String text) {
            String next = text == null ? "" : text.trim();
            boolean fresh = !next.isEmpty() && !(next.equals(this.text) && kind == this.kind);
            this.kind = kind;
            this.text = next;
            getAccessibleContext().setAccessibleName(next);
            int before = lines.size();
            wrap(Math.max(getWidth(), ROW_W));
            if (lines.size() != before) {
                setMaximumSize(null);
                setMaximumSize(new Dimension(Integer.MAX_VALUE, getPreferredSize().height));
                revalidate();
            }
            if (fresh && kind != Kind.PLAIN && !Anim.reducedMotion()) {
                Anim.run(240, Anim.Ease.OUT_CUBIC, t -> {
                    shown = t;
                    repaint();
                });
            }
            repaint();
        }

        String text() {
            return text;
        }

        private int signWidth() {
            return kind == Kind.PLAIN ? 0 : 24;
        }

        /**
         * Breaks the text into lines for the given width. When it needs more
         * than one line, the lines are made about the same length, so no
         * single word is left alone on the last line.
         */
        private void wrap(int width) {
            wrappedFor = width;
            List<String> widest = linesFor(width);
            lines = widest;
            for (int narrower = width - 12; widest.size() > 1 && narrower > width / 2; narrower -= 12) {
                List<String> tighter = linesFor(narrower);
                if (tighter.size() > widest.size()) {
                    break;
                }
                lines = tighter;
            }
        }

        private List<String> linesFor(int width) {
            FontMetrics fm = getFontMetrics(font);
            List<String> out = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                String longer = line.length() == 0 ? word : line + " " + word;
                int room = width - (out.isEmpty() ? signWidth() : 0);
                if (line.length() > 0 && fm.stringWidth(longer) > room) {
                    out.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(longer);
                }
            }
            if (line.length() > 0) {
                out.add(line.toString());
            }
            return out;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(font);
            return new Dimension(ROW_W, Math.max(1, lines.size()) * (fm.getHeight() + 1));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (text.isEmpty()) {
                return;
            }
            if (wrappedFor != getWidth()) {
                wrap(getWidth());
            }
            Graphics2D g = Theme.quality(g0);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(shown)));
            g.translate(0, (1 - shown) * 5);
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            int lineH = fm.getHeight() + 1;
            Color color = switch (kind) {
                case PLAIN -> Theme.CHALK_DIM;
                case ERROR -> Theme.DANGER;
                case NOTICE -> Theme.GOLD;
                case GOOD -> Theme.SUCCESS;
            };
            for (int i = 0; i < lines.size(); i++) {
                int textW = fm.stringWidth(lines.get(i));
                int sign = i == 0 ? signWidth() : 0;
                double x = (getWidth() - textW - sign) / 2.0;
                double baseline = i * lineH + fm.getAscent();
                if (sign > 0) {
                    paintSign(g, x, i * lineH + (lineH - 17) / 2.0, color);
                }
                g.setColor(color);
                g.drawString(lines.get(i), (float) (x + sign), (float) baseline);
            }
            g.dispose();
        }

        /** The small round sign before the text: ! for an error, a clock for a notice, a check when all is well. */
        private void paintSign(Graphics2D g, double x, double y, Color color) {
            double side = 17;
            switch (kind) {
                case ERROR -> {
                    g.setColor(Theme.alpha(color, 0.18f));
                    g.fill(new Ellipse2D.Double(x, y, side, side));
                    g.setColor(color);
                    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(new Line2D.Double(x + side / 2, y + 4.4, x + side / 2, y + 9.4));
                    g.fill(new Ellipse2D.Double(x + side / 2 - 1.2, y + 11.6, 2.4, 2.4));
                }
                case NOTICE -> Icons.draw(g, Icon.CLOCK, x, y, side, color);
                case GOOD -> Icons.draw(g, Icon.CHECK, x, y, side, color);
                default -> { }
            }
        }
    }

    /** The help line under the card: a dark pill with an icon; every second part of the text is stronger. */
    private static final class Hint extends A11yComponent {
        private static final int HEIGHT = 34;
        private final Icon icon;
        private final String[] parts;

        Hint(Icon icon, String... parts) {
            super(AccessibleRole.LABEL);
            this.icon = icon;
            this.parts = parts;
            setOpaque(false);
            setFocusable(false);
            getAccessibleContext().setAccessibleName(String.join("", parts));
        }

        private Font font(int part) {
            return part % 2 == 1 ? Theme.mono(700, 12.5f) : Theme.ui(500, 13.5f);
        }

        @Override
        public Dimension getPreferredSize() {
            int w = 16 + 16 + 9 + 18;
            for (int i = 0; i < parts.length; i++) {
                w += getFontMetrics(font(i)).stringWidth(parts[i]);
            }
            return new Dimension(w, HEIGHT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D pill = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, h, h);
            g.setColor(new Color(3, 14, 18, 150));
            g.fill(pill);
            g.setColor(Theme.LINE);
            g.draw(pill);
            Icons.draw(g, icon, 16, (h - 15) / 2.0, 15, Theme.GOLD);
            double x = 16 + 16 + 9;
            FontMetrics base = getFontMetrics(font(0));
            float baseline = (float) ((h - base.getHeight()) / 2.0 + base.getAscent());
            for (int i = 0; i < parts.length; i++) {
                g.setFont(font(i));
                g.setColor(i % 2 == 1 ? Theme.CHALK : Theme.CHALK_DIM);
                g.drawString(parts[i], (float) x, baseline);
                x += g.getFontMetrics().stringWidth(parts[i]);
            }
            g.dispose();
        }
    }
}
