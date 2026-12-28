package View.game;

import Model.Trace;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Theme;
import View.ui.Words;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The X-ray of the game: the board turns to glass, and on it stand the classes that really run, in the order in which
 * they ran, with a line from the one that called to the one that was called. It knows nothing about the game; everything
 * comes from {@link Trace}.
 */
final class Xray implements Trace.Watcher {
    /** What the list beside the board shows. */
    record Row(int number, String text, boolean event) { }

    /** One class on the board. */
    private static final class Box {
        final Trace.Part part;
        final String type;
        final int number;
        final double from;
        final boolean strategy;
        final Box by;
        final boolean event;
        String methods = "";
        /** The middle of the box. */
        double x;
        double y;
        double w;
        double h;

        Box(Trace.Step step, int number, double from, Box by) {
            this.part = step.call().part();
            this.type = step.call().type();
            this.strategy = step.strategy();
            this.event = step.event();
            this.number = number;
            this.from = from;
            this.by = by;
        }

        void add(String method) {
            if (methods.isEmpty()) {
                methods = method + "()";
            } else if (!methods.contains(", ")) {
                methods += ", " + method + "()";
            }
        }
    }

    private static final double TURN = 0.95;
    /** Seconds between two classes: the code needs less than a thousandth of that, but nobody could follow it. */
    private static final double GAP = 0.16;
    private static final double GROW = 0.28;
    private static final int MOST = 9;
    private static final Color CALL = new Color(0xFFE2A0);
    private static final Color EVENT = new Color(0x74E3B4);
    private static final Color TAG = new Color(0x1E6B4C);
    private static final Color INSIDE = new Color(16, 9, 5, 232);
    private static final List<String> MOVES = List.of("NormalStrategy", "AttackerStrategy", "CarefulStrategy",
            "RunnerStrategy", "CleverStrategy");
    /** Places of the boxes on the board, in parts of its width and height; the first one is for the class that is called from outside. */
    private static final Map<Trace.Part, double[][]> PLACES = Map.of(
            Trace.Part.CONTROLLER, new double[][]{{0.34, 0.15}, {0.82, 0.15}, {0.58, 0.15}},
            Trace.Part.MODEL, new double[][]{{0.24, 0.53}, {0.58, 0.37}, {0.85, 0.51}, {0.54, 0.64}, {0.24, 0.37}, {0.86, 0.66}},
            Trace.Part.VIEW, new double[][]{{0.24, 0.87}, {0.58, 0.78}, {0.83, 0.90}, {0.54, 0.93}, {0.85, 0.78}});
    /** Where the other characters stand while one of them thinks. */
    private static final double[][] OTHERS = {{0.24, 0.37}, {0.54, 0.64}, {0.86, 0.66}, {0.85, 0.37}};
    private static final double[] LINES = {0.285, 0.70};

    private final Runnable changed;
    private boolean on;
    private double there;
    private double now;
    private double last;
    private final Map<String, Box> boxes = new LinkedHashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private String first = "";

    /** @param changed called when there is something new to draw */
    Xray(Runnable changed) {
        this.changed = changed;
    }

    boolean isOn() {
        return on;
    }

    /** Turns it on or off. The board is glass a moment later. */
    void turn(boolean next) {
        on = next;
        Trace.watch(next ? this : null);
        changed.run();
    }

    /** Ends it at once, because the game is left. */
    void close() {
        if (Trace.watcher() == this) {
            Trace.watch(null);
        }
        on = false;
        there = 0;
        clear();
    }

    private void clear() {
        boxes.clear();
        rows.clear();
        first = "";
        last = 0;
    }

    @Override
    public void begins() {
        clear();
    }

    @Override
    public void ran(Trace.Step step) {
        // the callers have no line of their own, but they are on the stack, so they ran before
        List<Trace.Call> callers = step.callers();
        int known = 0;
        while (known < callers.size() && !boxes.containsKey(callers.get(known).type())) {
            known++;
        }
        int from = known == callers.size() ? Math.min(1, known) : known;
        for (int i = from - 1; i >= 0; i--) {
            add(new Trace.Step(callers.get(i), callers.subList(i + 1, callers.size()), false, false));
        }
        add(step);
        changed.run();
    }

    private void add(Trace.Step step) {
        String text = step.call().type() + "." + step.call().method();
        if (rows.size() >= MOST || rows.stream().anyMatch(r -> r.text.equals(text))) {
            return;
        }
        if (rows.isEmpty()) {
            first = step.call().method();
        }
        rows.add(new Row(rows.size() + 1, text, step.event()));
        Box box = boxes.get(step.call().type());
        if (box == null) {
            last = Math.max(now, last + GAP);
            Box by = step.callers().isEmpty() ? null : boxes.get(step.callers().get(0).type());
            box = new Box(step, rows.size(), last, by);
            boxes.put(box.type, box);
        }
        box.add(step.call().method());
    }

    /** The calls so far; a row comes when its class is on the board. */
    List<Row> rows() {
        return rows.stream().filter(r -> now >= boxes.get(r.text.substring(0, r.text.indexOf('.'))).from).toList();
    }

    /** What is seen now, in the words of the game. */
    String title() {
        boolean captured = rows.stream().anyMatch(r -> r.text.endsWith(".captured"));
        return first.equals("rollOrChoose") ? "X-ray: the computer's turn"
                : captured ? "X-ray: a capture"
                : switch (first) {
                    case "roll" -> "X-ray: a roll";
                    case "pick" -> "X-ray: a move";
                    case "answer" -> "X-ray: an answer";
                    case "usePower" -> "X-ray: a power";
                    default -> "X-ray";
                };
    }

    // ------------------------------------------------------------------ time

    void update(double dt) {
        now += dt;
        there = Anim.clamp01(there + (on ? dt : -dt) / TURN);
        if (!on && there == 0 && !rows.isEmpty()) {
            clear();
        }
    }

    /** Something moves, so the board has to be drawn at the full rate. */
    boolean isBusy() {
        return on ? there < 1 || now < last + GROW + 0.1 : there > 0;
    }

    boolean isSeen() {
        return there > 0;
    }

    boolean isWhole() {
        return there >= 1;
    }

    // ------------------------------------------------------------------ the line that goes over the board

    private double edge(double w, double h) {
        return -h * 0.5 + Anim.Ease.IN_OUT_CUBIC.apply(there) * (w + h);
    }

    /** The part that is glass (or the rest) while the line goes over a window part of this size. */
    Shape half(double w, double h, boolean glass) {
        double x = edge(w, h);
        double far = glass ? -h * 2 : w + h * 2;
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x + h * 0.225, 0);
        p.lineTo(x - h * 0.225, h);
        p.lineTo(far, h);
        p.lineTo(far, 0);
        p.closePath();
        return p;
    }

    // ------------------------------------------------------------------ painting

    /** Draws the classes over a board that has these corners in the window, from the top left one clockwise. */
    void paint(Graphics2D g0, Projection board, int n, int w, int h, int inset, boolean choosing) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (there < 1) {
            paintLight(g, w, h);
        }
        double s = Math.max(0.72, Math.min(1.7, Math.min(w / 1175.0, h / 1000.0)));
        float in = (float) Anim.clamp01(there * 3 - 2);
        if (in > 0) {
            float dim = choosing && now > last + 2.5 ? 0.35f : 1; // now the pieces are more important
            paintHead(g, s, inset + 25 * s, in);
            Graphics2D d = (Graphics2D) g.create();
            d.setComposite(AlphaComposite.SrcOver.derive(in * dim));
            paintParts(d, board, n, s);
            place(d, board, n, s);
            paintMove(d, s, in * dim);
            paintOthers(d, board, n, s, in * dim);
            boxes.values().forEach(b -> paintCall(d, b, s, in * dim));
            boxes.values().forEach(b -> paintBox(d, b, s, in * dim));
            d.dispose();
        }
        g.dispose();
    }

    private void paintLight(Graphics2D g, double w, double h) {
        double x = edge(w, h);
        Path2D.Double line = new Path2D.Double();
        line.moveTo(x + h * 0.225, 0);
        line.lineTo(x - h * 0.225, h);
        float[][] light = {{34, 0.07f}, {18, 0.14f}, {8, 0.35f}, {3, 0.95f}};
        for (float[] l : light) {
            g.setStroke(new BasicStroke(l[0]));
            g.setColor(Theme.alpha(new Color(0xFFEFA8), l[1]));
            g.draw(line);
        }
    }

    private void paintHead(Graphics2D g0, double s, double y, float in) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.SrcOver.derive(in));
        double x = 27 * s;
        String title = title();
        g.setFont(Theme.ui(700, (float) (17 * s)));
        FontMetrics fm = g.getFontMetrics();
        double wide = Words.width(fm, title) + 56 * s;
        Shape plate = DamascusCard.plate(x, y, wide, 45 * s, 6 * s);
        g.setColor(INSIDE);
        g.fill(plate);
        g.setStroke(new BasicStroke((float) (1.2 * s)));
        g.setColor(DamascusCard.BRASS);
        g.draw(plate);
        g.setColor(CALL);
        g.setFont(Theme.mono(700, (float) (16 * s)));
        g.drawString("X", (float) (x + 17 * s), (float) (y + 28.5 * s));
        g.setFont(Theme.ui(700, (float) (17 * s)));
        g.setColor(Color.WHITE);
        Words.draw(g, title, x + 38 * s, y + 28.5 * s);
        legend(g, "a call", CALL, false, x, y + 67 * s, s);
        legend(g, "an event (Observer)", EVENT, true, x, y + 93 * s, s);
        g.dispose();
    }

    private void legend(Graphics2D g, String text, Color color, boolean dashed, double x, double y, double s) {
        g.setStroke(stroke(dashed, s));
        g.setColor(color);
        g.draw(new java.awt.geom.Line2D.Double(x, y, x + 33 * s, y));
        g.setFont(Theme.ui(600, (float) (14 * s)));
        shadowed(g, text, x + 43 * s, y + 5 * s, Color.WHITE);
    }

    private static void shadowed(Graphics2D g, String text, double x, double y, Color color) {
        g.setColor(new Color(0, 0, 0, 170));
        Words.draw(g, text, x + 1, y + 1);
        g.setColor(color);
        Words.draw(g, text, x, y);
    }

    private static BasicStroke stroke(boolean dashed, double s) {
        return dashed ? new BasicStroke((float) (3 * s), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1,
                new float[]{(float) (9 * s), (float) (5 * s)}, 0)
                : new BasicStroke((float) (2.6 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** The three parts of the program, as bands on the board. */
    private void paintParts(Graphics2D g, Projection board, int n, double s) {
        g.setColor(Theme.alpha(CALL, 0.55f));
        g.setStroke(new BasicStroke((float) (1.2 * s)));
        for (double line : LINES) {
            for (double off : new double[]{-0.013, 0.013}) {
                Point2D.Double a = board.at(-0.8, (line + off) * n);
                Point2D.Double b = board.at(n + 0.8, (line + off) * n);
                g.draw(new java.awt.geom.Line2D.Double(a, b));
            }
        }
        g.setFont(Theme.display(700, (float) (24 * s)));
        String[] names = {"Controller", "Model", "View"};
        double[] tops = {0.0, LINES[0], LINES[1]};
        for (int i = 0; i < 3; i++) {
            Point2D.Double p = board.at(0.1, (tops[i] + 0.045) * n);
            double wide = g.getFontMetrics().stringWidth(names[i]);
            g.setColor(new Color(16, 9, 5, 205));
            g.fill(DamascusCard.plate(p.x - 10 * s, p.y - 16 * s, wide + 20 * s, 34 * s, 6 * s));
            g.setColor(CALL);
            g.drawString(names[i], (float) p.x, (float) (p.y + 8.5 * s));
        }
    }

    private void place(Graphics2D g, Projection board, int n, double s) {
        FontMetrics name = g.getFontMetrics(Theme.mono(700, (float) (16.5 * s)));
        FontMetrics method = g.getFontMetrics(Theme.mono(500, (float) (14 * s)));
        for (Trace.Part part : Trace.Part.values()) {
            double[][] places = PLACES.get(part);
            int i = 0;
            for (Box box : boxes.values()) {
                if (box.part == part) {
                    Point2D.Double p = board.at(places[i % places.length][0] * n, places[i % places.length][1] * n);
                    box.x = p.x;
                    box.y = p.y;
                    box.w = Math.max(name.stringWidth(box.type), method.stringWidth(box.methods)) + 32 * s;
                    box.h = 60 * s;
                    i++;
                }
            }
        }
    }

    /** The move that goes from the controller to the game is an object of its own (Command). */
    private void paintMove(Graphics2D g, double s, float in) {
        Box game = boxes.get("Game");
        if (game == null || !game.methods.contains("play()")) {
            return;
        }
        double t = Anim.clamp01((now - game.from - GAP) / GROW);
        g.setComposite(AlphaComposite.SrcOver.derive((float) (in * t * 0.8)));
        double w = 92 * s;
        double x = game.x + game.w / 2 + 30 * s;
        double y = game.y - 16 * s;
        plate(g, x, y, w, 34 * s, s, 0.7f);
        g.setFont(Theme.mono(600, (float) (15 * s)));
        g.setColor(Theme.alpha(Color.WHITE, 0.85f));
        g.drawString("Move", (float) (x + 26 * s), (float) (y + 23 * s));
        tag(g, "Command", x + w / 2, y - 3 * s, s);
        g.setComposite(AlphaComposite.SrcOver.derive(in));
    }

    /** The other characters of the computer players, which could stand in the same place. */
    private void paintOthers(Graphics2D g, Projection board, int n, double s, float in) {
        Box thinks = boxes.values().stream().filter(b -> MOVES.contains(b.type)).findFirst().orElse(null);
        if (thinks == null) {
            return;
        }
        double t = Anim.clamp01((now - thinks.from) / GROW);
        g.setFont(Theme.mono(500, (float) (14 * s)));
        FontMetrics fm = g.getFontMetrics();
        g.setComposite(AlphaComposite.SrcOver.derive((float) (in * t * 0.55)));
        int i = 0;
        for (String other : MOVES) {
            if (boxes.containsKey(other)) {
                continue;
            }
            Point2D.Double p = null;
            while (i < OTHERS.length && p == null) {
                Point2D.Double at = board.at(OTHERS[i][0] * n, OTHERS[i][1] * n);
                double half = fm.stringWidth(other) / 2.0 + 14 * s;
                Rectangle2D area = new Rectangle2D.Double(at.x - half, at.y - 17 * s, half * 2, 34 * s);
                if (boxes.values().stream().noneMatch(b -> area.intersects(b.x - b.w / 2, b.y - b.h / 2, b.w, b.h))) {
                    p = at;
                }
                i++;
            }
            if (p != null) {
                double w = fm.stringWidth(other) + 28 * s;
                plate(g, p.x - w / 2, p.y - 17 * s, w, 34 * s, s, 0.6f);
                g.setColor(Theme.alpha(Color.WHITE, 0.8f));
                g.drawString(other, (float) (p.x - w / 2 + 14 * s), (float) (p.y + 5 * s));
            }
        }
        g.setComposite(AlphaComposite.SrcOver.derive(in));
    }

    private void paintCall(Graphics2D g, Box box, double s, float in) {
        double t = Anim.clamp01((now - box.from) / GROW);
        if (box.by == null || t <= 0) {
            return;
        }
        double dx = box.x - box.by.x;
        double dy = box.y - box.by.y;
        // a little bent, so two lines between the same rows don't lie on each other
        double bend = Math.min(46 * s, Math.hypot(dx, dy) * 0.16);
        Path2D.Double way = new Path2D.Double();
        way.moveTo(box.by.x, box.by.y);
        way.quadTo(box.by.x + dx / 2 - bend * Math.signum(dy) * 0.5, box.by.y + dy / 2 - bend, box.x, box.y);
        Color color = box.event ? EVENT : CALL;
        Graphics2D line = (Graphics2D) g.create();
        // the line grows from the one that calls to the one that is called
        double r = Math.hypot(dx, dy) * Anim.Ease.OUT_CUBIC.apply(t) + 2;
        line.clip(new Ellipse2D.Double(box.by.x - r, box.by.y - r, r * 2, r * 2));
        line.setComposite(AlphaComposite.SrcOver.derive(in * 0.22f));
        line.setColor(color);
        line.setStroke(new BasicStroke((float) (9 * s)));
        line.draw(way);
        line.setComposite(AlphaComposite.SrcOver.derive(in));
        line.setStroke(stroke(box.event, s));
        line.draw(way);
        line.dispose();
    }

    private void paintBox(Graphics2D g, Box box, double s, float in) {
        double t = Anim.clamp01((now - box.from) / GROW);
        if (t <= 0) {
            return;
        }
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) (in * t)));
        double x = box.x - box.w / 2;
        double y = box.y - box.h / 2 + (1 - Anim.Ease.OUT_CUBIC.apply(t)) * 10 * s;
        plate(g, x, y, box.w, box.h, s, 1);
        g.setFont(Theme.mono(700, (float) (16.5 * s)));
        g.setColor(Color.WHITE);
        g.drawString(box.type, (float) (x + 16 * s), (float) (y + 26 * s));
        g.setFont(Theme.mono(500, (float) (14 * s)));
        g.setColor(CALL);
        g.drawString(box.methods, (float) (x + 16 * s), (float) (y + 46 * s));
        if (box.strategy) {
            tag(g, "Strategy", x + box.w - 44 * s, y - 1 * s, s);
        }
        double r = 13 * s;
        g.setColor(new Color(0xFFD27A));
        g.fill(new Ellipse2D.Double(x + 2 * s - r, y + 2 * s - r, r * 2, r * 2));
        g.setColor(new Color(0x2A1705));
        g.setFont(Theme.ui(800, (float) (14 * s)));
        String number = String.valueOf(box.number);
        g.drawString(number, (float) (x + 2 * s - g.getFontMetrics().stringWidth(number) / 2.0), (float) (y + 7 * s));
        g.setComposite(old);
    }

    private static void plate(Graphics2D g, double x, double y, double w, double h, double s, float light) {
        Shape plate = DamascusCard.plate(x, y, w, h, 8 * s);
        g.setColor(INSIDE);
        g.fill(plate);
        g.setStroke(new BasicStroke((float) (4 * s)));
        g.setColor(Theme.alpha(CALL, 0.13f * light));
        g.draw(plate);
        g.setStroke(new BasicStroke((float) (1.4 * s)));
        g.setColor(Theme.alpha(CALL, 0.9f * light));
        g.draw(plate);
    }

    private static void tag(Graphics2D g, String text, double x, double y, double s) {
        g.setFont(Theme.ui(700, (float) (12.5 * s)));
        double w = g.getFontMetrics().stringWidth(text) + 16 * s;
        g.setColor(TAG);
        g.fill(new RoundRectangle2D.Double(x - w / 2, y - 10 * s, w, 20 * s, 9 * s, 9 * s));
        g.setColor(new Color(0xD9FFEE));
        g.drawString(text, (float) (x - w / 2 + 8 * s), (float) (y + 4.5 * s));
    }

    static Color color(boolean event) {
        return event ? EVENT : Theme.CHALK;
    }
}
