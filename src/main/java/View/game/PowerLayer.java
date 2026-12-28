package View.game;

import Model.Piece;
import Model.Power;
import View.ui.Anim;
import View.ui.PowerArt;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/**
 * What a power shows on the board: the small guardian round the piece for a moment, and the ring of the shield as long
 * as it holds. A normal game doesn't have this layer.
 */
final class PowerLayer implements BoardLayer {
    static final int SHOWN_MS = 1500;
    private static final Color SHIELD = new Color(0x3FE07C);

    /** Where a guardian stands: the point of its picture on the square, the pixels of one square and its size. */
    private record Stand(double x, double y, double square, double size, double above) { }

    private final BoardView view;
    private Piece shielded;
    private Power power;
    private Point2D.Double at;
    private BufferedImage picture;
    /** How many times smaller the picture is than the file. */
    private double shrunk = 1;
    private double t;

    PowerLayer(BoardView view) {
        this.view = view;
    }

    /** The ring stays round this piece, or goes away with null. */
    void shield(Piece piece) {
        shielded = piece;
        view.repaint();
    }

    Piece shielded() {
        return shielded;
    }

    /** The guardian comes to this piece, stays a moment and goes. */
    void come(Power guardian, Piece piece, double pace, Runnable done) {
        power = guardian;
        at = view.pointOf(piece);
        picture = PowerArt.guardian(guardian);
        shrunk = 1;
        // halved until it is near its size on the screen: smoother than one big step
        double size = view.cellAt(at.x, at.y) / stand(guardian).square() * stand(guardian).size() * screenScale();
        while (size * shrunk < 0.5) {
            picture = half(picture);
            shrunk *= 2;
        }
        t = 0;
        view.wake();
        Anim.run((int) (SHOWN_MS * Math.max(0.35, pace)), Anim.Ease.LINEAR, now -> {
            t = now;
            view.repaint();
        }, () -> {
            power = null;
            picture = null;
            view.repaint();
            done.run();
        });
    }

    private static Stand stand(Power power) {
        return switch (power) {
            case REBIRTH -> new Stand(445, 661.7, 133.3, 1, 0);
            case SHIELD -> new Stand(292, 687.4, 181.8, 1, 0);
            case TRICK -> new Stand(535, 760, 181.8, 1, 0);
            case BITE -> new Stand(267, 479, 139.5, 0.72, 0.9);
        };
    }

    @Override
    public void paintUnder(Graphics2D g) {
        if (shielded == null || shielded.inCastle()) {
            return;
        }
        Point2D.Double p = view.pointOf(shielded);
        double cell = view.cellAt(p.x, p.y);
        g.setColor(Theme.alpha(SHIELD, 0.16f));
        g.fill(view.disc(p.x, p.y, 0.52));
        g.setColor(Theme.alpha(SHIELD, 0.3f));
        g.setStroke(new BasicStroke((float) (cell * 0.16)));
        g.draw(view.disc(p.x, p.y, 0.5));
        g.setColor(Theme.mix(SHIELD, Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke((float) (cell * 0.05)));
        g.draw(view.disc(p.x, p.y, 0.5));
    }

    @Override
    public void paintStanding(Graphics2D g0) {
        BufferedImage shown = picture;
        if (power == null || shown == null) {
            return;
        }
        Stand stand = stand(power);
        double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(t / 0.22));
        double out = Anim.clamp01((1 - t) / 0.16);
        double cell = view.cellAt(at.x, at.y);
        Point2D.Double p = view.at(at.x, at.y);
        double k = cell / stand.square() * stand.size() * (0.75 + 0.25 * in);
        // the shark comes down on its prey, the others rise from the board
        double dy = (1 - in) * cell * (power == Power.BITE ? -1.6 : 0.4) - stand.above() * cell;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setComposite(AlphaComposite.SrcOver.derive((float) (Math.min(in, out))));
        g.translate(p.x, p.y + dy);
        k *= shrunk;
        g.drawImage(shown, new AffineTransform(k, 0, 0, k, -stand.x() / shrunk * k, -stand.y() / shrunk * k), null);
        g.dispose();
    }

    private double screenScale() {
        return view.getGraphicsConfiguration() == null ? 1
                : view.getGraphicsConfiguration().getDefaultTransform().getScaleX();
    }

    private static BufferedImage half(BufferedImage from) {
        BufferedImage to = new BufferedImage(from.getWidth() / 2, from.getHeight() / 2, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, 0, 0, to.getWidth(), to.getHeight(), null);
        g.dispose();
        return to;
    }

    /** Just in front of its piece, so the coils of the dragon go round it. */
    @Override
    public double row() {
        return at == null ? 0 : at.y + 0.01;
    }

    @Override
    public void paintOver(Graphics2D g) { }

    @Override
    public boolean isBusy() {
        return power != null;
    }
}
