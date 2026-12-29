package View.game;

import Model.DiceRoll;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Theme;

import javax.swing.SwingUtilities;

/** Shows what a turn does on the board: the meaning of the dice, the way of a piece and a capture. */
final class GameMoves {
    private final GameScreen screen;
    private final Game game;
    private final BoardView boardView;
    private final GameSide side;
    private final GameMusic music;
    /** The film camera is on. */
    private final boolean filmed;

    GameMoves(GameScreen screen, Game game, GameSide side, GameMusic music, boolean filmed) {
        this.screen = screen;
        this.game = game;
        this.boardView = screen.boardView();
        this.side = side;
        this.music = music;
        this.filmed = filmed;
    }

    /**
     * The dice lie still: what they mean, and the scene of a six. One scene is enough for one six.
     *
     * @param gift   this six brings a guardian with a power, which has its own scene
     * @param powers the game is played with powers: a guardian comes when it brings one, and at no other six
     */
    void showRolled(Player player, DiceRoll roll, boolean gift, boolean powers, Runnable done) {
        GameScenes scenes = screen.scenes();
        boolean firstSix = !gift && scenes.takesFirstSix(player, roll.isSix());
        boolean guarded = !powers && roll.isSix() && !firstSix && scenes.guardianComes(player);
        Anim.delay((int) ((roll.isSix() ? 380 : 220) * screen.turnPace()),
                firstSix ? () -> scenes.speak(player, LineCutIn.Line.SIX, done)
                        : guarded ? () -> scenes.playGuardian(player.color(), done) : done);
    }

    /** The piece walks; {@code safe} if it stands on a protected square then. */
    void move(Piece piece, int from, int to, boolean safe, Runnable done) {
        walk(piece, from, to, () -> {
            side.players().repaint();
            if (to == game.board().finishIndex()) {
                boardView.toast(nameOf(piece.color()) + " brought a piece home", Theme.player(piece.color()));
                music.pieceHome();
            }
            if (safe && Guardian.on()) {
                boardView.guard(piece, to);
            }
            done.run();
        });
    }

    /** With the film camera a move ends when the whole board is seen again, but before a capture it stays close. */
    private void walk(Piece piece, int from, int to, Runnable done) {
        if (!filmed) {
            boardView.animateMove(piece, from, to, done);
            return;
        }
        // later: whether a capture follows is only known after this event
        SwingUtilities.invokeLater(() -> boardView.animateMove(piece, from, to, () -> {
            if (boardView.film().isClose()) {
                done.run();
            } else {
                boardView.whenStill(done);
            }
        }));
    }

    /** Called when the capture happens: its scene, if it has one, and then the piece flies home. */
    void capture(Piece attacker, Piece victim) {
        GameScenes scenes = screen.scenes();
        boolean scene = scenes.hasCapture(attacker.color());
        boolean slow = scene && scenes.isNextCaptureSlow();
        if (filmed && !slow) {
            boardView.expectCapture(attacker);
        }
        if (scene) {
            scenes.countCapture(attacker.color());
            screen.sequencer().add(done -> scenes.playCapture(attacker.color(), victim.color(), slow, done));
        }
        screen.sequencer().add(done -> {
            music.captured();
            boardView.toast(nameOf(attacker.color()) + " captured " + nameOf(victim.color()) + "!",
                    Theme.player(attacker.color()));
            boardView.animateCapture(attacker, victim, done);
        });
    }

    private String nameOf(PlayerColor color) {
        for (Player p : game.players()) {
            if (p.color() == color) {
                return p.name();
            }
        }
        return color.displayName();
    }
}
