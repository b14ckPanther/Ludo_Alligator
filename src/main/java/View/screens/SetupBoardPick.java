package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Skin;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Picks the table the game is played on, next to Start: a small picture of each one. */
final class SetupBoardPick extends JPanel {
    private final Runnable changed;
    private final List<Card> cards = new ArrayList<>();

    /** @param changed called after another table was chosen */
    SetupBoardPick(Runnable changed) {
        super(new GridLayout(1, Settings.Board.values().length, 10, 0));
        this.changed = changed;
        setOpaque(false);
        setPreferredSize(new Dimension(Settings.Board.values().length * 142 - 10, 60));
        for (Settings.Board board : Settings.Board.values()) {
            Card card = new Card(board);
            cards.add(card);
            add(card);
        }
        // the pictures of the other tables, so choosing one does not wait for them
        Thread reader = new Thread(() -> {
            for (Settings.Board board : Settings.Board.values()) {
                for (String level : new String[]{"easy", "medium", "hard"}) {
                    picture(board, level);
                }
            }
        }, "table-pictures");
        reader.setDaemon(true);
        reader.start();
    }

    /** The small picture of a table with the board of a level. */
    static BufferedImage picture(Settings.Board board, String level) {
        String table = board == Settings.Board.COURTYARD ? "" : board.key() + "-";
        return DamascusGate.read("/damascus/setup/" + table + level + ".jpg");
    }

    /** Paints the cards once before the screen is shown. */
    void ahead(Graphics2D g) {
        cards.forEach(card -> card.paintComponent(g));
    }

    /** Chooses a table, like a click on its card. */
    void choose(Settings.Board board) {
        if (Settings.board() != board) {
            Settings.setBoard(board);
            Sfx.get().play(Sfx.Sound.CLICK);
            changed.run();
        }
        repaint();
    }

    private final class Card extends A11yComponent {
        private final Settings.Board board;
        private float hover;
        private final Skin skin = new Skin();

        Card(Settings.Board board) {
            super(AccessibleRole.RADIO_BUTTON);
            this.board = board;
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(Words.say(board.title() + " board"));
            getAccessibleContext().setAccessibleDescription(Words.say(board.about()));
            setToolTipText(Words.say(board.about()));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) t; repaint(); });
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) (1 - t); repaint(); });
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    choose(board);
                }
            });
            key("SPACE", 0);
            key("ENTER", 0);
            key("LEFT", -1);
            key("RIGHT", 1);
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) { repaint(); }

                @Override
                public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        /** This key chooses the card that many places from here. */
        private void key(String stroke, int by) {
            getInputMap().put(KeyStroke.getKeyStroke(stroke), stroke);
            getActionMap().put(stroke, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    int next = cards.indexOf(Card.this) + by;
                    if (next >= 0 && next < cards.size()) {
                        cards.get(next).requestFocusInWindow();
                        choose(cards.get(next).board);
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            boolean on = Settings.board() == board;
            Graphics2D g = Theme.quality(g0);
            if (hover > 0 && hover < 1) {
                paintCard(g, on); // it moves: a new picture for every frame would cost more
            } else {
                skin.paint(g, getWidth(), getHeight(), on + "/" + hover + "/" + isFocusOwner(), gs -> paintCard(gs, on));
            }
            g.dispose();
        }

        private void paintCard(Graphics2D g, boolean on) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = getWidth();
            int h = getHeight();
            Shape plate = DamascusCard.plate(1.5, 1.5, w - 3, h - 3, 10);
            Graphics2D gp = (Graphics2D) g.create();
            gp.clip(plate);
            // the top of the picture shows the room; it grows a little under the mouse
            BufferedImage picture = picture(board, "easy");
            double s = w / (double) picture.getWidth() * (1.25 + 0.08 * hover);
            int pw = (int) Math.ceil(picture.getWidth() * s);
            int ph = (int) Math.ceil(picture.getHeight() * s);
            gp.drawImage(picture, (w - pw) / 2, (int) (-ph * 0.04), pw, ph, null);
            gp.setPaint(new GradientPaint(0, 0, new Color(10, 4, 2, on ? 10 : 110), 0, h, new Color(10, 4, 2, on ? 215 : 235)));
            gp.fillRect(0, 0, w, h);
            gp.dispose();
            g.setStroke(new BasicStroke(on ? 2.4f : 1.2f));
            g.setColor(on ? Theme.GOLD : Theme.alpha(DamascusCard.BRASS, 0.45f + 0.4f * hover));
            g.draw(plate);
            if (isFocusOwner()) {
                g.setStroke(new BasicStroke(1.4f));
                g.setColor(Theme.alpha(Theme.CHALK, 0.9f));
                g.draw(DamascusCard.plate(5, 5, w - 10, h - 10, 8));
            }
            g.setFont(Theme.ui(700, 13.5f));
            g.setColor(on ? Theme.CHALK : Theme.CHALK_DIM);
            Words.draw(g, board.title(), Words.rightToLeft() ? w - 13 - Words.width(g.getFontMetrics(), board.title()) : 13, h - 12);
        }
    }
}
