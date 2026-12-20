package View.screens;

import View.ui.Quality;
import Model.PlayerColor;
import View.MainFrame;
import View.Screen;
import View.ui.A11yComponent;
import View.game.Piece3D;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Sfx;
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
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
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

    /** The glow and the rays are painted here, behind everything, so they can reach the window edges. */
    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (podium.getWidth() == 0) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        java.awt.Point at = javax.swing.SwingUtilities.convertPoint(podium, 0, 0, this);
        podium.paintLights(g, getWidth(), getHeight(), at.x + podium.lightX(), at.y + podium.lightY());
        g.dispose();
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
     * The winner's name, the podium with a pawn for every player, the cup
     * over the winner, light rays and confetti. Everything is timed from
     * one clock (seconds since the screen was shown).
     */
    private static final class Podium extends JComponent {
        private static final double DEPTH = 30;
        private static final Color GOLD = new Color(0xFFC94A);

        private final List<Place> places;
        private final Timer timer = new Timer(1000 / 60, e -> step());
        private final List<Bit> confetti = new ArrayList<>();
        private final List<double[]> sparks = new ArrayList<>();
        private final Random random = new Random();
        private final boolean[] landed;
        /** Repaints the whole screen: the lights behind the podium move too. */
        private final Runnable repaintAll;
        private long start;
        private long last;
        /** Seconds since the start. Very big when motion is reduced, so everything is in its final place. */
        private double clock = 1000;
        private boolean cannons;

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
            cannons = false;
            confetti.clear();
            sparks.clear();
            java.util.Arrays.fill(landed, false);
            timer.start();
        }

        /** When the column of this place starts to rise: the last place first, the winner last. */
        private double delayOf(Place p) {
            return 0.25 + (places.size() - p.rank()) * 0.3;
        }

        private double winnerTime() {
            return delayOf(places.get(0)) + 0.75;
        }

        private void step() {
            long now = System.nanoTime();
            double dt = Math.min(0.05, (now - last) / 1e9);
            last = now;
            clock = (now - start) / 1e9;
            int w = getWidth();
            int h = getHeight();

            if (!cannons && clock > winnerTime() + 0.35) {
                // two confetti cannons from the bottom corners when the cup lands
                cannons = true;
                for (int i = 0; i < 90; i++) {
                    boolean left = i % 2 == 0;
                    double a = Math.toRadians(left ? -62 - random.nextDouble() * 22 : -118 + random.nextDouble() * 22);
                    double v = h * (1.1 + random.nextDouble() * 0.9);
                    confetti.add(new Bit(left ? w * 0.12 : w * 0.88, h + 10, Math.cos(a) * v, Math.sin(a) * v, random));
                }
            }
            if (cannons && confetti.size() < 150 && random.nextDouble() < 0.5) {
                // after that it keeps falling slowly from the top
                confetti.add(new Bit(random.nextDouble() * w, -12, (random.nextDouble() - 0.5) * 40,
                        40 + random.nextDouble() * 60, random));
            }
            for (Bit b : confetti) {
                b.vy += 520 * dt;
                // air: slows down fast, then floats
                double drag = Math.exp(-1.7 * dt);
                b.vx = b.vx * drag + Math.sin(b.sway + clock * 2.2) * 34 * dt;
                b.vy = Math.min(b.vy * drag, 150 + b.size * 6);
                b.x += b.vx * dt;
                b.y += b.vy * dt;
                b.angle += b.spin * dt;
                b.flip += b.flipSpeed * dt;
            }
            confetti.removeIf(b -> b.y > h + 30);
            for (double[] s : sparks) {
                s[0] += s[2] * dt;
                s[1] += s[3] * dt;
                s[3] += 300 * dt;
                s[4] += dt;
            }
            sparks.removeIf(s -> s[4] >= s[5]);
            repaintAll.run();
        }

        private void burst(double x, double y, Color c, int count, double power) {
            for (int i = 0; i < count; i++) {
                double a = -Math.PI * random.nextDouble();
                double v = power * (0.4 + random.nextDouble());
                sparks.add(new double[]{x, y, Math.cos(a) * v, Math.sin(a) * v * 0.7, 0, 0.5 + random.nextDouble() * 0.5,
                        c.getRGB(), 3 + random.nextDouble() * 5});
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            double pixels = g.getTransform().getScaleX();
            int w = getWidth();
            int h = getHeight();
            Place winner = places.get(0);
            Color wc = Theme.player(winner.color());

            // columns from left to right: 2nd, 1st, 3rd, 4th (with 2 players: 1st, 2nd)
            int[] order = places.size() >= 3 ? new int[]{1, 0, 2, 3} : new int[]{0, 1};
            int cols = Math.min(order.length, places.size());
            double colW = Math.min(176, w / 5.0);
            double gap = 18;
            double startX = (w - cols * colW - (cols - 1) * gap) / 2.0;
            double baseY = h - 26;
            double maxH = Math.max(90, Math.min(230, h - 350));
            int winnerCol = places.size() >= 3 ? 1 : 0;
            double wx = startX + winnerCol * (colW + gap) + colW / 2;
            double winTop = baseY - maxH;

            paintTitle(g, w, winner, wc);

            // the floor under the podium
            g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, baseY + 6), (float) (cols * colW * 0.75),
                    new float[]{0f, 1f}, new Color[]{new Color(0, 0, 0, 120), new Color(0, 0, 0, 0)}));
            g.fill(new Ellipse2D.Double(w / 2.0 - cols * colW, baseY - 14, cols * colW * 2, 36));

            for (int k = 0; k < order.length; k++) {
                int index = order[k];
                if (index < places.size()) {
                    paintColumn(g, places.get(index), index, startX + k * (colW + gap), colW, baseY, maxH, pixels);
                }
            }
            paintCup(g, wx, winTop, pixels);

            for (double[] s : sparks) {
                double k = s[4] / s[5];
                double r = s[7] * (1 - k * 0.5);
                g.setColor(Theme.alpha(new Color((int) s[6]), (float) (1 - k * k)));
                g.fill(new Ellipse2D.Double(s[0] - r / 2, s[1] - r / 2, r, r));
            }
            for (Bit b : confetti) {
                b.paint(g, h);
            }
            g.dispose();
        }

        /** Middle of the lights (where the cup floats), in this component. */
        double lightX() {
            int cols = Math.min(places.size() >= 3 ? 4 : 2, places.size());
            double colW = Math.min(176, getWidth() / 5.0);
            double startX = (getWidth() - cols * colW - (cols - 1) * 18) / 2.0;
            return startX + (places.size() >= 3 ? 1 : 0) * (colW + 18) + colW / 2;
        }

        double lightY() {
            int h = getHeight();
            return h - 26 - Math.max(90, Math.min(230, h - 350)) - 165;
        }

        /** Colored glow and slowly turning rays behind the winner. */
        void paintLights(Graphics2D g, int w, int h, double cx, double cy) {
            Color wc = Theme.player(places.get(0).color());
            float in = (float) Anim.clamp01((clock - winnerTime() + 0.3) / 0.9);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h * 0.5), (float) (Math.min(w, h) * 0.75),
                    new float[]{0, 1}, new Color[]{Theme.alpha(wc, 0.3f), Theme.alpha(wc, 0f)}));
            g.fillRect(0, 0, w, h);
            if (in <= 0) {
                return;
            }
            double reach = Math.hypot(w, h) * 0.62;
            double turn = clock > 900 ? 0.2 : clock * 0.1;
            GeneralPath rays = new GeneralPath();
            int count = 14;
            for (int i = 0; i < count; i++) {
                double a = turn + i * 2 * Math.PI / count;
                double half = Math.PI / count * (i % 2 == 0 ? 0.42 : 0.24);
                rays.moveTo(cx, cy);
                rays.lineTo(cx + Math.cos(a - half) * reach, cy + Math.sin(a - half) * reach);
                rays.lineTo(cx + Math.cos(a + half) * reach, cy + Math.sin(a + half) * reach);
                rays.closePath();
            }
            Color ray = Theme.mix(wc, GOLD, 0.5f);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) reach, new float[]{0f, 0.35f, 1f},
                    new Color[]{Theme.alpha(ray, 0.3f * in), Theme.alpha(ray, 0.12f * in), Theme.alpha(ray, 0f)}));
            g.fill(rays);
            // bright core, like bloom round a lamp
            double pulse = clock > 900 ? 0.5 : 0.5 + 0.5 * Math.sin(clock * 2.2);
            double r = 150 + 16 * pulse;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 0.4f, 1f},
                    new Color[]{Theme.alpha(Color.WHITE, 0.4f * in), Theme.alpha(GOLD, 0.22f * in), Theme.alpha(GOLD, 0f)}));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        }

        private void paintTitle(Graphics2D g0, int w, Place winner, Color wc) {
            double t = Anim.clamp01((clock - 0.1) / 0.6);
            if (t <= 0) {
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, t * 1.6)));
            g.setFont(Theme.ui(700, 16f));
            FontMetrics fm = g.getFontMetrics();
            String kicker = "Winner";
            g.setColor(Theme.CHALK_DIM);
            g.drawString(kicker, (w - fm.stringWidth(kicker)) / 2f, 26);
            // the name grows in a little too big and settles
            double s = 0.7 + 0.3 * Anim.Ease.OUT_BACK.apply(t);
            g.translate(w / 2.0, 70);
            g.scale(s, s);
            g.setFont(Theme.display(900, 54f));
            fm = g.getFontMetrics();
            float x = -fm.stringWidth(winner.name()) / 2f;
            g.setColor(Theme.playerDeep(winner.color()));
            g.drawString(winner.name(), x + 3, 22);
            g.setPaint(new GradientPaint(0, -24, Theme.mix(wc, Color.WHITE, 0.45f), 0, 20, wc));
            g.drawString(winner.name(), x, 18);
            g.dispose();
        }

        /** One block of the podium, drawn as a box seen a little from above, and the player's pawn on it. */
        private void paintColumn(Graphics2D g, Place p, int index, double x, double colW, double baseY, double maxH,
                                 double pixels) {
            double share = switch (p.rank()) {
                case 1 -> 1.0;
                case 2 -> 0.74;
                case 3 -> 0.54;
                default -> 0.38;
            };
            double since = clock - delayOf(p);
            double rise = Anim.clamp01(since / 0.7);
            if (rise <= 0) {
                return;
            }
            double colH = maxH * share * Anim.Ease.OUT_BACK.apply(rise);
            double y = baseY - colH;
            Color c = Theme.player(p.color());
            Color deep = Theme.playerDeep(p.color());
            if (rise >= 1 && !landed[index] && clock < 900) {
                landed[index] = true;
                burst(x + colW / 2, y, Theme.mix(c, Color.WHITE, 0.5f), p.rank() == 1 ? 26 : 12, p.rank() == 1 ? 320 : 220);
            }

            // right side, front and top of the box
            double side = 12;
            GeneralPath right = Icons.poly(x + colW, y, x + colW + side, y - DEPTH, x + colW + side, baseY - DEPTH,
                    x + colW, baseY);
            g.setColor(Theme.mix(deep, Color.BLACK, 0.45f));
            g.fill(right);
            g.setPaint(new GradientPaint(0, (float) y, c, 0, (float) baseY, Theme.mix(deep, Color.BLACK, 0.25f)));
            g.fill(new Rectangle2D.Double(x, y, colW, colH));
            g.setPaint(new GradientPaint((float) x, 0, new Color(255, 255, 255, 46), (float) (x + colW * 0.45), 0,
                    new Color(255, 255, 255, 0)));
            g.fill(new Rectangle2D.Double(x, y, colW * 0.45, colH));
            GeneralPath top = Icons.poly(x, y, x + side, y - DEPTH, x + colW + side, y - DEPTH, x + colW, y);
            g.setPaint(new GradientPaint(0, (float) (y - DEPTH), Theme.mix(c, Color.WHITE, 0.55f), 0, (float) y,
                    Theme.mix(c, Color.WHITE, 0.22f)));
            g.fill(top);
            g.setColor(Theme.alpha(Color.WHITE, 0.75f));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new java.awt.geom.Line2D.Double(x, y, x + colW, y));
            if (p.rank() == 1) {
                g.setColor(Theme.alpha(GOLD, 0.9f));
                g.setStroke(new BasicStroke(3f));
                g.draw(new java.awt.geom.Line2D.Double(x + 1, y + 7, x + colW - 1, y + 7));
            }

            // place number pops in when the block has arrived
            double pop = Anim.clamp01((since - 0.55) / 0.35);
            if (pop > 0 && colH > 60) {
                // a low block gets a smaller number, so it stays clear of the name
                float digit = (float) Math.max(20, Math.min(46, colH - 70));
                Graphics2D gn = (Graphics2D) g.create();
                gn.translate(x + colW / 2, y + digit + 12);
                double s = Anim.Ease.OUT_BACK.apply(pop);
                gn.scale(s, s);
                gn.setFont(Theme.display(900, digit));
                FontMetrics fm = gn.getFontMetrics();
                String rank = String.valueOf(p.rank());
                gn.setColor(Theme.alpha(deep, 0.8f));
                gn.drawString(rank, -fm.stringWidth(rank) / 2f + 2, 3);
                gn.setColor(Theme.alpha(Color.WHITE, 0.95f));
                gn.drawString(rank, -fm.stringWidth(rank) / 2f, 0);
                gn.dispose();
            }
            // name and color on the front
            float fade = (float) Anim.clamp01((since - 0.5) / 0.4);
            if (fade > 0) {
                float size = 16f;
                Font font = Theme.ui(700, size);
                FontMetrics fm = g.getFontMetrics(font);
                while (fm.stringWidth(p.name()) > colW - 40 && size > 10f) {
                    size -= 0.5f;
                    font = Theme.ui(700, size);
                    fm = g.getFontMetrics(font);
                }
                double ny = Math.max(y + 26, baseY - 30);
                double tw = fm.stringWidth(p.name()) + 22;
                double nx = x + (colW - tw) / 2;
                g.setColor(Theme.alpha(Theme.INK, 0.55f * fade));
                g.fill(new RoundRectangle2D.Double(nx - 9, ny - 17, tw + 18, 26, 26, 26));
                Icons.draw(g, p.computer() ? Icon.BOT : Icon.USER, nx, ny - 12, 16, Theme.alpha(Color.WHITE, 0.9f * fade));
                g.setFont(font);
                g.setColor(Theme.alpha(Color.WHITE, fade));
                g.drawString(p.name(), (float) (nx + 22), (float) (ny + 1));
                g.setFont(Theme.ui(500, 12f));
                fm = g.getFontMetrics();
                String color = p.color().displayName();
                g.setColor(Theme.alpha(Color.WHITE, 0.7f * fade));
                g.drawString(color, (float) (x + (colW - fm.stringWidth(color)) / 2), (float) (baseY - 8 + 20));
            }

            // the pawn falls onto the block and bounces
            double fall = Anim.clamp01((since - 0.5) / 0.55);
            if (fall > 0) {
                double foot = p.rank() == 1 ? 34 : 27;
                double px = x + colW / 2 + side / 2;
                double py = y - DEPTH / 2;
                double lift = (1 - bounce(fall)) * 180;
                double near = 1 / (1 + lift / 60);
                g.setColor(new Color(0, 0, 0, (int) (90 * near)));
                g.fill(new Ellipse2D.Double(px - foot * 1.05, py - foot * 0.42, foot * 2.3, foot * 0.95));
                Graphics2D gp = (Graphics2D) g.create();
                gp.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, fall * 5)));
                Piece3D.draw(gp, Piece3D.pawn(c, (int) Math.round(foot * pixels)), px, py - lift, foot);
                gp.dispose();
            }
        }

        /** The gold cup comes down over the winner and then floats there. */
        private void paintCup(Graphics2D g, double cx, double winTop, double pixels) {
            double fall = Anim.clamp01((clock - winnerTime()) / 0.7);
            if (fall <= 0) {
                return;
            }
            double size = 40;
            double floatY = clock > 900 ? 0 : Math.sin(clock * 1.8) * 5;
            double y = winTop - 122 - (1 - bounce(fall)) * 220 + floatY;
            Graphics2D gc = (Graphics2D) g.create();
            gc.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, fall * 4)));
            // handles first, the cup is drawn over their inner ends
            gc.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int side = -1; side <= 1; side += 2) {
                gc.setColor(new Color(0xB07A12));
                gc.draw(new java.awt.geom.Arc2D.Double(cx + side * size * 0.92 - size * 0.42, y - size * 1.78, size * 0.84,
                        size * 0.86, side < 0 ? 70 : -110, 220, java.awt.geom.Arc2D.OPEN));
                gc.setColor(new Color(0xFFD866));
                gc.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                gc.draw(new java.awt.geom.Arc2D.Double(cx + side * size * 0.92 - size * 0.42, y - size * 1.8, size * 0.84,
                        size * 0.86, side < 0 ? 80 : -20, 110, java.awt.geom.Arc2D.OPEN));
                gc.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            }
            Piece3D.draw(gc, Piece3D.trophy((int) Math.round(size * pixels)), cx, y, size);
            // a glint that comes back every few seconds
            double u = clock > 900 ? 2 : (clock * 0.45) % 1.0 / 0.22;
            if (u < 1) {
                double r = 15 * Math.sin(u * Math.PI);
                double sx = cx - size * 0.45;
                double sy = y - size * 1.55;
                GeneralPath star = new GeneralPath();
                star.moveTo(sx + r, sy);
                star.quadTo(sx, sy, sx, sy + r);
                star.quadTo(sx, sy, sx - r, sy);
                star.quadTo(sx, sy, sx, sy - r);
                star.quadTo(sx, sy, sx + r, sy);
                gc.setColor(Color.WHITE);
                gc.fill(star);
            }
            gc.dispose();
        }

        private static double bounce(double t) {
            double n = 7.5625;
            double d = 2.75;
            if (t < 1 / d) {
                return n * t * t;
            }
            if (t < 2 / d) {
                t -= 1.5 / d;
                return n * t * t + 0.75;
            }
            if (t < 2.5 / d) {
                t -= 2.25 / d;
                return n * t * t + 0.9375;
            }
            t -= 2.625 / d;
            return n * t * t + 0.984375;
        }
    }

    /** One piece of confetti: a paper rectangle, a round dot or a ribbon that turns while it falls. */
    private static final class Bit {
        private static final Color[] COLORS = {Theme.player(PlayerColor.RED), Theme.player(PlayerColor.GREEN),
            Theme.player(PlayerColor.YELLOW), Theme.player(PlayerColor.BLUE), Color.WHITE, new Color(0xFFC94A),
            new Color(0xFF7AC3)};

        double x;
        double y;
        double vx;
        double vy;
        double angle;
        double flip;
        final double spin;
        final double flipSpeed;
        final double sway;
        final double size;
        final int shape;
        final Color color;

        Bit(double x, double y, double vx, double vy, Random random) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.angle = random.nextDouble() * 6.28;
            this.flip = random.nextDouble() * 6.28;
            this.spin = (random.nextDouble() - 0.5) * 7;
            this.flipSpeed = 4 + random.nextDouble() * 9;
            this.sway = random.nextDouble() * 6.28;
            this.size = 7 + random.nextDouble() * 8;
            this.shape = random.nextInt(5);
            this.color = COLORS[random.nextInt(COLORS.length)];
        }

        void paint(Graphics2D g0, int height) {
            Graphics2D g = (Graphics2D) g0.create();
            g.translate(x, y);
            g.rotate(angle);
            // the paper turns round its own axis: it gets thin, and its back is darker
            double turn = Math.cos(flip);
            float fade = (float) Anim.clamp01((height + 30 - y) / 90.0);
            Color c = turn < 0 ? Theme.mix(color, Color.BLACK, 0.3f) : color;
            g.setColor(Theme.alpha(c, fade));
            double thin = Math.max(0.12, Math.abs(turn));
            if (shape == 0) {
                g.fill(new Ellipse2D.Double(-size * 0.3, -size * 0.3 * thin, size * 0.6, size * 0.6 * thin));
            } else if (shape == 1) {
                g.fill(new RoundRectangle2D.Double(-size * 0.9, -size * 0.14 * thin, size * 1.8, size * 0.28 * thin, 2, 2));
            } else {
                g.fill(new Rectangle2D.Double(-size / 2, -size * 0.32 * thin, size, size * 0.64 * thin));
            }
            g.dispose();
        }
    }
}
