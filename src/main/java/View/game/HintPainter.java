package View.game;

import Model.Piece;
import Model.PlayerColor;
import Model.Square;
import View.ui.DrawnOnce;
import View.ui.OldLook;
import View.ui.Theme;
import View.ui.Words;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the help for the player on top of the board: the rings round the
 * pieces that can move and the way they would go, the ring round a Double
 * Block, and the tip that says what the square under the mouse does.
 */
final class HintPainter {
    private final BoardView view;
    /** The rings of the Double Blocks, and the light and the ring of every piece that can move. */
    private final Map<Square, DrawnOnce> blocks = new HashMap<>();
    private final Map<Piece, DrawnOnce[]> beats = new IdentityHashMap<>();

    HintPainter(BoardView view) {
        this.view = view;
    }

    /** A small dark label above the square under the mouse: what the square does. */
    void paintTip(Graphics2D g) {
        Square tipSquare = view.tipSquare;
        if (tipSquare == null || view.walking() != null) {
            return;
        }
        Point2D.Double top = view.at(tipSquare.col() + 0.5, tipSquare.row());
        Point2D.Double below = view.at(tipSquare.col() + 0.5, tipSquare.row() + 1);
        String title = SquareGuide.title(tipSquare);
        String text = SquareGuide.text(tipSquare);
        if (view.table.isBlocked(tipSquare)) {
            text = "Double Block: you can't land here or pass it";
        }
        java.awt.Font titleFont = Theme.ui(700, 13f);
        java.awt.Font textFont = Theme.ui(500, 12.5f);
        int w = Math.max(Words.width(g.getFontMetrics(titleFont), title), Words.width(g.getFontMetrics(textFont), text)) + 24;
        int h = 46;
        double sx = top.x;
        double sy = top.y;
        int x = (int) Math.max(4, Math.min(view.getWidth() - w - 4, sx - w / 2.0));
        int y = (int) (sy - h - 6);
        if (y < 4) {
            y = (int) (below.y + 6);
        }
        g.setColor(OldLook.or(new Color(6, 23, 27, 235), new Color(27, 13, 6, 235)));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        g.setColor(Theme.LINE_STRONG);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 12, 12));
        g = (Graphics2D) g.create();
        g.translate(x, 0);
        Words.turn(g, w);
        g.setFont(titleFont);
        g.setColor(Theme.CHALK);
        Words.draw(g, title, 12, y + 19);
        g.setFont(textFont);
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, text, 12, y + 36);
        g.dispose();
    }

    /**
     * A Double Block (P-MOV-6) gets a thick ring in its color round the
     * square, so players see where they can't land or pass.
     */
    void paintBlocks(Graphics2D g) {
        if (!view.table.showsBlocks()) {
            return;
        }
        Map<Square, List<Piece>> standing = view.piecesOnTrack();
        if (standing.values().stream().allMatch(here -> here.size() < 2)) {
            blocks.clear();
            return;
        }
        double cell = view.cell();
        for (Square square : view.board.track()) {
            List<Piece> here = standing.getOrDefault(square, List.of());
            if (here.size() < 2) {
                continue;
            }
            for (PlayerColor color : PlayerColor.values()) {
                if (here.stream().filter(p -> p.color() == color).count() >= 2) {
                    paintBlock(g, square, color, cell);
                }
            }
            if (here.size() == 2 && view.table.arePartners(here.get(0).color(), here.get(1).color())) {
                paintTeamBlock(g, square.col() + 0.5, square.row() + 0.5);
            }
        }
    }

    private void paintBlock(Graphics2D g, Square square, PlayerColor color, double cell) {
        double pad = 0.02;
        Shape ring = view.lay(new RoundRectangle2D.Double(square.col() + pad, square.row() + pad,
                1 - pad * 2, 1 - pad * 2, 0.3, 0.3));
        BasicStroke thick = new BasicStroke((float) (cell * 0.09));
        Color deep = Theme.playerDeep(color);
        Rectangle2D area = around(ring, thick);
        blocks.computeIfAbsent(square, s -> new DrawnOnce()).paint(g, view.atRest(), List.of(area, deep), area, 1, p -> {
            p.setColor(deep);
            p.setStroke(thick);
            p.draw(ring);
        });
    }

    private static Rectangle2D around(Shape line, BasicStroke stroke) {
        Rectangle2D b = line.getBounds2D();
        double w = stroke.getLineWidth();
        return new Rectangle2D.Double(b.getX() - w, b.getY() - w, b.getWidth() + w * 2, b.getHeight() + w * 2);
    }

    /** One piece of each partner is a Double Block of the team: a golden ring goes round both. */
    private void paintTeamBlock(Graphics2D g, double x, double y) {
        double cell = view.cellAt(x, y);
        g.setColor(Theme.alpha(Manga.GOLD, 0.25f));
        g.fill(view.disc(x, y, 0.64));
        g.setColor(Theme.alpha(Manga.GOLD, 0.4f));
        g.setStroke(new BasicStroke((float) (cell * 0.16)));
        g.draw(view.disc(x, y, 0.62));
        g.setColor(new Color(0xFFE9B0));
        g.setStroke(new BasicStroke((float) (cell * 0.055)));
        g.draw(view.disc(x, y, 0.62));
    }

    /**
     * A pulsing ring around every piece that can move. When the mouse is on
     * one of them, dots show the way and a dashed ring shows where it will
     * land, so the player sees the result before clicking.
     */
    void paintHighlights(Graphics2D g) {
        if (view.movable.isEmpty() || view.walking() != null) {
            beats.clear();
            return;
        }
        double cell = view.cell();
        double t = view.time();
        double beat = 0.5 + 0.5 * Math.sin(t * 5);
        for (Piece piece : view.movable.keySet()) {
            Point2D.Double p = view.pointOf(piece);
            Color c = Theme.player(piece.color());
            // drawn once at its middle size; the beat stretches it by a few pixels
            double r = 0.45 * view.scaleOf(piece);
            double stretch = (0.42 + 0.06 * beat) / 0.45;
            Point2D.Double middle = view.at(p.x, p.y);
            Graphics2D beating = (Graphics2D) g.create();
            beating.translate(middle.x, middle.y);
            beating.scale(stretch, stretch);
            beating.translate(-middle.x, -middle.y);
            Shape light = view.disc(p.x, p.y, r * 1.25);
            Shape ring = view.disc(p.x, p.y, r);
            BasicStroke thin = new BasicStroke((float) (cell * 0.06));
            DrawnOnce[] drawn = beats.computeIfAbsent(piece, k -> new DrawnOnce[]{new DrawnOnce(), new DrawnOnce()});
            Rectangle2D area = around(light, thin);
            drawn[0].paint(beating, view.atRest(), List.of(area, c), area, 0.25 + 0.2 * beat, once -> {
                once.setColor(c);
                once.fill(light);
            });
            drawn[1].paint(beating, view.atRest(), area, area, 0.95, once -> {
                once.setColor(Color.WHITE);
                once.setStroke(thin);
                once.draw(ring);
            });
            beating.dispose();
        }

        Piece hovered = view.hovered;
        List<Integer> way = hovered == null ? null : view.movable.get(hovered);
        if (way == null) {
            return;
        }
        PlayerColor color = hovered.color();
        g.setColor(Theme.alpha(Theme.playerDeep(color), 0.85f));
        for (int at : way.subList(0, way.size() - 1)) {
            Point2D.Double p = view.routePoint(hovered, at);
            g.fill(view.disc(p.x, p.y, 0.09));
        }
        Point2D.Double dest = view.routePoint(hovered, way.get(way.size() - 1));
        g.setStroke(new BasicStroke((float) (cell * 0.07), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                new float[]{(float) (cell * 0.12), (float) (cell * 0.12)}, (float) (t * cell)));
        g.setColor(Theme.player(color));
        g.draw(view.disc(dest.x, dest.y, 0.36));
    }
}
