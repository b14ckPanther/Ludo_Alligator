package View.screens;

import View.ui.Quality;
import Model.PlayerColor;
import View.MainFrame;
import View.Screen;
import View.ui.A11yComponent;
import View.game.DamascusArt;
import View.game.DamascusCard;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Kept;
import View.ui.Sfx;
import View.ui.GlowAtlas;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Shown when a game ends (P-END-3): every place with the player's name and
 * color on a podium, and how long the game took.
 */
public final class ResultsScreen extends Screen {

    /** One line of the result: place, name, color and whether the computer played it. */
    public record Place(int rank, String name, PlayerColor color, boolean computer) {
        public Place(int rank, String name, PlayerColor color) {
            this(rank, name, color, false);
        }
    }

    private final Podium podium;
    private final TypeLine message;
    private final Rise buttons;

    /**
     * @param places          players in finishing order
     * @param durationSeconds game time without pauses
     */
    public ResultsScreen(List<Place> places, long durationSeconds, Runnable onPlayAgain, Runnable onHome) {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 26, 48, 36, 48));
        podium = new Podium(places, this::repaint);
        root.add(podium, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        message = new TypeLine("Game time " + Theme.formatDuration(durationSeconds));
        south.add(message, BorderLayout.NORTH);

        buttons = new Rise(new FlowLayout(FlowLayout.CENTER, 12, 12));
        buttons.add(new GameButton("Play again", Icon.PLAY, GameButton.Variant.PRIMARY).size(52, 16f).onClick(onPlayAgain));
        buttons.add(new GameButton("Main menu", Icon.BACK, GameButton.Variant.SECONDARY).size(52, 16f).onClick(onHome));
        south.add(buttons, BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        add(root, BorderLayout.CENTER);
    }

    /** Text under the podium, for example whether the game was saved. */
    public void setMessage(String text, boolean error) {
        message.set(text, error ? Theme.DANGER : Theme.CHALK_DIM);
    }

    @Override
    public void onShow() {
        podium.play();
        Sfx.get().play(Sfx.Sound.WIN, 0.7f, 1f);
        // the line under the podium is typed, then the buttons come up
        message.shown = 0;
        buttons.t = 0;
        Anim.delay(1500, () -> Anim.run(Math.min(1400, message.text.length() * 24), Anim.Ease.LINEAR, t -> {
            message.shown = t;
            message.repaint();
        }));
        Anim.delay(1100, () -> Anim.run(520, Anim.Ease.OUT_BACK, t -> {
            buttons.t = t;
            buttons.repaint();
        }));
    }

    @Override
    public void onHide() {
        podium.timer.stop();
    }

    /** The gate fills the window, nothing behind it is seen. */
    @Override
    public boolean coversBackdrop() {
        return true;
    }

    @Override
    public void ahead(Graphics2D g) {
        paintComponent(g);
        podium.ahead(g);
    }

    /** The gate in the evening and the light behind the winner: they reach the window edges. */
    @Override
    protected void paintComponent(Graphics g0) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        double scale = Math.ceil(GlowAtlas.scale(g) - 0.01);
        BufferedImage gate = Kept.get("podium/gate/" + w + "x" + h + "@" + scale, () -> gate(w, h, scale));
        g.drawImage(gate, AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
        if (podium.getWidth() > 0) {
            java.awt.Point at = javax.swing.SwingUtilities.convertPoint(podium, 0, 0, this);
            podium.paintLights(g, at.x + podium.lightX(), at.y + podium.lightY());
        }
        g.dispose();
    }

    /** The gate a little closer than on Home, and darker, so the men stand out. */
    private static BufferedImage gate(int w, int h, double scale) {
        BufferedImage from = DamascusArt.gate();
        BufferedImage made = new BufferedImage((int) (w * scale), (int) (h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = made.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double k = Math.max(made.getWidth() / (0.72 * from.getWidth()), made.getHeight() / (0.94 * from.getHeight()));
        // the middle of the gate comes to the middle of the window
        double x = Math.min(0, Math.max(made.getWidth() - from.getWidth() * k, made.getWidth() / 2.0 - 0.63 * from.getWidth() * k));
        g.drawImage(from, new AffineTransform(k, 0, 0, k, x, made.getHeight() - from.getHeight() * k), null);
        g.setColor(new Color(14, 7, 3, 118));
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        float high = made.getHeight();
        g.setPaint(new GradientPaint(0, 0, new Color(12, 6, 3, 205), 0, high * 0.30f, new Color(12, 6, 3, 0)));
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        g.setPaint(new GradientPaint(0, high * 0.66f, new Color(12, 6, 3, 0), 0, high, new Color(12, 6, 3, 235)));
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        g.dispose();
        return made;
    }

    /** One line of text that appears letter by letter, but keeps its final place from the start. */
    private static final class TypeLine extends A11yComponent {
        private String text;
        private Color color = Theme.CHALK_DIM;
        private double shown = 1;

        TypeLine(String text) {
            super(AccessibleRole.LABEL);
            this.text = text;
            setPreferredSize(new Dimension(200, 32));
            getAccessibleContext().setAccessibleName(text);
        }

        void set(String text, Color color) {
            this.text = text;
            this.color = color;
            getAccessibleContext().setAccessibleName(text);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            float size = 15f;
            Font font = Theme.ui(500, size);
            FontMetrics fm = g.getFontMetrics(font);
            // a long message gets smaller letters, it is never cut off
            while (fm.stringWidth(text) > getWidth() - 8 && size > 10f) {
                size -= 0.5f;
                font = Theme.ui(500, size);
                fm = g.getFontMetrics(font);
            }
            int count = (int) Math.round(Anim.clamp01(shown) * text.length());
            float x = (getWidth() - fm.stringWidth(text)) / 2f;
            float y = (getHeight() - fm.getHeight()) / 2f + fm.getAscent();
            g.setFont(font);
            g.setColor(color);
            g.drawString(text.substring(0, count), x, y);
            if (count < text.length() && count > 0) {
                g.setColor(Theme.alpha(Theme.CHALK, 0.8f));
                g.fill(new Rectangle2D.Double(x + fm.stringWidth(text.substring(0, count)) + 2, y - fm.getAscent() + 2, 2,
                        fm.getAscent()));
            }
            g.dispose();
        }
    }

    /** A row whose content slides up and fades in. */
    private static final class Rise extends JPanel {
        private double t = 1;

        Rise(java.awt.LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        protected void paintChildren(Graphics g0) {
            if (t >= 1) {
                super.paintChildren(g0);
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(t)));
            g.translate(0, (1 - t) * 26);
            super.paintChildren(g);
            g.dispose();
        }
    }

    /**
     * The winner's name and the four men on plinths of walnut and brass, the
     * winner in the light of the lanterns, while jasmine falls. Everything is
     * timed from one clock (seconds since the screen was shown).
     */
    private static final class Podium extends JComponent {
        private static final Color GOLD = new Color(0xFFC94A);
        private static final Color LAMP = new Color(0xFFA63D);
        private static final Color NIGHT = new Color(0x120906);
        private static final BufferedImage GOLD_LIGHT = GlowAtlas.soft(0xFFB04A);
        private static final double GAP = 26;
        /** Room round the picture of a plinth for its shadow. */
        private static final int EDGE = 30;
        /** How far back the top of a plinth goes. */
        private static final double DEPTH = 24;
        private static final int PETALS = 46;

        private final List<Place> places;
        private final Timer timer = new Timer(1000 / 60, e -> step());
        private final List<double[]> petals = new ArrayList<>();
        private final List<double[]> sparks = new ArrayList<>();
        private final Random random = new Random();
        private final boolean[] landed;
        /** Repaints the whole screen: the lights behind the podium move too. */
        private final Runnable repaintAll;
        private long start;
        private long last;
        /** Seconds since the start. Very big when motion is reduced, so everything is in its final place. */
        private double clock = 1000;

        Podium(List<Place> places, Runnable repaintAll) {
            this.places = places;
            this.repaintAll = repaintAll;
            this.landed = new boolean[places.size()];
            setOpaque(false);
        }

        void play() {
            if (Quality.still()) {
                clock = 1000;
                repaintAll.run();
                return;
            }
            start = System.nanoTime();
            last = start;
            clock = 0;
            petals.clear();
            sparks.clear();
            java.util.Arrays.fill(landed, false);
            timer.start();
        }

        // ------------------------------------------------------------ places

        /** The players from left to right: 2nd, 1st, 3rd, 4th (with 2 players: 1st, 2nd). */
        private int[] order() {
            return switch (places.size()) {
                case 1 -> new int[]{0};
                case 2 -> new int[]{0, 1};
                case 3 -> new int[]{1, 0, 2};
                default -> new int[]{1, 0, 2, 3};
            };
        }

        private double wide() {
            return Math.min(230, (getWidth() - 40) / 4.0 - GAP);
        }

        /** The left edge of the plinth at place k from the left. */
        private double leftOf(int k) {
            int cols = order().length;
            return (getWidth() - cols * wide() - (cols - 1) * GAP) / 2.0 + k * (wide() + GAP);
        }

        private double highest() {
            return Math.max(170, Math.min(262, getHeight() * 0.34));
        }

        private double heightOf(Place p) {
            return highest() * switch (p.rank()) {
                case 1 -> 1.0;
                case 2 -> 0.84;
                case 3 -> 0.72;
                default -> 0.62;
            };
        }

        private double floor() {
            return getHeight() - 14;
        }

        /** How tall a man is drawn: the winner is a little closer. */
        private double manHeight(Place p) {
            return Math.max(90, floor() - highest() - 132) * (p.rank() == 1 ? 1 : 0.9);
        }

        double lightX() {
            return leftOf(places.size() >= 3 ? 1 : 0) + wide() / 2;
        }

        double lightY() {
            return floor() - highest() - manHeight(places.get(0)) * 0.62;
        }

        /** When the plinth of this place starts to rise: the last place first, the winner last. */
        private double delayOf(Place p) {
            return 0.25 + (places.size() - p.rank()) * 0.32;
        }

        private double winnerTime() {
            return delayOf(places.get(0)) + 0.75;
        }

        // ------------------------------------------------------------ moving

        private void step() {
            long now = System.nanoTime();
            double dt = Math.min(0.05, (now - last) / 1e9);
            last = now;
            clock = (now - start) / 1e9;
            int w = getWidth();
            int h = getHeight();
            if (clock > winnerTime() && petals.size() < PETALS && random.nextDouble() < 0.35) {
                petals.add(new double[]{random.nextDouble() * w, -30, 34 + random.nextDouble() * 46, random.nextDouble() * 6.28,
                        (random.nextDouble() - 0.5) * 2.4, 9 + random.nextDouble() * 11, random.nextDouble() * 6.28,
                        random.nextInt(3)});
            }
            for (double[] p : petals) {
                p[0] += Math.sin(clock * 1.1 + p[6]) * 26 * dt;
                p[1] += p[2] * dt;
                p[3] += p[4] * dt;
            }
            petals.removeIf(p -> p[1] > h + 30);
            for (double[] s : sparks) {
                s[0] += s[2] * dt;
                s[1] += s[3] * dt;
                s[3] += 260 * dt;
                s[4] += dt;
            }
            sparks.removeIf(s -> s[4] >= s[5]);
            repaintAll.run();
        }

        private void burst(double x, double y, int count, double power) {
            for (int i = 0; i < count; i++) {
                double a = -Math.PI * random.nextDouble();
                double v = power * (0.4 + random.nextDouble());
                sparks.add(new double[]{x, y, Math.cos(a) * v, Math.sin(a) * v * 0.7, 0, 0.5 + random.nextDouble() * 0.6,
                        5 + random.nextDouble() * 7});
            }
        }

        // ---------------------------------------------------------- pictures

        /** Makes the plinths, the men and the petals before the screen is seen. */
        void ahead(Graphics2D g) {
            double sharp = sharp(g);
            for (Place p : places) {
                g.drawImage(plinth(p, sharp), 0, 0, null);
                g.drawImage(man(p, sharp), 0, 0, null);
            }
            for (int i = 0; i < 3; i++) {
                g.drawImage(petal(i), 0, 0, null);
            }
            g.drawImage(rays(), 0, 0, null);
        }

        private static double sharp(Graphics2D g) {
            return Math.ceil(GlowAtlas.scale(g) - 0.01);
        }

        private BufferedImage plinth(Place p, double sharp) {
            double w = wide();
            double h = heightOf(p);
            return Kept.get("podium/" + p + "/" + Math.round(w * sharp) + "x" + Math.round(h * sharp), () -> makePlinth(p, w, h, sharp));
        }

        /** The front of a plinth: the wood, the place on a star and the name. */
        private static BufferedImage makePlinth(Place p, double w, double h, double sharp) {
            BufferedImage made = new BufferedImage((int) Math.ceil((w + 2 * EDGE) * sharp),
                    (int) Math.ceil((h + 2 * EDGE) * sharp), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = Theme.quality(made.createGraphics());
            g.scale(sharp, sharp);
            g.translate(EDGE, EDGE);
            Color c = Theme.player(p.color());
            DamascusCard.paint(g, 0, 0, w, h, p.rank() == 1 ? GOLD : c);
            // the top he stands on, seen a little from above
            GeneralPath top = Icons.poly(22, 0, 40, -DEPTH, w - 40, -DEPTH, w - 22, 0);
            g.setPaint(new GradientPaint(0, (float) -DEPTH, new Color(0x2B180D), 0, 0, new Color(0x7A4B27)));
            g.fill(top);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(p.rank() == 1 ? new Color(0xF6DA92) : DamascusCard.BRASS);
            g.draw(top);
            double room = h - 2 * (12 + DamascusCard.BAND);
            double r = Math.min(46, room * 0.30);
            double cy = 12 + DamascusCard.BAND + room * 0.33;
            g.setColor(p.rank() == 1 ? GOLD : DamascusCard.BRASS);
            g.fill(DamascusCard.star(w / 2, cy, r));
            g.setColor(NIGHT);
            g.setStroke(new BasicStroke(1.4f));
            g.draw(DamascusCard.star(w / 2, cy, r * 0.86));
            Font digit = Theme.display(900, (float) (r * 0.98));
            FontMetrics fm = g.getFontMetrics(digit);
            String rank = String.valueOf(p.rank());
            g.setFont(digit);
            java.awt.geom.Rectangle2D box = digit.createGlyphVector(g.getFontRenderContext(), rank).getVisualBounds();
            g.drawString(rank, (float) (w / 2 - box.getCenterX()), (float) (cy - box.getCenterY()));

            float size = 21f;
            Font font = Theme.display(900, size);
            fm = g.getFontMetrics(font);
            while (fm.stringWidth(p.name()) > w - 66 && size > 11f) {
                size -= 0.5f;
                font = Theme.display(900, size);
                fm = g.getFontMetrics(font);
            }
            double wide = fm.stringWidth(p.name()) + 24;
            double x = (w - wide) / 2;
            double y = 12 + DamascusCard.BAND + room * 0.92;
            Icons.draw(g, p.computer() ? Icon.BOT : Icon.USER, x, y - 14, 16, Theme.mix(c, Color.WHITE, 0.35f));
            g.setFont(font);
            g.setColor(Theme.CHALK);
            g.drawString(p.name(), (float) (x + 24), (float) y);
            g.dispose();
            return made;
        }

        private BufferedImage man(Place p, double sharp) {
            int high = (int) Math.round(manHeight(p) * sharp);
            return Kept.get("podium/man/" + p.color() + "/" + p.rank() + "/" + high, () -> makeMan(p, high));
        }

        /** The man in the light of his place: the further back, the darker. */
        private static BufferedImage makeMan(Place p, int high) {
            BufferedImage from = DamascusArt.man(p.color());
            int wide = Math.max(1, Math.round(from.getWidth() * (high / (float) from.getHeight())));
            BufferedImage made = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = made.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(from, 0, 0, wide, high, null);
            g.setComposite(AlphaComposite.SrcAtop);
            g.setColor(p.rank() == 1 ? new Color(255, 176, 84, 34) : Theme.alpha(NIGHT, 0.02f + 0.07f * (p.rank() - 1)));
            g.fillRect(0, 0, wide, high);
            g.dispose();
            return made;
        }

        /** A petal of jasmine, or a small leaf of gold. */
        private static BufferedImage petal(int kind) {
            return Kept.get("podium/petal/" + kind, () -> {
                BufferedImage made = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB_PRE);
                Graphics2D g = Theme.quality(made.createGraphics());
                GeneralPath leaf = new GeneralPath();
                leaf.moveTo(24, 3);
                leaf.curveTo(kind == 1 ? 46 : 40, 14, 36, 36, 24, 45);
                leaf.curveTo(12, 36, kind == 1 ? 2 : 8, 14, 24, 3);
                Color c = kind == 2 ? new Color(0xE5B04C) : new Color(0xF6ECD9);
                g.setPaint(new GradientPaint(10, 6, c, 38, 44, Theme.mix(c, new Color(0x8A5A2A), 0.55f)));
                g.fill(leaf);
                g.dispose();
                return made;
            });
        }

        /** Rays of light, drawn once and then only turned. */
        private static BufferedImage rays() {
            return Kept.get("podium/rays", () -> {
                int size = 900;
                BufferedImage made = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
                Graphics2D g = Theme.quality(made.createGraphics());
                double c = size / 2.0;
                GeneralPath all = new GeneralPath();
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8;
                    double half = Math.PI / 16 * (i % 2 == 0 ? 0.42 : 0.22);
                    all.moveTo(c, c);
                    all.lineTo(c + Math.cos(a - half) * size, c + Math.sin(a - half) * size);
                    all.lineTo(c + Math.cos(a + half) * size, c + Math.sin(a + half) * size);
                    all.closePath();
                }
                g.setPaint(new RadialGradientPaint(new Point2D.Double(c, c), (float) c, new float[]{0f, 0.35f, 1f},
                        new Color[]{Theme.alpha(LAMP, 0.26f), Theme.alpha(LAMP, 0.09f), Theme.alpha(LAMP, 0f)}));
                g.fill(all);
                g.dispose();
                return made;
            });
        }

        // ----------------------------------------------------------- drawing

        /** Slowly turning rays and the light of the lanterns behind the winner; (cx, cy) is in the screen. */
        void paintLights(Graphics2D g, double cx, double cy) {
            double in = Anim.clamp01((clock - winnerTime() + 0.3) / 0.9);
            if (in <= 0) {
                return;
            }
            double pulse = clock > 900 ? 0.5 : 0.5 + 0.5 * Math.sin(clock * 2.2);
            BufferedImage rays = rays();
            double k = Math.max(1, getHeight() / 620.0) * 1.35;
            Graphics2D gr = (Graphics2D) g.create();
            gr.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            gr.setComposite(AlphaComposite.SrcOver.derive((float) (in * 0.9)));
            gr.translate(cx, cy);
            gr.rotate(clock > 900 ? 0.2 : clock * 0.06);
            gr.scale(k, k);
            gr.drawImage(rays, -rays.getWidth() / 2, -rays.getHeight() / 2, null);
            gr.dispose();
            double r = manHeight(places.get(0)) * (0.78 + 0.04 * pulse);
            GlowAtlas.of(GOLD_LIGHT).draw(g, cx - r, cy - r, r * 2, r * 2, in * (0.62 + 0.12 * pulse));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int[] order = order();
            for (int k = 0; k < order.length; k++) {
                paintPlace(g, places.get(order[k]), order[k], leftOf(k));
            }
            for (double[] s : sparks) {
                double u = s[4] / s[5];
                double r = s[6] * (1 - u * 0.4);
                GlowAtlas.of(GOLD_LIGHT).draw(g, s[0] - r, s[1] - r, r * 2, r * 2, 1 - u * u);
            }
            for (double[] p : petals) {
                double k = p[5] / 48 * 1.6;
                AffineTransform at = AffineTransform.getTranslateInstance(p[0], p[1]);
                at.rotate(p[3]);
                // it turns over while it falls
                at.scale(k * (0.35 + 0.65 * Math.abs(Math.cos(clock * 1.7 + p[6]))), k);
                at.translate(-24, -24);
                g.drawImage(petal((int) p[7]), at, null);
            }
            paintTitle(g, getWidth(), places.get(0));
            g.dispose();
        }

        /** One plinth that rises out of the ground, and the man who steps out of the dark onto it. */
        private void paintPlace(Graphics2D g, Place p, int index, double x) {
            double since = clock - delayOf(p);
            double rise = Anim.clamp01(since / 0.7);
            if (rise <= 0) {
                return;
            }
            double sharp = sharp(g);
            double w = wide();
            double h = heightOf(p);
            double top = floor() - h * Anim.Ease.OUT_CUBIC.apply(rise);
            if (rise >= 1 && !landed[index] && clock < 900) {
                landed[index] = true;
                burst(x + w / 2, top, p.rank() == 1 ? 30 : 12, p.rank() == 1 ? 320 : 200);
            }
            Graphics2D gp = (Graphics2D) g.create();
            gp.clipRect(-1000, -1000, getWidth() + 2000, (int) floor() + EDGE + 1000);
            gp.drawImage(plinth(p, sharp), new AffineTransform(1 / sharp, 0, 0, 1 / sharp, x - EDGE, top - EDGE), null);
            gp.dispose();

            double here = Anim.clamp01((since - 0.45) / 0.6);
            if (here <= 0) {
                return;
            }
            double foot = top - DEPTH * 0.36;
            double mid = x + w / 2;
            g.setColor(new Color(0, 0, 0, (int) (120 * here)));
            g.fill(new Ellipse2D.Double(mid - w * 0.27, foot - 8, w * 0.54, 13));
            BufferedImage man = man(p, sharp);
            double time = clock > 900 ? 0 : clock;
            double breath = 1 + 0.0045 * Math.sin(time * (1.5 + index * 0.13) + index * 1.9);
            double step = 0.93 + 0.07 * Anim.Ease.OUT_CUBIC.apply(here);
            AffineTransform at = AffineTransform.getTranslateInstance(mid, foot);
            at.scale(step / sharp, step * breath / sharp);
            at.translate(-man.getWidth() / 2.0, -man.getHeight());
            Graphics2D gm = (Graphics2D) g.create();
            gm.setComposite(AlphaComposite.SrcOver.derive((float) here));
            gm.drawImage(man, at, null);
            gm.dispose();
        }

        private void paintTitle(Graphics2D g0, int w, Place winner) {
            double t = Anim.clamp01((clock - winnerTime() + 0.15) / 0.6);
            if (t <= 0) {
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, t * 1.6)));
            Font small = Theme.display(700, 20f);
            FontMetrics fm = g.getFontMetrics(small);
            String kicker = "Winner";
            double half = fm.stringWidth(kicker) / 2.0;
            g.setFont(small);
            g.setColor(DamascusCard.BRASS);
            g.drawString(kicker, (float) (w / 2.0 - half), 22);
            for (int side = -1; side <= 1; side += 2) {
                g.fill(DamascusCard.star(w / 2.0 + side * (half + 20), 16, 6));
            }
            // the name grows in a little too big and settles
            double s = 0.7 + 0.3 * Anim.Ease.OUT_BACK.apply(t);
            g.translate(w / 2.0, 66);
            g.scale(s, s);
            float size = 62f;
            Font font = Theme.display(900, size);
            while (g.getFontMetrics(font).stringWidth(winner.name()) > w * 0.8 && size > 24f) {
                size -= 2f;
                font = Theme.display(900, size);
            }
            g.setFont(font);
            float x = -g.getFontMetrics().stringWidth(winner.name()) / 2f;
            g.setColor(new Color(0, 0, 0, 170));
            g.drawString(winner.name(), x + 2, 24);
            g.setPaint(new GradientPaint(0, -26, new Color(0xFFF0C4), 0, 24, new Color(0xD08A2C)));
            g.drawString(winner.name(), x, 20);
            g.dispose();
        }
    }
}
