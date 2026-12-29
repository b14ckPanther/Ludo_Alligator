package View.game;

import Model.DiceRoll;
import Model.Game;
import Model.MultiplierDie;
import View.ui.Anim;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

/** The dice of the player: the button that rolls them, and the hand that takes them and throws them on the board. */
final class GameDice {
    /** How long the hand of the show holds the dice. */
    private static final int THROW_MILLIS = 1200;

    private final GameScreen screen;
    private final Game game;
    private final BoardView boardView;
    private final GameSide side;
    /** The dice while they are in the hand of the player or fly over the board. */
    private final ThrowLayer throwLayer;
    private final DiceView.Hand hand = new ThrowingHand();

    GameDice(GameScreen screen, Game game, BoardView boardView, GameSide side) {
        this.screen = screen;
        this.game = game;
        this.boardView = boardView;
        this.side = side;
        throwLayer = new ThrowLayer(boardView);
        side.dice().canBeThrown(hand);
        side.dice().setMultiplier(game.difficulty().diceStrategy().multiplier());
    }

    JComponent layer() {
        return throwLayer;
    }

    /** The mouse takes the dice from the side panel and throws them on the board. */
    private final class ThrowingHand implements DiceView.Hand {
        @Override
        public void grab(Point at, double size) {
            screen.closeTips();
            throwLayer.take(over(at), size, nextMultiplier());
        }

        @Override
        public void drag(Point at) {
            throwLayer.move(over(at));
        }

        @Override
        public void release(Point at) {
            letGo(over(at));
        }

        private Point over(Point at) {
            return SwingUtilities.convertPoint(side.dice(), at, throwLayer);
        }
    }

    /** The surprise extra roll uses the UltraBoost die on every level. */
    MultiplierDie nextMultiplier() {
        return game.nextRollIsBonus() ? MultiplierDie.ULTRA_BOOST : game.difficulty().diceStrategy().multiplier();
    }

    /** The hand let go of the dice: over the side panel they go back to their place, else it is a roll. */
    private void letGo(Point at) {
        if (!throwLayer.isHolding()) {
            return;
        }
        if (at.x >= boardView.getX() && at.x < boardView.getX() + boardView.getWidth()) {
            throwLayer.letGo(at);
            screen.pressRoll();
        }
        if (!throwLayer.isFlying()) {
            putBack(); // nobody can roll now
        }
    }

    void putBack() {
        throwLayer.drop();
        side.dice().putBack();
    }

    boolean isHeld() {
        return throwLayer.isHolding();
    }

    /** Thrown, and maybe still in the air. */
    boolean isThrown() {
        return throwLayer.isThrown();
    }

    boolean isMoving() {
        return throwLayer.isThrown() || throwLayer.isFlying();
    }

    /** The old look has no hand for the dice. */
    void canBeThrown(boolean on) {
        side.dice().canBeThrown(on ? hand : null);
    }

    void setEnabled(boolean enabled) {
        if (!enabled && throwLayer.isHolding()) {
            putBack(); // the time is up, or somebody paused
        }
        side.arm(enabled);
    }

    /** Shows the numbers of a roll: thrown dice land on the board, others roll in the side panel. */
    void play(DiceRoll roll, double pace, Runnable done) {
        side.dice().setMultiplier(roll.kind());
        if (throwLayer.isThrown()) {
            throwLayer.fly(roll, () -> {
                side.dice().show(roll);
                done.run();
            });
        } else {
            side.dice().play(roll, pace, done);
        }
    }

    // ------------------------------------------------------------------ the show

    /** The mouse takes the dice, shakes them and throws them on the board, with the events of a real one. */
    void throwByItself() {
        Point from = new Point(side.dice().getWidth() / 2, side.dice().getHeight() / 2);
        Point to = SwingUtilities.convertPoint(boardView, boardView.getWidth() / 2, boardView.getHeight() / 2, side.dice());
        mouse(MouseEvent.MOUSE_PRESSED, from);
        Anim.run(THROW_MILLIS, Anim.Ease.LINEAR, t -> mouse(MouseEvent.MOUSE_DRAGGED, HandPath.at(from, to, t)),
                () -> mouse(MouseEvent.MOUSE_RELEASED, HandPath.at(from, to, 1)));
    }

    private void mouse(int what, Point at) {
        side.dice().dispatchEvent(new MouseEvent(side.dice(), what, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK, at.x, at.y, 1, false, MouseEvent.BUTTON1));
    }
}
