package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.progression.Achievement;
import edu.towson.cosc442.halls7800.quest.Quest;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Pathfinder;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RunCompletionTest {
    @Test
    void recoveringTheRegistrarsDiplomaAndTakingItOutOfTheAtriumWins() {
        FixedFloorSource source = new FixedFloorSource().add("Atrium", "#######", "#<...>#", "#######");
        for (int depth = 1; depth < GameRules.FINAL_DEPTH; depth++) {
            source.add("Hall", "#######", "#<...>#", "#######");
        }
        source.add("Sanctum", "#######", "#<....#", "#######");
        var game = new GameSession(1L, source, "Ada", Difficulty.GRADUATE);
        var east = new MoveCommand(Direction.EAST);
        var west = new MoveCommand(Direction.WEST);
        assertFalse(game.submit(StairsCommand.ascend()).performed());
        assertEquals(GamePhase.PLAYING, game.phase());
        assertEquals(0, game.turn());

        game.changeFloor(GameRules.FINAL_DEPTH);
        Position altar = new Position(2, 1);
        game.floor().setTerrain(altar, Terrain.ALTAR);
        var registrar = new Monster(MonsterType.HOLLOW_REGISTRAR, new Position(3, 1), true);
        game.addMonster(registrar);
        game.killMonster(registrar, game.player());
        assertTrue(game.submit(east).performed());
        assertTrue(game.submit(new PickUpCommand()).performed());
        assertEquals(Quest.State.READY, game.quests().state(Quest.Id.DIPLOMA));
        var diploma = game.player().inventory().ofType(QuestItem.class).get(0);
        int slot = game.player().inventory().indexOf(diploma);
        assertTrue(game.submit(new UseItemCommand(slot)).performed());
        assertEquals(0, game.depth());
        int stepsToExit = game.player().position().x() - 1;
        for (int step = 0; step < stepsToExit; step++) {
            assertTrue(game.submit(west).performed());
        }

        assertTrue(game.submit(StairsCommand.ascend()).performed());
        assertEquals(GamePhase.VICTORY, game.phase());
        assertEquals(Quest.State.COMPLETED, game.quests().state(Quest.Id.DIPLOMA));
        assertTrue(game.achievements().earned().containsAll(Set.of(
                Achievement.COMMENCEMENT, Achievement.DEANS_LIST, Achievement.ACCELERATED,
                Achievement.CLEAN_CODE, Achievement.HELLO_WORLD)));
        assertEquals(1, game.stats().bossesDefeated());
        List<String> finishedRecording = game.recording();
        assertFalse(game.submit(new WaitCommand()).performed());
        assertEquals(finishedRecording, game.recording());
    }

    @Test
    void orientationCanBeCompletedThroughItsActualMap() {
        GameSession game = GameFactory.newTutorial("Ada");
        Position exit = game.floor().exit();
        assertTrue(game.isTutorial());
        assertTrue(game.lastMessage().contains("Orientation"));
        assertFalse(game.submit(StairsCommand.descend()).performed());
        List<Position> path = Pathfinder.findPath(game.floor(), game.player().position(), exit, true,
                p -> game.npcAt(p) != null || game.contents().trapAt(p) != null || game.monsterAt(p) != null);
        assertFalse(path.isEmpty());
        for (Position tile : path) {
            Direction direction = Direction.toward(game.player().position(), tile).orElseThrow();
            if (game.floor().terrainAt(tile) == Terrain.DOOR_CLOSED) {
                assertTrue(game.submit(new MoveCommand(direction)).performed());
            }
            assertTrue(game.submit(new MoveCommand(direction)).performed());
            assertEquals(tile, game.player().position());
        }

        assertEquals(exit, game.player().position());
        assertTrue(game.submit(StairsCommand.descend()).performed());
        assertEquals(GamePhase.VICTORY, game.phase());
        assertEquals(Set.of(Achievement.ORIENTATION), game.achievements().earned());
    }
}
