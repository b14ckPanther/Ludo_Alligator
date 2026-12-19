package Model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A player: name, color, four pieces, place at the end, computer flag and a lost turn. */
class PlayerTest {

    @Test
    void newPlayerHasFourPiecesInTheCastle() {
        Player p = new Player("Lama", PlayerColor.RED);
        assertEquals(Player.PIECES, p.pieces().size());
        assertTrue(p.pieces().stream().allMatch(Piece::inCastle));
    }

    @Test
    void piecesHaveThePlayersColor() {
        Player p = new Player("Lama", PlayerColor.YELLOW);
        assertTrue(p.pieces().stream().allMatch(piece -> piece.color() == PlayerColor.YELLOW));
    }

    @Test
    void piecesAreNumberedZeroToThree() {
        Player p = new Player("Lama", PlayerColor.GREEN);
        assertEquals(List.of(0, 1, 2, 3), p.pieces().stream().map(Piece::number).toList());
    }

    @Test
    void piecesListCantBeChangedFromOutside() {
        Player p = new Player("Lama", PlayerColor.BLUE);
        assertThrows(UnsupportedOperationException.class, () -> p.pieces().clear());
    }

    @Test
    void aPlayerIsAPersonUnlessSaidOtherwise() {
        assertFalse(new Player("Lama", PlayerColor.RED).isComputer());
        assertTrue(new Player("Bot A", PlayerColor.RED, true).isComputer());
    }

    @Test
    void noPlaceAtTheStart() {
        Player p = new Player("Lama", PlayerColor.RED);
        assertEquals(0, p.rank());
        assertFalse(p.hasFinished());
    }

    @Test
    void aPlaceMeansThePlayerHasFinished() {
        Player p = new Player("Lama", PlayerColor.RED);
        p.setRank(2);
        assertEquals(2, p.rank());
        assertTrue(p.hasFinished());
    }

    @Test
    void lostTurnIsSkippedOnce() {
        Player p = new Player("Lama", PlayerColor.RED);
        assertFalse(p.skipsTurn());
        p.loseNextTurn();
        assertTrue(p.skipsTurn());
        p.turnSkipped();
        assertFalse(p.skipsTurn());
    }

    @Test
    void twoLostTurnsInARowStillSkipOnlyOneTurn() {
        Player p = new Player("Lama", PlayerColor.RED);
        p.loseNextTurn();
        p.loseNextTurn();
        p.turnSkipped();
        assertFalse(p.skipsTurn());
    }

    @Test
    void eachPlayerHasItsOwnPieces() {
        Player a = new Player("Lama", PlayerColor.RED);
        Player b = new Player("Nour", PlayerColor.RED);
        assertTrue(a.pieces().stream().noneMatch(b.pieces()::contains));
    }

    @Test
    void shownWithNameAndColor() {
        assertEquals("Lama (Red)", new Player("Lama", PlayerColor.RED).toString());
    }

    @Test
    void aComputerPlayerStillStartsInTheCastle() {
        Player p = new Player("Bot A", PlayerColor.GREEN, true);
        assertTrue(p.pieces().stream().allMatch(Piece::inCastle));
        assertEquals(0, p.rank());
    }

    @Test
    void movingAPieceChangesOnlyThatPiece() {
        Player p = new Player("Lama", PlayerColor.BLUE);
        p.pieces().get(2).moveTo(5);
        assertEquals(5, p.pieces().get(2).position());
        assertFalse(p.pieces().get(2).inCastle());
        assertEquals(3, p.pieces().stream().filter(Piece::inCastle).count());
    }

    @Test
    void aPieceSentBackIsInTheCastleAgain() {
        Player p = new Player("Lama", PlayerColor.RED);
        Piece piece = p.pieces().get(0);
        piece.moveTo(12);
        piece.moveTo(Piece.IN_CASTLE);
        assertTrue(piece.inCastle());
    }

    @Test
    void piecesAreShownWithColorAndNumberFromOne() {
        Player p = new Player("Aya", PlayerColor.YELLOW);
        assertEquals("Yellow 1", p.pieces().get(0).toString());
        assertEquals("Yellow 4", p.pieces().get(3).toString());
    }

    @Test
    void aLostTurnIsKeptAfterFinishing() {
        Player p = new Player("Lama", PlayerColor.RED);
        p.loseNextTurn();
        p.setRank(1);
        assertTrue(p.hasFinished());
        assertTrue(p.skipsTurn());
    }

    @Test
    void everyColorGetsItsOwnName() {
        for (PlayerColor color : PlayerColor.values()) {
            Player p = new Player("Lama", color);
            assertEquals("Lama (" + color.displayName() + ")", p.toString());
            assertTrue(p.pieces().stream().allMatch(piece -> piece.color() == color));
        }
    }
}
