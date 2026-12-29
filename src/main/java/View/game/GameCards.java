package View.game;

import Model.Game;
import Model.Player;
import Model.Question;
import Model.Surprise;
import View.ui.Anim;

import java.util.function.IntConsumer;

/** The cards that open over the board during a game: a question, a surprise, and what happened before a saved game. */
final class GameCards {
    private final Game game;
    private final BoardView boardView;
    private final TipCard tips;
    private final QuestionDialog question;
    private final SurpriseCard surprise = new SurpriseCard();
    private final RecapCard recap = new RecapCard();

    GameCards(Game game, BoardView boardView, TipCard tips, IntConsumer onAnswer) {
        this.game = game;
        this.boardView = boardView;
        this.tips = tips;
        question = new QuestionDialog(onAnswer);
    }

    /** @param start the card of "Who starts first", which lies between them */
    void addTo(GameStage stage, GameStart start) {
        stage.addCards(question, surprise, start.card(), recap);
    }

    // ------------------------------------------------------------------ opening

    /** Opens the question card (P-QUE-3). */
    void ask(Player player, Question asked) {
        boardView.hideTip();
        question.ask(player, asked);
        if (game.isPaused()) {
            question.pause(); // paused during the move animation: the 45 s wait for Resume
        }
    }

    /** Shows the result and the right answer (P-QUE-4). A computer goes on by itself. */
    void showResult(Player player, Question asked, int chosen, boolean correct, double pace, Runnable done) {
        question.showResult(asked, chosen, correct, done);
        if (player.isComputer()) {
            whenPlaying((int) (1800 * pace), question::pressContinue);
        }
    }

    /** Shows the surprise card (P-SUR-1). A computer closes it by itself. */
    void open(Player player, Surprise drawn, double pace, Runnable done) {
        boardView.hideTip();
        surprise.open(player, drawn, pace, () -> {
            tips.close();
            done.run();
        });
        if (player.isComputer()) {
            whenPlaying((int) (2600 * pace), surprise::closeByItself);
        } else {
            tips.first(TipCard.Tip.SURPRISE);
        }
    }

    void openRecap(Runnable done) {
        recap.open(game, done);
    }

    boolean isRecapOpen() {
        return recap.isOpen();
    }

    // ------------------------------------------------------------------ answering and closing

    boolean isAsking() {
        return question.isAsking();
    }

    void choose(int answer) {
        question.choose(answer);
    }

    /** A computer player's answer, shown on the question card (US-19). */
    void computerChoose(int answer) {
        question.computerChoose(answer);
    }

    /** Space or Enter: closes the card that waits for it. False if there is none. */
    boolean goOn() {
        if (recap.isOpen()) {
            recap.close();
        } else if (question.isShowingResult()) {
            question.pressContinue();
        } else if (surprise.isOpen()) {
            surprise.close();
        } else {
            return false;
        }
        return true;
    }

    /** A card shows something and waits until it is closed. */
    boolean waits() {
        return question.isShowingResult() || surprise.isOpen();
    }

    void closeByItself() {
        if (question.isShowingResult()) {
            question.pressContinue();
        } else {
            surprise.closeByItself();
        }
    }

    void pause() {
        question.pause();
    }

    void resume() {
        question.resume();
    }

    /** The game was left. */
    void drop() {
        question.close();
        surprise.setVisible(false);
        recap.drop();
    }

    /** Runs the action after the delay, but waits while the game is paused. */
    private void whenPlaying(int millis, Runnable action) {
        Anim.delay(millis, () -> {
            if (game.isPaused()) {
                whenPlaying(300, action);
            } else {
                action.run();
            }
        });
    }
}
