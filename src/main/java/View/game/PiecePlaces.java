package View.game;

import Model.Board;
import Model.Piece;
import Model.PlayerColor;
import Model.Square;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where the pieces are on the screen, in squares of the board. During an animation this is behind the model: the model
 * already has the new position, the screen still walks the piece there square by square.
 */
final class PiecePlaces {
    private final BoardView view;
    private final Table table;
    private final Board board;
    private final int n;
    private final Map<Piece, Integer> shown = new IdentityHashMap<>();

    PiecePlaces(BoardView view) {
        this.view = view;
        table = view.table;
        board = view.board;
        n = view.n;
        for (Piece piece : table.pieces()) {
            shown.put(piece, piece.position());
        }
    }

    Set<Piece> pieces() {
        return shown.keySet();
    }

    /** Puts a piece on this route index on the screen. */
    void show(Piece piece, int at) {
        shown.put(piece, at);
    }

    /** Turns a point 90 degrees clockwise around the board center, once per turn. */
    Point2D.Double rot(double x, double y, int turns) {
        for (int i = 0; i < turns; i++) {
            double nx = n - y;
            double ny = x;
            x = nx;
            y = ny;
        }
        return new Point2D.Double(x, y);
    }

    /** The 4 places for pieces inside a castle. Written for Red and turned for the others. */
    Point2D.Double castleSlot(PlayerColor color, int slot) {
        double[][] slots = {{1.9, 1.9}, {4.1, 1.9}, {1.9, 4.1}, {4.1, 4.1}};
        return rot(view.off + slots[slot][0], view.off + slots[slot][1], color.quadrant());
    }

    /** Center of a route square (the finish uses the middle of the color's triangle). */
    Point2D.Double routePoint(Piece piece, int index) {
        if (index == board.finishIndex()) {
            return finishSpot(piece);
        }
        Square sq = table.square(piece, index);
        return new Point2D.Double(sq.col() + 0.5, sq.row() + 0.5);
    }

    /**
     * Where a finished piece is drawn, inside the color's triangle in the
     * middle: its place among the pieces of its color that are there (see
     * {@link FinishLayout}), so they stand side by side and never on each other.
     */
    Point2D.Double finishSpot(Piece piece) {
        int[] place = finishPlace(piece);
        return FinishLayout.spot(piece.color(), place[0], place[1], n);
    }

    /**
     * Which place a piece takes in the finish and how many share it: the
     * pieces of its color that are there (or arriving, like this one) in the
     * order of their numbers.
     */
    private int[] finishPlace(Piece piece) {
        Piece walking = view.walking();
        int index = 0;
        int count = 1;
        for (Piece other : table.pieces()) {
            if (other == piece || other.color() != piece.color() || shown.get(other) != board.finishIndex()
                    || other == walking) {
                continue;
            }
            count++;
            if (other.number() < piece.number()) {
                index++;
            }
        }
        return new int[]{index, count};
    }

    /**
     * Where a piece is drawn. If more than one piece is on the same square
     * they are moved a little apart in a circle so all of them can be seen.
     */
    Point2D.Double pointOf(Piece piece) {
        if (piece == view.walking() && view.walkAt() != null) {
            return view.walkAt();
        }
        int at = shown.get(piece);
        if (at == Piece.IN_CASTLE) {
            return castleSlot(piece.color(), piece.number());
        }
        if (at == board.finishIndex()) {
            return finishSpot(piece);
        }
        Square square = table.square(piece, at);
        List<Piece> here = piecesOn(square);
        double cx = square.col() + 0.5;
        double cy = square.row() + 0.5;
        if (here.size() <= 1) {
            return new Point2D.Double(cx, cy);
        }
        int i = here.indexOf(piece);
        double a = -Math.PI / 4 + i * 2 * Math.PI / here.size();
        return new Point2D.Double(cx + Math.cos(a) * 0.2, cy + Math.sin(a) * 0.2);
    }

    /** Pieces on a shared square are drawn smaller, finished ones even smaller. */
    double scaleOf(Piece piece) {
        if (piece == view.walking()) {
            return 1;
        }
        int at = shown.get(piece);
        if (at == Piece.IN_CASTLE) {
            return 1;
        }
        if (at == board.finishIndex()) {
            return FinishLayout.scale(finishPlace(piece)[1]);
        }
        return piecesOn(table.square(piece, at)).size() > 1 ? 0.72 : 1;
    }

    /** Pieces drawn on a square right now (not the one that is moving). */
    List<Piece> piecesOn(Square square) {
        Piece walking = view.walking();
        List<Piece> result = new ArrayList<>();
        for (Piece piece : table.pieces()) {
            int at = shown.get(piece);
            if (piece != walking && at >= 0 && at < board.finishIndex() && table.square(piece, at) == square) {
                result.add(piece);
            }
        }
        return result;
    }

    /** The same for the whole track in one go: the squares that have pieces, with their pieces. */
    Map<Square, List<Piece>> piecesOnTrack() {
        Piece walking = view.walking();
        Map<Square, List<Piece>> result = new IdentityHashMap<>();
        for (Piece piece : table.pieces()) {
            int at = shown.get(piece);
            if (piece != walking && at >= 0 && at < board.finishIndex()) {
                result.computeIfAbsent(table.square(piece, at), s -> new ArrayList<>()).add(piece);
            }
        }
        return result;
    }

    /** True if the other pieces of this color are all home. */
    boolean isLastHome(Piece piece) {
        return table.pieces().stream().allMatch(p -> p == piece || p.color() != piece.color()
                || shown.get(p) == board.finishIndex());
    }
}
