package View.game;

import View.MainFrame;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** The room with the board and the side panel, and everything that lies over it, each as big as the window. */
final class GameStage extends JLayeredPane {
    private final JPanel base;
    /** The close pictures of the film camera; null when it is turned off. */
    private final FilmLayer film;

    GameStage(BoardView boardView, JComponent panel, FilmLayer film) {
        this.film = film;
        base = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D room = (Graphics2D) g.create();
                boardView.paintRoom(room, getWidth(), getHeight());
                room.dispose();
            }
        };
        base.setOpaque(false);
        // the board goes to the edges of the window; only the side panel keeps its distance
        base.setBorder(BorderFactory.createEmptyBorder());
        base.add(boardView, BorderLayout.CENTER);
        panel.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 10, 0, 18, 18));
        base.add(panel, BorderLayout.EAST);
        add(base, DEFAULT_LAYER);
        if (film != null) {
            add(film, Integer.valueOf(DEFAULT_LAYER + 1));
        }
    }

    @Override
    public void doLayout() {
        for (Component c : getComponents()) {
            c.setBounds(0, 0, getWidth(), getHeight());
        }
    }

    /** Lays these cards over the game, the first one on top. */
    void addCards(JComponent... cards) {
        for (JComponent card : cards) {
            add(card, MODAL_LAYER);
        }
    }

    /** What lies right over the board, under all cards: the seconds, and over them the dice in the hand. */
    void addOnBoard(JComponent dice, JComponent seconds) {
        add(dice, Integer.valueOf(DEFAULT_LAYER + 2));
        add(seconds, Integer.valueOf(DEFAULT_LAYER + 1));
    }

    /** What lies over all cards: the tips, over them the pause menu, and on top the change of the look. */
    void addOnTop(JComponent tips, JComponent pauseMenu, JComponent looks) {
        add(tips, Integer.valueOf(MODAL_LAYER + 1));
        add(pauseMenu, POPUP_LAYER);
        add(looks, DRAG_LAYER);
    }

    /** The room, the board and the side panel without anything over them. */
    void paintGame(Graphics2D g) {
        base.paint(g);
    }

    /** The same as it is seen now, maybe from close by the film camera. */
    void paintSeen(Graphics2D g) {
        if (film != null && film.isVisible()) {
            film.paintNow(g);
        } else {
            base.paint(g);
        }
    }
}
