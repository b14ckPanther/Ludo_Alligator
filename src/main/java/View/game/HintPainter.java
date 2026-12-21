package View.game;

import Model.Game;
import Model.Move;
import Model.Piece;
import Model.PlayerColor;
import Model.Square;
import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * Draws the help for the player on top of the board: the rings round the
 * pieces that can move and the way they would go, the ring round a Double
 * Block, and the tip that says what the square under the mouse does.
 */
final class HintPainter {
    private final BoardView view;
    private final Game game;

    HintPainter(BoardView view) {
        this.view = view;
        this.game = view.game;
    }

    private double px(double gx) {
        return view.px(gx);
    }

    private double py(double gy) {
        return view.py(gy);
    }

    /** A small dark label above the square under the mouse: what the square does. */
    void paintTip(Graphics2D g) {
        Square tipSquare = view.tipSquare;
        if (tipSquare == null || view.walking() != null) {
            return;
        }
        double cell = view.cell();
        String title = SquareGuide.title(tipSquare);
        String text = SquareGuide.text(tipSquare);
        if (game.isBlockedFor(tipSquare, game.currentPlayer().color())) {
            text = "Double Block: you can't land here or pass it";
        }
        java.awt.Font titleFont = Theme.ui(700, 13f);
        java.awt.Font textFont = Theme.ui(500, 12.5f);
        int w = Math.max(g.getFontMetrics(titleFont).stringWidth(title), g.getFontMetrics(textFont).stringWidth(text)) + 24;
        int h = 46;
        double sx = px(tipSquare.col()) + cell / 2;
        double sy = py(tipSquare.row());
        int x = (int) Math.max(4, Math.min(view.getWidth() - w - 4, sx - w / 2.0));
        int y = (int) (sy - h - 6);
        if (y < 4) {
            y = (int) (sy + cell + 6);
        }
        g.setColor(new Color(6, 23, 27, 235));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        g.setColor(Theme.LINE_STRONG);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 12, 12));
        g.setFont(titleFont);
        g.setColor(Theme.CHALK);
        g.drawString(title, x + 12, y + 19);
        g.setFont(textFont);
        g.setColor(Theme.CHALK_DIM);
        g.drawString(text, x + 12, y + 36);
    }

    /**
     * A Double Block (P-MOV-6) gets a thick ring in its color round the
     * square, so players see where they can't land or pass.
     */
    void paintBlocks(Graphics2D g) {
        double cell = view.cell();
        for (Square square : view.board.track()) {
            List<Piece> here = view.piecesOn(square);
            for (PlayerColor color : PlayerColor.values()) {
                if (here.stream().filter(p -> p.color() == color).count() >= 2) {
                    double pad = cell * 0.02;
                    g.setColor(Theme.playerDeep(color));
                    g.setStroke(new BasicStroke((float) (cell * 0.09)));
                    g.draw(new RoundRectangle2D.Double(px(square.col()) + pad, py(square.row()) + pad,
                            cell - pad * 2, cell - pad * 2, cell * 0.3, cell * 0.3));
                }
            }
        }
    }

    /**
     * A pulsing ring around every piece that can move. When the mouse is on
     * one of them, dots show the way and a dashed ring shows where it will
     * land, so the player sees the result before clicking.
     */
    void paintHighlights(Graphics2D g) {
        if (view.movable.isEmpty() || view.walking() != null) {
            return;
        }
        double cell = view.cell();
        double t = view.time();
        double beat = 0.5 + 0.5 * Math.sin(t * 5);
        for (Piece piece : view.movable.keySet()) {
            Point2D.Double p = view.pointOf(piece);
            double r = cell * (0.42 + 0.06 * beat) * view.scaleOf(piece);
            Color c = Theme.player(piece.color());
            g.setColor(Theme.alpha(c, 0.25f + 0.2f * (float) beat));
            g.fill(new Ellipse2D.Double(px(p.x) - r * 1.25, py(p.y) - r * 1.25, r * 2.5, r * 2.5));
            g.setColor(Theme.alpha(Color.WHITE, 0.95f));
            g.setStroke(new BasicStroke((float) (cell * 0.06)));
            g.draw(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
        }

        Piece hovered = view.hovered;
        Move move = hovered == null ? null : view.movable.get(hovered);
        if (move == null) {
            return;
        }
        PlayerColor color = hovered.color();
        g.setColor(Theme.alpha(Theme.playerDeep(color), 0.85f));
        int first = move.isEnter() ? 0 : move.from() + 1;
        for (int i = first; i < move.to(); i++) {
            Point2D.Double p = view.routePoint(hovered, i);
            double r = cell * 0.09;
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
        }
        Point2D.Double dest = view.routePoint(hovered, move.to());
        double r = cell * 0.36;
        g.setStroke(new BasicStroke((float) (cell * 0.07), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                new float[]{(float) (cell * 0.12), (float) (cell * 0.12)}, (float) (t * cell)));
        g.setColor(Theme.player(color));
        g.draw(new Ellipse2D.Double(px(dest.x) - r, py(dest.y) - r, r * 2, r * 2));
    }
}
