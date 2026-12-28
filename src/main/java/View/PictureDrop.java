package View;

import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Takes a file that is dragged onto the window, and says where to drop it while it is over the game. */
final class PictureDrop extends DropTargetAdapter {
    private final BooleanSupplier wanted;
    private final Consumer<File> onFile;
    private final JComponent sign = new Sign();

    /** @param wanted true while a picture can be dropped here */
    PictureDrop(BooleanSupplier wanted, Consumer<File> onFile) {
        this.wanted = wanted;
        this.onFile = onFile;
        sign.setVisible(false);
    }

    /** Lies over the screen, only while a file is dragged over the window. */
    JComponent sign() {
        return sign;
    }

    @Override
    public void dragEnter(DropTargetDragEvent e) {
        dragOver(e);
    }

    @Override
    public void dragOver(DropTargetDragEvent e) {
        boolean good = wanted.getAsBoolean() && e.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
        if (good) {
            e.acceptDrag(DnDConstants.ACTION_COPY);
        } else {
            e.rejectDrag();
        }
        if (sign.isVisible() != good) {
            sign.setVisible(good);
        }
    }

    @Override
    public void dragExit(DropTargetEvent e) {
        sign.setVisible(false);
    }

    @Override
    public void drop(DropTargetDropEvent e) {
        sign.setVisible(false);
        if (!wanted.getAsBoolean() || !e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            e.rejectDrop();
            return;
        }
        e.acceptDrop(DnDConstants.ACTION_COPY);
        File file = first(e.getTransferable());
        e.dropComplete(file != null);
        if (file != null) {
            onFile.accept(file);
        }
    }

    private static File first(Transferable dragged) {
        try {
            List<?> files = (List<?>) dragged.getTransferData(DataFlavor.javaFileListFlavor);
            return files.isEmpty() ? null : (File) files.get(0);
        } catch (UnsupportedFlavorException | IOException e) {
            return null; // the other program took it back
        }
    }

    private static final class Sign extends JComponent {
        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            g.setColor(new Color(10, 6, 4, 190));
            g.fillRect(0, 0, w, h);
            g.setColor(Theme.GOLD);
            g.setStroke(new BasicStroke(5));
            double edge = Math.min(w, h) * 0.07;
            g.draw(new RoundRectangle2D.Double(edge, edge, w - 2 * edge, h - 2 * edge, 36, 36));
            float size = (float) Math.min(w / 18.0, 64);
            middle(g, "Drop the picture here", Theme.page(size), Theme.CHALK, h / 2.0);
            middle(g, "The game inside it goes on", Theme.drawn(600, size * 0.45f), Theme.GOLD, h / 2.0 + size);
            g.dispose();
        }

        private void middle(Graphics2D g, String english, Font font, Color color, double y) {
            g.setFont(font);
            g.setColor(color);
            Words.draw(g, english, (getWidth() - Words.width(g.getFontMetrics(), english)) / 2.0, y);
        }
    }
}
