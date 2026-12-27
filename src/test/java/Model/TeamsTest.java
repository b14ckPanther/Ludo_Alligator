package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Two against two: partners never hurt each other, block together, help each other and win together. */
class TeamsTest {
    private static final int HOME = 99;
    private static final int RED = 0;
    private static final int GREEN = 1;
    private static final int YELLOW = 2;
    private static final int BLUE = 3;

    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> events = new ArrayList<>();
    private final Random random = new Random(3) {
        @Override
        public int nextInt(int bound) {
            return dice.isEmpty() ? 0 : dice.poll();
        }
    };

    private static GameConfig.Builder four(boolean teams) {
        return GameConfig.builder().difficulty(Difficulty.EASY).teams(teams).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).seat("Lama", PlayerColor.YELLOW).seat("Sleeman", PlayerColor.BLUE);
    }

    private Game game(boolean teams, int... faces) {
        return game(four(teams), faces);
    }

    private Game game(GameConfig.Builder config, int... faces) {
        Game game = new Game(config.build(), BoardFactory.create(Difficulty.EASY, new Random(1)), random);
        listen(game);
        roll(faces);
        return game;
    }

    private void listen(Game game) {
        game.addListener(new GameListener() {
            @Override
            public void helpStarted(Player player, Player partner) {
                events.add(player.name() + " helps " + partner.name());
            }

            @Override
            public void teamWon(Player first, Player second) {
                events.add(first.name() + " and " + second.name() + " win");
            }

            @Override
            public void playerFinished(Player player, int rank) {
                events.add(player.name() + " finished");
            }

            @Override
            public void captured(Piece attacker, Piece victim) {
                events.add(attacker.color() + " captured " + victim.color());
            }

            @Override
            public void gameOver(List<Player> ranking) {
                events.add("over");
            }
        });
    }

    private void roll(int... faces) {
        for (int face : faces) {
            dice.add(face - 1);
        }
    }

    private static Piece piece(Game game, int player, int number) {
        return game.players().get(player).pieces().get(number);
    }

    private static void put(Game game, int player, int... places) {
        for (int i = 0; i < places.length; i++) {
            piece(game, player, i).moveTo(places[i] == HOME ? game.board().finishIndex() : places[i]);
        }
    }

    /** A free square on the track of Red, at least this far from its start, and what place it is for another color. */
    private static int plain(Game game, int from) {
        int at = from;
        while (game.board().route(PlayerColor.RED).get(at).isProtected()) {
            at++;
        }
        return at;
    }

    private static int placeFor(Game game, int player, int redPlace) {
        return game.board().route(game.players().get(player).color())
                .indexOf(game.board().route(PlayerColor.RED).get(redPlace));
    }

    private static Move moveOf(Game game, Piece piece) {
        return game.legalMoves().stream().filter(m -> m.piece() == piece).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ who plays with whom

    @Test
    void theOneOnTheOtherSideIsThePartner() {
        Game game = game(true);
        assertTrue(game.teams().areOn());
        assertSame(game.players().get(YELLOW), game.partnerOf(game.players().get(RED)));
        assertSame(game.players().get(RED), game.partnerOf(game.players().get(YELLOW)));
        assertSame(game.players().get(BLUE), game.partnerOf(game.players().get(GREEN)));
        assertTrue(game.teams().together(PlayerColor.GREEN, PlayerColor.BLUE));
        assertFalse(game.teams().together(PlayerColor.GREEN, PlayerColor.RED));
    }

    @Test
    void aNormalGameHasNoTeams() {
        Game game = game(false);
        assertFalse(game.teams().areOn());
        assertNull(game.partnerOf(game.players().get(RED)));
        assertTrue(game.teams().together(PlayerColor.RED, PlayerColor.RED));
        assertFalse(game.teams().together(PlayerColor.RED, PlayerColor.YELLOW));
        assertFalse(GameConfig.builder().difficulty(Difficulty.EASY).seat("a", PlayerColor.RED)
                .seat("b", PlayerColor.BLUE).build().teams());
    }

    @Test
    void teamsNeedFourPlayers() {
        GameConfig.Builder three = GameConfig.builder().difficulty(Difficulty.EASY).teams(true)
                .seat("a", PlayerColor.RED).seat("b", PlayerColor.GREEN).seat("c", PlayerColor.YELLOW);
        SetupException e = assertThrows(SetupException.class, three::build);
        assertEquals(SetupException.Field.PLAYER_COUNT, e.field());
        assertEquals("Teams need 4 players", e.getMessage());
        assertTrue(three.seat("d", PlayerColor.BLUE).build().teams());
    }

    // ------------------------------------------------------------------ on the board

    @Test
    void aPartnerIsNotCaptured() {
        Game game = game(true, 3);
        int at = plain(game, 20);
        put(game, RED, at - 3);
        put(game, YELLOW, placeFor(game, YELLOW, at));
        game.start();
        game.roll();
        game.play(moveOf(game, piece(game, RED, 0)));
        assertEquals(at, piece(game, RED, 0).position());
        assertEquals(placeFor(game, YELLOW, at), piece(game, YELLOW, 0).position());
        assertEquals(List.of(), events);
    }

    @Test
    void withoutTeamsTheSameMoveCaptures() {
        Game game = game(false, 3);
        int at = plain(game, 20);
        put(game, RED, at - 3);
        put(game, YELLOW, placeFor(game, YELLOW, at));
        game.start();
        game.roll();
        game.play(moveOf(game, piece(game, RED, 0)));
        assertTrue(piece(game, YELLOW, 0).inCastle());
        assertEquals(List.of("RED captured YELLOW"), events);
    }

    @Test
    void oneOfTheOtherTeamIsCaptured() {
        Game game = game(true, 3);
        int at = plain(game, 20);
        put(game, RED, at - 3);
        put(game, BLUE, placeFor(game, BLUE, at));
        game.start();
        game.roll();
        game.play(moveOf(game, piece(game, RED, 0)));
        assertTrue(piece(game, BLUE, 0).inCastle());
        assertEquals(List.of("RED captured BLUE"), events);
    }

    @Test
    void onePieceOfEachPartnerIsABlock() {
        Game game = game(true, 3);
        int at = plain(game, 20);
        Square square = game.board().route(PlayerColor.RED).get(at);
        put(game, RED, at - 3);
        put(game, GREEN, placeFor(game, GREEN, at));
        put(game, BLUE, placeFor(game, BLUE, at));
        assertTrue(game.isBlockedFor(square, PlayerColor.RED));
        assertTrue(game.isBlockedFor(square, PlayerColor.YELLOW));
        assertFalse(game.isBlockedFor(square, PlayerColor.GREEN));
        assertFalse(game.isBlockedFor(square, PlayerColor.BLUE));
        game.start();
        game.roll();
        // P-MOV-7: it stops on the square before the block
        assertEquals(at - 1, moveOf(game, piece(game, RED, 0)).to());
    }

    @Test
    void withoutTeamsTwoColorsAreNoBlock() {
        Game game = game(false);
        int at = plain(game, 20);
        put(game, GREEN, placeFor(game, GREEN, at));
        put(game, BLUE, placeFor(game, BLUE, at));
        assertFalse(game.isBlockedFor(game.board().route(PlayerColor.RED).get(at), PlayerColor.RED));
    }

    @Test
    void theBlockOfThePartnerIsOpen() {
        Game game = game(true, 3);
        int at = plain(game, 20);
        put(game, RED, at - 2);
        put(game, YELLOW, placeFor(game, YELLOW, at), placeFor(game, YELLOW, at));
        game.start();
        game.roll();
        assertEquals(at + 1, moveOf(game, piece(game, RED, 0)).to());
    }

    @Test
    void onlyTheOtherTeamCanBePushedOrBitten() {
        Game game = game(four(true).powers(true));
        put(game, RED, 5);
        put(game, GREEN, 5);
        put(game, YELLOW, 5);
        put(game, BLUE, 5);
        game.start();
        SavedGame pushing = with(game.snapshot(), TurnPhase.CHOOSE_PUSH_TARGET);
        Game again = Game.restore(pushing, null, random);
        assertEquals(List.of(piece(again, GREEN, 0), piece(again, BLUE, 0)), again.pushTargets());
    }

    @Test
    void theSharkLeavesThePartnerAlone() {
        for (boolean teams : new boolean[]{true, false}) {
            int shark = Power.BITE.color().ordinal();
            int partner = (shark + 2) % 4;
            int other = (shark + 1) % 4;
            Game game = game(four(teams).powers(true), 6);
            put(game, shark, 10);
            List<Square> way = game.board().route(game.players().get(shark).color());
            put(game, partner, game.board().route(game.players().get(partner).color()).indexOf(way.get(15)));
            put(game, other, game.board().route(game.players().get(other).color()).indexOf(way.get(14)));
            game.startWith(game.players().get(shark));
            game.start();
            game.roll();
            game.play(moveOf(game, piece(game, shark, 1)));
            List<Piece> prey = game.powerUses().stream().map(PowerUse::piece).toList();
            assertTrue(prey.contains(piece(game, other, 0)));
            assertEquals(!teams, prey.contains(piece(game, partner, 0)));
            dice.clear();
        }
    }

    // ------------------------------------------------------------------ helping and winning

    @Test
    void whoIsHomeRollsForThePartner() {
        Game game = game(true, 2, 1, 1, 1, 4);
        int end = game.board().finishIndex();
        put(game, RED, HOME, HOME, HOME, end - 2);
        put(game, YELLOW, 10);
        game.start();
        assertFalse(game.isHelping(game.players().get(RED)));
        assertSame(game.players().get(RED), game.movedBy(game.players().get(RED)));
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(List.of("Aya helps Lama"), events);
        assertFalse(game.players().get(RED).hasFinished());
        assertEquals(List.of(), game.ranking());
        game.roll();    // Green needs a six
        game.roll();    // Yellow moves one
        game.play(game.legalMoves().get(0));
        game.roll();    // Blue needs a six
        assertSame(game.players().get(RED), game.currentPlayer());
        assertSame(game.players().get(YELLOW), game.movedBy(game.currentPlayer()));
        game.roll();
        game.play(moveOf(game, piece(game, YELLOW, 0)));
        assertEquals(15, piece(game, YELLOW, 0).position());
    }

    @Test
    void theSixThatBringsTheLastPieceHomeHelpsAtOnce() {
        Game game = game(true, 6, 6);
        put(game, RED, HOME, HOME, HOME, game.board().finishIndex() - 6);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(game.players().get(RED), game.currentPlayer());
        game.roll();
        assertEquals(4, game.legalMoves().size());
        game.play(game.legalMoves().get(0));
        assertEquals(0, piece(game, YELLOW, 0).position());
    }

    @Test
    void theHelperIsNamedWhenNothingMoves() {
        Game game = game(true, 3);
        put(game, RED, HOME, HOME, HOME, HOME);
        game.start();
        game.roll();
        assertEquals("Aya needs a six to leave the castle", game.recentLog().get(0));
        assertSame(game.players().get(GREEN), game.currentPlayer());
    }

    @Test
    void theFirstTeamThatIsHomeWins() {
        Game game = game(true, 2);
        put(game, RED, HOME, HOME, HOME, game.board().finishIndex() - 2);
        put(game, YELLOW, HOME, HOME, HOME, HOME);
        put(game, GREEN, HOME, 4);
        put(game, BLUE, HOME, HOME, 4);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(TurnPhase.GAME_OVER, game.phase());
        assertEquals(List.of("Lama and Aya win", "over"), events);
        assertEquals(List.of("Lama", "Aya", "Sleeman", "Nour"), game.ranking().stream().map(Player::name).toList());
        assertEquals(List.of(1, 2, 3, 4), game.ranking().stream().map(Player::rank).toList());
        GameRecord record = GameRecord.of(game, java.time.LocalDateTime.now());
        assertEquals(List.of("Lama", "Aya", "Sleeman", "Nour"), record.places());
        assertThrows(IllegalStateException.class, game::roll);
    }

    @Test
    void theHelperCanBringTheLastPieceHome() {
        Game game = game(true, 2);
        put(game, RED, HOME, HOME, HOME, HOME);
        put(game, YELLOW, HOME, HOME, HOME, game.board().finishIndex() - 2);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(List.of("Aya and Lama win", "over"), events);
        assertEquals("Aya and Lama brought all their pieces home and win together",
                game.recentLog().get(game.recentLog().size() - 1));
    }

    // ------------------------------------------------------------------ the last duel

    @Test
    void theDuelIsNeverBetweenPartners() {
        Question hard = new Question(7, QuestionLevel.HARD, "Testing", "Which one?", List.of("a", "b", "c", "d"), 2);
        Game game = game(four(true).blitz(true), 1, 1);
        game.allowDuel(new QuestionDeck(() -> List.of(hard), new Random(1)));
        put(game, RED, HOME, -1);
        put(game, YELLOW, HOME, -1);
        game.start();
        game.roll();
        assertFalse(game.inDuel());
        put(game, BLUE, HOME, -1);
        game.roll();
        assertTrue(game.inDuel());
        assertEquals(List.of("Aya", "Sleeman"), game.duel().players().stream().map(Player::name).toList());
    }

    // ------------------------------------------------------------------ saving

    private static SavedGame with(SavedGame g, TurnPhase phase) {
        return new SavedGame(g.difficulty(), g.playedMillis(), g.seats(), g.specials(), g.current(), phase, g.sixesInRow(),
                g.bonusRolls(), g.extraRoll(), g.lastRoll(), g.lastRollWasBonus(), g.question(), g.questionBy(), g.asked(),
                g.log(), g.powers(), g.duel(), g.teams());
    }

    @Test
    void aSavedGameKeepsTheTeams() throws Exception {
        Game game = game(true, 3);
        put(game, RED, HOME, HOME, HOME, HOME);
        put(game, YELLOW, 7);
        game.start();
        game.roll();
        SavedGame saved = game.snapshot();
        assertTrue(saved.teams());
        assertTrue(SavedGameStore.read(SavedGameStore.write(saved)).teams());
        Game again = Game.restore(saved, null, random);
        assertTrue(again.teams().areOn());
        assertTrue(again.isHelping(again.currentPlayer()));
        assertEquals(List.of(new Move(piece(again, YELLOW, 0), 7, 10)), again.legalMoves());
        again.goOn();
        again.play(again.legalMoves().get(0));
        assertEquals(10, piece(again, YELLOW, 0).position());
    }

    @Test
    void aNormalSavedGameHasNoLineForTeams() throws Exception {
        Game game = game(false);
        game.start();
        String text = SavedGameStore.write(game.snapshot());
        assertFalse(text.contains("teams"));
        assertFalse(SavedGameStore.read(text).teams());
    }

    @Test
    void aTeamThatIsHomeCantGoOn() {
        Game game = game(true);
        put(game, RED, HOME, HOME, HOME, HOME);
        put(game, YELLOW, HOME, HOME, HOME, HOME);
        game.start();
        SavedGame saved = game.snapshot();
        assertThrows(IllegalArgumentException.class, () -> Game.restore(saved, null, random));
    }

    // ------------------------------------------------------------------ computers

    @Test
    void aComputerSeesThePartnerAsAFriend() {
        for (boolean teams : new boolean[]{true, false}) {
            Game game = game(teams);
            int at = plain(game, 20);
            put(game, RED, at - 3);
            put(game, YELLOW, placeFor(game, YELLOW, at));
            BoardSight sight = new BoardSight(game, new Move(piece(game, RED, 0), at - 3, at));
            assertEquals(teams, sight.victim() == null);
            assertEquals(teams, sight.isSafeAfter());
            put(game, YELLOW, placeFor(game, YELLOW, at) - 5);
            sight = new BoardSight(game, new Move(piece(game, RED, 0), at - 3, at));
            assertEquals(!teams, sight.inDangerAfter());
            assertEquals(!teams, sight.riskAfter(piece(game, RED, 0)) > 0);
            put(game, YELLOW, placeFor(game, YELLOW, at - 3));
            assertEquals(0, new BoardSight(game, new Move(piece(game, RED, 1), -1, 0)).riskBefore(piece(game, RED, 0)));
        }
    }

    @Test
    void aBlockWithThePartnerIsSafeFromTheOthers() {
        Game game = game(true);
        int at = plain(game, 20);
        put(game, RED, at, -1);
        put(game, GREEN, placeFor(game, GREEN, at) - 2);
        Move other = new Move(piece(game, RED, 1), -1, 0);
        assertTrue(new BoardSight(game, other).riskBefore(piece(game, RED, 0)) > 0);
        assertTrue(new BoardSight(game, other).riskAfter(piece(game, RED, 0)) > 0);
        put(game, YELLOW, placeFor(game, YELLOW, at));
        assertEquals(0, new BoardSight(game, other).riskBefore(piece(game, RED, 0)));
        assertEquals(0, new BoardSight(game, other).riskAfter(piece(game, RED, 0)));
    }

    /** Whole games between computers, saved and continued again and again on the way. */
    @ParameterizedTest
    @CsvSource({"EASY,false,false", "EASY,true,true", "MEDIUM,false,true", "MEDIUM,true,false", "HARD,false,false", "HARD,true,true"})
    void wholeGamesEndWithATeam(Difficulty difficulty, boolean blitz, boolean powers) throws Exception {
        for (int seed = 0; seed < 12; seed++) {
            Random luck = new Random(seed);
            GameConfig.Builder config = GameConfig.builder().difficulty(difficulty).teams(true).blitz(blitz).powers(powers);
            for (PlayerColor color : PlayerColor.values()) {
                config.seat(color.displayName(), color, true, BotStyle.values()[(seed + color.ordinal()) % BotStyle.values().length]);
            }
            List<Question> bank = new ArrayList<>();
            for (QuestionLevel level : QuestionLevel.values()) {
                for (int i = 0; i < 5; i++) {
                    bank.add(new Question(bank.size() + 1, level, "Testing", "Q" + bank.size(), List.of("a", "b", "c", "d"), i % 4));
                }
            }
            QuestionDeck deck = new QuestionDeck(() -> bank, luck);
            Game game = new Game(config.build(), BoardFactory.create(difficulty, luck), luck);
            game.useQuestions(deck);
            game.allowDuel(deck);
            ComputerPlayer computer = new ComputerPlayer(luck);
            listen(game);
            game.start();
            int steps = 0;
            while (game.phase() != TurnPhase.GAME_OVER) {
                assertTrue(++steps < 20_000, "the game doesn't end");
                if (steps % 25 == 0) {
                    SavedGame saved = SavedGameStore.read(SavedGameStore.write(game.snapshot()));
                    game = Game.restore(saved, deck, luck);
                    listen(game);
                    game.goOn();
                }
                step(game, computer);
            }
            List<Player> ranking = game.ranking();
            assertSame(ranking.get(1), game.partnerOf(ranking.get(0)));
            assertSame(ranking.get(3), game.partnerOf(ranking.get(2)));
            assertEquals(game.piecesEach(), game.finishedCount(ranking.get(1)));
            assertTrue(game.finishedCount(ranking.get(3)) < game.piecesEach());
            assertEquals("over", events.get(events.size() - 1));
            for (String friendly : List.of("RED captured YELLOW", "YELLOW captured RED", "GREEN captured BLUE", "BLUE captured GREEN")) {
                assertFalse(events.contains(friendly));
            }
            events.clear();
        }
    }

    private static void step(Game game, ComputerPlayer computer) {
        if (game.inDuel()) {
            Player next = game.duel().players().stream().filter(game.duel()::canAnswer).findFirst().orElseThrow();
            game.answerDuel(next, computer.answer(game.duel().question()));
            return;
        }
        java.util.Optional<PowerUse> power = computer.choosePower(game);
        if (power.isPresent()) {
            game.usePower(power.get());
            return;
        }
        switch (game.phase()) {
            case ROLL -> game.roll();
            case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
            case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
            case ANSWER_QUESTION -> game.answer(computer.answer(game.currentQuestion()));
            default -> { }
        }
    }
}
