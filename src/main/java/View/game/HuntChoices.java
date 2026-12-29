package View.game;

import Model.AlligatorMove;
import Model.Hunt;
import Model.HuntPhase;
import Model.Piece;
import View.ui.Sfx;
import View.ui.Theme;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * What somebody can choose on the board of the hunt: a piece to move, a friend to betray, a move of the alligator
 * and turning back time. It shows what is possible now and passes the choice on. The hunt decides what is allowed.
 */
final class HuntChoices {
    /** So long the team can think about it when the last piece was eaten. */
    private static final int LAST_CHANCE_SECONDS = 12;

    private final HuntScreen screen;
    private final Hunt hunt;
    private final HuntScreen.Actions actions;
    private final BoardView boardView;
    private final HuntLayer layer;
    private final HuntSide side;
    private final TimeClock clock;
    private final BetrayalCard betrayal;
    private final AlligatorCard alligatorCard;
    /** Counts the waits for the clock, so that an old one ends when a new one begins. */
    private int chance;

    HuntChoices(HuntScreen screen, Hunt hunt, HuntScreen.Actions actions, HuntLayer layer, HuntSide side) {
        this.screen = screen;
        this.hunt = hunt;
        this.actions = actions;
        this.boardView = screen.boardView();
        this.layer = layer;
        this.side = side;
        clock = new TimeClock(boardView::wallIn, this::turnBack);
        betrayal = new BetrayalCard(this::pick, this::takeBite);
        alligatorCard = new AlligatorCard(this::moveAlligator, this::comeUp);
    }

    TimeClock clock() {
        return clock;
    }

    BetrayalCard betrayalCard() {
        return betrayal;
    }

    AlligatorCard alligatorCard() {
        return alligatorCard;
    }

    void close() {
        betrayal.close();
        alligatorCard.close();
        chance++;
    }

    // ------------------------------------------------------------------ who can do what now

    /** A person can do this now: everything before it was shown. */
    boolean canAct(HuntPhase phase) {
        return isFree() && hunt.isStarted() && hunt.phase() == phase && !hunt.currentPlayer().isComputer();
    }

    /** The owner of the bitten piece decides, whoever's turn it is. */
    private boolean canBetray() {
        return isFree() && hunt.phase() == HuntPhase.BETRAY && betrayal.isOpen();
    }

    /** Any person of the team can press the clock, whoever's turn it is, when the bite was shown. */
    private boolean canTurnBack() {
        return isFree() && hunt.canTurnBack() && clock.state() == TimeClock.State.OFFERED;
    }

    /** The player of the alligator decides, and everything before it was shown. */
    private boolean canBeAlligator() {
        return isFree() && hunt.phase() == HuntPhase.ALLIGATOR && alligatorCard.isOpen();
    }

    private boolean isFree() {
        return !screen.isPaused() && screen.sequencer().isIdle();
    }

    // ------------------------------------------------------------------ the choice

    /** The arrows go through the pieces that can be picked. */
    void next(int step) {
        if (canAct(HuntPhase.MOVE) || canBetray() || canBeAlligator()) {
            boardView.chooseNext(step);
        }
    }

    /** The keys 1-8 while no question is open. */
    void pickNumber(int number) {
        if (canBeAlligator()) {
            if (hunt.isUnder()) {
                if (number < Hunt.SIDES) {
                    comeUp(number);
                }
            } else if (number < AlligatorCard.MOVES.size() - 1) {
                moveAlligator(AlligatorCard.MOVES.get(number));
            }
        } else if (canBetray()) {
            if (number < hunt.betrayable().size()) {
                pick(hunt.betrayable().get(number));
            }
        } else if (number < Hunt.PIECES_EACH) {
            pick(Hunt.pieces(hunt.currentPlayer()).get(number));
        }
    }

    /** A click on a piece: it moves, is bitten or is betrayed. */
    void pick(Piece piece) {
        if (canBeAlligator()) {
            if (hunt.biteable().contains(piece)) {
                closeAlligator();
                actions.bite(piece);
            }
        } else if (canBetray() && boardView.isMovable(piece)) {
            closeBetrayal();
            actions.betray(piece);
        } else if (canAct(HuntPhase.MOVE)) {
            if (boardView.isMovable(piece)) {
                boardView.clearMovable();
                actions.pick(piece);
            } else {
                Sfx.get().play(Sfx.Sound.BLOCKED);
            }
        }
    }

    void turnBack() {
        if (canTurnBack()) {
            clock.offer(false);
            screen.setRollEnabled(false);
            actions.turnBack();
        }
    }

    /** The last piece is eaten, and the team doesn't want to turn back time. */
    void giveUp() {
        if (canTurnBack() && hunt.phase() == HuntPhase.LAST_CHANCE) {
            actions.acceptLoss();
        }
    }

    void moveAlligator(AlligatorMove move) {
        if (!canBeAlligator()) {
            return;
        }
        if (!hunt.alligatorMoves().contains(move)) {
            Sfx.get().play(Sfx.Sound.BLOCKED);
        } else if (move != AlligatorMove.BITE) {
            closeAlligator();
            actions.alligator(move);
        } else if (hunt.biteable().size() == 1) {
            pick(hunt.biteable().get(0));
        } else if (boardView.chosen() != null) {
            pick(boardView.chosen());
        } else {
            boardView.chooseNext(1);
            side.setHint("Pick a glowing piece (arrows, Space)");
            screen.say("Which piece do you bite? Click it", Theme.DANGER);
        }
    }

    private void comeUp(int at) {
        if (canBeAlligator() && hunt.isUnder()) {
            closeAlligator();
            actions.comeUp(at);
        }
    }

    void takeBite() {
        if (canBetray()) {
            closeBetrayal();
            actions.takeBite();
        }
    }

    private void closeAlligator() {
        alligatorCard.close();
        side.setHint("");
        boardView.clearMovable();
    }

    private void closeBetrayal() {
        betrayal.close();
        layer.aim(null);
        side.setHint("");
        boardView.clearMovable();
    }

    // ------------------------------------------------------------------ what is offered

    /** The pieces that can move glow, with the way they would go. */
    void offerMoves() {
        Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
        for (Piece piece : hunt.movable()) {
            List<Integer> path = hunt.path(piece);
            ways.put(piece, path.subList(1, path.size()));
        }
        boardView.setWays(ways);
    }

    void offerClock() {
        boolean on = hunt.canTurnBack();
        if (on && clock.state() == TimeClock.State.WAITS) {
            boardView.toast(hunt.phase() == HuntPhase.LAST_CHANCE ? "All pieces are eaten. Turn back time? Press T"
                    : "Turn back time? Press T", Theme.GOLD);
        }
        clock.offer(on);
    }

    /** The hunt is lost if nobody turns back time now. */
    void offerLastChance() {
        waitForClock(LAST_CHANCE_SECONDS);
    }

    private void waitForClock(int seconds) {
        int offer = ++chance;
        side.setHint("Turn back time (T) or give up (0): " + seconds);
        screen.whenPlaying(1000, () -> {
            if (offer != chance || !canTurnBack() || hunt.phase() != HuntPhase.LAST_CHANCE) {
                return;
            }
            if (seconds > 1) {
                waitForClock(seconds - 1);
            } else {
                actions.acceptLoss();
            }
        });
    }

    /** The pieces it can bite glow while it chooses. The computer needs no card. */
    void offerAlligator() {
        boardView.clearMovable();
        if (!screen.isPlayed()) {
            side.setHint(hunt.alligator().name() + " (computer) is playing...");
            return;
        }
        Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
        hunt.biteable().forEach(p -> ways.put(p, List.of(p.position())));
        boardView.setWays(ways);
        side.setHint(hunt.isUnder() ? "Come up on any side (1-4)" : "Bite, walk or dive (1-4)");
        alligatorCard.open(hunt);
        side.team().repaint();
    }

    /** Everything stands still until a friend was picked or the time is over. */
    void offerBetrayal() {
        if (betrayal.isOpen()) {
            betrayal.goOn();
        } else {
            betrayal.open(hunt, boardView);
        }
        int danger = hunt.threatened().position();
        layer.aim(danger);
        Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
        hunt.betrayable().forEach(p -> ways.put(p, List.of(danger)));
        boardView.setWays(ways);
        side.setHint(hunt.ownerOf(hunt.threatened()).name() + ": betray a friend?");
        side.team().repaint();
    }
}
