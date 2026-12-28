package View.game;

import Model.LastDuel;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The last duel over the board: the two men face each other, then both have the same question with their own keys,
 * and the first right answer wins. The left player has the keys 1-4 and the right one 7, 8, 9 and 0. When only one
 * of them is a person, that player can use both. The rules are in {@link LastDuel}; here is only what is seen.
 */
final class DuelScene extends JComponent {
    /** What the scene tells the game. */
    interface Answers {
        void answer(Player player, int chosen);

        void timeUp();
    }

    enum Stage { CLOSED, FACING, ASKING, SHOWN, WON }

    /** The keys as they are written on the card. */
    static final String[] LEFT_KEYS = {"1", "2", "3", "4"};
    static final String[] RIGHT_KEYS = {"7", "8", "9", "0"};
    private static final double FACING = 2.3;
    private static final double SLASH = 0.22;
    private static final double SLAM = 0.55;
    private static final double WON = 1.9;
    /** A key that was still held from the board is not an answer. */
    static final double GRACE = 0.5;
    /** When only a computer can still answer, nobody waits longer than this. */
    private static final double ALONE = 1.5;
    private static final int SHOWN_BEFORE_FILM = 1200;
    private static final int SHOWN = 2800;
    private static final int SHOWN_QUICK = 500;
    private static final Color GOLD = new Color(0xFFC85A);
    private static final Color INK = new Color(14, 7, 4);

    /** What a computer will answer, and when. */
    private record Plan(double at, int chosen) { }

    private final Answers answers;
    private final BooleanSupplier paused;
    private final Timer ticker = new Timer(33, e -> tick());
    private final StillFrame leftHalf = new StillFrame();
    private final StillFrame rightHalf = new StillFrame();
    private final StillFrame card = new StillFrame();
    private final Map<Player, Plan> plans = new HashMap<>();
    private final Map<Player, Integer> wrong = new HashMap<>();
    /** Where the keys of both sides are on the card: [side][answer]. */
    private final Rectangle2D[][] keys = new Rectangle2D[2][Question.ANSWERS];
    private Rectangle2D bar = new Rectangle2D.Double();
    private Stage stage = Stage.CLOSED;
    private Player left;
    private Player right;
    private Player winner;
    private Question question;
    private Predicate<Player> canAnswer;
    private boolean quick;
    private double film;
    private double elapsed;
    private long lastTick;
    private int soundsPlayed;
    private Anim.Tween running;
    private Timer waiting;
    private Runnable next;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    /** @param paused true while the pause menu is open: the time stands still then */
    DuelScene(Answers answers, BooleanSupplier paused) {
        this.answers = answers;
        this.paused = paused;
        setOpaque(false);
        setVisible(false);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                click(e.getX(), e.getY());
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(ownerAt(e.getX(), e.getY()) != null ? Cursor.HAND_CURSOR
                        : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** What lies under the scene. It is painted once, when the scene begins. */
    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    Stage stage() {
        return stage;
    }

    boolean isOpen() {
        return stage != Stage.CLOSED;
    }

    /**
     * Opens the duel.
     *
     * @param canAnswer false for a player who already answered wrong (in a game that is continued)
     * @param quick     without the films, when only fast computers play
     * @param ready     runs when both can answer
     */
    void open(Player left, Player right, Question question, Predicate<Player> canAnswer, boolean quick, Runnable ready) {
        close();
        this.left = left;
        this.right = right;
        this.question = question;
        this.canAnswer = canAnswer;
        this.quick = quick;
        for (Player player : List.of(left, right)) {
            if (!canAnswer.test(player)) {
                wrong.put(player, -1); // which answer it was is not saved
            }
        }
        behind = CaptureCutIn.pictureOf(this, under);
        setVisible(true);
        if (quick || !Quality.scenes()) {
            ask(ready);
            return;
        }
        play(Stage.FACING, FACING, () -> ask(ready));
    }

    /** One of the two films; {@code after} runs at its end or when it is skipped. */
    private void play(Stage which, double seconds, Runnable after) {
        stage = which;
        next = after;
        film = 0;
        soundsPlayed = 0;
        warmUp();
        running = Anim.run((int) (seconds * 1000), Anim.Ease.LINEAR, t -> {
            film = t * seconds;
            sounds();
            repaint();
        }, this::skip);
    }

    /** Makes the big pictures before the clock of the film starts, so its first frames are not lost. */
    private void warmUp() {
        if (behind == null) {
            return;
        }
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        double s = behind.getWidth() / (double) getWidth();
        g.scale(s, s);
        paintComponent(g);
        g.dispose();
    }

    private void sounds() {
        double[] at = stage == Stage.FACING ? new double[]{SLASH, SLAM} : new double[]{0};
        String[] clip = stage == Stage.FACING ? new String[]{"cutin/slash", "cutin/slam"} : new String[]{"cutin/slam"};
        while (soundsPlayed < at.length && film >= at[soundsPlayed]) {
            Sfx.get().playClip(clip[soundsPlayed], 0.9f);
            soundsPlayed++;
        }
    }

    private void ask(Runnable ready) {
        stage = Stage.ASKING;
        leftHalf.clear();
        rightHalf.clear();
        card.clear();
        elapsed = 0;
        lastTick = System.nanoTime();
        Sfx.get().play(Sfx.Sound.QUESTION);
        ticker.start();
        repaint();
        ready.run();
    }

    /** Space, or a click on a film: goes on to what comes next. A question can't be skipped. */
    void skip() {
        Runnable then = next;
        next = null;
        stopWaiting();
        if (then != null) {
            then.run();
        }
    }

    private void stopWaiting() {
        if (running != null) {
            running.cancel();
            running = null;
        }
        if (waiting != null) {
            waiting.stop();
            waiting = null;
        }
    }

    // ------------------------------------------------------------------ answers

    private void tick() {
        long now = System.nanoTime();
        double step = (now - lastTick) / 1e9;
        lastTick = now;
        if (stage == Stage.ASKING && !paused.getAsBoolean()) {
            pass(step);
        }
    }

    /** Some time went by in which both could answer. */
    void pass(double step) {
        int before = secondsLeft();
        elapsed += step;
        if (secondsLeft() != before && secondsLeft() <= 5 && secondsLeft() > 0) {
            Sfx.get().play(Sfx.Sound.TICK);
        }
        repaint(bar.getBounds());
        for (Player player : List.of(left, right)) {
            Plan plan = plans.get(player);
            if (stage == Stage.ASKING && plan != null && elapsed >= plan.at) {
                plans.remove(player);
                answers.answer(player, plan.chosen);
            }
        }
        if (stage == Stage.ASKING && question != null && elapsed >= LastDuel.SECONDS && ticking()) {
            ticker.stop();
            answers.timeUp();
        }
    }

    /** False when the duel was just decided and only its picture is still to change. */
    private boolean ticking() {
        return canAnswer.test(left) || canAnswer.test(right);
    }

    int secondsLeft() {
        return (int) Math.ceil(Math.max(0, LastDuel.SECONDS - elapsed));
    }

    /** A computer will give this answer after some time, unless somebody is faster. It is told once. */
    void computerWill(Player player, int millis, int chosen) {
        if (stage == Stage.ASKING && canAnswer.test(player) && !plans.containsKey(player)) {
            plans.put(player, new Plan(elapsed + millis / 1000.0, chosen));
            hurry();
        }
    }

    /** Only a computer is left: it doesn't let the others wait. */
    private void hurry() {
        for (Player player : List.of(left, right)) {
            Player other = player == left ? right : left;
            Plan plan = plans.get(player);
            if (plan != null && !canAnswer.test(other)) {
                plans.put(player, new Plan(Math.min(plan.at, elapsed + ALONE), plan.chosen));
            }
        }
    }

    /** The key for answer 0-3 of the left or the right player. */
    void press(int chosen, boolean rightKeys) {
        Player only = onlyPerson();
        give(only != null ? only : rightKeys ? right : left, chosen);
    }

    private void give(Player player, int chosen) {
        if (stage == Stage.ASKING && elapsed >= GRACE && !paused.getAsBoolean() && !player.isComputer()
                && canAnswer.test(player)) {
            answers.answer(player, chosen);
        }
    }

    /** The person, when the other one is a computer; else null. */
    private Player onlyPerson() {
        return left.isComputer() == right.isComputer() ? null : left.isComputer() ? right : left;
    }

    private void click(int x, int y) {
        if (next != null) {
            skip();
            return;
        }
        Player owner = ownerAt(x, y);
        for (int i = 0; owner != null && i < Question.ANSWERS; i++) {
            if (keys[owner == left ? 0 : 1][i].contains(x, y)) {
                give(owner, i);
                return;
            }
        }
    }

    /** Whose key is at this place, or null. Only the keys of a person who can still answer count. */
    private Player ownerAt(int x, int y) {
        for (int i = 0; stage == Stage.ASKING && i < Question.ANSWERS; i++) {
            for (Player player : List.of(left, right)) {
                Rectangle2D key = keys[player == left ? 0 : 1][i];
                if (key != null && key.contains(x, y) && !player.isComputer() && canAnswer.test(player)) {
                    return player;
                }
            }
        }
        return null;
    }

    /** Somebody answered. A wrong answer is marked, and the other one goes on alone. */
    void answered(Player player, int chosen, boolean correct) {
        Sfx.get().play(correct ? Sfx.Sound.CORRECT : Sfx.Sound.WRONG);
        if (!correct) {
            wrong.put(player, chosen);
            hurry();
        }
        card.clear();
        repaint();
    }

    /** Shows the right answer and the winner (null for nobody), and closes. */
    void finish(Player winner, Runnable done) {
        ticker.stop();
        plans.clear();
        stage = Stage.SHOWN;
        this.winner = winner;
        card.clear();
        setCursor(Cursor.getDefaultCursor());
        repaint();
        boolean withFilm = winner != null && !quick && Quality.scenes();
        Runnable end = () -> {
            close();
            done.run();
        };
        next = withFilm ? () -> play(Stage.WON, WON, end) : end;
        // reading takes its time, also with less motion
        waiting = new Timer(quick ? SHOWN_QUICK : withFilm ? SHOWN_BEFORE_FILM : SHOWN, e -> skip());
        waiting.setRepeats(false);
        waiting.start();
    }

    /** Ends the scene and forgets what comes after it. */
    void close() {
        if (stage == Stage.CLOSED) {
            return;
        }
        stage = Stage.CLOSED;
        next = null;
        stopWaiting();
        ticker.stop();
        plans.clear();
        wrong.clear();
        winner = null;
        question = null;
        behind = null;
        leftHalf.clear();
        rightHalf.clear();
        card.clear();
        setCursor(Cursor.getDefaultCursor());
        setVisible(false);
        Memory.tidy(1000);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void paintComponent(Graphics graphics) {
        if (stage == Stage.CLOSED) {
            return;
        }
        Graphics2D g = Theme.quality(graphics);
        int w = getWidth();
        int h = getHeight();
        switch (stage) {
            case FACING -> paintFacing(g, w, h);
            case WON -> paintWon(g, w, h);
            default -> {
                card.paint(g, w, h, still -> {
                    Graphics2D gs = Theme.quality(still);
                    paintQuestion(gs, w, h);
                    gs.dispose();
                });
                paintTime(g);
            }
        }
        g.dispose();
    }

    private void paintBehind(Graphics2D g, int w, int h) {
        if (behind != null) {
            g.drawImage(behind, 0, 0, w, h, null);
        }
    }

    /** Both men rush in from their sides, the cut opens between them, and the words land on it. */
    private void paintFacing(Graphics2D g, int w, int h) {
        paintBehind(g, w, h);
        double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(film / SLASH));
        double hit = Math.max(Math.max(0, 1 - Math.abs(film - SLASH) / 0.2), film < SLAM ? 0 : 1 - (film - SLAM) / 0.3);
        double[] shake = CaptureCutIn.shake(h * 0.008 * Math.max(0, hit), film);
        if (film >= SLASH) {
            dark(g, w, h);
        }
        g.translate(shake[0], shake[1]);
        Shape l = shape(-w * 0.02, -h * 0.02, w * 0.5889, -h * 0.02, w * 0.4111, h * 1.02, -w * 0.02, h * 1.02);
        Shape r = shape(w * 0.5889, -h * 0.02, w * 1.02, -h * 0.02, w * 1.02, h * 1.02, w * 0.4111, h * 1.02);
        half(g, leftHalf, -(1 - in) * w * 0.65, w, h, gs -> {
            face(gs, l, left.color(), false, w * 0.272, h * 0.37, 1, 0, w, h);
            rays(gs, l, w * 0.25, h * 0.42, h, 3);
            shade(gs, l, h * 0.62, h);
            ink(gs, letters(left.name(), h * 0.107, w * 0.036, h * 0.962, 0, w * 0.36), h * 0.013, bright(left));
        });
        half(g, rightHalf, (1 - in) * w * 0.65, w, h, gs -> {
            face(gs, r, right.color(), true, w * 0.757, h * 0.42, 1, 0, w, h);
            rays(gs, r, w * 0.75, h * 0.42, h, 4);
            shade(gs, r, h * 0.62, h);
            ink(gs, letters(right.name(), h * 0.107, w * 0.964, h * 0.962, 1, w * 0.36), h * 0.013, bright(right));
        });
        if (film >= SLASH) {
            double grow = Anim.clamp01((film - SLASH) / 0.09);
            slash(g, w * 0.594, -h * 0.04, w * (0.594 - 0.188 * grow), h * (-0.04 + 1.08 * grow), h * 0.0145);
        }
        if (film >= SLAM) {
            double big = 1 + 1.4 * (1 - Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((film - SLAM) / 0.12)));
            Shape words = letters(Words.plain("LAST DUEL"), h * 0.235, w * 0.5, h * 0.828, 0.5, w * 0.8);
            Rectangle2D box = words.getBounds2D();
            AffineTransform at = AffineTransform.getTranslateInstance(box.getCenterX(), box.getCenterY());
            at.scale(big, big);
            at.translate(-box.getCenterX(), -box.getCenterY());
            ink(g, at.createTransformedShape(words), h * 0.026, GOLD);
        }
        g.translate(-shake[0], -shake[1]);
        double white = Math.max(film >= SLASH ? 0.8 * (1 - (film - SLASH) / 0.09) : 0,
                film >= SLAM ? 0.5 * (1 - (film - SLAM) / 0.08) : 0);
        flash(g, white, w, h);
    }

    private static void half(Graphics2D g, StillFrame still, double x, int w, int h, Consumer<Graphics2D> painter) {
        g.translate(x, 0);
        still.paint(g, w, h, raw -> {
            Graphics2D gs = Theme.quality(raw);
            painter.accept(gs);
            gs.dispose();
        });
        g.translate(-x, 0);
    }

    /** The winner has most of the screen, and the other one holds his head. */
    private void paintWon(Graphics2D g, int w, int h) {
        Player loser = winner == left ? right : left;
        Shape l = shape(-w * 0.02, -h * 0.02, w * 0.7405, -h * 0.02, w * 0.593, h * 1.02, -w * 0.02, h * 1.02);
        Shape r = shape(w * 0.7405, -h * 0.02, w * 1.02, -h * 0.02, w * 1.02, h * 1.02, w * 0.593, h * 1.02);
        double[] shake = CaptureCutIn.shake(h * 0.012 * Math.max(0, 1 - film / 0.3), film);
        dark(g, w, h);
        g.translate(shake[0], shake[1]);
        half(g, leftHalf, 0, w, h, gs -> {
            shock(gs, r, loser.color(), w, h);
            face(gs, l, winner.color(), false, w * 0.333, h * 0.40, 1.09, 0, w, h);
            rays(gs, l, w * 0.32, h * 0.43, h, 8);
            slash(gs, w * 0.743, -h * 0.034, w * 0.59, h * 1.034, h * 0.0145);
            shade(gs, shape(0, 0, w, 0, w, h, 0, h), h * 0.58, h);
        });
        ink(g, letters(winner.name(), h * 0.133, w * 0.042, h * 0.778, 0, w * 0.5), h * 0.0155, Theme.CHALK);
        double come = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((film - 0.08) / 0.14));
        Shape words = letters(Words.plain("ROLLS AGAIN"), h * 0.21, w * 0.042 - (1 - come) * w * 0.7, h * 0.947, 0, w * 0.56);
        ink(g, words, h * 0.024, bright(winner));
        BufferedImage die = DamascusArt.small("die-6");
        double k = h * 0.25 / die.getHeight();
        double turn = (1 - Anim.clamp01(film / 0.45)) * 3;
        AffineTransform at = AffineTransform.getTranslateInstance(words.getBounds2D().getMaxX() + h * 0.16,
                h * 0.84 - h * 0.3 * Math.abs(Math.sin(turn)));
        at.rotate(turn);
        at.scale(k, k);
        at.translate(-die.getWidth() / 2.0, -die.getHeight() / 2.0);
        g.drawImage(die, at, null);
        g.translate(-shake[0], -shake[1]);
        flash(g, 0.9 * (1 - film / 0.1), w, h);
    }

    /** Under a picture that shakes, so the board doesn't show at its edge. */
    private static void dark(Graphics2D g, int w, int h) {
        g.setColor(INK);
        g.fillRect(0, 0, w, h);
    }

    private static void flash(Graphics2D g, double white, int w, int h) {
        if (white > 0.01) {
            g.setColor(Theme.alpha(Color.WHITE, (float) Math.min(1, white)));
            g.fillRect(0, 0, w, h);
        }
    }

    // ------------------------------------------------------------------ the question

    /** Everything on the card but the time, as one picture. */
    private void paintQuestion(Graphics2D g, int w, int h) {
        paintBehind(g, w, h);
        g.setColor(new Color(6, 3, 2, 205));
        g.fillRect(0, 0, w, h);
        double u = Math.min(w / 1440.0, h / 900.0);
        double cw = 660 * u;
        double ch = 606 * u;
        double x = (w - cw) / 2;
        double y = (h - ch) / 2 - 10 * u;
        double lean = 85 * u;
        double edge = Math.max(90 * u, x - 20 * u);
        panel(g, left, shape(0, 0, edge + lean / 2, 0, edge - lean / 2, h, 0, h),
                new Line2D.Double(edge + lean / 2, 0, edge - lean / 2, h), edge * 0.46, u, w, h);
        panel(g, right, shape(w - edge + lean / 2, 0, w, 0, w, h, w - edge - lean / 2, h),
                new Line2D.Double(w - edge + lean / 2, 0, w - edge - lean / 2, h), w - edge * 0.46, u, w, h);
        paintSide(g, left, 0, u, edge, w, h);
        paintSide(g, right, 1, u, edge, w, h);

        DamascusCard.paint(g, x, y, cw, ch, GOLD);
        double inside = cw - 104 * u;
        boolean shown = stage == Stage.SHOWN;
        String head = shown && winner == null ? "Nobody rolls again"
                : shown ? winner.name() + " rolls again" : "Last duel: the first right answer rolls again";
        lines(g, Words.say(head), Theme.display(800, (float) (20 * u)), GOLD, x + 52 * u, y + 40 * u, inside, 36 * u, 1, false);
        lines(g, question.text(), Theme.display(800, (float) (26 * u)), Theme.CHALK, x + 52 * u, y + 80 * u, inside, 116 * u, 4,
                false);
        bar = new Rectangle2D.Double(x + 52 * u, y + 206 * u, inside, 10 * u);
        for (int i = 0; i < Question.ANSWERS; i++) {
            paintAnswer(g, i, x + 44 * u, y + (232 + i * 76) * u, cw - 88 * u, 68 * u, u, shown);
        }
        if (!shown) {
            lines(g, Words.say("A wrong answer, and only the other one can still answer"), Theme.drawn(600, (float) (16 * u)),
                    Theme.CHALK_DIM, x + 52 * u, y + 534 * u, inside, 28 * u, 1, true);
        }
    }

    private void paintAnswer(Graphics2D g, int i, double x, double y, double w, double h, double u, boolean shown) {
        boolean right = shown && i == question.correctIndex();
        Shape plate = DamascusCard.plate(x, y, w, h, 10 * u);
        g.setColor(right ? Theme.alpha(Theme.SUCCESS, 0.22f) : new Color(0, 0, 0, 84));
        g.fill(plate);
        g.setColor(right ? Theme.SUCCESS : Theme.alpha(DamascusCard.BRASS, 0.45f));
        g.setStroke(new BasicStroke((float) ((right ? 2.4 : 1.4) * u)));
        g.draw(plate);
        lines(g, question.answers().get(i), Theme.drawn(600, (float) (19 * u)), Theme.CHALK, x + 74 * u, y + 4 * u, w - 148 * u,
                h - 8 * u, 3, true);
        double size = 40 * u;
        Player[] sides = {this.left, this.right};
        for (int side = 0; side < 2; side++) {
            double cx = side == 0 ? x + 38 * u : x + w - 38 * u;
            Player player = sides[side];
            // a little more than the key itself can be clicked
            keys[side][i] = new Rectangle2D.Double(cx - 32 * u, y, 64 * u, h);
            Integer missed = wrong.get(player);
            if (missed != null && missed == i) {
                key(g, "\u00d7", cx, y + h / 2, size, Theme.DANGER, true);
            } else if (!player.isComputer() && canAnswer(player)) {
                key(g, keysOf(player)[i], cx, y + h / 2, size, bright(player), false);
            }
        }
    }

    /** After the end nobody can answer, but the keys stay as they were. */
    private boolean canAnswer(Player player) {
        return stage == Stage.SHOWN ? !wrong.containsKey(player) : canAnswer.test(player);
    }

    private String[] keysOf(Player player) {
        return player == right && onlyPerson() == null ? RIGHT_KEYS : LEFT_KEYS;
    }

    private void panel(Graphics2D g, Player player, Shape clip, Line2D line, double x, double u, int w, int h) {
        boolean out = !canAnswer(player);
        Eye eye = Eye.of(player.color());
        picture(g, clip, CaptureCutIn.face(player.color(), "attack"), eye.x, eye.y, x, h * 0.40, 1.02, player == right,
                Theme.player(player.color()), out ? 0.62f : 0, w, h);
        shade(g, clip, h * 0.70, h);
        g.setStroke(new BasicStroke((float) (9 * u)));
        g.setColor(INK);
        g.draw(line);
        g.setStroke(new BasicStroke((float) (4 * u)));
        g.setColor(out ? Theme.CHALK_FAINT : Theme.player(player.color()));
        g.draw(line);
    }

    /** The name of the player and the keys, under the face. */
    private void paintSide(Graphics2D g, Player player, int side, double u, double edge, int w, int h) {
        double x = side == 0 ? 26 * u : w - 26 * u;
        ink(g, letters(player.name(), 66 * u, x, h - 92 * u, side, edge - 84 * u), 9 * u, bright(player));
        boolean out = !canAnswer(player);
        if (out || player.isComputer()) {
            String text = Words.say(out ? "Wrong answer." : "Computer");
            Font font = Words.fontFor(Theme.drawn(700, (float) (19 * u)), text);
            g.setFont(font);
            g.setColor(out ? Theme.DANGER : Theme.CHALK_DIM);
            double wide = font.getStringBounds(text, g.getFontRenderContext()).getWidth();
            g.drawString(text, (float) (side == 0 ? x : x - wide), (float) (h - 40 * u));
            return;
        }
        double step = Math.min(50 * u, (edge - 84 * u) / 4);
        for (int i = 0; i < Question.ANSWERS; i++) {
            double cx = side == 0 ? x + step * (i + 0.42) : x - step * (3.42 - i);
            key(g, keysOf(player)[i], cx, h - 48 * u, step * 0.8, bright(player), false);
        }
    }

    private void paintTime(Graphics2D g) {
        double left = stage == Stage.ASKING ? Anim.clamp01(1 - elapsed / LastDuel.SECONDS) : 0;
        double arc = bar.getHeight();
        g.setColor(new Color(60, 34, 18));
        g.fill(new RoundRectangle2D.Double(bar.getX(), bar.getY(), bar.getWidth(), bar.getHeight(), arc, arc));
        if (left > 0) {
            g.setColor(secondsLeft() <= 5 ? Theme.DANGER : GOLD);
            double wide = Math.max(arc, bar.getWidth() * left);
            // the time gets less towards the middle: it is the same for both sides
            g.fill(new RoundRectangle2D.Double(bar.getCenterX() - wide / 2, bar.getY(), wide, bar.getHeight(), arc, arc));
        }
    }

    // ------------------------------------------------------------------ parts

    /** Where the bright eye and the middle of the face are in the picture of a player, as parts of it. */
    private record Eye(double x, double y, double middleX, double middleY) {
        static Eye of(PlayerColor color) {
            return switch (color) {
                case RED -> new Eye(0.38, 0.30, 0.49, 0.42);
                case GREEN -> new Eye(0.27, 0.42, 0.45, 0.42);
                case YELLOW -> new Eye(0.40, 0.38, 0.50, 0.38);
                case BLUE -> new Eye(0.66, 0.40, 0.52, 0.44);
            };
        }
    }

    private static void face(Graphics2D g, Shape clip, PlayerColor color, boolean flip, double x, double y, double zoom,
                             float grey, int w, int h) {
        Eye eye = Eye.of(color);
        picture(g, clip, CaptureCutIn.face(color, "attack"), eye.middleX, eye.middleY, x, y, zoom, flip, Theme.player(color),
                grey, w, h);
    }

    private static void shock(Graphics2D g, Shape clip, PlayerColor color, int w, int h) {
        double[] at = switch (color) {
            case RED -> new double[]{0.49, 0.45};
            case GREEN -> new double[]{0.50, 0.36};
            case YELLOW -> new double[]{0.60, 0.50};
            case BLUE -> new double[]{0.48, 0.55};
        };
        picture(g, clip, CaptureCutIn.face(color, "shock"), at[0], at[1], w * 0.835, h * 0.44, 1.05, false,
                Theme.player(color), 0.4f, w, h);
    }

    /**
     * A picture that fills the shape: the point (fx, fy) of it, as parts of the picture, lies at (x, y) when the
     * picture is big enough for that. It is never smaller than the window is high.
     */
    private static void picture(Graphics2D g0, Shape clip, BufferedImage f, double fx, double fy, double x, double y,
                                double zoom, boolean flip, Color tint, float grey, int w, int h) {
        Rectangle2D box = clip.getBounds2D().createIntersection(new Rectangle2D.Double(0, 0, w, h));
        double mx = flip ? 1 - fx : fx;
        double k = Math.max(box.getWidth() / f.getWidth(), h / (double) f.getHeight()) * zoom;
        double wide = f.getWidth() * k;
        double high = f.getHeight() * k;
        // moved back a little when the side of the picture would show
        double px = Math.max(box.getMaxX() - wide, Math.min(box.getX(), x - mx * wide));
        double py = Math.max(h - high, Math.min(0, y - fy * high));
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(clip);
        AffineTransform at = AffineTransform.getTranslateInstance(flip ? px + wide : px, py);
        at.scale(flip ? -k : k, k);
        g.drawImage(f, at, null);
        g.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0, 0.45f, 1},
                new Color[]{Theme.alpha(tint, 0.12f), Theme.alpha(tint, 0), Theme.alpha(tint, 0.32f)}));
        g.fill(clip);
        if (grey > 0) {
            g.setColor(Theme.alpha(new Color(12, 8, 8), grey));
            g.fill(clip);
        }
        g.dispose();
    }

    /** Dark at the bottom, so the letters can be read on every face. */
    private static void shade(Graphics2D g0, Shape clip, double from, int h) {
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(clip);
        g.setPaint(new LinearGradientPaint(0, (float) from, 0, h, new float[]{0, 1},
                new Color[]{new Color(8, 4, 2, 0), new Color(8, 4, 2, 228)}));
        g.fill(clip);
        g.dispose();
    }

    /** Speed lines that point at a face. */
    private static void rays(Graphics2D g0, Shape clip, double x, double y, int h, long seed) {
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(clip);
        Random r = new Random(seed);
        double far = h * 2.2;
        for (int i = 0; i < 80; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double from = h * 0.49 * (1 + r.nextDouble() * 0.5);
            double thin = 0.002 + r.nextDouble() * 0.007;
            g.setColor(new Color(1f, 0.95f, 0.85f, 0.2f + 0.35f * r.nextFloat()));
            g.fill(shape(x + Math.cos(a) * from * 1.3, y + Math.sin(a) * from, x + Math.cos(a - thin) * far,
                    y + Math.sin(a - thin) * far, x + Math.cos(a + thin) * far, y + Math.sin(a + thin) * far));
        }
        g.dispose();
    }

    /** The cut between two pictures: black outside, then gold, and white in the middle. */
    private static void slash(Graphics2D g, double x0, double y0, double x1, double y1, double thick) {
        double a = Math.atan2(y1 - y0, x1 - x0);
        double nx = -Math.sin(a);
        double ny = Math.cos(a);
        double mx = (x0 + x1) / 2;
        double my = (y0 + y1) / 2;
        double b = thick * 1.6;
        g.setColor(INK);
        g.fill(shape(x0 - nx * b, y0 - ny * b, x1 - nx * b, y1 - ny * b, x1 + nx * b, y1 + ny * b, x0 + nx * b, y0 + ny * b));
        g.setColor(GOLD);
        g.fill(shape(x0, y0, mx - nx * thick, my - ny * thick, x1, y1, mx + nx * thick, my + ny * thick));
        double c = thick * 0.35;
        g.setColor(Color.WHITE);
        g.fill(shape(x0, y0, mx - nx * c, my - ny * c, x1, y1, mx + nx * c, my + ny * c));
    }

    private static Color bright(Player player) {
        return Theme.mix(Theme.player(player.color()), Color.WHITE, 0.28f);
    }

    private static void key(Graphics2D g, String text, double x, double y, double size, Color color, boolean filled) {
        Shape box = new RoundRectangle2D.Double(x - size / 2, y - size / 2, size, size, size * 0.26, size * 0.26);
        g.setColor(filled ? color : new Color(20, 11, 6));
        g.fill(box);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) (size * 0.055)));
        g.draw(box);
        g.setFont(Theme.keyboard((float) (size * 0.56)));
        g.setColor(filled ? Color.WHITE : color);
        g.drawString(text, (float) (x - g.getFontMetrics().stringWidth(text) / 2.0), (float) (y + size * 0.2));
    }

    /** Manga letters that lean: {@code side} 0 begins at x, 1 ends there and 0.5 has its middle there. */
    private static Shape letters(String text, double size, double x, double y, double side, double most) {
        String said = Words.name(text).toUpperCase(Locale.ROOT);
        Font font = Words.fontFor(Theme.manga((float) size), said);
        Shape outline = new TextLayout(said, font, new FontRenderContext(null, true, true)).getOutline(null);
        Rectangle2D box = outline.getBounds2D();
        double k = Math.min(1, most / box.getWidth());
        AffineTransform at = AffineTransform.getTranslateInstance(x - box.getWidth() * k * side, y);
        at.scale(k, k);
        at.shear(-0.12, 0);
        at.translate(-box.getX(), 0);
        return at.createTransformedShape(outline);
    }

    private static void ink(Graphics2D g, Shape letters, double line, Color color) {
        g.setStroke(new BasicStroke((float) line, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(INK);
        g.draw(letters);
        g.setColor(color);
        g.fill(letters);
    }

    /** Text in a box, in the middle of its height. The letters get smaller until everything fits. */
    private static void lines(Graphics2D g, String text, Font wanted, Color color, double x, double y, double w, double h,
                              int most, boolean middle) {
        if (text.isBlank()) {
            return;
        }
        Font font = Words.fontFor(wanted, text);
        FontRenderContext context = g.getFontRenderContext();
        List<TextLayout> lines = wrap(text, font, context, w);
        while (font.getSize2D() > 7 && (lines.size() > most || height(lines) > h)) {
            font = font.deriveFont(font.getSize2D() * 0.94f);
            lines = wrap(text, font, context, w);
        }
        g.setColor(color);
        double at = y + (h - height(lines)) / 2;
        for (TextLayout line : lines) {
            double free = w - line.getVisibleAdvance();
            at += line.getAscent();
            line.draw(g, (float) (x + (middle ? free / 2 : line.isLeftToRight() ? 0 : free)), (float) at);
            at += line.getDescent() + line.getLeading();
        }
    }

    private static List<TextLayout> wrap(String text, Font font, FontRenderContext context, double w) {
        AttributedString letters = new AttributedString(text);
        letters.addAttribute(TextAttribute.FONT, font);
        LineBreakMeasurer measurer = new LineBreakMeasurer(letters.getIterator(), context);
        List<TextLayout> lines = new ArrayList<>();
        while (measurer.getPosition() < text.length()) {
            lines.add(measurer.nextLayout((float) w));
        }
        return lines;
    }

    private static double height(List<TextLayout> lines) {
        return lines.stream().mapToDouble(l -> l.getAscent() + l.getDescent() + l.getLeading()).sum();
    }

    private static Shape shape(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        return path;
    }
}
