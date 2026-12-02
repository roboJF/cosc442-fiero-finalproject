package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FloorInteractionsTest {
    private static final Position START = new Position(2, 2);
    private static final Position EAST = new Position(3, 2);
    private static final Position WEST = new Position(1, 2);
    private static final Position NORTH = new Position(2, 1);
    private GameSession game;

    @BeforeEach
    void setUp() {
        game = new GameSession(54L, new FixedFloorSource()
                .add("Hall", "#############", "#...........#", "#.@.........#", "#...........#",
                        "#############"), "Ada");
    }

    @Test
    void searchRevealsAHiddenDoorAndTrapOnlyWhenTheRollPasses() {
        game.floor().setTerrain(NORTH, Terrain.SECRET_DOOR);
        var trap = new Trap(Trap.Type.SNARE, true);
        game.contents().addTrap(EAST, trap);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(35, 50, 34, 49));

        assertTrue(game.submit(new SearchCommand()).message().contains("find nothing"));
        assertEquals(Terrain.SECRET_DOOR, game.floor().terrainAt(NORTH));
        assertTrue(trap.isHidden());
        assertTrue(game.submit(new SearchCommand()).performed());
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(NORTH));
        assertFalse(trap.isHidden());
        assertEquals(2, game.turn());
    }

    @Test
    void openingAndClosingDoorsRespectsAmbiguityAndOccupants() {
        var close = CloseDoorCommand.nearest();
        assertFalse(game.submit(close).performed());
        game.floor().setTerrain(EAST, Terrain.DOOR_OPEN);
        game.floor().setTerrain(WEST, Terrain.DOOR_OPEN);
        assertFalse(game.submit(close).performed());
        assertFalse(game.submit(new CloseDoorCommand(Direction.NORTH)).performed());

        var rat = new Monster(MonsterType.GIANT_RAT, EAST, true);
        game.addMonster(rat);
        var closeEast = new CloseDoorCommand(Direction.EAST);
        assertFalse(game.submit(closeEast).performed());
        assertEquals(0, game.turn());
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
        game.killMonster(rat, null);
        assertTrue(game.submit(closeEast).performed());
        assertTrue(game.submit(close).performed());
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(EAST));
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(WEST));
        assertTrue(game.submit(new MoveCommand(Direction.EAST)).performed());
        assertEquals(START, game.player().position());
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
    }

    @Test
    void fireSpreadsOrthogonallyThenBurnedGrassBecomesFloor() {
        Position diagonal = new Position(3, 1);
        game.floor().setTerrain(START, Terrain.TALL_GRASS);
        game.floor().setTerrain(EAST, Terrain.TALL_GRASS);
        game.floor().setTerrain(diagonal, Terrain.TALL_GRASS);
        game.floor().setTerrain(WEST, Terrain.WATER);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(0, 99, 99, 99));
        assertFalse(Hazards.ignite(game, WEST));
        assertTrue(Hazards.ignite(game, START));
        assertFalse(Hazards.ignite(game, START));

        Hazards.tick(game);
        assertEquals(Hazards.FIRE_DURATION - 1, game.burningTiles().get(START));
        assertEquals(Hazards.FIRE_DURATION, game.burningTiles().get(EAST));
        assertFalse(game.burningTiles().containsKey(diagonal));
        assertTrue(game.player().effects().has(EffectType.BURNING));
        for (int i = 1; i < Hazards.FIRE_DURATION; i++) {
            Hazards.tick(game);
        }
        assertEquals(Terrain.FLOOR, game.floor().terrainAt(START));
        assertFalse(game.burningTiles().containsKey(START));
        assertEquals(Terrain.WATER, game.floor().terrainAt(WEST));
    }

    @Test
    void steppingIntoWaterPutsOutFireAndCostsMoreTime() {
        game.floor().setTerrain(EAST, Terrain.WATER);
        game.player().applyEffect(EffectType.BURNING, 5, 2);
        int base = game.player().actionCost();

        assertEquals(base + GameRules.WATER_EXTRA_COST, game.submit(new MoveCommand(Direction.EAST)).timeCost());
        assertEquals(EAST, game.player().position());
        assertTrue(game.player().effects().has(EffectType.WET));
        assertFalse(game.player().effects().has(EffectType.BURNING));
    }

    @Test
    void aTeleporterNeverArrivesOnAnOccupiedOrTrappedTile() {
        game.contents().addTrap(EAST, new Trap(Trap.Type.TELEPORTER, true));
        Position occupied = new Position(10, 2);
        game.addMonster(new Monster(MonsterType.TRAINING_DUMMY, occupied, false));
        for (Position tile : List.of(new Position(10, 1), new Position(10, 3))) {
            game.contents().addTrap(tile, new Trap(Trap.Type.SNARE, true));
        }
        assertTrue(game.submit(new MoveCommand(Direction.EAST)).performed());
        Position destination = game.player().position();
        assertTrue(destination.distanceTo(EAST) > 6);
        assertNotEquals(occupied, destination);
        assertNull(game.contents().trapAt(destination));
        assertEquals(1, game.stats().trapsTriggered());
    }

    @Test
    void poisonAndFlameTrapsApplyEffectsAndTheAlarmWakesSleepingMonsters() {
        var rat = new Monster(MonsterType.GIANT_RAT, new Position(9, 2), true);
        game.addMonster(rat);
        Traps.trigger(game, new Trap(Trap.Type.POISON_NEEDLE, true));
        assertTrue(game.player().effects().has(EffectType.POISONED));
        game.floor().setTerrain(EAST, Terrain.TALL_GRASS);
        Traps.trigger(game, new Trap(Trap.Type.FLAME_VENT, true));
        assertTrue(game.player().effects().has(EffectType.BURNING));
        assertTrue(game.burningTiles().containsKey(EAST));
        Traps.trigger(game, new Trap(Trap.Type.ALARM, true));
        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(START, rat.lastKnownPlayerPosition());
        assertEquals(3, game.stats().trapsTriggered());
    }

    @Test
    void examineShowsLiveInformationOnlyForVisibleTiles() {
        var trap = new Trap(Trap.Type.SPIKE, true);
        game.contents().addTrap(EAST, trap);
        game.placeItem(EAST, new Gold(5));
        game.contents().addFire(EAST, 2);
        game.contents().addNpc(new Npc(Npc.Role.SCRIBE, EAST));
        game.addMonster(new Monster(MonsterType.SESSION_HIJACKER, NORTH, true));
        game.player().applyEffect(EffectType.SHIELDED, 8, 5);
        assertTrue(Examiner.describe(game, START).contains("shielded"));
        assertTrue(Examiner.describe(game, NORTH).contains("steals gold"));
        assertTrue(Examiner.describe(game, EAST).contains("Scribe Irani"));
        assertTrue(Examiner.describe(game, EAST).contains("Flames are burning"));
        assertTrue(Examiner.describe(game, EAST).contains("5 gold"));
        assertFalse(Examiner.describe(game, EAST).contains("spike trap"));
        trap.reveal();
        assertTrue(Examiner.describe(game, EAST).contains("spike trap"));

        game.floor().updateVisibility(List.of(START));
        String remembered = Examiner.describe(game, EAST);
        assertTrue(remembered.contains("remember"));
        assertTrue(remembered.contains("floor"));
        assertFalse(remembered.contains("Scribe"));
        assertFalse(remembered.contains("Flames"));
        assertFalse(remembered.contains("gold"));
        assertFalse(remembered.contains("spike trap"));
        assertEquals("You haven't seen that spot.", Examiner.describe(game, new Position(-1, -1)));
        assertEquals(0, game.turn());
        assertTrue(game.recording().isEmpty());
    }
}
