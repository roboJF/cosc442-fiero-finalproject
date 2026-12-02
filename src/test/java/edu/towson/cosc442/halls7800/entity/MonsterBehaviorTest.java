package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.combat.AttackResult;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MonsterBehaviorTest {
    private static final Position START = new Position(1, 2);
    private static final AttackResult HIT = new AttackResult(true, false, 1, 0, false, false, null);
    private GameSession game;

    @BeforeEach
    void setUp() {
        game = new GameSession(131L, new FixedFloorSource().add("Hall",
                "############", "#..........#", "#@.........#", "#..........#", "############"), "Ada");
    }

    @Test
    void aSleepingRatWakesOnANearbyRollButDoesNotAttackUntilItsNextTurn() {
        Position at = new Position(2, 2);
        Monster rat = add(MonsterType.GIANT_RAT, at, true);
        game.setRng(RandomStream.AI, new ScriptedRng(60, 59));
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 0, 2, 0));
        int hp = game.player().hp();

        MonsterAi.takeTurn(rat, game);
        assertEquals(Monster.State.SLEEPING, rat.state());
        MonsterAi.takeTurn(rat, game);
        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(START, rat.lastKnownPlayerPosition());
        assertEquals(hp, game.player().hp());
        MonsterAi.takeTurn(rat, game);
        assertTrue(game.player().hp() < hp);
        assertEquals(at, rat.position());
    }

    @Test
    void huntersOpenADoorToReachTheLastKnownPositionAndThenGiveUp() {
        game = new GameSession(131L, new FixedFloorSource().add("Hall",
                "###########", "#@.+......#", "###########"), "Ada");
        Position door = new Position(3, 1);
        Position at = new Position(4, 1);
        Monster rat = add(MonsterType.GIANT_RAT, at, false);
        rat.alert();
        rat.setLastKnownPlayerPosition(new Position(2, 1));
        assertFalse(MonsterAi.canSee(rat, game.player(), game.floor()));

        MonsterAi.takeTurn(rat, game);
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(door));
        assertEquals(at, rat.position());
        MonsterAi.takeTurn(rat, game);
        assertEquals(door, rat.position());

        game.floor().setTerrain(new Position(2, 1), Terrain.WALL);
        rat.setLastKnownPlayerPosition(door);
        MonsterAi.takeTurn(rat, game);
        assertEquals(Monster.State.WANDERING, rat.state());
        assertNull(rat.lastKnownPlayerPosition());
    }

    @Test
    void aWoundedSpriteRetreatsUntilItRecovers() {
        Monster sprite = add(MonsterType.SYNTAX_ERROR_SPRITE, new Position(3, 2), false);
        sprite.alert();
        sprite.takeDamage(sprite.maxHp() - 2);
        int distance = sprite.position().distanceTo(START);

        MonsterAi.takeTurn(sprite, game);
        assertEquals(Monster.State.FLEEING, sprite.state());
        assertTrue(sprite.position().distanceTo(START) > distance);
        sprite.heal(sprite.maxHp());
        MonsterAi.takeTurn(sprite, game);
        assertEquals(Monster.State.HUNTING, sprite.state());
    }

    @Test
    void aRangedMonsterCanDamageThePlayerWithoutMoving() {
        Position at = new Position(5, 2);
        Monster bolter = add(MonsterType.RECURSIVE_BOLTER, at, false);
        bolter.alert();
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 0, 2, 0));
        int hp = game.player().hp();

        MonsterAi.takeTurn(bolter, game);
        assertEquals(at, bolter.position());
        assertTrue(game.player().hp() < hp);
    }

    @Test
    void aConfusedMonsterCanStumbleBeforeReturningToItsPursuit() {
        Position at = new Position(4, 2);
        Monster rat = add(MonsterType.GIANT_RAT, at, false);
        rat.alert();
        rat.applyEffect(EffectType.CONFUSED, 4, 0);
        game.setRng(RandomStream.AI, new ScriptedRng(0, 0, 99));

        MonsterAi.takeTurn(rat, game);
        assertEquals(at.step(Direction.NORTH), rat.position());
        MonsterAi.takeTurn(rat, game);
        assertTrue(rat.position().distanceTo(START) < at.distanceTo(START));
    }

    @Test
    void aThiefStealsOnceAndDropsTheStolenGoldOnDefeat() {
        Monster thief = add(MonsterType.SESSION_HIJACKER, new Position(2, 2), false);
        game.player().addGold(50);
        int startingGold = game.player().gold();
        MonsterAbilities.afterHittingPlayer(game, thief, AttackResult.miss());
        assertEquals(startingGold, game.player().gold());

        MonsterAbilities.afterHittingPlayer(game, thief, HIT);
        MonsterAbilities.afterHittingPlayer(game, thief, HIT);
        assertEquals(startingGold - 15, game.player().gold());
        assertEquals(15, thief.stolenGold());
        assertEquals(Monster.State.FLEEING, thief.state());
        game.killMonster(thief, null);
        assertTrue(game.submit(new MoveCommand(Direction.EAST)).performed());
        assertEquals(startingGold, game.player().gold());
        assertTrue(game.itemsAt(thief.position()).stream().noneMatch(Gold.class::isInstance));
    }

    @Test
    void anOozeSplitsOnlyAfterTakingDamageAndTheChildRetainsItsGeneration() {
        Monster ooze = add(MonsterType.MEMORY_LEAK_OOZE, new Position(4, 2), false);
        MonsterAbilities.afterHit(game, ooze, AttackResult.miss());
        assertEquals(List.of(ooze), game.monsters());
        ooze.takeDamage(2);
        MonsterAbilities.afterHit(game, ooze, HIT);
        assertEquals(2, game.monsters().size());
        Monster child = game.monsters().stream().filter(monster -> monster != ooze).findFirst().orElseThrow();
        assertEquals(8, ooze.hp());
        assertEquals(8, child.hp());
        assertEquals(1, ooze.generation());
        assertEquals(1, child.generation());
        assertEquals(Monster.State.HUNTING, child.state());
        assertTrue(child.position().isAdjacentTo(ooze.position()));
    }

    @Test
    void registrarPhaseTransitionsSummonTeleportAndHasteExactlyOnce() {
        Position initial = new Position(4, 2);
        Monster registrar = add(MonsterType.HOLLOW_REGISTRAR, initial, false);
        registrar.takeDamage(registrar.maxHp() - 40);

        BossAi.checkPhases(registrar, game);

        assertEquals(3, registrar.bossPhase());
        assertTrue(registrar.effects().has(EffectType.HASTED));
        assertNotEquals(initial, registrar.position());
        assertTrue(registrar.position().distanceTo(START) >= 6);
        assertEquals(4L, game.monsters().stream().filter(m -> m.type() == MonsterType.REGISTRATION_HOLD).count());
        BossAi.checkPhases(registrar, game);
        assertEquals(5, game.monsters().size());
    }

    private Monster add(MonsterType type, Position position, boolean asleep) {
        Monster monster = new Monster(type, position, asleep);
        game.addMonster(monster);
        return monster;
    }
}
