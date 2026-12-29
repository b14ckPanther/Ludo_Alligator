package View.game;

import Model.Game;
import Model.SavedGame;
import Model.TurnPhase;
import View.GamePicture;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Locale;

/** "Save as a picture" in the pause menu: a picture of the board with the whole game in it. */
final class PictureSaver {
    private static final int WIDTH = 1520;

    private final JComponent screen;
    private final Game game;
    private final BoardView boardView;
    private final PauseMenu pauseMenu;

    PictureSaver(JComponent screen, Game game, BoardView boardView, PauseMenu pauseMenu) {
        this.screen = screen;
        this.game = game;
        this.boardView = boardView;
        this.pauseMenu = pauseMenu;
        pauseMenu.offerPicture(this::canSave, this::askAndSave);
    }

    /** An open question stays in the bank of this computer, so the picture waits until it is answered. */
    private boolean canSave() {
        return game.isStarted() && game.phase() != TurnPhase.GAME_OVER && game.phase() != TurnPhase.ANSWER_QUESTION;
    }

    /** The board as it is seen now, without the side panel. */
    private BufferedImage boardPicture() {
        double k = (double) WIDTH / Math.max(1, boardView.getWidth());
        BufferedImage out = new BufferedImage(WIDTH, Math.max(1, (int) Math.round(boardView.getHeight() * k)),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.scale(k, k);
        g.translate(-boardView.getX(), 0);
        boardView.paintRoom(g, screen.getWidth(), screen.getHeight());
        g.translate(boardView.getX(), 0);
        boardView.paintAll(g);
        g.dispose();
        return out;
    }

    private void askAndSave() {
        FileDialog dialog = new FileDialog((Frame) SwingUtilities.getWindowAncestor(screen),
                Words.say("Save as a picture"), FileDialog.SAVE);
        dialog.setFile("Ludo game " + LocalDate.now() + ".png");
        dialog.setVisible(true);
        if (dialog.getFile() != null) {
            save(new File(dialog.getDirectory(), dialog.getFile()), boardPicture());
        }
    }

    /** Puts the game into a picture. The file is written on a side thread, the window doesn't wait for it. */
    void save(File chosen, BufferedImage board) {
        File file = chosen.getName().toLowerCase(Locale.ROOT).endsWith(".png") ? chosen
                : new File(chosen.getParentFile(), chosen.getName() + ".png");
        SavedGame now = game.snapshot();
        pauseMenu.pictureButton().setEnabled(false);
        Thread writer = new Thread(() -> {
            boolean done;
            try {
                done = ImageIO.write(GamePicture.draw(board, now), "png", file);
            } catch (IOException e) {
                done = false; // a full disk or a folder that can't be written
            }
            boolean good = done;
            SwingUtilities.invokeLater(() -> {
                pauseMenu.pictureButton().setEnabled(true);
                pauseMenu.say(good ? "The picture is saved. Drop it on Home, here or on another computer, and the game goes on."
                        : "The picture couldn't be saved. Try another folder.");
            });
        }, "game-picture");
        writer.setDaemon(true);
        writer.start();
    }
}
