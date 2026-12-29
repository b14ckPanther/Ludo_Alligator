package View.game;

import View.ui.OldLook;
import View.ui.Sfx;

import javax.swing.JComponent;

/** The two other ways to see the same game: the X-ray, and the look of iteration 3. The game under them goes on. */
final class GameLooks {
    /** With the X-ray the computers wait longer, so what they did can be read. */
    private static final double XRAY_PACE = 3;

    private final GameScreen screen;
    private final BoardView boardView;
    private final GameSide side;
    private final GameDice dice;
    private final TipCard tips;
    /** The film camera is on. */
    private final boolean filmed;
    private final LookSwitch old;
    private Xray xray;

    GameLooks(GameScreen screen, GameSide side, GameDice dice, TipCard tips, boolean filmed) {
        this.screen = screen;
        this.boardView = screen.boardView();
        this.side = side;
        this.dice = dice;
        this.tips = tips;
        this.filmed = filmed;
        old = new LookSwitch(screen, new OldStage());
    }

    /** Lies over everything while the look changes. */
    JComponent layer() {
        return old;
    }

    // ------------------------------------------------------------------ the X-ray

    /** The board turns to glass and shows the classes that run. A second time turns it back. */
    void turnXray() {
        if (isOld()) {
            return;
        }
        if (xray == null) {
            xray = new Xray(boardView::wake);
            XrayList list = new XrayList(xray);
            side.addXray(list);
            boardView.setXray(xray, list::update);
        }
        xray.turn(!xray.isOn());
        side.showInfo(xray.isOn());
        Sfx.get().play(Sfx.Sound.SAFE, 0.6f, xray.isOn() ? 0.75f : 0.6f);
        boardView.repaint();
    }

    double paceWithXray(double pace) {
        return xray != null && xray.isOn() ? Math.max(pace, XRAY_PACE) : pace;
    }

    // ------------------------------------------------------------------ the look of iteration 3

    /** The lecturer is coming: the same game with the look of iteration 3. A second time brings today's back. */
    void turnOld() {
        old.turn();
    }

    /** The look of today, then {@code done}. */
    void today(Runnable done) {
        old.today(done);
    }

    boolean isOld() {
        return old.isOld();
    }

    boolean isBusy() {
        return old.isBusy();
    }

    void close() {
        old.close();
    }

    void closeXray() {
        if (xray != null) {
            xray.close();
        }
    }

    private final class OldStage implements LookSwitch.Stage {
        @Override
        public Runnable ahead(double scale) {
            return boardView.oldAhead(screen.getWidth(), screen.getHeight(), scale);
        }

        @Override
        public void look(boolean old) {
            if (old && xray != null && xray.isOn()) {
                xray.turn(false);
                side.showInfo(false);
            }
            if (!dice.isThrown()) {
                dice.putBack();
            }
            dice.canBeThrown(!old);
            tips.rest(old);
            boardView.hideToast();
            boardView.setOld(old);
            OldLook.fonts(screen, old);
        }

        /** A scene is skipped first, and dice in the air land first. */
        @Override
        public boolean isFree() {
            boolean scene = screen.scenes().isInGame();
            if (scene) {
                screen.rollOrGoOn();
            }
            boolean close = filmed && !boardView.film().atRest();
            if (close) {
                boardView.skipFilm();
            }
            return !scene && !close && !dice.isMoving();
        }
    }
}
