package View.game;

import Model.Board;
import Model.Piece;
import View.ui.Anim;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.function.Supplier;

/**
 * Plays the moves on the board: a piece walks square by square, jumps out
 * of its castle or back into it, lands with a squash, and a capture shakes
 * the board. It keeps the piece that is moving right now and tells the view
 * where to draw it.
 */
final class MoveAnimator {
    /** A longer walk than this, in milliseconds, is a run. The longest roll of the dice is shorter. */
    private static final int LONGEST_WALK = 2200;
    private static final int RUN = 2400;
    /** Jumps of a piece that runs, and the least time between two sounds of its steps. */
    private static final int RUN_JUMPS = 14;
    private static final double RUN_SOUND = 0.045;

    private final BoardView view;
    private final Board board;
    private final BoardEffects effects;
    private final PiecePainter pieces;

    /** Piece that is moving right now, with its position between two squares. */
    private Piece walking;
    private Point2D.Double walkAt;
    private double hop;
    /** How far the moving piece has turned over in the air, in full turns. */
    private double spin;
    /** How fast moves are shown: 1 for a person, less (faster) for a computer player. */
    private double pace = 1;

    /** A step may end one frame late, in milliseconds. What is later than that is made up for in the next steps. */
    private static final int FRAME = 17;
    /** When this walk began, by the clock of the animations. */
    private double walkBegan;

    /** A walk shorter than this, in milliseconds, is not followed by the film camera. */
    private static final int FILM_WALK = 480;
    /** Computers faster than this are not filmed. */
    private static final double FILM_PACE = 0.5;
    private static final int SLOW_STEP = 950;
    private static final int HOME_STAYS = 800;
    private static final double TURN = 0.06;
    /** The capture at the end of this walk: who hits, and where. */
    private Piece hits;
    private int hitPlace;
    /** What is slow right now, and what comes after it; both can be cut short. */
    private Anim.Tween slow;
    private Runnable afterSlow;

    MoveAnimator(BoardView view, BoardEffects effects, PiecePainter pieces) {
        this.view = view;
        this.board = view.board;
        this.effects = effects;
        this.pieces = pieces;
    }

    /** The piece that is moving right now, or null. */
    Piece walking() {
        return walking;
    }

    /** Where the moving piece is right now, or null. */
    Point2D.Double walkAt() {
        return walkAt;
    }

    /** How high the moving piece is in the air, in squares. */
    double hop() {
        return hop;
    }

    /** How far a thrown piece has turned over, in full turns. */
    double spin() {
        return spin;
    }

    /** Sets how fast the next moves are shown (1 = normal, 0.5 = twice as fast). */
    void setPace(double pace) {
        this.pace = Math.max(0.1, Math.min(1, pace));
    }

    /**
     * Walks a piece from one route index to another, one square at a time,
     * and calls done when it has arrived.
     */
    void animateMove(Piece piece, int from, int to, Runnable done) {
        if (to == Piece.IN_CASTLE) {
            // captured: a high jump back to its place in the castle
            Point2D.Double a = view.pointOf(piece);
            Point2D.Double b = view.castleSlot(piece.color(), piece.number());
            effects.clearTrail();
            if (Quality.particles()) {
                throwHome(piece, a, b, () -> land(piece, to, done));
                return;
            }
            Sfx.get().play(Sfx.Sound.STEP, 0.35f, 0.7f);
            jump(piece, a, b, 2.6, (int) (650 * pace), () -> land(piece, to, done));
            return;
        }
        if (from == Piece.IN_CASTLE) {
            // out of the castle: one jump onto the start square
            Point2D.Double a = view.castleSlot(piece.color(), piece.number());
            Point2D.Double b = view.routePoint(piece, 0);
            Sfx.get().play(Sfx.Sound.ENTER);
            effects.clearTrail();
            jump(piece, a, b, 1.2, (int) (420 * pace), () -> land(piece, to, done));
            return;
        }
        int steps = Math.max(1, to - from);
        int perSquare = (int) (Math.max(70, Math.min(160, 1800.0 / steps)) * pace);
        effects.clearTrail();
        if (films() && steps * perSquare >= FILM_WALK) {
            view.film().follow(looksAt(piece));
        }
        if (steps * perSquare > LONGEST_WALK * pace) {
            runAlong(piece, from, to, done);
            return;
        }
        walkBegan = Anim.millis();
        step(piece, from, from, to, perSquare, done);
    }

    /** How many milliseconds the walk is behind after these steps, or 0 on a computer that keeps up. */
    private double late(int steps, int ms) {
        return Math.max(0, Anim.millis() - walkBegan - steps * (ms + FRAME));
    }

    /**
     * Straight to the finish (P-SUR-1) can be nearly the whole route: the piece runs along
     * the same squares in one go, so that it arrives within 3 seconds (PER-2).
     */
    private void runAlong(Piece piece, int from, int to, Runnable done) {
        walking = piece;
        double[] sound = {-1};
        Anim.run((int) (RUN * pace), Anim.Ease.LINEAR, t -> {
            double way = from + (to - from) * t;
            int at = Math.min(to - 1, (int) way);
            Point2D.Double a = view.routePoint(piece, at);
            Point2D.Double b = view.routePoint(piece, at + 1);
            walkAt = new Point2D.Double(Anim.lerp(a.x, b.x, way - at), Anim.lerp(a.y, b.y, way - at));
            hop = Math.abs(Math.sin(Math.PI * t * RUN_JUMPS)) * 0.5;
            if (t < 1 && t - sound[0] >= RUN_SOUND) {
                sound[0] = t;
                Sfx.get().step((int) (t * RUN_JUMPS));
            }
            if (Quality.particles()) {
                effects.addTrail(Theme.player(piece.color()), walkAt.x, walkAt.y - hop, view.time());
                view.wake();
            }
            view.refresh();
        }, () -> {
            if (view.film() != null) {
                view.film().back();
            }
            arrive(piece, to, done);
        });
    }

    void animatePath(Piece piece, List<Integer> path, Runnable done) {
        effects.clearTrail();
        pathStep(piece, path, 0, done);
    }

    private void pathStep(Piece piece, List<Integer> path, int i, Runnable done) {
        if (i == path.size() - 1) {
            land(piece, path.get(i), done);
            return;
        }
        Sfx.get().step(i);
        jump(piece, view.routePoint(piece, path.get(i)), view.routePoint(piece, path.get(i + 1)), 0.42,
                (int) (160 * pace), () -> {
                    view.show(piece, path.get(i + 1));
                    pathStep(piece, path, i + 1, done);
                });
    }

    void animateJump(Piece piece, Point2D.Double from, int to, Runnable done) {
        effects.clearTrail();
        jump(piece, from, view.routePoint(piece, to), 2.6, 650, () -> land(piece, to, done));
    }

    private void arrive(Piece piece, int to, Runnable done) {
        if (to == board.finishIndex()) {
            Sfx.get().play(Sfx.Sound.PIECE_HOME);
            burstFinish(piece);
        }
        land(piece, to, done);
    }

    private void step(Piece piece, int first, int from, int to, int ms, Runnable done) {
        if (from >= to) {
            arrive(piece, to, done);
            return;
        }
        // a slow computer: squares it has no time to show are left out, never the last one (PER-2)
        int at = Math.min(to - 1, from + (int) (late(from - first, ms) / (ms + FRAME)));
        int left = (int) Math.max(1, ms - late(at - first, ms));
        Sfx.get().step(at - first);
        Point2D.Double a = view.routePoint(piece, at);
        Point2D.Double b = view.routePoint(piece, at + 1);
        if (at == to - 1 && films()) {
            if (isBig(piece, to)) {
                slowStep(piece, a, b, to, done);
                return;
            }
            view.film().back();
        }
        jump(piece, a, b, 0.42, left, () -> {
            view.show(piece, at + 1);
            step(piece, first, at + 1, to, ms, done);
        });
    }

    // ------------------------------------------------------------------ the film camera

    private boolean films() {
        return pace >= FILM_PACE && view.films();
    }

    void expectCapture(Piece attacker) {
        hits = attacker;
        hitPlace = attacker.position();
    }

    /** A capture, or the last piece of a color comes home. */
    private boolean isBig(Piece piece, int to) {
        return piece == hits && to == hitPlace || to == board.finishIndex() && view.isLastHome(piece);
    }

    /** The piece while it moves, and then the place where it came down. */
    private Supplier<Point2D.Double> looksAt(Piece piece) {
        return () -> view.onStage(view.pointOf(piece));
    }

    /** The last step before a big moment: slow, high and from close. */
    private void slowStep(Piece piece, Point2D.Double a, Point2D.Double b, int to, Runnable done) {
        Point2D.Double middle = new Point2D.Double((a.x + b.x) / 2, (a.y + b.y) / 2);
        boolean home = to == board.finishIndex();
        view.film().close(() -> view.onStage(home ? b : middle), b.x < a.x ? TURN : -TURN);
        slowly(jump(piece, a, b, 0.95, (int) (SLOW_STEP * Math.max(0.7, pace)), this::goOn), () -> {
            arrive(piece, to, () -> {
                if (!home) {
                    done.run(); // the camera stays for the hit
                    return;
                }
                slowly(Anim.delay((int) (HOME_STAYS * Math.max(0.7, pace)), this::goOn), () -> {
                    view.film().back();
                    done.run();
                });
            });
        });
    }

    private void slowly(Anim.Tween tween, Runnable next) {
        slow = tween;
        afterSlow = next;
    }

    private void goOn() {
        Runnable next = afterSlow;
        slow = null;
        afterSlow = null;
        if (next != null) {
            next.run();
        }
    }

    /** Ends the slow moment at once. */
    void skipFilm() {
        if (view.film() == null) {
            return;
        }
        while (slow != null) {
            slow.cancel();
            goOn();
        }
        view.film().back();
    }

    /** The screen is left: nothing comes after the slow moment. */
    void dropFilm() {
        if (slow != null) {
            slow.cancel();
        }
        slow = null;
        afterSlow = null;
    }

    /** Moves the piece in a small arc from a to b. */
    private Anim.Tween jump(Piece piece, Point2D.Double a, Point2D.Double b, double height, int ms, Runnable done) {
        walking = piece;
        return Anim.run(ms, Anim.Ease.LINEAR, t -> {
            double e = Anim.Ease.IN_OUT_CUBIC.apply(t);
            walkAt = new Point2D.Double(Anim.lerp(a.x, b.x, e), Anim.lerp(a.y, b.y, e));
            hop = Math.sin(Math.PI * t) * height;
            if (Quality.particles()) {
                effects.addTrail(Theme.player(piece.color()), walkAt.x, walkAt.y - hop, view.time());
                view.wake();
            }
            view.refresh();
        }, done);
    }

    /** A captured piece is thrown through the air, turns over and crashes into its castle. */
    private void throwHome(Piece piece, Point2D.Double a, Point2D.Double b, Runnable done) {
        walking = piece;
        double far = a.distance(b);
        double height = 2.2 + far * 0.16;
        double turns = b.x < a.x ? -2 : 2;
        Color color = Theme.player(piece.color());
        Sfx.get().playClip("cutin/slash", 0.5f);
        Anim.run((int) ((620 + far * 16) * Math.max(0.7, pace)), Anim.Ease.LINEAR, t -> {
            // fast away from the hit, slower at the top, then down hard
            double e = t < 0.5 ? 0.55 * Anim.Ease.OUT_CUBIC.apply(t * 2) : 0.55 + 0.45 * Math.pow(t * 2 - 1, 1.6);
            walkAt = new Point2D.Double(Anim.lerp(a.x, b.x, e), Anim.lerp(a.y, b.y, e));
            hop = height * (t < 0.45 ? Anim.Ease.OUT_CUBIC.apply(t / 0.45) : 1 - Math.pow((t - 0.45) / 0.55, 2.4));
            spin = turns * t;
            effects.addTrail(color, walkAt.x, walkAt.y - hop, view.time());
            view.wake();
            view.refresh();
        }, () -> {
            spin = 0;
            Sfx.get().playClip("cutin/slam", 0.8f);
            Sfx.get().playClip("cutin/shatter", 0.45f);
            view.hit(b, 1.18, 0.3 * pace);
            effects.captureBurst(b, color, Color.WHITE);
            effects.dust(b);
            done.run();
        });
    }

    private void land(Piece piece, int to, Runnable done) {
        view.show(piece, to);
        walking = null;
        walkAt = null;
        hop = 0;
        if (Quality.particles()) {
            // squash and a little dust where the piece comes down
            pieces.squash(piece, view.time());
            effects.dust(view.pointOf(piece));
            view.wake();
        }
        view.refresh();
        done.run();
    }

    /** Gold and colored sparkles when a piece reaches the finish. */
    private void burstFinish(Piece piece) {
        if (!Quality.particles()) {
            return;
        }
        view.hit(FinishLayout.middle(piece.color(), view.n), 1.24, 0.6 * pace);
        effects.finishBurst(FinishLayout.middle(piece.color(), view.n), Theme.player(piece.color()));
        view.wake();
    }

    /**
     * Short effect where a capture happened: a ring in the attacker's color
     * grows and fades, and the board shakes a little.
     */
    void animateCapture(Piece attacker, Piece victim, Runnable done) {
        hits = null;
        boolean close = view.film() != null && view.film().isClose();
        if (Quality.particles() && !close) {
            // the attacker jumps up and comes down on the other piece
            Point2D.Double on = view.pointOf(attacker);
            walking = attacker;
            Anim.run((int) (300 * Math.max(0.7, pace)), Anim.Ease.LINEAR, t -> {
                walkAt = on;
                hop = 1.5 * (t < 0.6 ? Anim.Ease.OUT_CUBIC.apply(t / 0.6) : 1 - Math.pow((t - 0.6) / 0.4, 2));
                view.refresh();
            }, () -> {
                walking = null;
                walkAt = null;
                hop = 0;
                Sfx.get().play(Sfx.Sound.CAPTURE);
                Sfx.get().playClip("cutin/slam", 0.8f);
                pieces.squash(attacker, view.time());
                strike(attacker, victim, done);
            });
            return;
        }
        Sfx.get().play(Sfx.Sound.CAPTURE);
        if (close) {
            Sfx.get().playClip("cutin/slam", 0.8f);
        }
        strike(attacker, victim, () -> {
            if (close) {
                view.film().back();
            }
            done.run();
        });
    }

    private void strike(Piece attacker, Piece victim, Runnable done) {
        Point2D.Double at = view.pointOf(victim);
        Color color = Theme.player(attacker.color());
        view.hit(at, 1.32, 0.75 * pace);
        effects.startCapture(at, color);
        if (Quality.particles()) {
            // the captured piece breaks into bits of its own color
            effects.captureBurst(at, Theme.player(victim.color()), color);
            view.wake();
        }
        Anim.run(420, Anim.Ease.OUT_CUBIC, t -> {
            effects.captureStep(t);
            view.refresh();
        }, () -> {
            effects.endCapture();
            view.refresh();
            done.run();
        });
    }
}
