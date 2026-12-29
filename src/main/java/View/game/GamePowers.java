package View.game;

import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.Power;
import Model.PowerUse;
import Model.Powers;
import View.ui.Anim;
import View.ui.Sfx;
import View.ui.Theme;

import java.util.List;
import java.util.function.Consumer;

/** The powers of the guardians on the screen: the button, choosing a piece for a power, and what each power looks like. */
final class GamePowers {
    private final GameScreen screen;
    private final Game game;
    private final BoardView boardView;
    private final GameSide side;
    private final Consumer<PowerUse> use;
    /** Only in a game with powers; null in a normal game. */
    private final PowerLayer layer;
    private final PowerButton button = new PowerButton(this::press);
    /** True while the player chooses the piece for the power. */
    private boolean aiming;
    /** The piece the phoenix or the shark throws; its next move is one high jump. */
    private Piece thrown;
    private boolean rebirthNow;

    GamePowers(GameScreen screen, Game game, BoardView boardView, GameSide side, Consumer<PowerUse> use) {
        this.screen = screen;
        this.game = game;
        this.boardView = boardView;
        this.side = side;
        this.use = use;
        layer = game.powers().areOn() ? new PowerLayer(boardView) : null;
        if (layer != null) {
            boardView.setLayer(layer);
            layer.shield(game.powers().shielded());
            side.turnCard().setPower(button);
        }
    }

    boolean areOn() {
        return layer != null;
    }

    boolean isAiming() {
        return aiming;
    }

    void stopAiming() {
        aiming = false;
    }

    /** The current player can use a power now. */
    boolean isReady() {
        return button.isReady();
    }

    /** The guardian was clicked, or P: use the power, or first choose a piece for it. A second time takes it back. */
    void press() {
        if (screen.isPaused() || game.currentPlayer().isComputer() || !screen.sequencer().isIdle()) {
            return;
        }
        if (aiming) {
            screen.showPhase();
            return;
        }
        List<PowerUse> uses = game.powerUses();
        if (uses.isEmpty()) {
            if (button.isVisible()) {
                Sfx.get().play(Sfx.Sound.BLOCKED);
            }
            return;
        }
        screen.closeTips();
        if (uses.get(0).piece() == null) {
            screen.setRollEnabled(false);
            boardView.clearMovable();
            use.accept(uses.get(0));
            return;
        }
        aiming = true;
        screen.setRollEnabled(false);
        boardView.setMovable(uses.stream().map(u -> new Move(u.piece(), u.piece().position(), u.piece().position())).toList());
        side.setHint("Choose a piece (P goes back)");
        Sfx.get().play(Sfx.Sound.CLICK);
    }

    /** The piece for the power was chosen. */
    void aimAt(Piece piece) {
        PowerUse chosen = game.powerUses().stream().filter(u -> u.piece() == piece).findFirst().orElse(null);
        if (chosen == null || !screen.sequencer().isIdle()) {
            Sfx.get().play(Sfx.Sound.BLOCKED);
            return;
        }
        aiming = false;
        boardView.clearMovable();
        use.accept(chosen);
    }

    /** The guardian on the turn card: seen while the player still has the power, bright when it can be used now. */
    void show(Player player, boolean usable) {
        if (layer != null) {
            boolean has = game.powers().stateOf(player.color()) == Powers.State.READY;
            button.show(has ? Power.of(player.color()) : null, has && usable && !game.powerUses().isEmpty());
            side.turnCard().repaint();
        }
    }

    /** The guardian brought a power. */
    void gained(Player player, Power power, boolean onCard) {
        boardView.toast(player.name() + " gets a power: " + power.title(), Theme.player(player.color()));
        if (onCard) {
            button.show(power, false);
            side.turnCard().repaint();
        }
    }

    /** The shark and the phoenix throw a piece with the next move. Called when it happens, not when it is shown. */
    void expectThrow(Power power, Piece piece) {
        if (power == Power.BITE || power == Power.REBIRTH) {
            thrown = piece;
            rebirthNow = power == Power.REBIRTH;
        }
    }

    /** Is this move the jump of the thrown piece? It is asked once for each move. */
    boolean takesThrow(Piece piece) {
        boolean jumps = piece == thrown;
        thrown = null;
        return jumps;
    }

    /** One high jump back, instead of a walk over half of the board. The phoenix lands with its piece. */
    Consumer<Runnable> throwBack(Piece piece, int to) {
        boolean reborn = Power.of(piece.color()) == Power.REBIRTH && game.powers().stateOf(piece.color()) == Powers.State.USED
                && rebirthNow;
        rebirthNow = false;
        return done -> boardView.animateJump(piece, boardView.pointOf(piece), to, () -> {
            side.players().repaint();
            if (reborn) {
                say(Power.REBIRTH, piece);
                layer.come(Power.REBIRTH, piece, screen.turnPace(), done);
            } else {
                done.run();
            }
        });
    }

    /** Shows how a power is used. */
    void play(Power power, Piece piece, boolean onCard, Runnable done) {
        double pace = screen.turnPace();
        boardView.hideTip();
        if (onCard) {
            button.show(null, false);
            side.setHint(power.title());
            side.turnCard().repaint();
        }
        if (power != Power.REBIRTH) {
            say(power, piece);
        }
        switch (power) {
            case TRICK -> side.dice().trick(pace, done);
            case SHIELD -> layer.come(power, piece, pace, () -> {
                layer.shield(piece);
                done.run();
            });
            case BITE -> layer.come(power, piece, pace, () -> {
                boardView.burst(boardView.pointOf(piece), Theme.player(piece.color()));
                done.run();
            });
            case REBIRTH -> Anim.delay((int) (300 * pace), done);
        }
    }

    void dropShield() {
        layer.shield(null);
    }

    private void say(Power power, Piece piece) {
        boardView.toastAwayFrom(piece, game.players().stream().filter(p -> p.color() == power.color()).findFirst()
                .orElseThrow().name() + ": " + power.title(), Theme.player(power.color()));
    }
}
