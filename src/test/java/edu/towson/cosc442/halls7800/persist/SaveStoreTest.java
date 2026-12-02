package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import edu.towson.cosc442.halls7800.progression.Achievement;
import edu.towson.cosc442.halls7800.progression.ScoreCalculator;
import edu.towson.cosc442.halls7800.quest.Quest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveStoreTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void deletingAnUnfinishedRunPreservesTheFinishedReplay() {
        SaveStore store = new SaveStore(temporaryDirectory.resolve("profile"));
        GameSession game = GameFactory.newGame(42, "Ada");
        game.submit(new WaitCommand());
        RunRecord first = RunRecord.of(game);
        game.submit(new WaitCommand());
        RunRecord second = RunRecord.of(game);

        assertFalse(store.hasSavedRun());
        assertTrue(store.loadRun().isEmpty());
        assertTrue(store.loadLastRun().isEmpty());
        store.saveRun(first);
        store.saveRun(second);
        store.saveLastRun(first);
        assertTrue(store.hasSavedRun());
        assertEquals(second, store.loadRun().orElseThrow());
        assertEquals(first, store.loadLastRun().orElseThrow());
        assertFalse(Files.exists(store.directory().resolve(SaveStore.CURRENT_RUN + ".tmp")));

        store.deleteRun();
        store.deleteRun();
        assertFalse(store.hasSavedRun());
        assertTrue(store.loadRun().isEmpty());
        assertEquals(first, store.loadLastRun().orElseThrow());
    }

    @Test
    void progressFilesSurviveAnUnknownAchievementAndMalformedScore() throws IOException {
        SaveStore store = new SaveStore(temporaryDirectory);
        assertTrue(store.loadAchievements().isEmpty());
        assertTrue(store.loadScores().entries().isEmpty());
        Files.writeString(temporaryDirectory.resolve(SaveStore.ACHIEVEMENTS), "FUTURE_ENTRY\nHELLO_WORLD\n");
        assertEquals(Set.of(Achievement.HELLO_WORLD), store.loadAchievements());
        assertEquals(Set.of(Achievement.UNTANGLED),
                store.recordAchievements(Set.of(Achievement.HELLO_WORLD, Achievement.UNTANGLED)));
        assertTrue(store.recordAchievements(Set.of(Achievement.UNTANGLED)).isEmpty());
        assertEquals(Set.of(Achievement.HELLO_WORLD, Achievement.UNTANGLED), store.loadAchievements());

        HighScoreTable scores = new HighScoreTable();
        var score = new HighScoreTable.Entry(120, "Ada", 2, GamePhase.DEAD, Difficulty.FRESHMAN, 20, 42,
                "2026-11-30");
        scores.add(score);
        store.saveScores(scores);
        assertEquals(List.of(score), store.loadScores().entries());
        Files.writeString(temporaryDirectory.resolve(SaveStore.SCORES), score.toLine() + "\n\ninvalid row\n");
        assertEquals(List.of(score), store.loadScores().entries());
    }

    @Test
    void lifetimeStatisticsPersistWinningAndLosingRunsAndExcludeTutorials() {
        SaveStore store = new SaveStore(temporaryDirectory);
        LifetimeStats total = store.loadLifetimeStats();
        assertEquals(0, total.winPercent());
        assertEquals(0, total.averageTurns());
        assertNull(total.mostCommonCause());

        GameSession winner = newRun(Difficulty.GRADUATE);
        winner.changeFloor(1);
        winner.submit(new WaitCommand());
        winner.submit(new WaitCommand());
        winner.player().addExperience(5);
        winner.stats().addGoldCollected(20);
        winner.stats().recordKill(MonsterType.SPAGHETTI_HYDRA);
        winner.stats().recordBoss();
        winner.stats().recordPotion();
        winner.stats().recordScroll();
        Quest survey = winner.quests().get(Quest.Id.CARTOGRAPHY);
        survey.start();
        survey.setProgress(3);
        survey.complete();
        winner.endGame(GamePhase.VICTORY, "Commencement");
        int score = ScoreCalculator.score(winner);
        assertEquals((150 + 10 + 20 + 500 + 300) * 2 + 5000 + 2999, score);
        total.record(winner, score);

        GameSession loser = newRun(Difficulty.FRESHMAN);
        loser.submit(new WaitCommand());
        loser.playerKilled("an angry rat");
        total.record(loser, ScoreCalculator.score(loser));
        GameSession unexplained = newRun(Difficulty.FRESHMAN);
        unexplained.endGame(GamePhase.DEAD, "Lost");
        total.record(unexplained, 0);
        GameSession tutorial = GameFactory.newTutorial("Learner");
        tutorial.endGame(GamePhase.VICTORY, "Finished Orientation");
        assertEquals(0, ScoreCalculator.score(tutorial));
        total.record(tutorial, 0);

        store.saveLifetimeStats(total);
        LifetimeStats loaded = store.loadLifetimeStats();
        assertEquals(3, loaded.runs());
        assertEquals(1, loaded.wins());
        assertEquals(2, loaded.deaths());
        assertEquals(33, loaded.winPercent());
        assertEquals(3, loaded.totalTurns());
        assertEquals(1, loaded.averageTurns());
        assertEquals(1, loaded.totalKills());
        assertEquals(1, loaded.bossesDefeated());
        assertEquals(20, loaded.goldCollected());
        assertEquals(1, loaded.deepestDepth());
        assertEquals(score, loaded.bestScore());
        assertEquals(1, loaded.potionsDrunk());
        assertEquals(1, loaded.scrollsRead());
        assertEquals("an angry rat", loaded.mostCommonCause());
        assertEquals(Map.of("an angry rat", 1, "unknown causes", 1), loaded.causesOfDeath());
        assertEquals(Map.of(Difficulty.FRESHMAN, 2, Difficulty.GRADUATE, 1), loaded.runsByDifficulty());
        assertThrows(UnsupportedOperationException.class, loaded.causesOfDeath()::clear);
        assertThrows(UnsupportedOperationException.class, loaded.runsByDifficulty()::clear);
    }

    @Test
    void malformedLifetimeRowsLeaveOtherCountersReadable() {
        LifetimeStats total = LifetimeStats.parse("""
                invalid row
                =2
                wins=invalid
                future:key=10
                difficulty:Future=9
                runs=5
                totalTurns= 4000000000
                cause:spikes=1
                cause:poison=3
                """);
        assertEquals(5, total.runs());
        assertEquals(0, total.wins());
        assertEquals(4_000_000_000L, total.totalTurns());
        assertEquals(800_000_000L, total.averageTurns());
        assertEquals("poison", total.mostCommonCause());
        assertTrue(total.runsByDifficulty().isEmpty());
    }

    private GameSession newRun(Difficulty difficulty) {
        return new GameSession(41, new FixedFloorSource()
                .add("Atrium", "#####", "#@.>#", "#####")
                .add("Dungeon", "#####", "#<..#", "#####"), "Ada", difficulty);
    }
}
