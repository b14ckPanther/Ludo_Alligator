package View.game;

import View.DesktopWindow;
import View.ui.Anim;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;

/**
 * The die is thrown too hard: it breaks through the edge of the window, falls onto the desktop and bounces there,
 * until the alligator puts its head out, takes it and throws it back. The number was rolled before and does not change.
 * Without room on the screen, or without see-through windows, the same happens on top of the game.
 */
final class DieEscape extends JComponent {
    /** The parts of the scene, one after the other, with their seconds. */
    enum Part {
        FLY(0.8), STUCK(0.45), STEP_BACK(0), FALL(1.9), LIE(0.35), GRAB(1.35), THROW(1.3), SEAL(0.25);

        private final double seconds;

        Part(double seconds) {
            this.seconds = seconds;
        }
    }

    static final List<String> CLIPS = List.of("hunt/glass", "hunt/growl", "hunt/bite", "cutin/slash");
    private static final double JAW = 0.8;
    /** Parts of GRAB: it creeps out, opens its mouth, jumps at the die and closes it. */
    private static final double CREEP = 0.5;
    private static final double SNAP = 0.8;
    /** The part of THROW in which it shakes the die, before it lets go. */
    private static final double SHAKE = 0.5;

    private final BrokenGlass broken = new BrokenGlass();
    private final AlligatorPainter alligator;
    private Part part;
    private double time;
    private int bounced;
    private boolean snapped;
    private boolean opened;
    private Point2D from = new Point2D.Double();
    /** Where all of it happens: on the screen, or in this component when nothing leaves the window. */
    private EscapePlace place;
    private int side;
    private OverDesktop over;
    private Anim.Tween running;
    private Runnable after;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    DieEscape(AlligatorModel model) {
        alligator = new AlligatorPainter(model);
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    static boolean isAllowed() {
        return Quality.scenes() && Settings.on(Settings.Flag.DESKTOP);
    }

    /** What lies under the scene. It is painted once, when the die flies. */
    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    boolean isOpen() {
        return part != null;
    }

    /** @param start where the die lies now, in this component. {@code done} always runs, also without the scene */
    void play(Point2D start, Runnable done) {
        close();
        if (!isAllowed()) {
            done.run();
            return;
        }
        after = done;
        from = start;
        opened = false;
        snapped = false;
        bounced = 0;
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        side = sideNow(); // only what is visible knows its place on the screen
        begin(Part.FLY);
    }

    /** The side with more desktop. Without room the window goes to the right, so the left gets free. 0 is inside. */
    private int sideNow() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (!(window instanceof DesktopWindow game) || !isShowing() || !game.canStepBack()
                || !OverDesktop.isPossible(window)) {
            return 0;
        }
        int free = EscapePlace.freeSide(onScreen(), screen());
        return free == 0 ? -1 : free;
    }

    private Rectangle onScreen() {
        return new Rectangle(getLocationOnScreen(), getSize());
    }

    /** The screen without the menu bar and the Dock. */
    private Rectangle screen() {
        GraphicsConfiguration screen = getGraphicsConfiguration();
        Rectangle all = screen.getBounds();
        Insets bars = Toolkit.getDefaultToolkit().getScreenInsets(screen);
        return new Rectangle(all.x + bars.left, all.y + bars.top, all.width - bars.left - bars.right,
                all.height - bars.top - bars.bottom);
    }

    private void begin(Part next) {
        part = next;
        time = 0;
        switch (next) {
            case FLY -> Sfx.get().play(Sfx.Sound.DICE_RATTLE);
            case STUCK -> Sfx.get().playClip("hunt/glass", 1f);
            case STEP_BACK -> {
                stepBack();
                return;
            }
            case GRAB -> Sfx.get().playClip("hunt/growl", 1f);
            case SEAL -> {
                closeOver();
                repaint();
            }
            default -> { }
        }
        running = Anim.run((int) (next.seconds * 1000), Anim.Ease.LINEAR, t -> {
            time = t;
            sounds();
            showNow();
        }, () -> {
            if (next == Part.SEAL) {
                skip();
            } else {
                begin(Part.values()[next.ordinal() + 1]);
            }
        });
    }

    private void showNow() {
        if (over == null) {
            repaint();
        } else {
            over.repaint(); // the game under it stands still
        }
    }

    private void sounds() {
        double[] hits = EscapePlace.hits();
        while (part == Part.FALL && bounced < hits.length && time >= hits[bounced]) {
            Sfx.get().play(Sfx.Sound.DICE_LAND, 1f - bounced * 0.22f, 1f + bounced * 0.08f);
            bounced++;
        }
        if (part == Part.GRAB && !snapped && time >= SNAP) {
            snapped = true;
            Sfx.get().playClip("hunt/bite", 1f);
        } else if (part == Part.THROW && snapped && time >= SHAKE) {
            snapped = false;
            Sfx.get().playClip("cutin/slash", 0.5f);
        }
    }

    private void stepBack() {
        if (side == 0) {
            stay();
            return;
        }
        Runnable mine = after;
        Window window = SwingUtilities.getWindowAncestor(this);
        behind = null; // the window gets another size
        setOpaque(false);
        Consumer<Runnable> room = EscapePlace.freeSide(onScreen(), screen()) == 0 ? ((DesktopWindow) window)::makeRoom
                : SwingUtilities::invokeLater;
        room.accept(() -> {
            if (part != Part.STEP_BACK || after != mine) {
                return; // skipped meanwhile
            }
            Rectangle game = onScreen();
            Rectangle screen = screen();
            side = EscapePlace.freeSide(game, screen);
            if (side == 0) {
                stay();
                return;
            }
            opened = true;
            place = EscapePlace.beside(game, screen, side);
            over = new OverDesktop(window, strip(), this::paintOver, this::skip);
            over.setVisible(true);
            repaint();
            begin(Part.FALL);
        });
    }

    private void stay() {
        opened = true;
        place = EscapePlace.inside(new Rectangle(getSize()));
        begin(Part.FALL);
    }

    /** Only the free part of the screen and the hole get the see-through window: less to paint. */
    private Rectangle strip() {
        Rectangle all = getGraphicsConfiguration().getBounds();
        Rectangle2D hole = place.hole();
        double left = side < 0 ? all.getMinX() : hole.getMinX() - hole.getWidth() * 0.2;
        double right = side < 0 ? hole.getMaxX() + hole.getWidth() * 0.2 : all.getMaxX();
        return new Rectangle((int) left, all.y, (int) Math.ceil(right - left), all.height);
    }

    private void closeOver() {
        if (over != null) {
            over.dispose();
            over = null;
        }
    }

    /** Ends the scene now and goes on with the game. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the scene, puts the window back and forgets what comes after it. */
    void close() {
        after = null;
        if (running != null) {
            running.cancel();
            running = null;
        }
        closeOver();
        behind = null;
        if (part != null) {
            part = null;
            setVisible(false);
            if (SwingUtilities.getWindowAncestor(this) instanceof DesktopWindow game) {
                game.comeBack();
            }
        }
    }

    // ------------------------------------------------------------------ the pictures

    /** The place as this component sees it. */
    private EscapePlace here() {
        Rectangle game = new Rectangle(getSize());
        return side == 0 ? EscapePlace.inside(game) : EscapePlace.beside(game, game, side);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (part == null) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        int h = getHeight();
        if (behind != null) {
            g.drawImage(behind, 0, 0, getWidth(), h, null);
        }
        EscapePlace here = here();
        Point2D.Double hit = new Point2D.Double(here.hole().getCenterX(), here.hole().getCenterY());
        if (part == Part.FLY) {
            double t = time;
            // once onto the board, and from there much too far
            double jump = Math.abs(Math.sin(t * Math.PI * 1.75)) * (t < 0.57 ? 0.20 : 0.10) * h;
            paintDie(g, from.getX() + (hit.x - from.getX()) * t, from.getY() + (hit.y - from.getY()) * t - jump,
                    here.size() * (1 + 0.5 * t), t * 1.6);
        } else {
            double shut = part == Part.SEAL ? 1 - time : 1;
            if (opened) {
                broken.paintHole(g, here.hole(), shut, h);
            }
            double grown = part == Part.STUCK ? Anim.Ease.OUT_CUBIC.apply(Math.min(1, time * 2.5)) : 1;
            broken.paintCracks(g, here.hole(), opened, h * 0.42 * grown, shut, h);
            if (!opened) {
                paintDie(g, hit.x, hit.y, here.size() * 1.5, 0.6);
            }
        }
        if (over == null && place != null && opened && part != Part.SEAL) {
            paintActors(g, new Rectangle(getSize()));
        }
        g.dispose();
    }

    private void paintOver(Graphics2D g) {
        Point corner = over.getLocation();
        g.translate(-corner.x, -corner.y);
        paintActors(g, over.getBounds());
    }

    /** The die, and the alligator if it is there, in the pixels of {@link #place}. */
    private void paintActors(Graphics2D g, Rectangle all) {
        switch (part) {
            case FALL -> {
                Point2D.Double at = place.falling(time);
                paintShadow(g, at);
                paintDie(g, at.x, at.y, place.size() * (1.5 - 0.5 * Math.min(1, time * 2)), 3 * (1 - Math.pow(1 - time, 2)));
            }
            case LIE -> lie(g);
            case GRAB -> grab(g, all);
            case THROW -> giveBack(g, all);
            default -> { }
        }
    }

    /** It lies on the desktop and shows no number yet. */
    private void lie(Graphics2D g) {
        Point2D.Double at = place.falling(1);
        paintShadow(g, at);
        paintDie(g, at.x, at.y, place.size(), -1);
    }

    private void grab(Graphics2D g, Rectangle all) {
        double reach = place.reach();
        double nose;
        double jaw;
        if (time < CREEP) {
            nose = Anim.lerp(-0.4, reach * 0.42, Anim.Ease.OUT_CUBIC.apply(time / CREEP));
            jaw = 0.05;
        } else if (time < SNAP) {
            double t = (time - CREEP) / (SNAP - CREEP);
            nose = Anim.lerp(reach * 0.42, reach, t * t * t);
            jaw = JAW * Math.min(1, t * 1.6);
        } else {
            nose = reach;
            jaw = Anim.lerp(JAW, 0.22, Math.min(1, (time - SNAP) / 0.07));
        }
        lie(g);
        paintAlligator(g, all, nose, jaw, 0);
    }

    private void giveBack(Graphics2D g, Rectangle all) {
        double reach = place.reach();
        double t = Math.min(1, time / SHAKE);
        double nose = Anim.lerp(reach, reach * 0.5, Anim.Ease.IN_OUT_CUBIC.apply(t));
        if (time < SHAKE) {
            Point2D.Double mouth = place.mouth(nose);
            double swing = Math.sin(t * Math.PI * 4) * (1 - t * 0.5);
            paintDie(g, mouth.x, mouth.y + swing * place.size() * 0.3, place.size(), -1);
            paintAlligator(g, all, nose, 0.22, swing * 0.35);
            return;
        }
        double k = (time - SHAKE) / (1 - SHAKE);
        paintAlligator(g, all, Anim.lerp(nose, -0.6, Anim.Ease.IN_OUT_CUBIC.apply(Math.max(0, k * 1.4 - 0.4))),
                JAW * Math.max(0, 1 - k * 2.2), 0);
        double fly = Math.min(1, k * 2);
        if (fly < 1) {
            Point2D.Double a = place.mouth(nose);
            Rectangle2D hole = place.hole();
            paintDie(g, Anim.lerp(a.x, hole.getCenterX(), fly),
                    Anim.lerp(a.y, hole.getCenterY(), fly) - Math.sin(fly * Math.PI) * place.size() * 1.6,
                    place.size() * (1 - 0.45 * fly), fly * 1.8);
        }
    }

    /** It comes out of the hole; the rest of its body is still behind the glass. */
    private void paintAlligator(Graphics2D g, Rectangle all, double nose, double jaw, double look) {
        double pixels = Math.min(2, Math.max(1, g.getTransform().getScaleX()));
        double walk = part == Part.GRAB && time < SNAP ? 1 : 0.4;
        alligator.draw(new AlligatorPainter.Pose(place::way, nose, 0, nose * 4.6, walk, 0.05, jaw, look, 0, 0),
                place.camera(), pixels);
        Graphics2D at = (Graphics2D) g.create();
        double edge = place.hole().getCenterX();
        Area seen = new Area(place.side() < 0 ? new Rectangle2D.Double(all.x, all.y, edge - all.x, all.height)
                : new Rectangle2D.Double(edge, all.y, all.getMaxX() - edge, all.height));
        seen.add(new Area(broken.edge(place.hole(), 1)));
        at.clip(seen);
        at.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        at.drawImage(alligator.picture(), new AffineTransform(1 / alligator.scale(), 0, 0, 1 / alligator.scale(),
                alligator.left(), alligator.top()), null);
        at.dispose();
    }

    private void paintShadow(Graphics2D g, Point2D.Double at) {
        double high = Math.min(1, (place.floor() - at.y) / (place.size() * 3));
        double wide = place.size() * (1.05 - 0.4 * high);
        g.setColor(new Color(0, 0, 0, (int) (110 * (1 - 0.8 * high))));
        g.fill(new Ellipse2D.Double(at.x - wide / 2, place.floor() + place.size() * 0.34, wide, place.size() * 0.24));
    }

    /** @param turns how often it has turned round, or less than 0 when it lies still */
    private static void paintDie(Graphics2D g, double x, double y, double size, double turns) {
        BufferedImage picture = DamascusArt.small(turns < 0 ? "die-0" : String.format("die-roll-%02d",
                Math.floorMod((int) (turns * DamascusArt.ROLL_FRAMES), DamascusArt.ROLL_FRAMES)));
        double k = size * 1.72 / picture.getWidth(); // the die fills this part of its picture
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, new AffineTransform(k, 0, 0, k, x - picture.getWidth() * k / 2,
                y - picture.getHeight() * k / 2), null);
    }
}
