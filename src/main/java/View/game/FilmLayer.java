package View.game;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * A close picture of the {@link FilmCamera} over the whole window: the side panel slides away and the two dark bars of
 * a film come in. It lies over the game and is only there while the camera is close.
 */
final class FilmLayer extends JComponent {
    private static final double BARS = 0.11;
    private static final Color DARK = new Color(0x060302);

    private final BoardView board;
    private final JComponent panel;
    private final BufferedImage shade = shade();

    FilmLayer(BoardView board, JComponent panel, Runnable skip) {
        this.board = board;
        this.panel = panel;
        setOpaque(true);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip.run();
            }
        });
    }

    /** Called when the camera has moved. */
    void moved() {
        boolean on = board.film() != null && board.film().wide() > 0;
        if (on != isVisible()) {
            setVisible(on);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        paintNow(g0);
    }

    /** What is seen now, also for a scene that begins over it. */
    void paintNow(Graphics g0) {
        double wide = board.film().wide();
        int w = getWidth();
        int h = getHeight();
        Graphics2D room = (Graphics2D) g0.create();
        board.paintRoom(room, w, h);
        room.dispose();
        Graphics2D on = (Graphics2D) g0.create();
        on.translate(board.getX(), board.getY());
        board.paintAll(on);
        on.dispose();
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float) wide));
        g.drawImage(shade, 0, 0, w, h, null);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
        double out = wide * 1.15; // the panel is gone before the bars are in
        if (out < 1) {
            Graphics2D p = (Graphics2D) g0.create();
            p.translate(panel.getX() + out * (w - panel.getX()), panel.getY());
            p.clipRect(0, 0, panel.getWidth(), panel.getHeight());
            panel.paint(p);
            p.dispose();
        }
        double bar = h * BARS * wide;
        g.setColor(DARK);
        g.fill(new Rectangle2D.Double(0, 0, w, bar));
        g.fill(new Rectangle2D.Double(0, h - bar, w, bar + 1));
        g.dispose();
    }

    /** The dark edges as a small picture that is stretched: cheaper than a gradient in every frame. */
    private static BufferedImage shade() {
        BufferedImage picture = new BufferedImage(160, 100, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = picture.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(80, 56), 98, new float[]{0.35f, 1},
                new Color[]{new Color(8, 4, 2, 0), new Color(8, 4, 2, 190)}));
        g.fillRect(0, 0, 160, 100);
        g.dispose();
        return picture;
    }
}
