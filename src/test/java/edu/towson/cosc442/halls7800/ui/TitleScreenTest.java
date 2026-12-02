package edu.towson.cosc442.halls7800.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.persist.HighScoreTable;
import edu.towson.cosc442.halls7800.persist.LifetimeStats;
import edu.towson.cosc442.halls7800.progression.Achievement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import org.junit.jupiter.api.Test;

class TitleScreenTest {
    @Test
    void newGameTrimsTheNameAndUsesTheSelectedDifficulty() {
        var actions = new RecordedActions();
        var title = screen(actions, "", false, 0);
        title.keyPressed(KeyCode.BACK_SPACE);
        title.keyTyped("");
        for (String character : List.of(" ", "A", "d", "@", "a", " ", "-")) {
            title.keyTyped(character);
        }
        title.keyPressed(KeyCode.BACK_SPACE);
        title.keyPressed(KeyCode.RIGHT);
        title.keyPressed(KeyCode.RIGHT);
        title.keyPressed(KeyCode.LEFT);
        title.keyPressed(KeyCode.ENTER);

        assertEquals(List.of("new:Ada:UNDERGRADUATE"), actions.chosen);
    }

    @Test
    void menuWrapsAndTutorialUsesTheDefaultNameForBlankInput() {
        var actions = new RecordedActions();
        var title = screen(actions, " ", false, 0);
        title.keyPressed(KeyCode.UP);
        title.keyPressed(KeyCode.ENTER);
        title.keyPressed(KeyCode.DOWN);
        title.keyPressed(KeyCode.DOWN);
        title.keyPressed(KeyCode.ENTER);

        assertEquals(List.of("quit", "tutorial:Adventurer"), actions.chosen);
    }

    @Test
    void continueIsSelectedWhenASaveExistsAndUnavailableWithoutIt() {
        var actions = new RecordedActions();
        var title = screen(actions, "Ada", true, 0);
        title.keyPressed(KeyCode.ENTER);
        assertEquals(List.of("continue"), actions.chosen);

        var noSave = screen(actions, "Ada", false, 0);
        noSave.keyPressed(KeyCode.DOWN);
        noSave.keyPressed(KeyCode.DOWN);
        noSave.keyPressed(KeyCode.ENTER);
        assertEquals(List.of("continue"), actions.chosen);
    }

    @Test
    void scoreAchievementAndStatisticsPanelsConsumeKeysUntilDismissed() {
        var actions = new RecordedActions();
        var title = screen(actions, "Ada", true, 1);
        Pane root = (Pane) title.root();
        root.resize(1280, 800);

        title.keyPressed(KeyCode.DOWN);
        title.keyTyped("X");
        assertTrue(actions.chosen.isEmpty());
        title.keyPressed(KeyCode.SPACE);
        title.keyPressed(KeyCode.DOWN);
        title.keyPressed(KeyCode.ENTER);
        title.keyPressed(KeyCode.ESCAPE);
        title.keyPressed(KeyCode.DOWN);
        title.keyPressed(KeyCode.ENTER);
        title.keyTyped("Q");
        title.keyPressed(KeyCode.ESCAPE);
        title.keyPressed(KeyCode.DOWN);
        title.keyPressed(KeyCode.ENTER);
        title.keyPressed(KeyCode.ESCAPE);

        assertTrue(actions.chosen.isEmpty());
        for (int i = 0; i < 5; i++) {
            title.keyPressed(KeyCode.UP);
        }
        title.keyPressed(KeyCode.ENTER);
        assertEquals(List.of("new:Ada:FRESHMAN"), actions.chosen);
    }

    private static TitleScreen screen(RecordedActions actions, String name, boolean hasSave, int rank) {
        HighScoreTable table = new HighScoreTable();
        if (rank > 0) {
            table.add(new HighScoreTable.Entry(7800, "Ada", 10, GamePhase.VICTORY, Difficulty.FRESHMAN, 15, 42,
                    "2026-11-30"));
        }
        return new TitleScreen(actions, name, Difficulty.FRESHMAN, hasSave, table,
                Set.of(Achievement.COMMENCEMENT), new LifetimeStats(), rank, null);
    }

    private static final class RecordedActions implements TitleScreen.Actions {
        private final List<String> chosen = new ArrayList<>();

        @Override
        public void newGame(String name, Difficulty difficulty) {
            chosen.add("new:" + name + ":" + difficulty);
        }

        @Override
        public void tutorial(String name) {
            chosen.add("tutorial:" + name);
        }

        @Override
        public void continueGame() {
            chosen.add("continue");
        }

        @Override
        public void quit() {
            chosen.add("quit");
        }
    }
}
