package View.game;

import Model.Game;
import View.ui.Sfx;

/**
 * The music of a game grows with it: it begins small, and becomes a battle when the fight is on, which is when the
 * first piece is home or after some captures. The podium has its own music.
 */
final class GameMusic {
    static final String BEGIN = "score/begin";
    static final String BATTLE = "score/battle";
    static final int CAPTURES = 3;

    private int captures;
    private boolean battle;

    /** @param game a game from its start, or a saved one that may be in the middle of the battle */
    GameMusic(Game game) {
        battle = game.players().stream().flatMap(p -> p.pieces().stream())
                .anyMatch(piece -> piece.position() == game.board().finishIndex());
    }

    String now() {
        return battle ? BATTLE : BEGIN;
    }

    void begin() {
        Sfx.get().score(now());
    }

    void captured() {
        captures++;
        if (captures >= CAPTURES) {
            fight();
        }
    }

    void pieceHome() {
        fight();
    }

    /** The game is won. It is asked for before the last film, so nothing else is heard between the film and the podium. */
    void won() {
        Sfx.get().score(Sfx.PODIUM);
    }

    private void fight() {
        if (!battle) {
            battle = true;
            begin();
        }
    }
}
