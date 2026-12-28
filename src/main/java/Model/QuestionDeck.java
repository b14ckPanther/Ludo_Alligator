package Model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Draws the questions for one game (P-QUE-1, P-QUE-2).
 *
 * <p>A question is picked at random from the square's level and is not asked
 * again in this game until every question of that level was asked; then the
 * level starts over.
 *
 * <p>The deck reads the bank again on every draw, so a question the admin
 * adds or edits is used from the next draw (A-QM-7). Only the drawn question
 * leaves the deck, never the whole bank (SEC-3).
 */
public final class QuestionDeck {
    private final Supplier<List<Question>> bank;
    private final Random random;
    private final Map<QuestionLevel, Set<Integer>> asked = new EnumMap<>(QuestionLevel.class);

    /** @param bank gives the current questions of the bank every time it is called */
    public QuestionDeck(Supplier<List<Question>> bank, Random random) {
        this.bank = bank;
        this.random = random;
        for (QuestionLevel level : QuestionLevel.values()) {
            asked.put(level, new HashSet<>());
        }
    }

    /** A random question of this level, or empty if the bank has none of it. */
    public Optional<Question> draw(QuestionLevel level) {
        Trace.here();
        List<Question> ofLevel = new ArrayList<>();
        for (Question q : bank.get()) {
            if (q.level() == level) {
                ofLevel.add(q);
            }
        }
        if (ofLevel.isEmpty()) {
            return Optional.empty();
        }
        Set<Integer> done = asked.get(level);
        List<Question> fresh = new ArrayList<>();
        for (Question q : ofLevel) {
            if (!done.contains(q.id())) {
                fresh.add(q);
            }
        }
        if (fresh.isEmpty()) {
            // every question of this level was asked: start the level over
            done.clear();
            fresh = ofLevel;
        }
        Question picked = fresh.get(random.nextInt(fresh.size()));
        done.add(picked.id());
        return Optional.of(picked);
    }

    /** The numbers of the questions asked so far, by level (for a saved game). */
    Map<QuestionLevel, Set<Integer>> asked() {
        Map<QuestionLevel, Set<Integer>> copy = new EnumMap<>(QuestionLevel.class);
        asked.forEach((level, ids) -> copy.put(level, Set.copyOf(ids)));
        return copy;
    }

    /** A saved game goes on: these questions were already asked in it. */
    void setAsked(Map<QuestionLevel, Set<Integer>> before) {
        before.forEach((level, ids) -> asked.get(level).addAll(ids));
    }

    /** The question with this number, or another one of the level if the admin deleted it meanwhile. */
    Optional<Question> find(int id, QuestionLevel level) {
        Optional<Question> same = bank.get().stream().filter(q -> q.id() == id && q.level() == level).findFirst();
        return same.isPresent() ? same : draw(level);
    }

    /** How many questions of this level were asked since the level last started over. */
    public int askedCount(QuestionLevel level) {
        return asked.get(level).size();
    }
}
