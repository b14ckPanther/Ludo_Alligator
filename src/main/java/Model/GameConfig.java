package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The settings of a new game: difficulty and the players.
 * It is made with {@link Builder}, which checks the rules in P-SET-2 and P-SET-3,
 * so a GameConfig object is always valid.
 */
public final class GameConfig {
    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;
    public static final int MAX_NAME_LENGTH = PlayerName.MAX_LENGTH;

    /** One player row of the setup screen. {@code computer} is true for a computer player. */
    public record Seat(String name, PlayerColor color, boolean computer, BotStyle style) {
        public Seat {
            style = computer ? style : BotStyle.NORMAL;
        }

        public Seat(String name, PlayerColor color, boolean computer) {
            this(name, color, computer, BotStyle.NORMAL);
        }

        public Seat(String name, PlayerColor color) {
            this(name, color, false);
        }
    }

    private final Difficulty difficulty;
    private final List<Seat> seats;
    private final boolean powers;
    private final boolean blitz;
    private final boolean teams;

    private GameConfig(Difficulty difficulty, List<Seat> seats, boolean powers, boolean blitz, boolean teams) {
        this.difficulty = difficulty;
        this.powers = powers;
        this.blitz = blitz;
        this.teams = teams;
        this.seats = Collections.unmodifiableList(seats);
    }

    public Difficulty difficulty() {
        return difficulty;
    }

    public List<Seat> seats() {
        return seats;
    }

    /** True if the guardians give every player a power. A normal game has none. */
    public boolean powers() {
        return powers;
    }

    /** True for the short game: two pieces each and little time for a turn. A normal game is not. */
    public boolean blitz() {
        return blitz;
    }

    /** True for two against two, see {@link Teams}. In a normal game everybody plays alone. */
    public boolean teams() {
        return teams;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Builder pattern: collect the values, then build() checks them all at once. */
    public static final class Builder {
        private Difficulty difficulty;
        private int fewest = MIN_PLAYERS;
        private boolean powers;
        private boolean blitz;
        private boolean teams;
        private boolean saved;
        private final List<Seat> seats = new ArrayList<>();

        public Builder difficulty(Difficulty difficulty) {
            this.difficulty = difficulty;
            return this;
        }

        /** Plays with the powers of the guardians, or without them, which is the normal game. */
        public Builder powers(boolean on) {
            powers = on;
            return this;
        }

        /** Plays the short game with two pieces each, or the normal one with four. */
        public Builder blitz(boolean on) {
            blitz = on;
            return this;
        }

        /** Plays two against two, or everybody alone, which is the normal game. */
        public Builder teams(boolean on) {
            teams = on;
            return this;
        }

        /** The players come from a saved game, so a name of an earlier version is fine as it is. */
        public Builder saved() {
            saved = true;
            return this;
        }

        /** The players are one team, as in The Hunt, so one player is enough. */
        public Builder team() {
            fewest = 1;
            return this;
        }

        /** Adds a player. Spaces around the name are removed. */
        public Builder seat(String name, PlayerColor color) {
            return seat(name, color, false);
        }

        /** Adds a player that is played by a person or by the computer. */
        public Builder seat(String name, PlayerColor color, boolean computer) {
            return seat(name, color, computer, BotStyle.NORMAL);
        }

        /** Adds a computer player with a character; for a person it doesn't matter. */
        public Builder seat(String name, PlayerColor color, boolean computer, BotStyle style) {
            seats.add(new Seat(PlayerName.clean(name), color, computer, style));
            return this;
        }

        /**
         * Checks everything and returns the config.
         *
         * @throws SetupException with the first problem found
         */
        public GameConfig build() {
            if (seats.size() < fewest || seats.size() > MAX_PLAYERS) {
                throw new SetupException("A game needs 2 to 4 players", SetupException.Field.PLAYER_COUNT);
            }
            if (teams && seats.size() != Teams.PLAYERS) {
                throw new SetupException("Teams need 4 players", SetupException.Field.PLAYER_COUNT);
            }
            if (difficulty == null) {
                throw new SetupException("Choose a difficulty", SetupException.Field.DIFFICULTY);
            }
            if (!difficulty.isAvailable()) {
                throw new SetupException(difficulty.displayName() + " is not available yet, please choose Easy",
                        SetupException.Field.DIFFICULTY);
            }

            Set<String> names = new HashSet<>();
            Set<PlayerColor> colors = EnumSet.noneOf(PlayerColor.class);
            for (int i = 0; i < seats.size(); i++) {
                Seat seat = seats.get(i);
                if (seat.name().isEmpty()) {
                    throw new SetupException("Every player needs a name", SetupException.Field.NAME, i);
                }
                String problem = saved && seat.name().length() <= MAX_NAME_LENGTH ? null : PlayerName.problem(seat.name());
                if (problem != null) {
                    throw new SetupException(problem, SetupException.Field.NAME, i);
                }
                if (!names.add(seat.name().toLowerCase(Locale.ROOT))) {
                    throw new SetupException("Two players can't have the same name", SetupException.Field.NAME, i);
                }
                if (seat.color() == null) {
                    throw new SetupException("Every player needs a color", SetupException.Field.COLOR, i);
                }
                if (!colors.add(seat.color())) {
                    throw new SetupException("Each color can be taken only once", SetupException.Field.COLOR, i);
                }
            }
            return new GameConfig(difficulty, new ArrayList<>(seats), powers, blitz, teams);
        }
    }
}
