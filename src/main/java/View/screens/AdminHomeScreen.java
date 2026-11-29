package View.screens;

import Model.QuestionLevel;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Text;
import View.ui.Theme;

import java.util.Map;

/**
 * First screen after the admin signs in: how many questions the bank has
 * per level, and the account buttons. The question wizard (T2.10) opens
 * from here.
 */
public final class AdminHomeScreen extends CardScreen {

    public AdminHomeScreen(String username, Map<QuestionLevel, Integer> counts, Runnable onChangePassword,
                           Runnable onSignOut) {
        super("Sign out", onSignOut, "Admin area", "Signed in as " + username + ".");
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        addRow(Text.label("Question bank: " + total + " questions", Theme.ui(700, 16f), Theme.CHALK));
        addGap(8);
        for (QuestionLevel level : QuestionLevel.values()) {
            addRow(Text.label(level.displayName() + ": " + counts.getOrDefault(level, 0), Theme.ui(500, 15f),
                    Theme.CHALK_DIM));
            addGap(4);
        }
        addGap(6);
        addRow(Text.label("The question wizard comes in the next version.", Theme.ui(500, 14f), Theme.CHALK_FAINT));
        addFooter(new GameButton("Change password", Icon.KEY, GameButton.Variant.SECONDARY).size(46, 14f)
                        .onClick(onChangePassword),
                new GameButton("Sign out", Icon.LOGOUT, GameButton.Variant.GHOST).size(46, 14f).onClick(onSignOut));
        done();
    }
}
