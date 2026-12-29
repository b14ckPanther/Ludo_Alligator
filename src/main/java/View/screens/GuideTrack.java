package View.screens;

import Model.PlayerColor;
import View.screens.GuideArt.Mark;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * The way through the guide, drawn as a row of board squares: one square per
 * chapter, and a pawn that hops to the chapter being read. A click on a
 * square opens its chapter; with the keyboard the left and right arrows move
 * the pawn.
 */
final class GuideTrack extends A11yComponent {
    private static final GuideChapter[] CHAPTERS = GuideChapter.values();
    private static final double TILE = 46;

    private int selected;
    /** Where the pawn is drawn: the same as selected, or between two squares while it hops. */
    private double pawnAt;
    private double pawnLift;
    private Anim.Tween hopping;
    private int hovered = -1;
    private boolean focused;
    private Consumer<GuideChapter> onPick = c -> { };

    GuideTrack() {
        super(AccessibleRole.PAGE_TAB_LIST);
        setOpaque(false);
        setFocusable(true);
        describe();
        followMouse();
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                focused = true;
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                focused = false;
                repaint();
            }
        });
        followKeys();
    }

    private void followMouse() {
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int over = squareAt(Words.turned(e.getX(), getWidth()), e.getY());
                if (over != hovered) {
                    hovered = over;
                    setCursor(Cursor.getPredefinedCursor(over >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = -1;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                int over = squareAt(Words.turned(e.getX(), getWidth()), e.getY());
                if (over >= 0) {
                    requestFocusInWindow();
                    pick(over);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private void followKeys() {
        getInputMap().put(KeyStroke.getKeyStroke(Words.rightToLeft() ? "RIGHT" : "LEFT"), "before");
        getInputMap().put(KeyStroke.getKeyStroke(Words.rightToLeft() ? "LEFT" : "RIGHT"), "after");
        getActionMap().put("before", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                pick(selected - 1);
            }
        });
        getActionMap().put("after", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                pick(selected + 1);
            }
        });
    }

    /** Called with the chapter of the square the player picked. */
    void onPick(Consumer<GuideChapter> listener) {
        this.onPick = listener;
    }

    private void pick(int index) {
        if (index < 0 || index >= CHAPTERS.length || index == selected) {
            return;
        }
        onPick.accept(CHAPTERS[index]);
    }

    /** Moves the pawn to a chapter. */
    void select(GuideChapter chapter) {
        int to = chapter.ordinal();
        if (to == selected) {
            return;
        }
        selected = to;
        describe();
        if (hopping != null) {
            hopping.cancel();
        }
        double from = pawnAt;
        hopping = Anim.run(460, Anim.Ease.IN_OUT_CUBIC, v -> {
            pawnAt = Anim.lerp(from, to, v);
            pawnLift = Math.sin(Math.PI * v);
            repaint();
        });
    }

    private void describe() {
        getAccessibleContext().setAccessibleName(Words.say("Chapters"));
        getAccessibleContext().setAccessibleDescription(Words.say("Chapter " + (selected + 1) + " of " + CHAPTERS.length + ": "
                + CHAPTERS[selected].title() + ". The left and right arrow keys change the chapter."));
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(760, 104);
    }

    private double gap() {
        return Math.min(112, (getWidth() - 20.0) / CHAPTERS.length);
    }

    private double middleOf(double index) {
        double gap = gap();
        return getWidth() / 2.0 + (index - (CHAPTERS.length - 1) / 2.0) * gap;
    }

    private double tileTop() {
        return getHeight() - 26 - TILE;
    }

    private int squareAt(int x, int y) {
        for (int i = 0; i < CHAPTERS.length; i++) {
            if (Math.abs(x - middleOf(i)) <= gap() / 2 && y >= tileTop() - 12) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        double mid = tileTop() + TILE / 2;

        paintWay(g, mid);

        g.setFont(Theme.drawn(600, 12f));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < CHAPTERS.length; i++) {
            paintSquare(g, i, fm);
        }

        paintPawn(g, mid);

        if (focused) {
            g.setColor(Theme.alpha(Theme.CHALK, 0.85f));
            g.setStroke(new BasicStroke(2f));
            double left = middleOf(0) - gap() / 2 + 2;
            double right = middleOf(CHAPTERS.length - 1) + gap() / 2 - 2;
            g.draw(new RoundRectangle2D.Double(left, 1, right - left, getHeight() - 2, 26, 26));
        }
        g.dispose();
    }

    /** The way between the squares: dots, in color up to the pawn. */
    private void paintWay(Graphics2D g, double mid) {
        for (int i = 0; i < CHAPTERS.length - 1; i++) {
            double from = middleOf(i) + TILE / 2 + 5;
            double to = middleOf(i + 1) - TILE / 2 - 5;
            int dots = Math.max(1, (int) ((to - from) / 11));
            for (int d = 0; d < dots; d++) {
                double x = from + (to - from) * (d + 0.5) / dots;
                boolean passed = i + (d + 0.5) / dots < pawnAt;
                g.setColor(passed ? Theme.alpha(CHAPTERS[i + 1].accent(), 0.85f) : Theme.alpha(Color.WHITE, 0.2f));
                g.fill(new Ellipse2D.Double(x - 2, mid - 2, 4, 4));
            }
        }
    }

    /** The square of one chapter with its short title under it. */
    private void paintSquare(Graphics2D g, int i, FontMetrics fm) {
        double top = tileTop();
        double mid = top + TILE / 2;
        GuideChapter chapter = CHAPTERS[i];
        double cx = middleOf(i);
        boolean reached = i <= selected;
        boolean here = i == selected;
        double grow = here ? 1.08 : i == hovered ? 1.05 : 1;
        if (here) {
            g.setColor(Theme.alpha(chapter.accent(), 0.28f));
            g.fill(new Ellipse2D.Double(cx - TILE * 0.95, mid - TILE * 0.8, TILE * 1.9, TILE * 1.6));
        }
        Graphics2D gt = (Graphics2D) g.create();
        if (!reached && i != hovered) {
            gt.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
        }
        gt.translate(cx - TILE * grow / 2, mid - TILE * grow / 2);
        gt.scale(TILE * grow, TILE * grow);
        GuideArt.tile(gt, 0, 0, chapter.accent(), Mark.NONE);
        Icons.draw(gt, chapter.icon(), 0.25, 0.25, 0.5, Color.WHITE);
        gt.dispose();
        if (here) {
            g.setColor(Theme.alpha(Color.WHITE, 0.9f));
            g.setStroke(new BasicStroke(2f));
            double s = TILE * grow + 5;
            g.draw(new RoundRectangle2D.Double(cx - s / 2, mid - s / 2, s, s, s * 0.32, s * 0.32));
        }
        g.setColor(here ? Theme.CHALK : i == hovered ? Theme.CHALK : reached ? Theme.CHALK_DIM : Theme.CHALK_FAINT);
        g.setFont(Theme.drawn(here ? 700 : 600, 12f));
        Words.draw(g, chapter.shortTitle(), (float) (cx - Words.width(g.getFontMetrics(), chapter.shortTitle()) / 2.0),
                (float) (top + TILE + 8 + fm.getAscent()));
    }

    /** The pawn on its square, or in the air between two squares. */
    private void paintPawn(Graphics2D g, double mid) {
        double x = middleOf(pawnAt);
        double foot = TILE * 0.33;
        double lift = pawnLift * 26;
        double near = 1 / (1 + lift / 30);
        g.setColor(new Color(10, 6, 0, (int) (110 * near)));
        g.fill(new Ellipse2D.Double(x - foot * near, mid + 3 - foot * 0.5 * near, foot * 2 * near, foot * near));
        GraphicsConfiguration gc = getGraphicsConfiguration();
        double pixels = gc == null ? 1 : gc.getDefaultTransform().getScaleX();
        GuideArt.piece(g, Theme.player(PlayerColor.YELLOW), x, mid + 5 - lift, foot, pixels);
    }
}
