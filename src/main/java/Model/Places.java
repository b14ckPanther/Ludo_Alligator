package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Who is home, in which place, and whether the game is over with that (P-END-1, P-END-2). */
final class Places {
    private final Game game;
    private final List<Player> ranking = new ArrayList<>();

    Places(Game game) {
        this.game = game;
    }

    /** The players in finishing order. */
    List<Player> ranking() {
        return Collections.unmodifiableList(ranking);
    }

    /**
     * P-END-1: a player with all pieces home takes the next place.
     * P-END-2: when only one player still has pieces on the board the game
     * ends, and that player is last.
     */
    void check(Player player) {
        if (player.hasFinished() || game.finishedCount(player) < game.piecesEach()) {
            return;
        }
        if (game.teams().areOn()) {
            checkTeam(player);
            return;
        }
        add(player);
        game.fire(l -> l.playerFinished(player, player.rank()));
        game.log(player.name() + " brought " + allPieces() + " pieces home and is #" + player.rank());

        List<Player> stillPlaying = game.players().stream().filter(p -> !p.hasFinished()).toList();
        if (stillPlaying.size() == 1) {
            add(stillPlaying.get(0));
            endGame();
        }
    }

    /**
     * With teams a player with all pieces home goes on rolling for the partner. Once the partner is home too, the team
     * has won and the game is over: the winners get the places 1 and 2, the other team gets 3 and 4.
     */
    private void checkTeam(Player player) {
        Player partner = game.partnerOf(player);
        if (!game.isHelping(partner)) {
            game.log(player.name() + " brought " + allPieces() + " pieces home and now plays for " + partner.name());
            game.fire(l -> l.helpStarted(player, partner));
            return;
        }
        add(partner);    // home before this player
        add(player);
        game.players().stream().filter(p -> p != player && p != partner)
                .sorted(Comparator.<Player>comparingLong(game::finishedCount).reversed()).forEach(this::add);
        game.log(partner.name() + " and " + player.name() + " brought all their pieces home and win together");
        game.fire(l -> l.teamWon(partner, player));
        endGame();
    }

    private String allPieces() {
        return game.isBlitz() ? "both" : "all four";
    }

    private void add(Player player) {
        ranking.add(player);
        player.setRank(ranking.size());
    }

    private void endGame() {
        game.clock().pause();
        game.setPhase(TurnPhase.GAME_OVER);
        game.fire(l -> l.gameOver(List.copyOf(ranking)));
    }

    /**
     * Takes the places of a saved game, which the players know already.
     *
     * @return false if the places don't follow each other
     */
    boolean fill() {
        game.players().stream().filter(Player::hasFinished).sorted(Comparator.comparingInt(Player::rank))
                .forEach(ranking::add);
        for (int i = 0; i < ranking.size(); i++) {
            if (ranking.get(i).rank() != i + 1) {
                return false;
            }
        }
        return true;
    }
}
