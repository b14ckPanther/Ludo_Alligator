package View.game;

import View.ui.Quality;
import Model.DiceRoll;
import Model.MultiplierDie;
import Model.Power;
import Model.Trace;
import View.ui.Anim;
import View.ui.PowerArt;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Image;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The die on the side panel. When rolling it spins and shows random faces
 * for a moment, then stops on the real result that came from the model.
 * It can also be clicked to roll.
 */
public final class DiceView extends JComponent {
    private final Random shuffle = new Random();
    private final Timer glowTimer;
    private int face = 6;
    private int multFace = 1;
    private MultiplierDie multiplier = MultiplierDie.NONE;
    /** No roll yet in this game: the dice show "?" instead of a face (usability test). */
    private boolean blank = true;
    private double tumble;
    private double settle = 1;
    private boolean armed;
    /** The die is not here: it flies through the window. */
    private boolean gone;
    private Color armColor = Theme.CHALK;
    private boolean hover;
    private Runnable onRoll = () -> { };

    /** Which second die to draw next to the step die (none on Easy). */
    public void setMultiplier(MultiplierDie kind) {
        this.multiplier = kind;
        repaint();
    }

    public DiceView() {
        setOpaque(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (armed) {
                    onRoll.run();
                }
            }
        });
        glowTimer = new Timer(1000 / 30, e -> repaint());
    }

    public void onRoll(Runnable action) {
        this.onRoll = action;
    }

    /** When armed the die glows in the player's color and can be clicked. */
    public void arm(boolean armed, Color color) {
        this.armed = armed;
        this.armColor = color;
        if (armed && !Quality.still()) {
            glowTimer.start();
        } else {
            glowTimer.stop();
        }
        setCursor(Cursor.getPredefinedCursor(armed ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    /** Plays the roll animation, ends on the given result, then calls done. */
    public void play(DiceRoll roll, Runnable done) {
        play(roll, 1, done);
    }

    /** Takes the die away, and says where it lay. The next roll brings it back. */
    Point2D takeAway() {
        gone = true;
        repaint();
        return new Point2D.Double(getWidth() / 2.0, getHeight() / 2.0);
    }

    /** Same, with a pace: 1 is normal, smaller is faster (used on a computer's turn). */
    public void play(DiceRoll roll, double pace, Runnable done) {
        Trace.here();
        int[] lastSwap = {-1};
        Sfx.get().play(Sfx.Sound.DICE_RATTLE);
        blank = false;
        gone = false;
        Anim.run((int) (620 * pace), Anim.Ease.OUT_CUBIC, t -> {
            tumble = 1 - t;
            int bucket = (int) (t * 9);
            if (bucket != lastSwap[0] && t < 0.92) {
                lastSwap[0] = bucket;
                face = 1 + shuffle.nextInt(6);
                if (multiplier != MultiplierDie.NONE) {
                    multFace = 1 + shuffle.nextInt(multiplier.faces());
                }
            }
            repaint();
        }, () -> {
            face = roll.step();
            if (roll.hasMultiplier()) {
                multFace = roll.multiplier();
            }
            settle = 0;
            Sfx.get().play(Sfx.Sound.DICE_LAND);
            Anim.run((int) (260 * Math.max(0.25, pace)), Anim.Ease.OUT_BACK, t -> {
                settle = t;
                repaint();
            }, done);
        });
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(260, 120);
    }

    /** The fox comes to the dice for a moment, then done runs. */
    void trick(double pace, Runnable done) {
        BufferedImage fox = PowerArt.guardian(Power.TRICK);
        // it is shown small, so it is made small once
        guest = new BufferedImage(fox.getWidth() / 4, fox.getHeight() / 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = guest.createGraphics();
        g.drawImage(fox.getScaledInstance(guest.getWidth(), guest.getHeight(), Image.SCALE_AREA_AVERAGING), 0, 0, null);
        g.dispose();
        Anim.run((int) (1100 * pace), Anim.Ease.LINEAR, t -> {
            guestTime = t;
            repaint();
        }, () -> {
            guest = null;
            repaint();
            done.run();
        });
    }

    private BufferedImage guest;
    private double guestTime;

    @Override
    protected void paintComponent(Graphics g0) {
        if (gone) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        boolean two = multiplier != MultiplierDie.NONE;
        double size = Math.min(getHeight() * 0.72, two ? getWidth() * 0.34 : getWidth() * 0.42);
        double gap = size * 0.32;
        double total = two ? size * 2 + gap : size;
        double x = (getWidth() - total) / 2;
        double y = (getHeight() - size) / 2;

        if (armed) {
            double pulse = 0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 4);
            g.setColor(Theme.alpha(armColor, (float) (0.10 + 0.12 * pulse + (hover ? 0.1 : 0))));
            g.fill(new RoundRectangle2D.Double(x - 14, y - 14, total + 28, size + 28, size * 0.5, size * 0.5));
        }
        if (guest != null) {
            // the fox sits next to the dice while it tricks them
            double high = size * 1.05;
            double wide = high * guest.getWidth() / guest.getHeight();
            Graphics2D gf = (Graphics2D) g.create();
            gf.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            gf.setComposite(AlphaComposite.SrcOver.derive((float) Math.sin(Math.PI * guestTime)));
            gf.drawImage(guest, (int) Math.max(0, x - wide - 4), (int) (y + size - high + 4), (int) wide, (int) high, null);
            gf.dispose();
        }
        double bounce = (1 - settle) * 0.12;
        paintBrass(g, "die", blank ? 0 : face, x + size / 2, y + size / 2, size * (1 + bounce));
        if (two) {
            paintBrass(g, !blank && multiplier == MultiplierDie.BOOST ? "boost" : "mult", blank ? 0 : multFace,
                    x + size * 1.5 + gap, y + size / 2, size * (1 + bounce));
            g.setFont(Theme.ui(700, 11f));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            Words.draw(g, "Step", (float) (x + (size - Words.width(fm, "Step")) / 2), (float) (y + size + 16));
            String label = multiplier.label();
            Words.draw(g, label, (float) (x + size + gap + (size - Words.width(fm, label)) / 2), (float) (y + size + 16));
        }
        g.dispose();
    }

    /** The 3D dice: pictures of a die that turns, then the rolled side on top. */
    private void paintBrass(Graphics2D g, String kind, int number, double cx, double cy, double size) {
        boolean flying = tumble > 0.06;
        String name = flying ? String.format("%s-roll-%02d", kind.equals("boost") ? "mult" : kind,
                (int) (tumble * DamascusArt.ROLL_FRAMES * 1.5) % DamascusArt.ROLL_FRAMES) : kind + "-" + number;
        BufferedImage picture = DamascusArt.small(name);
        double w = size * 1.72;
        double jump = Math.abs(Math.sin(tumble * Math.PI * 2.5)) * tumble * size * 0.45;
        double s = size * (1.1 - jump / size * 0.5);
        g.setColor(new Color(0, 0, 0, 100));
        g.fill(new Ellipse2D.Double(cx - s * 0.5, cy + size * 0.36, s, size * 0.2));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, new AffineTransform(w / picture.getWidth(), 0, 0, w / picture.getWidth(),
                cx - w / 2, cy - jump - w / 2), null);
    }
}
