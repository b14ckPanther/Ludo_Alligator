package View.screens;

import Model.Board;
import Model.PlayerColor;
import Model.Square;
import View.screens.GuideArt.Mark;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The moving picture of one chapter of the guide: a few seconds that show
 * the rule and then start again. A scene is drawn in a box of
 * {@link #WIDTH} x {@link #HEIGHT} with (0, 0) in the middle; the page makes
 * it bigger or smaller to fit the window.
 */
abstract class GuideScene {
    static final double WIDTH = 660;
    static final double HEIGHT = 480;

    private final Map<String, Still> stills = new HashMap<>();
    private double stillPixels;

    /** Seconds until the scene starts again. */
    abstract double length();

    /** The moment that says the most; shown as a still picture when motion is reduced. */
    abstract double poster();

    /** Which of the chapter's three steps is being shown at this moment (0 to 2), or -1. */
    abstract int step(double t, int round);

    /**
     * Draws the scene.
     *
     * @param t      seconds since the scene started (0 to length)
     * @param round  how many times it has played before, so a scene can show something else each time
     * @param pixels screen pixels for one unit of g
     */
    abstract void paint(Graphics2D g, double t, int round, double pixels);

    /**
     * Draws a part of the scene that never changes. It is painted once into an
     * image with exactly the pixels of the screen, and from then on the image
     * is only copied, so every frame stays cheap. When the part is drawn
     * bigger or smaller for a moment (a board that grows), the same image is
     * stretched instead of painted again.
     */
    protected final void still(Graphics2D g, String key, double pixels, Consumer<Graphics2D> painter) {
        double q = Math.max(0.25, Math.min(6, pixels));
        if (Math.abs(q - stillPixels) > 1e-9) {
            stills.clear();
            stillPixels = q;
        }
        Still still = stills.computeIfAbsent(key, k -> Still.paint(q, painter));
        AffineTransform at = g.getTransform();
        boolean straight = at.getShearX() == 0 && at.getShearY() == 0
                && Math.abs(at.getScaleX() - q) < 1e-6 && Math.abs(at.getScaleY() - q) < 1e-6;
        if (straight) {
            // the image has the pixels of the screen: copy it, at the nearest whole pixel
            Graphics2D gd = (Graphics2D) g.create();
            gd.setTransform(new AffineTransform());
            gd.drawImage(still.image, (int) Math.round(at.getTranslateX() + still.x),
                    (int) Math.round(at.getTranslateY() + still.y), null);
            gd.dispose();
            return;
        }
        AffineTransform place = AffineTransform.getTranslateInstance(still.x / q, still.y / q);
        place.scale(1 / q, 1 / q);
        g.drawImage(still.image, place, null);
    }

    /**
     * How far the scene draws round its middle, in its own units: its box,
     * and the still parts that reach out of it (a light under a board).
     */
    final Rectangle2D reach() {
        Rectangle2D all = new Rectangle2D.Double(-WIDTH / 2, -HEIGHT / 2, WIDTH, HEIGHT);
        for (Still still : stills.values()) {
            all.add(new Rectangle2D.Double(still.x / stillPixels, still.y / stillPixels,
                    still.image.getWidth() / stillPixels, still.image.getHeight() / stillPixels));
        }
        return all;
    }

    /** A still part, cut to what it really covers; (x, y) is its corner in pixels from the middle of the scene. */
    private record Still(BufferedImage image, int x, int y) {
        /** Room round the box for what reaches out of it. */
        private static final double MARGIN = 160;

        static Still paint(double q, Consumer<Graphics2D> painter) {
            int w = (int) Math.ceil((WIDTH + MARGIN * 2) * q);
            int h = (int) Math.ceil((HEIGHT + MARGIN * 2) * q);
            BufferedImage made = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D raw = made.createGraphics();
            Graphics2D gi = Theme.quality(raw);
            gi.translate(w / 2, h / 2);
            gi.scale(q, q);
            painter.accept(gi);
            gi.dispose();
            raw.dispose();
            // keep only the part with something in it
            int[] alpha = made.getAlphaRaster().getPixels(0, 0, w, h, (int[]) null);
            int minX = w;
            int minY = h;
            int maxX = -1;
            int maxY = -1;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (alpha[y * w + x] != 0) {
                        minX = Math.min(minX, x);
                        maxX = Math.max(maxX, x);
                        minY = Math.min(minY, y);
                        maxY = Math.max(maxY, y);
                    }
                }
            }
            if (maxX < 0) {
                return new Still(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB_PRE), 0, 0);
            }
            BufferedImage cut = new BufferedImage(maxX - minX + 1, maxY - minY + 1, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D gc = cut.createGraphics();
            gc.drawImage(made, -minX, -minY, null);
            gc.dispose();
            return new Still(cut, minX - w / 2, minY - h / 2);
        }
    }

    /** Lets go of the images, when the guide is closed. */
    final void forget() {
        stills.clear();
    }

    static GuideScene of(GuideChapter chapter) {
        return switch (chapter) {
            case GOAL -> new GuideBoardScenes.Goal();
            case TURN -> new GuideBoardScenes.Turn();
            case CAPTURE -> new GuideBoardScenes.Capture();
            case BLOCK -> new GuideBoardScenes.Block();
            case LEVELS -> new GuideCardScenes.Levels();
            case QUESTIONS -> new GuideCardScenes.Questions();
            case SURPRISES -> new GuideCardScenes.Surprises();
            case HELP -> new GuideCardScenes.Help();
        };
    }

    // ------------------------------------------------------- shared pieces

    /** Where the die of the player stands in most scenes: top left, with the words next to it. */
    protected static final double HUD_X = -262;
    protected static final double HUD_Y = -204;

    /** A few words next to the die, about what is happening now. */
    protected static void say(Graphics2D g, String text, Color dot, double shown) {
        GuideArt.chip(g, HUD_X + 46, HUD_Y, text, dot, shown, true);
    }

    /**
     * The die of the player whose turn it is, on a small dark plate with its
     * middle at (cx, cy) and a ring in the player's color.
     */
    protected static void tray(Graphics2D g0, double cx, double cy, Color player, int face, double rolling, double t,
                               double shown) {
        if (shown <= 0.01) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, shown)));
        double s = 68;
        GuideArt.plate(g, cx - s / 2, cy - s / 2, s, s, 22);
        g.setColor(Theme.alpha(player, 0.85f));
        g.setStroke(new BasicStroke(2f));
        g.draw(new RoundRectangle2D.Double(cx - s / 2 + 1, cy - s / 2 + 1, s - 2, s - 2, 21, 21));
        GuideArt.die(g, cx, cy, 38, face, rolling, t);
        g.dispose();
    }

    /** The squares of the real board, drawn like in a game; only those left of maxCol and above maxRow. */
    protected static void squares(Graphics2D gp, Board board, int maxCol, int maxRow) {
        for (Square sq : board.squares()) {
            if (sq.col() >= maxCol || sq.row() >= maxRow) {
                continue;
            }
            int c = sq.col();
            int r = sq.row();
            PlayerColor owner = sq.owner();
            switch (sq.type()) {
                case START -> GuideArt.tile(gp, c, r, Theme.player(owner), Mark.START);
                case HOME -> GuideArt.tile(gp, c, r, Theme.mix(Theme.player(owner), Color.WHITE, 0.08f), Mark.HOME);
                case ARROW -> GuideArt.tile(gp, c, r, Theme.playerLight(owner), Mark.ARROW, Theme.playerDeep(owner),
                        owner.quadrant());
                case SAFE -> GuideArt.tile(gp, c, r, Theme.TILE, Mark.STAR);
                case QUESTION -> GuideArt.tile(gp, c, r, Theme.level(sq.questionLevel()), Mark.QUESTION, null,
                        sq.questionLevel().steps());
                case SURPRISE -> GuideArt.tile(gp, c, r, GuideArt.SURPRISE, Mark.GIFT);
                case FINISH -> { }
                default -> GuideArt.tile(gp, c, r, Theme.TILE, Mark.NONE);
            }
        }
    }

    /** Turns a point 90 degrees clockwise round the middle of a board of n squares, once per turn. */
    protected static double[] turned(double x, double y, int turns, int n) {
        for (int i = 0; i < turns; i++) {
            double nx = n - y;
            y = x;
            x = nx;
        }
        return new double[]{x, y};
    }

    /** The top left corner of a color's castle on a board of n squares. */
    protected static double[] castleCorner(PlayerColor color, int n) {
        double off = (n - 15) / 2.0;
        double[] a = turned(off, off, color.quadrant(), n);
        double[] b = turned(off + 6, off + 6, color.quadrant(), n);
        return new double[]{Math.min(a[0], b[0]), Math.min(a[1], b[1])};
    }

    /** The finish in the middle of the board: four triangles in the player colors and a crown. */
    protected static void middle(Graphics2D gp, int n) {
        double off = (n - 15) / 2.0;
        double mid = n / 2.0;
        for (PlayerColor color : PlayerColor.values()) {
            double[] a = turned(off + 6, off + 6, color.quadrant(), n);
            double[] b = turned(off + 6, off + 9, color.quadrant(), n);
            GeneralPath tri = new GeneralPath();
            tri.moveTo(a[0], a[1]);
            tri.lineTo(b[0], b[1]);
            tri.lineTo(mid, mid);
            tri.closePath();
            gp.setPaint(new GradientPaint((float) ((a[0] + b[0]) / 2), (float) ((a[1] + b[1]) / 2),
                    Theme.mix(Theme.player(color), Color.WHITE, 0.15f), (float) mid, (float) mid, Theme.playerDeep(color)));
            gp.fill(tri);
            gp.setColor(Theme.alpha(Color.WHITE, 0.6f));
            gp.setStroke(new BasicStroke(0.04f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            gp.draw(tri);
        }
        double r = 0.42;
        gp.setPaint(new RadialGradientPaint(new Point2D.Double(mid - r * 0.3, mid - r * 0.3), (float) (r * 1.4),
                new float[]{0, 1}, new Color[]{Color.WHITE, Theme.SLAB}));
        gp.fill(new Ellipse2D.Double(mid - r, mid - r, r * 2, r * 2));
        Icons.draw(gp, Icon.CROWN, mid - r * 0.62, mid - r * 0.66, r * 1.24, new Color(0xC8952A));
        gp.setColor(Theme.alpha(new Color(0xC8952A), 0.55f));
        gp.setStroke(new BasicStroke(0.035f));
        gp.draw(new Ellipse2D.Double(mid - r, mid - r, r * 2, r * 2));
    }

    // ------------------------------------------------------------ the pawns

    /** One pawn of a scene at one moment. */
    protected record Pawn(Color color, double x, double y, double lift, double size, double squash) {
        Pawn(Color color, double x, double y) {
            this(color, x, y, 0, 1, 0);
        }

        /** A pawn at the place {@link GuideArt#hop} gives. */
        static Pawn hopping(Color color, double[] at, double size) {
            return new Pawn(color, at[0], at[1], at[2], size, at[3]);
        }
    }

    /** Draws the pawns from the back of the board to the front, so the near ones cover the far ones. */
    protected static void pawns(Graphics2D g, GuideArt.Plane plane, List<Pawn> pawns, double pixels) {
        List<Pawn> sorted = new ArrayList<>(pawns);
        sorted.sort(Comparator.comparingDouble(p -> plane.at(p.x(), p.y()).y));
        for (Pawn p : sorted) {
            GuideArt.pawn(g, plane, p.color(), p.x(), p.y(), p.lift(), p.size(), 1, p.squash(), pixels);
        }
    }
}
