package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CompanionAiTest {
    private GameSession game;
    private Companion doc;

    @BeforeEach
    void setUp() {
        game = new GameSession(36L, new FixedFloorSource()
                .add("Atrium", "###########", "#<........#", "###########")
                .add("Hall", "###########", "#<........#", "###########"), "Ada");
        game.changeFloor(1);
        assertTrue(game.recruitCompanion());
        doc = game.companion();
    }

    @Test
    void docIgnoresDistantSleepingMonstersButAttacksAnAwakeThreat() {
        var rat = new Monster(MonsterType.GIANT_RAT, new Position(4, 1), true);
        game.addMonster(rat);
        Position start = doc.position();
        CompanionAi.takeTurn(doc, game);
        assertEquals(start, doc.position());
        assertTrue(rat.isAsleep());

        rat.alert();
        CompanionAi.takeTurn(doc, game);
        assertEquals(new Position(3, 1), doc.position());
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 0, 1, 0));
        CompanionAi.takeTurn(doc, game);
        assertTrue(rat.hp() < rat.maxHp());
    }

    @Test
    void docOpensDoorsToFollowThePlayerWhenTooHurtToChase() {
        doc.setPosition(new Position(5, 1));
        doc.takeDamage(doc.maxHp() - 1);
        var rat = new Monster(MonsterType.GIANT_RAT, new Position(7, 1), false);
        game.addMonster(rat);
        rat.alert();
        Position door = new Position(4, 1);
        game.floor().setTerrain(door, Terrain.DOOR_CLOSED);

        CompanionAi.takeTurn(doc, game);
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(door));
        assertEquals(new Position(5, 1), doc.position());
        CompanionAi.takeTurn(doc, game);
        assertEquals(door, doc.position());
        assertEquals(rat.maxHp(), rat.hp());
    }

    @Test
    void aKnockedOutCompanionRestsUntilThePlayerReturnsToTheAtrium() {
        doc.takeDamage(doc.maxHp() - 1);
        doc.applyEffect(EffectType.POISONED, 3, 2);
        CompanionAi.takeTurn(doc, game);
        assertNull(game.companion());
        assertTrue(game.isCompanionResting());
        assertFalse(game.recruitCompanion());

        game.changeFloor(0);
        assertNotNull(game.companion());
        assertFalse(game.isCompanionResting());
        assertTrue(game.companion().isAlive());
        assertTrue(game.companion().position().isAdjacentTo(game.player().position()));
    }
}
