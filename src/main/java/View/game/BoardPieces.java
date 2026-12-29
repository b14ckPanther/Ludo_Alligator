package View.game;

import Model.Piece;
import Model.PlayerColor;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The pieces on the painted board: they stand up from it, each with its shadow, sharp at every size of the window. */
final class BoardPieces {
    /** The size of the picture of a piece in squares, and where the foot is in it. */
    private static final double SPRITE = 2.5;
    private static final double FOOT = 0.785;

    private final BoardView view;
    private final Supplier<Projection> projection;
    private final StandingPieces standing = new StandingPieces();
    private final Map<PlayerColor, BufferedImage> glassPieces = new HashMap<>();
    private final Map<PlayerColor, BufferedImage> scaled = new HashMap<>();
    private int scaledFor;
    private BufferedImage shadow;

    BoardPieces(BoardView view, Supplier<Projection> projection) {
        this.view = view;
        this.projection = projection;
    }

    /**
     * @param near the camera is close, so the pictures need every detail
     * @param xray the board is glass; null in a normal game
     */
    void paint(Graphics2D g, PiecePainter pieces, boolean near, Xray xray) {
        if (xray == null || !xray.isSeen() || xray.isWhole()) {
            paint(g, pieces, near, xray != null && xray.isWhole());
            return;
        }
        for (boolean asGlass : new boolean[]{false, true}) {
            Graphics2D side = (Graphics2D) g.create();
            side.clip(xray.half(view.getWidth(), view.getHeight(), asGlass));
            paint(side, pieces, near, asGlass);
            side.dispose();
        }
    }

    private void paint(Graphics2D g, PiecePainter pieces, boolean near, boolean asGlass) {
        double scale = g.getTransform().getScaleX();
        pieces.paint(g, (gp, piece, x, y, d, alpha, lift) -> {
            if (alpha <= 0) {
                return;
            }
            double cell = d / PiecePainter.PIECE_SIZE;
            boolean thrown = piece == view.walking() && view.spin() != 0;
            BufferedImage picture = asGlass ? glassPieces.computeIfAbsent(piece.color(), c -> GlassLook.piece(sprite(c, scale)))
                    : near ? DamascusArt.piece(piece.color()) : sprite(piece.color(), scale);
            if (thrown || alpha < 1 || lift != 0) {
                paintPiece(gp, picture, x, y, d, alpha, lift, thrown ? view.spin() : 0);
                return;
            }
            double w = cell * SPRITE;
            Rectangle2D area = new Rectangle2D.Double(x - w / 2, y - w * FOOT, w, w);
            area.add(shadowOf(x, y, cell, 1));
            standing.paint(gp, piece, List.of(picture, x, y, d), area, p -> paintPiece(p, picture, x, y, d, 1, 0, 0));
        });
    }

    /** One piece and its shadow; {@code spin} is not 0 while it is thrown. */
    private void paintPiece(Graphics2D g, BufferedImage picture, double x, double y, double d, float alpha, double lift,
                            double spin) {
        Composite old = g.getComposite();
        double cell = d / PiecePainter.PIECE_SIZE;
        double near = 1 / (1 + lift / d * 0.8);
        if (shadow == null) {
            shadow = SoftLight.picture(new Color(3, 1, 2), 96);
        }
        Rectangle2D dark = shadowOf(x, y, cell, near);
        g.setComposite(AlphaComposite.SrcOver.derive((float) (Math.min(1, alpha) * (0.45 + 0.5 * near))));
        SoftLight.stretch(g, shadow, dark.getCenterX(), dark.getCenterY(), dark.getWidth(), dark.getHeight());
        g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1, alpha)));
        // a thrown piece flies towards the camera
        double w = cell * SPRITE * (spin != 0 ? 1 + Math.min(1.1, lift / d * 0.28) : 1);
        AffineTransform at = new AffineTransform();
        if (spin != 0) {
            // a thrown piece turns round its own middle
            at.rotate(spin * Math.PI * 2, x, y - lift - w * 0.32);
        }
        at.concatenate(new AffineTransform(w / picture.getWidth(), 0, 0, w / picture.getWidth(),
                x - w / 2, y - lift - w * FOOT));
        g.drawImage(picture, at, null);
        g.setComposite(old);
    }

    /** The place of the shadow of a piece; it gets wider and weaker when the piece is high. */
    private static Rectangle2D shadowOf(double x, double y, double cell, double near) {
        double wide = cell * (0.62 + 0.25 * (1 - near)) * 2.1;
        return new Rectangle2D.Double(x + cell * 0.22 - wide / 2, y + cell * 0.02 - wide / 4, wide, wide / 2);
    }

    /** The picture of a piece, near the size it has in the middle of the board, so small pieces stay smooth. */
    private BufferedImage sprite(PlayerColor color, double scale) {
        int size = (int) Math.round(projection.get().cell(view.n / 2.0, view.n * 0.8) * SPRITE * view.getGraphicsConfiguration()
                .getDefaultTransform().getScaleX());
        if (size != scaledFor) {
            scaled.clear();
            glassPieces.clear();
            scaledFor = size;
        }
        return scaled.computeIfAbsent(color, c -> DamascusBoard.smaller(DamascusArt.piece(c), size));
    }

    /** The piece under the mouse. Pieces stand up, so their body counts and not only their foot. */
    Piece pieceAt(int x, int y, Collection<Piece> all) {
        Piece best = null;
        double nearest = Double.NEGATIVE_INFINITY;
        for (Piece piece : all) {
            Point2D.Double on = view.pointOf(piece);
            Point2D.Double p = projection.get().at(on.x, on.y);
            double cell = projection.get().cell(on.x, on.y) * view.scaleOf(piece);
            boolean body = Math.abs(x - p.x) < cell * 0.40 && y < p.y + cell * 0.28 && y > p.y - cell * 1.5;
            // of two pieces that overlap, the one in front
            if (body && on.y > nearest) {
                nearest = on.y;
                best = piece;
            }
        }
        return best;
    }
}
