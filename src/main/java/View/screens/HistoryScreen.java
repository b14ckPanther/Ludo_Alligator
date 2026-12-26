package View.screens;

import Model.Difficulty;
import Model.GameRecord;
import View.ui.Anim;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.SmoothScroll;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * All saved games, newest first, with the date, difficulty, finishing order
 * and duration of each one (P-HIS-1). Rows that couldn't be read were already
 * skipped by the repository, so the rest is still shown (REL-2).
 *
 * <p>It stands in the same night room as the admin screens, on one glass
 * card: a header with the filter, four numbers that count up, and the games
 * as strips of glass. Only the strips that can be seen are painted, so ten
 * thousand games open as fast as ten (PER-3).
 */
public final class HistoryScreen extends NightScreen {
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);
    /** The day in the language of the player. */
    static String day(java.time.LocalDateTime when) {
        return View.ui.Words.rightToLeft() ? DAY.withLocale(View.ui.Settings.language().locale()).format(when) : DAY.format(when);
    }

    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private final List<GameRecord> all;
    private List<GameRecord> shown = List.of();
    private final Segmented<Optional<Difficulty>> filter;
    private final HistoryStrips list = new HistoryStrips();
    private final JScrollPane scroll = Text.scroll(list);
    private final HistoryStatusLine status = new HistoryStatusLine();
    private final HistoryTile played = new HistoryTile("GAMES PLAYED", Icon.DICE, Theme.CHALK);
    private final HistoryTile average = new HistoryTile("AVERAGE LENGTH", Icon.CLOCK, new Color(0x6FC8E8));
    private final HistoryTile most = new HistoryTile("MOST WINS", Icon.CROWN, Theme.GOLD);
    private final HistoryTile fastest = new HistoryTile("FASTEST GAME", Icon.FLAG, Theme.SUCCESS);
    private Anim.Tween counting;

    /**
     * @param records saved games, newest first
     * @param onBack  goes back to Home
     */
    public HistoryScreen(List<GameRecord> records, Runnable onBack) {
        super("Back", Icon.BACK, onBack, true);
        this.all = records;
        List<Optional<Difficulty>> options = new ArrayList<>();
        options.add(Optional.empty());
        for (Difficulty d : Difficulty.values()) {
            options.add(Optional.of(d));
        }
        filter = new Segmented<>(options, o -> o.map(Difficulty::displayName).orElse("All"), Optional.empty());
        filter.accent(o -> o.map(HistoryScreen::levelColor).orElse(Theme.CHALK));
        filter.setPreferredSize(new Dimension(360, 42));
        filter.getAccessibleContext().setAccessibleName(Words.say("Filter by difficulty"));
        filter.onChange(this::show);

        JPanel card = card();
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 12));
        card.add(top(), BorderLayout.NORTH);
        card.add(new FadingList(scroll), BorderLayout.CENTER);
        SmoothScroll.install(scroll);
        bindPage("PAGE_UP", -1);
        bindPage("PAGE_DOWN", 1);
        show(Optional.empty());
    }

    private JComponent top() {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        // the glass header: the title on the left, the filter on the right
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        header.add(new HistoryTitle(), BorderLayout.CENTER);
        JPanel filterWrap = new JPanel(new GridBagLayout());
        filterWrap.setOpaque(false);
        filterWrap.add(filter);
        header.add(filterWrap, BorderLayout.EAST);
        addPart(top, header, 16);

        JPanel tiles = new JPanel(new GridLayout(1, 4, 12, 0));
        tiles.setOpaque(false);
        tiles.add(played);
        tiles.add(average);
        tiles.add(most);
        tiles.add(fastest);
        tiles.setPreferredSize(new Dimension(400, HistoryTile.HEIGHT));
        addPart(top, tiles, 14);
        addPart(top, status, 0);
        return top;
    }

    private static void addPart(JPanel box, JComponent part, int gapAfter) {
        part.setAlignmentX(LEFT_ALIGNMENT);
        part.setMaximumSize(new Dimension(Integer.MAX_VALUE, part.getPreferredSize().height));
        box.add(part);
        if (gapAfter > 0) {
            box.add(Box.createVerticalStrut(gapAfter));
        }
    }

    private void bindPage(String key, int direction) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JScrollBar bar = scroll.getVerticalScrollBar();
                bar.setValue(bar.getValue() + direction * Math.max(60, bar.getVisibleAmount() - 60));
            }
        });
    }

    /** Fills the numbers and the list for the chosen difficulty (empty = all). */
    private void show(Optional<Difficulty> chosen) {
        shown = chosen.isEmpty() ? all : all.stream().filter(r -> r.difficulty() == chosen.get()).toList();
        HistoryStats stats = HistoryStats.of(shown);
        played.set(stats.games(), HistoryScreen::count, null);
        average.set(stats.games() == 0 ? -1 : stats.average(), Theme::formatDuration, null);
        fastest.set(stats.fastest(), Theme::formatDuration, null);
        if (stats.topWinner() == null) {
            most.set(-1, String::valueOf, null);
        } else {
            most.setName(stats.topWinner(), stats.winnerColor(), stats.topWins());
        }
        String summary = statusText(shown.size(), all.size(), chosen);
        status.say(summary);
        list.show(shown, all.isEmpty(), chosen, summary);
        scroll.getVerticalScrollBar().setValue(0);
        countUp();
    }

    /** The line over the list: how many games are shown. */
    static String statusText(int shownCount, int allCount, Optional<Difficulty> chosen) {
        if (allCount == 0) {
            return "No games saved yet";
        }
        if (chosen.isEmpty()) {
            return allCount == 1 ? "Showing the only game" : "Showing all " + count(allCount) + " games";
        }
        String name = chosen.get().displayName().toLowerCase(Locale.ROOT);
        if (shownCount == 0) {
            return "No " + name + " games out of " + count(allCount);
        }
        return "Showing " + count(shownCount) + " " + name + (shownCount == 1 ? " game" : " games") + " of " + count(allCount);
    }

    /** The numbers count up from 0, unless motion is reduced. */
    private void countUp() {
        if (counting != null) {
            counting.cancel();
        }
        HistoryTile[] tiles = {played, average, most, fastest};
        if (Anim.reducedMotion() || !isShowing()) {
            for (HistoryTile t : tiles) {
                t.progress(1);
            }
            return;
        }
        counting = Anim.run(720, Anim.Ease.OUT_CUBIC, t -> {
            for (HistoryTile tile : tiles) {
                tile.progress(t);
            }
        });
    }

    @Override
    protected Rectangle cardPlace(int w, int h) {
        return placeUnderHeader(w, h, 1240, 0);
    }

    @Override
    public void ahead(Graphics2D g) {
        super.ahead(g);
        for (HistoryTile t : new HistoryTile[]{played, average, most, fastest}) {
            t.paintComponent(g);
        }
    }

    @Override
    public void onShow() {
        super.onShow();
        if (!Anim.reducedMotion()) {
            for (HistoryTile t : new HistoryTile[]{played, average, most, fastest}) {
                t.progress(0);
            }
            Anim.delay(140, this::countUp);
        }
        focusFirst(list);
    }

    // ------------------------------------------------------------ for the tests

    /** How many games the list holds now. */
    int rowCount() {
        return shown.size();
    }

    /** What a screen reader says for the game in row i. */
    String rowName(int i) {
        return describe(shown.get(i));
    }

    /** The number on a tile, as it is shown when the count is done. */
    String tileText(int tile) {
        return new HistoryTile[]{played, average, most, fastest}[tile].finalText();
    }

    String statusLine() {
        return status.text();
    }

    void filterBy(Optional<Difficulty> chosen) {
        filter.setValue(chosen);
    }

    JComponent listComponent() {
        return list;
    }

    JScrollPane scrollPane() {
        return scroll;
    }

    // ------------------------------------------------------------ helpers

    /** A number with a comma every three digits: 10,000. */
    static String count(long n) {
        return String.format(Locale.ENGLISH, "%,d", n);
    }

    static Color levelColor(Difficulty d) {
        return switch (d) {
            case EASY -> Theme.LEVEL_EASY;
            case MEDIUM -> Theme.LEVEL_MEDIUM;
            case HARD -> Theme.LEVEL_HARD;
        };
    }

    static String ordinal(int place) {
        return switch (place) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> place + "th";
        };
    }

    /** One game in words: the number, the winner first (as before), then when, the level, the length and the others. */
    static String describe(GameRecord r) {
        StringBuilder s = new StringBuilder("Game " + r.id() + ", won by " + r.places().get(0));
        if (r.computers().get(0)) {
            s.append(" (computer)");
        }
        s.append(". ").append(day(r.endedAt())).append(' ').append(TIME.format(r.endedAt()))
                .append(", ").append(r.difficulty().displayName())
                .append(", ").append(Theme.formatDuration(r.durationSeconds()));
        for (int i = 1; i < r.places().size(); i++) {
            s.append(", ").append(ordinal(i + 1)).append(' ').append(r.places().get(i));
            if (r.computers().get(i)) {
                s.append(" (computer)");
            }
        }
        return s.toString();
    }

    // ------------------------------------------------------------ one strip
}
