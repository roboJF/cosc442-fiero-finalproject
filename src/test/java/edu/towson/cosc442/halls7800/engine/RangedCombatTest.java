package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RangedCombatTest {
    private static final Position NEAR = new Position(4, 1);
    private static final Position FAR = new Position(6, 1);
    private GameSession game;

    @BeforeEach
    void setUp() {
        game = new GameSession(14L, new FixedFloorSource()
                .add("Hall", "#############", "#@..........#", "#############"), "Ada");
    }

    @Test
    void throwingSelectsTheNearestVisibleMonsterAndLeavesOneReusableDart() {
        var far = targetAt(FAR);
        var near = targetAt(NEAR);
        near.applyEffect(EffectType.STUNNED, 5, 0);
        var darts = new ThrownWeapon(ThrownWeapon.Kind.DART, 2);
        var throwing = new ThrowCommand(add(darts));

        assertTrue(game.submit(throwing).performed());

        assertEquals(1, darts.quantity());
        assertEquals(1, game.turn());
        assertTrue(near.hp() < near.maxHp());
        assertEquals(far.maxHp(), far.hp());
        assertEquals(List.of(ThrownWeapon.Kind.DART),
                game.itemsAt(NEAR).stream().map(item -> ((ThrownWeapon) item).kind()).toList());
        assertEquals(1, game.itemsAt(NEAR).get(0).quantity());
        assertTrue(game.itemsAt(FAR).isEmpty());
        assertTrue(game.recording().contains(throwing.encode()));
    }

    @Test
    void aClosedDoorBlocksTheThrowAndTheWandWithoutUsingResources() {
        targetAt(NEAR);
        var darts = new ThrownWeapon(ThrownWeapon.Kind.DART, 2);
        var wand = new Wand(Wand.Kind.THROTTLING, 1);
        var throwing = new ThrowCommand(add(darts));
        var zapping = new UseItemCommand(add(wand));
        game.floor().setTerrain(new Position(2, 1), Terrain.DOOR_CLOSED);
        game.refreshVisibility();

        assertFalse(game.submit(new ThrowCommand(-1)).performed());
        assertFalse(game.submit(new ThrowCommand(0)).performed());
        assertFalse(game.submit(throwing).performed());
        assertFalse(game.submit(zapping).performed());
        assertEquals(2, darts.quantity());
        assertEquals(1, wand.charges());
        assertEquals(0, game.turn());
    }

    @Test
    void fireboltIgnitesGrassAndDamagesItsTarget() {
        var target = new Monster(MonsterType.STACK_OVERFLOW_CONSTRUCT, NEAR, false);
        game.addMonster(target);
        target.applyEffect(EffectType.STUNNED, 5, 0);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 0, 0, 0));
        game.floor().setTerrain(NEAR, Terrain.TALL_GRASS);
        var wand = new Wand(Wand.Kind.FIREBOLT, 2);

        assertTrue(game.submit(new UseItemCommand(add(wand))).performed());
        assertEquals(1, wand.charges());
        assertTrue(game.burningTiles().containsKey(NEAR));
        assertTrue(target.hp() < target.maxHp());
        assertTrue(target.effects().has(EffectType.BURNING));
    }

    @Test
    void throttlingSlowsAndAlertsTheTargetAndAnEmptyWandSputters() {
        var rat = targetAt(NEAR);
        var wand = new Wand(Wand.Kind.THROTTLING, 1);
        var zapping = new UseItemCommand(add(wand));

        assertTrue(game.submit(zapping).performed());
        assertTrue(rat.effects().has(EffectType.SLOWED));
        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(game.player().position(), rat.lastKnownPlayerPosition());
        assertEquals(0, wand.charges());
        assertTrue(game.submit(zapping).message().contains("no charges"));
        assertEquals(2, game.turn());
    }

    @Test
    void interruptsStunsTheTargetAndAChargeReturnsOnlyAfterSixtyTurns() {
        var rat = targetAt(NEAR);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 0, 0, 0));
        var wand = new Wand(Wand.Kind.INTERRUPTS, 1);
        assertTrue(game.submit(new UseItemCommand(add(wand))).performed());
        assertTrue(rat.effects().has(EffectType.STUNNED));
        assertEquals(NEAR, rat.position());
        game.killMonster(rat, null);

        for (int turn = 1; turn < Wand.RECHARGE_TURNS - 1; turn++) {
            game.submit(new WaitCommand());
        }
        assertEquals(0, wand.charges());
        game.submit(new WaitCommand());
        assertEquals(1, wand.charges());
        game.submit(new WaitCommand());
        assertEquals(1, wand.charges());
    }

    private Monster targetAt(Position position) {
        var rat = new Monster(MonsterType.GIANT_RAT, position, false);
        game.addMonster(rat);
        return rat;
    }

    private int add(Item item) {
        var pack = game.player().inventory();
        assertTrue(pack.add(item));
        return pack.indexOf(item);
    }
}
