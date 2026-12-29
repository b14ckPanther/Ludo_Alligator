package View.screens;

import View.ui.Turned;
import View.MainFrame;
import View.Screen;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.LockEmblem;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.geom.Point2D;

/**
 * The look all the admin screens share: the game room at night behind one
 * glass card, and a Back button in the top left corner. A screen can also
 * have the round emblem on the card's top edge, one line of help under the
 * card, and a heading and a button on the room next to Back.
 *
 * <p>Only the room around the card moves (lanterns, fireflies), so a new
 * frame paints just these margins and not the card with everything on it.
 */
abstract class NightScreen extends Screen {
    /** Room left and right of the things that stand on the room itself. */
    protected static final int EDGE = 48;
    /** How much of the emblem's ring stands out above the card. */
    protected static final int EMBLEM_ABOVE = 62;
    /** Where the Back button is, below the title bar, and how high the row next to it is. */
    private static final int HEADER_TOP = 22;
    private static final int HEADER_HEIGHT = 40;
    /** How far below its place the card starts when the screen opens. */
    private static final int RISE = 14;

    private final NightRoom room = new NightRoom(this::roomMoved);
    private final Card card = new Card();
    private final Margin[] margins = {new Margin(), new Margin(), new Margin(), new Margin()};
    private final JPanel layer;
    private final GameButton back;
    private final Runnable onBack;
    private LockEmblem emblem;
    private boolean lightFollowsEmblem;
    private HintPill hint;
    private Heading heading;
    private JComponent cornerAction;
    /** Where the card stands when it is not moving; the room keeps its shadow and glass for this place. */
    private Rectangle cardHome = new Rectangle();
    private double shake;
    private double risen = 1;
    private boolean roomSettled;
    private boolean closed;

    /**
     * @param backIcon the icon of the corner button
     * @param escBack  true if Esc does the same as the corner button
     */
    protected NightScreen(String backText, Icon backIcon, Runnable onBack, boolean escBack) {
        this.onBack = onBack;
        back = new GameButton(backText, backIcon, GameButton.Variant.GHOST).size(HEADER_HEIGHT, 14f).onClick(this::goBack);

        layer = new JPanel(null) {
            @Override
            public void doLayout() {
                Turned.round(card);
                place();
            }

            @Override
            protected void paintComponent(Graphics g0) {
                // the margins paint the room around the card; what is left is the part under it
                Graphics2D g = (Graphics2D) g0.create();
                g.clipRect(cardHome.x, cardHome.y, cardHome.width, cardHome.height);
                Rectangle clip = g.getClipBounds();
                if (clip == null || !clip.isEmpty()) {
                    room.paint(g, getWidth(), getHeight(), cardHome);
                }
                g.dispose();
            }

            @Override
            public boolean isOptimizedDrawingEnabled() {
                return false; // the emblem lies on top of the card, the card on top of the margins
            }
        };
        layer.setOpaque(true);
        layer.setBackground(Theme.INK);
        layer.add(card);
        layer.add(back);
        for (Margin margin : margins) {
            layer.add(margin);
        }
        add(layer, BorderLayout.CENTER);

        if (escBack) {
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "back");
            getActionMap().put("back", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    escape();
                }
            });
        }
    }

    // ------------------------------------------------------------ what a screen can put on it

    /** The glass card; the screen gives it a border and its content. */
    protected final JPanel card() {
        return card;
    }

    /**
     * Puts the round emblem on the card's top edge.
     *
     * @param lightFollows true if the emblem changes its color while the screen is open,
     *                     so the light it throws on the card has to follow
     */
    protected final void setEmblem(LockEmblem emblem, boolean lightFollows) {
        this.emblem = emblem;
        this.lightFollowsEmblem = lightFollows;
        layer.add(emblem, 0);
    }

    /** The help line under the card; every second part is shown stronger. */
    protected final HintPill setHint(Icon icon, String... parts) {
        hint = new HintPill(icon, parts);
        onRoom(hint);
        return hint;
    }

    /** A title and one line under it on the room, right of the Back button. */
    protected final void setHeading(String title, String subtitle) {
        heading = new Heading(title, subtitle);
        onRoom(heading);
    }

    /** A button in the top right corner of the room, on the row of the Back button. */
    protected final void setCornerAction(JComponent action) {
        cornerAction = action;
        onRoom(action);
    }

    /** Above the margins, which have to stay at the bottom. */
    private void onRoom(JComponent c) {
        layer.add(c, layer.getComponentCount() - margins.length);
    }

    /**
     * Where the card stands in a window of w x h. This one puts a card of
     * {@link #cardWidth()} and the height its content needs in the middle,
     * with room for the emblem above and the help line under it.
     */
    protected Rectangle cardPlace(int w, int h) {
        int top = MainFrame.titleBarInset();
        int cardW = Math.min(cardWidth(), w - 40);
        int cardH = card.getPreferredSize().height;
        int above = emblem == null ? 0 : EMBLEM_ABOVE;
        int under = hint == null ? 0 : 16 + hint.getPreferredSize().height;
        int cardY = top + (int) Math.max(8, (h - top - above - cardH - under) * 0.45) + above;
        return new Rectangle((w - cardW) / 2, cardY, cardW, cardH);
    }

    protected int cardWidth() {
        return 460;
    }

    /**
     * A place for a wide card under the row with the Back button: as wide as
     * the window allows up to {@code maxWidth}, and {@code height} high or
     * as high as fits. A height of 0 takes all the room there is.
     */
    protected final Rectangle placeUnderHeader(int w, int h, int maxWidth, int height) {
        int top = MainFrame.titleBarInset() + HEADER_TOP + HEADER_HEIGHT + 14;
        int under = hint == null ? 0 : 14 + hint.getPreferredSize().height;
        int room = h - top - 26;
        int cardW = Math.min(maxWidth, w - 2 * EDGE);
        int cardH = height <= 0 ? room : Math.min(height, room);
        // the help line only stays when there is room for it under the card
        int free = room - cardH - under;
        int cardY = top + (int) (Math.max(0, free) * 0.4);
        return new Rectangle((w - cardW) / 2, cardY, cardW, cardH);
    }

    // ------------------------------------------------------------ layout

    /** Puts the card in its place, with the emblem on its top edge and the help line under it. */
    private void place() {
        int w = layer.getWidth();
        int h = layer.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        placeHeader(w);
        cardHome = cardPlace(w, h);
        int moved = (int) Math.round((1 - risen) * RISE);
        card.setBounds(cardHome.x + (int) Math.round(shake * 7), cardHome.y + moved, cardHome.width, cardHome.height);
        if (emblem != null) {
            Dimension e = emblem.getPreferredSize();
            int ringTop = (int) (e.height / 2.0 - 57);
            emblem.setBounds((w - e.width) / 2, cardHome.y + moved - EMBLEM_ABOVE - ringTop, e.width, e.height);
        }
        if (hint != null) {
            Dimension size = hint.getPreferredSize();
            int hintW = Math.min(size.width, w - 40);
            int y = cardHome.y + cardHome.height + (emblem == null ? 14 : 16);
            hint.setVisible(y + size.height <= h - 6);
            hint.setBounds((w - hintW) / 2, y + moved, hintW, size.height);
        }
        placeMargins(w, h);
    }

    /** Back, the heading and the button in the corner. */
    private void placeHeader(int w) {
        int top = MainFrame.titleBarInset() + HEADER_TOP;
        Dimension b = back.getPreferredSize();
        back.setBounds(EDGE, top, b.width, b.height);
        int right = w - EDGE;
        if (cornerAction != null) {
            Dimension a = cornerAction.getPreferredSize();
            cornerAction.setBounds(right - a.width, top + (HEADER_HEIGHT - a.height) / 2, a.width, a.height);
            right -= a.width + 16;
        }
        if (heading != null) {
            int x = EDGE + b.width + 14;
            int headingH = heading.getPreferredSize().height;
            heading.setBounds(x, top + (HEADER_HEIGHT - headingH) / 2, Math.max(0, right - x), headingH);
        }

        if (View.ui.Words.rightToLeft()) {
            for (JComponent c : new JComponent[]{back, cornerAction, heading}) {
                if (c != null) {
                    c.setLocation(w - c.getX() - c.getWidth(), c.getY());
                }
            }
        }
    }

    private void placeMargins(int w, int h) {
        // the room around the card, in four parts; the top and the bottom one also
        // go behind the card's round corners
        int corner = NightRoom.CARD_ARC / 2;
        int topEnd = Math.max(0, Math.min(h, cardHome.y + corner));
        int bottomStart = Math.max(topEnd, Math.min(h, cardHome.y + cardHome.height - corner));
        margins[0].setBounds(0, 0, w, topEnd);
        margins[1].setBounds(0, bottomStart, w, h - bottomStart);
        margins[2].setBounds(0, topEnd, Math.max(0, cardHome.x), bottomStart - topEnd);
        int rightStart = Math.min(w, cardHome.x + cardHome.width);
        margins[3].setBounds(rightStart, topEnd, w - rightStart, bottomStart - topEnd);
    }

    /**
     * The room has a new frame. Only its margins are painted again, and the
     * emblem; the whole screen only while the room's picture still comes in,
     * or when the light on the card has to follow the emblem.
     */
    private void roomMoved() {
        if (lightFollowsEmblem || !roomSettled) {
            roomSettled = room.settled();
            layer.repaint();
            return;
        }
        for (Margin margin : margins) {
            margin.repaint();
        }
        if (emblem != null) {
            emblem.repaint();
        }
    }

    // ------------------------------------------------------------ what a screen can do

    /** A wrong try: the card shakes from side to side. */
    protected final void shake() {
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

    /** What Esc does; the Back button's action unless the screen has something to close first. */
    protected void escape() {
        goBack();
    }

    protected final void goBack() {
        if (!closed) {
            onBack.run();
        }
    }

    /** After the screen's work is done: Back and Esc do nothing any more, the next screen is on its way. */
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
    public boolean keepsPlaceAfter(Screen previous) {
        return previous instanceof NightScreen; // the same room: only the cards change
    }

    @Override
    public void ahead(Graphics2D g) {
        room.paint(g, layer.getWidth(), layer.getHeight(), cardHome);
        room.paintGlass(g, layer.getWidth(), layer.getHeight(), cardHome);
    }

    @Override
    public void onShow() {
        room.start();
        if (emblem != null) {
            emblem.enter();
        }
        if (!Anim.reducedMotion()) {
            // the card comes up into its place while the window fades the screen in
            risen = 0;
            Anim.run(460, Anim.Ease.OUT_CUBIC, t -> {
                risen = t;
                place();
                layer.repaint();
            });
        }
    }

    @Override
    public void onHide() {
        room.stop();
    }

    /** The glass card. Its glass comes from the room, so it shows what is behind it, blurred. */
    private final class Card extends JPanel {
        Card() {
            super(new BorderLayout());
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            int w = getWidth();
            room.paintGlass(g, layer.getWidth(), layer.getHeight(), cardHome);
            if (emblem != null) {
                // the light of the emblem falls on the top of the card
                Color mood = emblem.mood();
                g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, 0), 200f, new float[]{0f, 1f},
                        new Color[]{Theme.alpha(mood, 0.20f), Theme.alpha(mood, 0f)}));
                g.fillRect(2, 2, w - 4, 200);
            }
            g.dispose();
        }
    }

    /** One part of the room around the card. It can be painted again without the card. */
    private final class Margin extends JComponent {
        Margin() {
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.translate(-getX(), -getY());
            room.paint(g, layer.getWidth(), layer.getHeight(), cardHome);
            g.dispose();
        }
    }

    /** The title on the room and the line under it. */
    private static final class Heading extends A11yComponent {
        private final String title;
        private final String subtitle;

        Heading(String title, String subtitle) {
            super(AccessibleRole.LABEL);
            this.title = title;
            this.subtitle = subtitle;
            setOpaque(false);
            setFocusable(false);
            getAccessibleContext().setAccessibleName(Words.say(title));
            getAccessibleContext().setAccessibleDescription(Words.say(subtitle));
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics big = getFontMetrics(Theme.display(900, 21f));
            FontMetrics small = getFontMetrics(Theme.ui(500, 13.5f));
            return new Dimension(Math.max(Words.width(big, title), Words.width(small, subtitle)) + 4,
                    big.getHeight() + small.getHeight());
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            g.setFont(Theme.display(900, 21f));
            FontMetrics big = g.getFontMetrics();
            g.setColor(Theme.CHALK);
            Words.draw(g, title, 0f, big.getAscent());
            g.setFont(Theme.ui(500, 13.5f));
            FontMetrics small = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            Words.draw(g, View.ui.Text.fit(Words.say(subtitle), getWidth(), small::stringWidth), 0f,
                    big.getHeight() + small.getAscent());
            g.dispose();
        }
    }
}
