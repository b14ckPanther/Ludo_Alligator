package Model;

import java.util.List;
import java.util.Map;

/** Turns a running game into a {@link SavedGame}, and fills a new game with one. It checks that the values fit together. */
final class GameSaver {
    private final Game game;
    private final TurnState turn;
    private final Places places;
    private final Landing landing;

    GameSaver(Game game, TurnState turn, Places places, Landing landing) {
        this.game = game;
        this.turn = turn;
        this.places = places;
        this.landing = landing;
    }

    /**
     * Everything needed to go on from this moment.
     *
     * @throws IllegalStateException if there is nothing to go on with: the game didn't start yet or is over
     */
    SavedGame snapshot() {
        if (!game.isStarted() || turn.phase == TurnPhase.GAME_OVER) {
            throw new IllegalStateException("Only a running game can be saved");
        }
        List<SavedGame.Seat> seats = game.players().stream().map(p -> new SavedGame.Seat(p.name(), p.color(), p.isComputer(),
                p.rank(), p.skipsTurn(), p.pieces().stream().map(Piece::position).toList(), p.style())).toList();
        return new SavedGame(game.difficulty(), game.clock().elapsedMillis(), seats, BoardFactory.specials(game.board()), turn.current, turn.phase, turn.sixesInRow,
                turn.bonusRolls, turn.extraRoll, turn.lastRoll, turn.lastRollWasBonus, openQuestion(),
                turn.questionPiece == null ? -1 : turn.questionPiece.number(), game.questions() == null ? Map.of() : game.questions().asked(),
                game.recentLog(), game.powers().snapshot(), game.duel() == null ? null : game.duel().snapshot(), game.teams().areOn());
    }

    /** The number of the question somebody has to answer now, or 0. */
    private int openQuestion() {
        Question open = game.inDuel() ? game.duel().question() : turn.question;
        return open == null ? 0 : open.id();
    }

    void fill(SavedGame saved, QuestionDeck deck) {
        game.useQuestions(deck);
        if (deck != null) {
            deck.setAsked(saved.asked());
        }
        for (int i = 0; i < game.players().size(); i++) {
            fillPlayer(game.players().get(i), saved.seats().get(i));
        }
        check(!game.teams().areOn() || game.players().stream().noneMatch(p -> game.isHelping(p) && game.isHelping(game.partnerOf(p))),
                "This game is already over");
        check(places.fill(), "The places don't follow each other");
        check(saved.current() >= 0 && saved.current() < game.players().size(), "There is no player " + saved.current());
        turn.current = saved.current();
        check(!game.currentPlayer().hasFinished() && game.ranking().size() < game.players().size() - 1, "This game is already over");
        check(saved.sixesInRow() >= 0 && saved.sixesInRow() < Game.MAX_SIXES && saved.bonusRolls() >= 0
                && saved.playedMillis() >= 0, "A number is out of range");
        turn.sixesInRow = saved.sixesInRow();
        turn.bonusRolls = saved.bonusRolls();
        turn.extraRoll = saved.extraRoll();
        turn.lastRoll = saved.lastRoll();
        turn.lastRollWasBonus = saved.lastRollWasBonus();
        turn.phase = saved.phase();
        if (saved.duel() != null) {
            check(deck != null, "A duel needs questions");
            game.allowDuel(deck);
            check(!saved.duel().on() || turn.phase == TurnPhase.ANSWER_QUESTION, "The duel waits for an answer");
            game.duel().fill(game, saved.duel(), saved.question());
        }
        fillPhase(saved);
        game.clock().setPlayed(saved.playedMillis());
        game.keepLog(saved.log());
        if (saved.powers() != null) {
            game.powers().fill(game, saved.powers());
        }
    }

    private void fillPlayer(Player player, SavedGame.Seat seat) {
        check(player.color() == seat.color() && seat.pieces().size() == game.piecesEach(), "The players are mixed up");
        for (int i = 0; i < game.piecesEach(); i++) {
            int position = seat.pieces().get(i);
            check(position >= Piece.IN_CASTLE && position <= game.board().finishIndex(), "A piece is off the board");
            player.pieces().get(i).moveTo(position);
        }
        // with teams nobody has a place before the end, a player who is home still helps
        check(seat.rank() >= 0 && (seat.rank() > 0) == (game.finishedCount(player) == game.piecesEach() && !game.teams().areOn()),
                "A place doesn't fit the pieces");
        player.setRank(seat.rank());
        if (seat.skipsTurn()) {
            player.loseNextTurn();
        }
    }

    /** What the current player can choose from is worked out again by the rules, not read from the file. */
    private void fillPhase(SavedGame saved) {
        switch (turn.phase) {
            case ROLL -> { }
            case CHOOSE_MOVE -> {
                check(turn.lastRoll != null, "The roll is missing");
                turn.legalMoves = game.rules().findLegalMoves(game.movedBy(game.currentPlayer()), turn.lastRoll);
                check(!turn.legalMoves.isEmpty(), "There is no move to choose");
            }
            case CHOOSE_PUSH_TARGET -> {
                turn.pushTargets = landing.pushTargets(game.currentPlayer());
                check(!turn.pushTargets.isEmpty(), "There is no piece to push back");
            }
            case ANSWER_QUESTION -> {
                if (game.inDuel()) {
                    return;
                }
                check(game.questions() != null && saved.questionBy() >= 0 && saved.questionBy() < game.piecesEach(),
                        "The question is missing");
                turn.questionPiece = game.movedBy(game.currentPlayer()).pieces().get(saved.questionBy());
                Square square = game.squareOf(turn.questionPiece);
                check(square != null && square.type() == SquareType.QUESTION, "The piece is not on a question square");
                turn.question = game.questions().find(saved.question(), square.questionLevel())
                        .orElseThrow(() -> new IllegalArgumentException("The bank has no question of this level"));
            }
            case GAME_OVER -> throw new IllegalArgumentException("This game is already over");
        }
    }

    private static void check(boolean fine, String problem) {
        if (!fine) {
            throw new IllegalArgumentException(problem);
        }
    }
}
