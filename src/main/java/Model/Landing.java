package Model;

import java.util.List;

/** What happens where a piece lands: it captures, or it is home. Also the moves that no dice make (P-QUE-6, P-QUE-7). */
final class Landing {
    private final Game game;
    private final Places places;

    Landing(Game game, Places places) {
        this.game = game;
        this.places = places;
    }

    /**
     * P-MOV-5: a piece that ends its move on an unprotected square with one
     * opponent piece sends that piece back to its castle.
     *
     * <p>Start, safe and home squares are protected, so nothing is captured
     * there. Two pieces of the same opponent on one square are a Double Block
     * (P-MOV-6), so they are not captured either. With teams one piece of each
     * partner is a Double Block too, and a partner is never captured.
     */
    void capture(Piece mover) {
        Square square = game.squareOf(mover);
        if (square == null || square.isProtected()) {
            return;
        }
        List<Piece> here = game.piecesOn(square);
        for (Player owner : game.players()) {
            if (game.teams().together(owner.color(), mover.color())) {
                continue;
            }
            List<Piece> theirs = here.stream().filter(p -> game.teams().together(p.color(), owner.color())).toList();
            if (theirs.size() == 1 && theirs.get(0).color() == owner.color()) {
                Piece victim = theirs.get(0);
                if (game.powers().protects(victim) || game.powers().rebirth(game, victim)) {
                    continue;
                }
                int from = victim.position();
                victim.moveTo(Piece.IN_CASTLE);
                game.fire(l -> l.captured(mover, victim));
                game.fire(l -> l.pieceMoved(victim, from, Piece.IN_CASTLE));
                game.log(game.currentPlayer().name() + " captured " + victim + ", it goes back to the castle");
            }
        }
    }

    /**
     * Moves a piece by a question or surprise (P-QUE-6, P-QUE-7): it stops
     * before an opponent block, doesn't go behind the start square and is
     * cancelled if it would pass the finish. It may capture.
     */
    void shift(Piece piece, int delta) {
        int from = piece.position();
        int to = game.rules().shiftTarget(piece, delta);
        if (to == from) {
            game.log(piece + " can't move there, so it stays");
            return;
        }
        piece.moveTo(to);
        game.fire(l -> l.pieceMoved(piece, from, to));
        land(piece);
    }

    /** A piece came home: that may be the last one of its player. */
    void finish(Piece piece) {
        Player owner = game.playerOf(piece.color());
        game.log(piece + " reached the finish (" + game.finishedCount(owner) + "/" + game.piecesEach() + ")");
        places.check(owner);
    }

    /** Every opponent piece on the board that has room to go back. */
    List<Piece> pushTargets(Player player) {
        return game.players().stream().filter(other -> !game.teams().together(other.color(), player.color()))
                .flatMap(other -> other.pieces().stream())
                .filter(p -> p.position() > 0 && !game.isFinished(p)).toList();
    }

    /** A piece came to this place by a question or a surprise. */
    void land(Piece piece) {
        if (game.isFinished(piece)) {
            finish(piece);
        } else {
            capture(piece);
        }
    }
}
