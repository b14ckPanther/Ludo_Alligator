package View.game;

import View.ui.Quality;
import Model.DiceRoll;
import Model.MultiplierDie;
import View.ui.Anim;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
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
    private boolean rolled;
    /** No roll yet in this game: the dice show "?" instead of a face (usability test). */
    private boolean blank = true;
    private double tumble;
    private double settle = 1;
    private double angle;
    private boolean armed;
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

    /** Same, with a pace: 1 is normal, smaller is faster (used on a computer's turn). */
    public void play(DiceRoll roll, double pace, Runnable done) {
        double spin = (shuffle.nextBoolean() ? 1 : -1) * (Math.PI * 2 + shuffle.nextDouble() * Math.PI);
        int[] lastSwap = {-1};
        Sfx.get().play(Sfx.Sound.DICE_RATTLE);
        blank = false;
        Anim.run((int) (620 * pace), Anim.Ease.OUT_CUBIC, t -> {
            tumble = 1 - t;
            angle = spin * (1 - t);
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
            rolled = true;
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

    @Override
    protected void paintComponent(Graphics g0) {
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
        double bounce = (1 - settle) * 0.12;
        boolean damascus = Settings.board() == Settings.Board.DAMASCUS;
        if (damascus) {
            paintBrass(g, "die", blank ? 0 : face, x + size / 2, y + size / 2, size * (1 + bounce));
        } else {
            paintDie(g, x, y - tumble * size * 0.18, size, 1 + bounce);
        }
        if (two && damascus) {
            paintBrass(g, !blank && multiplier == MultiplierDie.BOOST ? "boost" : "mult", blank ? 0 : multFace,
                    x + size * 1.5 + gap, y + size / 2, size * (1 + bounce));
        } else if (two) {
            // the Boost die: violet with the number on it
            paintNumberDie(g, x + size + gap, y - tumble * size * 0.22, size, 1 + bounce, new Color(0x9B7BFF));
        }
        if (two) {
            g.setFont(Theme.ui(700, 11f));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            g.drawString("Step", (float) (x + (size - fm.stringWidth("Step")) / 2), (float) (y + size + 16));
            String label = multiplier.label();
            g.drawString(label, (float) (x + size + gap + (size - fm.stringWidth(label)) / 2), (float) (y + size + 16));
        }
        g.dispose();
    }

    /** The 3D dice of the Damascus board: pictures of a die that turns, then the rolled side on top. */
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

    /** A colored die that shows its face as a number (used for the multiplier die). */
    private void paintNumberDie(Graphics2D g0, double x, double y, double s, double scale, Color tint) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x + s / 2, y + s / 2);
        g.rotate(-angle);
        g.scale(scale, scale);
        double r = s * 0.24;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(-s / 2 + 3, -s / 2 + 7, s, s, r, r));
        g.setPaint(new GradientPaint((float) (-s / 2), (float) (-s / 2), Theme.mix(tint, Color.WHITE, 0.25f),
                (float) (s / 2), (float) (s / 2), Theme.mix(tint, Color.BLACK, 0.25f)));
        g.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, r, r));
        g.setFont(Theme.display(900, (float) (s * 0.48)));
        FontMetrics fm = g.getFontMetrics();
        String text = blank ? "?" : String.valueOf(multFace);
        g.setColor(Color.WHITE);
        g.drawString(text, (float) (-fm.stringWidth(text) / 2.0), (float) (fm.getAscent() / 2.0 - fm.getDescent() / 2.0));
        g.dispose();
    }

    private void paintDie(Graphics2D g0, double x, double y, double s, double scale) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x + s / 2, y + s / 2);
        g.rotate(angle);
        g.scale(scale, scale);
        double r = s * 0.24;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(-s / 2 + 3, -s / 2 + 7, s, s, r, r));
        g.setPaint(new GradientPaint((float) (-s / 2), (float) (-s / 2), new Color(0xFFFDF8), (float) (s / 2),
                (float) (s / 2), new Color(0xE3D9C6)));
        g.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, r, r));
        g.setColor(new Color(255, 255, 255, 150));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(-s / 2 + 2, -s / 2 + 2, s - 4, s - 4, r * 0.9, r * 0.9));

        if (blank) {
            g.setFont(Theme.display(900, (float) (s * 0.48)));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.INK_3);
            g.drawString("?", (float) (-fm.stringWidth("?") / 2.0), (float) (fm.getAscent() / 2.0 - fm.getDescent() / 2.0));
            g.dispose();
            return;
        }
        double pr = s * 0.085;
        double o = s * 0.25;
        double[][] dots = switch (face) {
            case 1 -> new double[][]{{0, 0}};
            case 2 -> new double[][]{{-o, -o}, {o, o}};
            case 3 -> new double[][]{{-o, -o}, {0, 0}, {o, o}};
            case 4 -> new double[][]{{-o, -o}, {o, -o}, {-o, o}, {o, o}};
            case 5 -> new double[][]{{-o, -o}, {o, -o}, {0, 0}, {-o, o}, {o, o}};
            default -> new double[][]{{-o, -o}, {o, -o}, {-o, 0}, {o, 0}, {-o, o}, {o, o}};
        };
        for (double[] p : dots) {
            // a six gets red dots once the die has stopped
            g.setColor(rolled && face == 6 && settle >= 1 ? new Color(0xC2263A) : Theme.INK_3);
            g.fill(new Ellipse2D.Double(p[0] - pr, p[1] - pr, pr * 2, pr * 2));
            g.setColor(new Color(255, 255, 255, 60));
            g.fill(new Ellipse2D.Double(p[0] - pr * 0.4, p[1] - pr * 0.6, pr * 0.7, pr * 0.5));
        }
        g.dispose();
    }
}
