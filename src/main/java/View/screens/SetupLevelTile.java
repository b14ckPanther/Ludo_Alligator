package View.screens;

import Model.Difficulty;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Skin;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Locale;
import java.awt.image.BufferedImage;
import java.awt.geom.AffineTransform;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * One difficulty to choose on the Setup screen: its board lying on the table,
 * its dice and what is on the board. The chosen board turns slowly and its dice hop.
 */
final class SetupLevelTile extends A11yComponent {
    private final SetupScreen screen;
    /** All the tiles in the row, this one too. The arrow keys move between them. */
    private final List<SetupLevelTile> tiles;
    private final Difficulty level;
    private final String[] facts;
    private final Icon[] factIcons;
    private float hover;
    private float on;
    private double bump = 1;
    /** How far the board is turned. It only moves on while this level is the chosen one. */
    private double turn = 0.5;
    private double lastTime = -1;
    /** 0 = hidden, 1 = in place. Used when the screen opens. */
    private double appear = 1;
    private final Skin skin = new Skin();

    SetupLevelTile(SetupScreen screen, List<SetupLevelTile> tiles, Difficulty level) {
        super(AccessibleRole.RADIO_BUTTON);
        this.screen = screen;
        this.tiles = tiles;
        this.level = level;
        this.facts = facts(level);
        this.factIcons = new Icon[]{Icon.DICE, Icon.FLAG, Icon.STAR, level.questionsPerLevel() == 0 ? Icon.CLOSE : Icon.QUESTION};
        this.on = level == screen.difficulty() ? 1 : 0;
        setFocusable(level.isAvailable());
        setEnabled(level.isAvailable());
        setCursor(Cursor.getPredefinedCursor(level.isAvailable() ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        getAccessibleContext().setAccessibleName(Words.say(level.displayName() + " difficulty"
                + (level.isAvailable() ? "" : ", not available yet")));
        getAccessibleContext().setAccessibleDescription(Words.say(facts[0]) + ", " + Words.say(facts[1]) + ", " + Words.say(facts[2]) + ", " + Words.say(facts[3]));
        followMouse();
        followKeys();
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) { repaint(); }

            @Override
            public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    /** The four short lines about a level: the dice, the squares, the safe ones and what else is on the board. */
    private static String[] facts(Difficulty level) {
        int rings = level.ringCount();
        String dice = switch (level) {
            case EASY -> "Step die";
            case MEDIUM -> "Step die + Boost die";
            case HARD -> "Step die + UltraBoost die";
        };
        String squares = MiniBoard.trackSquares(level) + " squares \u00B7 " + rings + (rings == 1 ? " ring" : " rings");
        String safe = level.safeSquares() + " safe squares";
        String extras = level.questionsPerLevel() == 0 ? "No questions, no surprises"
                : level.questionsPerLevel() * 3 + " questions \u00B7 " + level.surpriseSquares() + " surprises";
        return new String[]{dice, squares, safe, extras};
    }

    private void followMouse() {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (isEnabled()) {
                    Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) t; repaint(); });
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (isEnabled()) {
                    Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) (1 - t); repaint(); });
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                choose();
            }
        });
    }

    private void followKeys() {
        getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "choose");
        getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "choose");
        getInputMap().put(KeyStroke.getKeyStroke("LEFT"), "before");
        getInputMap().put(KeyStroke.getKeyStroke("RIGHT"), "after");
        getActionMap().put("choose", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                choose();
            }
        });
        getActionMap().put("before", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step(-1);
            }
        });
        getActionMap().put("after", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step(1);
            }
        });
    }

    /** The tile fades in and grows the last bit into its place. */
    void enter(int delay) {
        if (Anim.reducedMotion()) {
            return;
        }
        appear = 0;
        repaint();
        Anim.delay(delay, () -> Anim.run(460, Anim.Ease.OUT_EXPO, t -> {
            appear = t;
            repaint();
        }));
    }

    /** The arrow keys go to the level before or after this one and choose it. */
    private void step(int by) {
        int next = tiles.indexOf(this) + by;
        if (next >= 0 && next < tiles.size() && tiles.get(next).isEnabled()) {
            tiles.get(next).requestFocusInWindow();
            tiles.get(next).choose();
        }
    }

    void choose() {
        if (!isEnabled() || screen.difficulty() == level) {
            return;
        }
        screen.chooseDifficulty(level);
        Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1f + level.ordinal() * 0.12f);
        for (SetupLevelTile tile : tiles) {
            float from = tile.on;
            float target = tile.level == level ? 1 : 0;
            Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
                tile.on = (float) Anim.lerp(from, target, t);
                tile.repaint();
            });
        }
        // the chosen tile is pressed in a little and springs back
        Anim.run(420, Anim.Ease.OUT_BACK, t -> {
            bump = 0.955 + 0.045 * t;
            repaint();
        });
    }

    private Color accent() {
        return switch (level) {
            case EASY -> Theme.LEVEL_EASY;
            case MEDIUM -> Theme.LEVEL_MEDIUM;
            case HARD -> Theme.LEVEL_HARD;
        };
    }

    /** The dice of this level. On the chosen tile they hop and show a new number now and then. */
    private void paintDice(Graphics2D g, double x, double cy, double size) {
        boolean alive = level == screen.difficulty() && screen.live();
        double t = alive ? screen.time() : 0;
        float alpha = 0.6f + 0.4f * on;
        double beat = t * 1.6 + level.ordinal();
        double hop = alive ? Math.abs(Math.sin(beat * Math.PI)) * size * 0.3 : 0;
        double tilt = alive ? Math.sin(beat * Math.PI * 2) * 0.16 : -0.1;
        int value = alive ? 1 + (int) ((Math.floor(beat) * 7 + level.ordinal()) % 6) : 5;
        paintDie(g, x, cy - hop, size, tilt, Theme.CHALK, Theme.INK, value, "", alpha);
        if (level != Difficulty.EASY) {
            // the second die: Boost on Medium, UltraBoost on Hard
            double beat2 = beat + 0.5;
            double hop2 = alive ? Math.abs(Math.sin(beat2 * Math.PI)) * size * 0.3 : 0;
            double tilt2 = alive ? Math.sin(beat2 * Math.PI * 2) * -0.16 : 0.12;
            int number = alive ? 1 + (int) ((Math.floor(beat2) * 5 + 2) % (level == Difficulty.HARD ? 6 : 3)) : 3;
            Color face = level == Difficulty.HARD ? new Color(0xE5484D) : new Color(0x8B5CF6);
            paintDie(g, x + size * 1.3, cy - hop2, size, tilt2, face, Color.WHITE, 0, String.valueOf(number), alpha);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int ch = getHeight() - 5;
        // the board turns only while its level is chosen
        boolean live = level == screen.difficulty() && screen.live();
        double now = screen.time();
        if (lastTime >= 0 && live) {
            turn += (now - lastTime) * 0.22;
        }
        lastTime = now;

        // the tile comes up a little under the mouse and when it is chosen
        g.translate(0, 4 - hover * 2 - on * 2);
        double k = bump * (0.93 + 0.07 * appear);
        if (k != 1) {
            g.translate(w / 2.0, ch / 2.0);
            g.scale(k, k);
            g.translate(-w / 2.0, -ch / 2.0);
        }
        if (appear < 1) {
            SetupScreen.fade(g, appear);
        }
        boolean still = (on == 0 || on == 1) && (hover == 0 || hover == 1);
        if (still) {
            skin.paint(g, w, ch, Settings.board() + "/" + on + "/" + hover + "/" + hasFocus() + "/" + live, gs -> paintTile(gs, w, ch, !live));
        } else {
            paintTile(g, w, ch, !live);
        }
        if (live) {
            paintBoard(g, w, ch, Math.sin(now * 1.7) * 2 * on);
        }
        g.dispose();
    }

    /** Width of the left part of the tile, where the board lies. */
    private double boardArea(int w, int ch) {
        return Math.min(ch * 1.22, w * 0.42);
    }

    /** The board on its patch of the table, with the dice next to it. */
    private void paintBoard(Graphics2D g, int w, int ch, double bob) {
        double area = boardArea(w, ch);
        double half = Math.min(area / 2.75, (ch - 34) / 1.7);
        // the camera moves slowly over the real board of this level
        BufferedImage board = SetupBoardPick.picture(Settings.board(), level.name().toLowerCase(Locale.ROOT));
        double wide = area - 8;
        double high = ch - 16;
        double k = Math.max(wide / board.getWidth(), high / board.getHeight()) * (1.12 + 0.06 * Math.sin(turn) + 0.05 * hover);
        Graphics2D gb = (Graphics2D) g.create();
        gb.clip(new RoundRectangle2D.Double(8, 8, wide, high, 16, 16));
        gb.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        AffineTransform at = AffineTransform.getTranslateInstance(8 + wide / 2 + Math.sin(turn * 0.7) * wide * 0.03, 8 + high / 2 + bob);
        at.scale(k, k);
        at.translate(-board.getWidth() / 2.0, -board.getHeight() * 0.54);
        gb.drawImage(board, at, null);
        gb.setColor(new Color(12, 6, 3, (int) (90 * (1 - Math.max(on, hover)))));
        gb.fillRect(8, 8, (int) wide, (int) high);
        gb.dispose();
        // the dice lie in front of the board and end where the text begins
        double die = Math.max(17, half * 0.4);
        double first = area - die * 0.5 - (level == Difficulty.EASY ? die * 0.5 : die * 1.3);
        paintDice(g, first, ch - 14 - die / 2, die);
    }

    /** The tile itself: the plate, the name, the level bars and the facts. The board only if it stands still. */
    private void paintTile(Graphics2D g, int w, int ch, boolean withBoard) {
        Color accent = accent();
        RoundRectangle2D shape = new RoundRectangle2D.Double(1, 1, w - 2, ch - 2, 24, 24);
        g.setColor(new Color(27, 13, 7, 200));
        g.fill(shape);
        g.setColor(Theme.alpha(Color.WHITE, 0.02f + hover * 0.04f));
        g.fill(shape);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(accent, 0.30f * on), w * 0.8f, ch, Theme.alpha(accent, 0.05f * on)));
        g.fill(shape);
        if (withBoard) {
            paintBoard(g, w, ch, 0);
        }

        double x = boardArea(w, ch) + 12;
        // the board stays where it is; the text next to it starts at the right when that is where it is read from
        Graphics2D gt = (Graphics2D) g.create();
        if (Words.rightToLeft()) {
            gt.translate(x - 16, 0);
            Words.turn(gt, w);
        }
        gt.setFont(Theme.display(900, ch > 150 ? 21f : 18f));
        FontMetrics fm = gt.getFontMetrics();
        double nameY = ch > 150 ? 40 : 31;
        gt.setColor(Theme.CHALK);
        Words.draw(gt, level.displayName(), (float) x, (float) nameY);
        int bars = level.ordinal() + 1;
        double bx = x + Words.width(fm, level.displayName()) + 12;
        for (int i = 0; i < 3; i++) {
            gt.setColor(i < bars ? accent : Theme.LINE_STRONG);
            gt.fill(new RoundRectangle2D.Double(bx + i * 9, nameY - 15, 6, 16, 3, 3));
        }
        paintFacts(gt, x, nameY, w - x - 16, ch);

        paintFrame(g, shape, w, ch);
        paintMark(gt, w);
        gt.dispose();
    }

    private void paintFacts(Graphics2D gt, double x, double nameY, double room, int ch) {
        Color accent = accent();
        double line = Math.max(17, Math.min(23, (ch - nameY - 18) / facts.length));
        double fy = nameY + line + 2;
        for (int i = 0; i < facts.length; i++) {
            float size = 13f;
            gt.setFont(Theme.ui(600, size));
            while (size > 10.5f && Words.width(gt.getFontMetrics(), facts[i]) > room - 22) {
                size -= 0.5f;
                gt.setFont(Theme.ui(600, size));
            }
            boolean none = factIcons[i] == Icon.CLOSE;
            Icons.draw(gt, factIcons[i], x, fy - 11.5, 14, none ? Theme.CHALK_FAINT : Theme.mix(accent, Color.WHITE, 0.25f));
            gt.setColor(none ? Theme.CHALK_FAINT : Theme.mix(Theme.CHALK_DIM, Theme.CHALK, 0.35f + 0.4f * on));
            Words.draw(gt, facts[i], (float) (x + 22), (float) fy);
            fy += line;
        }
    }

    /** The line round the tile, and a second one inside for the keyboard. */
    private void paintFrame(Graphics2D g, RoundRectangle2D shape, int w, int ch) {
        g.setColor(on > 0.5 ? accent() : hasFocus() ? Theme.alpha(Theme.CHALK, 0.8f)
                : Theme.alpha(Color.WHITE, 0.16f + hover * 0.14f));
        g.setStroke(new BasicStroke(on > 0.5 ? 2.2f : 1.3f));
        g.draw(shape);
        if (hasFocus() && on > 0.5) {
            g.setColor(Theme.alpha(Theme.CHALK, 0.85f));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new RoundRectangle2D.Double(5, 5, w - 10, ch - 10, 17, 17));
        }
    }

    /** The tick of the chosen level, or the lock of one that can't be played. */
    private void paintMark(Graphics2D gt, int w) {
        if (on > 0.02) {
            // the tick of the chosen level grows in
            double size = 26 * Math.min(1, on * 1.15);
            double cx = w - 27;
            double cy = 27;
            gt.setColor(accent());
            gt.fill(new Ellipse2D.Double(cx - size / 2, cy - size / 2, size, size));
            Icons.draw(gt, Icon.CHECK, cx - size * 0.33, cy - size * 0.33, size * 0.66,
                    level == Difficulty.MEDIUM ? Theme.INK : Color.WHITE);
        } else if (!level.isAvailable()) {
            Icons.draw(gt, Icon.LOCK, w - 38, 18, 18, Theme.CHALK_FAINT);
        }
    }

    /** A small die for the difficulty tiles. turn tilts it, value is the number of dots (0 = show the text). */
    private static void paintDie(Graphics2D g0, double cx, double cy, double size, double turn, Color face, Color ink,
                                 int value, String text, float alpha) {
        Graphics2D g = (Graphics2D) g0.create();
        SetupScreen.fade(g, alpha);
        g.translate(cx, cy);
        g.rotate(turn);
        double r = size / 2;
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new RoundRectangle2D.Double(-r + 1, -r + 4, size, size, size * 0.34, size * 0.34));
        g.setColor(Theme.mix(face, Color.BLACK, 0.35f));
        g.fill(new RoundRectangle2D.Double(-r, -r + 2.5, size, size, size * 0.34, size * 0.34));
        g.setPaint(new GradientPaint(0, (float) -r, Theme.mix(face, Color.WHITE, 0.35f), 0, (float) r, face));
        g.fill(new RoundRectangle2D.Double(-r, -r, size, size, size * 0.34, size * 0.34));
        g.setColor(ink);
        if (value == 0) {
            g.setFont(Theme.display(900, (float) (size * 0.5)));
            FontMetrics fm = g.getFontMetrics();
            Words.draw(g, text, -Words.width(fm, text) / 2f, fm.getAscent() / 2f - 2);
        } else {
            double d = size * 0.17;
            double o = size * 0.24;
            int[][] dots = switch (value) {
                case 1 -> new int[][]{{0, 0}};
                case 2 -> new int[][]{{-1, -1}, {1, 1}};
                case 3 -> new int[][]{{-1, -1}, {0, 0}, {1, 1}};
                case 4 -> new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
                case 5 -> new int[][]{{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}};
                default -> new int[][]{{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}};
            };
            for (int[] dot : dots) {
                g.fill(new Ellipse2D.Double(dot[0] * o - d / 2, dot[1] * o - d / 2, d, d));
            }
        }
        g.dispose();
    }
}
