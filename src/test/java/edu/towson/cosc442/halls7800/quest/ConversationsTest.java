package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.progression.Achievement;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConversationsTest {
    private static final Position RESIDENT = new Position(4, 3);
    private GameSession game;

    @BeforeEach
    void setUp() {
        var source = new FixedFloorSource()
                .add("Atrium", "#########", "#@......#", "#.......#", "#.......#",
                        "#.......#", "#.......#", "#########");
        for (int depth = 1; depth <= 3; depth++) {
            source.add("Dungeon", "#########", "#<......#", "#......>#", "#########");
        }
        game = new GameSession(21L, source, "Ada");
    }

    @Test
    void scribeChargesOnlyForSuccessfulDecipheringAndWaivesTheFeeAfterTheQuest() {
        Quest quest = game.quests().get(Quest.Id.TRANSLATION);
        game.player().spendGold(game.player().gold());
        talk(Npc.Role.SCRIBE);
        assertEquals(Quest.State.ACTIVE, quest.state());
        assertTrue(talk(Npc.Role.SCRIBE).contains("0 of 5 kinds"));
        assertTrue(game.player().inventory().add(new Scroll(Scroll.Kind.DOCUMENTATION, 1)));
        assertTrue(talk(Npc.Role.SCRIBE).contains("You have 0"));
        assertFalse(game.identification().isKnown(Scroll.Kind.DOCUMENTATION));

        game.player().addGold(Conversations.DECIPHER_PRICE);
        assertTrue(talk(Npc.Role.SCRIBE).contains("documentation"));
        assertTrue(game.identification().isKnown(Scroll.Kind.DOCUMENTATION));
        assertEquals(0, game.player().gold());
        for (Scroll.Kind kind : List.of(Scroll.Kind.REFACTORING, Scroll.Kind.DEBUGGING,
                Scroll.Kind.CODE_REVIEW, Scroll.Kind.CONTEXT_SWITCHING)) {
            game.identification().learn(kind);
        }
        game.quests().update(game);
        assertEquals(Quest.State.READY, quest.state());
        assertTrue(talk(Npc.Role.SCRIBE).contains("deciphering is free"));
        assertEquals(Quest.State.COMPLETED, quest.state());
        assertEquals(Conversations.TRANSLATION_GOLD, game.player().gold());
        var potion = new Potion(Potion.Kind.POISON, 1);
        assertTrue(game.player().inventory().add(potion));
        assertTrue(talk(Npc.Role.SCRIBE).contains("poison"));
        assertTrue(game.identification().isKnown(potion.kind()));
        assertEquals(Conversations.TRANSLATION_GOLD, game.player().gold());
    }

    @Test
    void surveyingThreeDistinctDungeonFloorsCompletesTheQuestOnce() {
        Quest quest = game.quests().get(Quest.Id.CARTOGRAPHY);
        game.floor().revealAll();
        talk(Npc.Role.LOREMASTER);
        assertTrue(talk(Npc.Role.LOREMASTER).contains("0 of 3 floors"));
        for (int depth = 1; depth <= 3; depth++) {
            game.changeFloor(depth);
            game.floor().revealAll();
            game.quests().update(game);
            assertEquals(depth, quest.progress());
        }
        game.changeFloor(1);
        game.changeFloor(0);
        int gold = game.player().gold();

        assertTrue(talk(Npc.Role.LOREMASTER).contains("potion of vitality"));
        assertEquals(Quest.State.COMPLETED, quest.state());
        assertTrue(game.identification().isKnown(Potion.Kind.VITALITY));
        talk(Npc.Role.LOREMASTER);
        assertEquals(gold + Conversations.SURVEY_GOLD, game.player().gold());
        game.achievements().check(game);
        assertTrue(game.achievements().earned().contains(Achievement.LEVEL_DESIGNER));
    }

    @Test
    void locksmithRewardsThreeRealUnlocksAndTheMasterKeyIsReusable() {
        Quest quest = game.quests().get(Quest.Id.SECURE_VAULTS);
        talk(Npc.Role.LOCKSMITH);
        assertTrue(talk(Npc.Role.LOCKSMITH).contains("0 of 3 vaults"));
        var east = new MoveCommand(Direction.EAST);
        Position door = new Position(2, 1);
        var pack = game.player().inventory();
        var wrongKey = new KeyItem(9);
        for (int depth = 1; depth <= 3; depth++) {
            game.changeFloor(depth);
            game.floor().setTerrain(door, Terrain.DOOR_LOCKED);
            assertFalse(game.submit(east).performed());
            assertTrue(pack.add(wrongKey));
            assertFalse(game.submit(east).performed());
            assertEquals(Terrain.DOOR_LOCKED, game.floor().terrainAt(door));
            assertTrue(pack.removeOne(wrongKey) instanceof KeyItem);
            var key = new KeyItem(depth);
            assertTrue(pack.add(key));
            assertTrue(game.submit(east).performed());
            assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(door));
            assertTrue(pack.ofType(KeyItem.class).isEmpty());
            assertEquals(depth, quest.progress());
        }
        game.changeFloor(0);
        int before = game.player().gold();
        assertTrue(talk(Npc.Role.LOCKSMITH).contains("master key"));
        assertEquals(Quest.State.COMPLETED, quest.state());
        talk(Npc.Role.LOCKSMITH);
        assertEquals(before + Conversations.VAULT_GOLD, game.player().gold());
        var master = pack.ofType(KeyItem.class).get(0);
        assertTrue(master.isMaster());
        game.player().setPosition(new Position(1, 1));
        game.floor().setTerrain(door, Terrain.DOOR_LOCKED);
        assertTrue(game.submit(east).performed());
        assertEquals(List.of(master), pack.ofType(KeyItem.class));
    }

    @Test
    void wardenReleasesThreeMutantsAndRewardsThePlayerOnlyAfterAllAreDefeated() {
        var weapon = game.player().weapon();
        int upgrade = weapon.upgrade();
        Quest trial = game.quests().get(Quest.Id.MUTATION_TRIAL);
        assertTrue(talk(Npc.Role.WARDEN).contains("3 of them"));
        assertEquals(Quest.State.ACTIVE, trial.state());
        var mutants = List.copyOf(game.monsters());
        assertEquals(List.of(MonsterType.MUTANT, MonsterType.MUTANT, MonsterType.MUTANT),
                mutants.stream().map(monster -> monster.type()).toList());

        game.killMonster(mutants.get(0), game.player());
        game.quests().update(game);
        assertTrue(talk(Npc.Role.WARDEN).contains("2 mutants still survive"));
        game.killMonster(mutants.get(1), game.player());
        game.killMonster(mutants.get(2), game.player());
        game.quests().update(game);
        assertEquals(Quest.State.READY, trial.state());
        talk(Npc.Role.WARDEN);
        assertEquals(Quest.State.COMPLETED, trial.state());
        talk(Npc.Role.WARDEN);
        assertEquals(upgrade + 1, weapon.upgrade());
        assertTrue(game.monsters().isEmpty());
    }

    @Test
    void tigerStatueHealsShieldsAndRecruitsDocOnlyOnce() {
        var player = game.player();
        player.takeDamage(10);
        assertTrue(talk(Npc.Role.TIGER_STATUE).contains("Doc has joined you"));
        assertEquals(player.maxHp(), player.hp());
        assertTrue(player.effects().has(EffectType.SHIELDED));
        var doc = game.companion();
        assertNotNull(doc);

        player.takeDamage(10);
        player.effects().remove(EffectType.SHIELDED);
        assertTrue(talk(Npc.Role.TIGER_STATUE).contains("last visit"));
        assertEquals(player.maxHp() - 10, player.hp());
        assertFalse(player.effects().has(EffectType.SHIELDED));
        assertEquals(doc, game.companion());
    }

    private String talk(Npc.Role role) {
        return Conversations.talk(game, new Npc(role, RESIDENT));
    }
}
