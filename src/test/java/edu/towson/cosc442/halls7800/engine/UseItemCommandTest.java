package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Food;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class UseItemCommandTest {

    private GameSession game;

    @BeforeEach
    void setUp() {
        game = new GameSession(7L, new FixedFloorSource()
                .add("Atrium", "#####", "#@..#", "#####")
                .add("Room", "#####", "#@..#", "#####"), "Tester");
    }

    @Test
    void drinkingAnUnknownPotionIdentifiesIt() {
        Potion potion = new Potion(Potion.Kind.HASTE, 1);
        game.player().inventory().add(potion);
        int slot = game.player().inventory().indexOf(potion);
        assertFalse(game.identification().isKnown(Potion.Kind.HASTE));

        CommandResult result = game.submit(new UseItemCommand(slot));

        assertTrue(result.performed());
        assertTrue(game.identification().isKnown(Potion.Kind.HASTE));
    }

    @Test
    void diplomaSignalsItemUseOnlyWhenItReturnsThePlayerToTheAtrium() {
        var inventory = game.player().inventory();
        var diploma = new QuestItem(QuestItem.Kind.DIPLOMA, 1);
        inventory.add(diploma);
        var use = new UseItemCommand(inventory.indexOf(diploma));
        var itemUses = new ArrayList<GameEvent>();
        game.events().subscribe(event -> {
            if (event.type() == GameEvent.Type.ITEM_USED) {
                itemUses.add(event);
            }
        });

        assertFalse(game.submit(use).performed());
        assertTrue(itemUses.isEmpty());

        game.changeFloor(1);
        assertTrue(game.submit(use).performed());
        assertEquals(List.of(new GameEvent(GameEvent.Type.ITEM_USED, null, game.player().position(),
                GameRules.HUB_DEPTH)), itemUses);
    }

    @ParameterizedTest
    @CsvSource({
        "HASTE, HASTED", "SHIELDING, SHIELDED", "REGENERATION, REGENERATING",
        "POISON, POISONED", "CONFUSION, CONFUSED", "BLINDNESS, BLINDED", "LIQUID_FIRE, BURNING"
    })
    void drinkingConsumesOneDoseAndAppliesTheNamedEffect(Potion.Kind kind, EffectType effect) {
        Potion potion = new Potion(kind, 2);
        int slot = add(potion);
        int turn = game.turn();

        assertTrue(game.submit(new UseItemCommand(slot)).performed());

        assertEquals(1, potion.quantity());
        assertEquals(turn + 1, game.turn());
        assertTrue(game.identification().isKnown(kind));
        assertTrue(game.player().effects().has(effect));
    }

    @Test
    void healingCuresPoisonAndVitalityIncreasesMaximumHealth() {
        var player = game.player();
        player.takeDamage(15);
        player.applyEffect(EffectType.POISONED, 6, 2);
        int hp = player.hp();
        int maxHp = player.maxHp();

        var healing = player.inventory().ofType(Potion.class).get(0);
        assertEquals(Potion.Kind.HEALING, healing.kind());
        assertTrue(game.submit(new UseItemCommand(player.inventory().indexOf(healing))).performed());
        assertTrue(player.hp() > hp);
        assertFalse(player.effects().has(EffectType.POISONED));
        assertTrue(use(new Potion(Potion.Kind.VITALITY, 1)).performed());
        assertEquals(maxHp + 5, player.maxHp());
        assertEquals(player.maxHp(), player.hp());
    }

    @Test
    void cleansingPreservesBeneficialEffectsAndWetnessBlocksLiquidFire() {
        var player = game.player();
        player.applyEffect(EffectType.POISONED, 6, 2);
        player.applyEffect(EffectType.SHIELDED, 25, 5);
        assertTrue(use(new Potion(Potion.Kind.CLEANSING, 1)).message().contains("afflictions"));
        assertFalse(player.effects().has(EffectType.POISONED));
        assertTrue(player.effects().has(EffectType.SHIELDED));
        assertTrue(use(new Potion(Potion.Kind.CLEANSING, 1)).message().contains("refreshed"));

        player.applyEffect(EffectType.WET, 5, 0);
        assertTrue(use(new Potion(Potion.Kind.LIQUID_FIRE, 1)).message().contains("Steam"));
        assertFalse(player.effects().has(EffectType.BURNING));
    }

    @Test
    void armorCostsTwoActionsAndCannotBeRemovedWhileCursed() {
        Armor armor = new Armor(Armor.Kind.LEATHER, 1, false);
        int slot = add(armor);
        int actionCost = game.player().actionCost();

        assertEquals(2 * actionCost, game.submit(new UseItemCommand(slot)).timeCost());
        assertSame(armor, game.player().wornArmor());
        assertTrue(armor.isKnown());
        assertEquals(2 * actionCost, game.submit(new UseItemCommand(slot)).timeCost());
        assertNull(game.player().wornArmor());

        Armor cursed = new Armor(Armor.Kind.STUDDED_LEATHER, -1, false);
        int cursedSlot = add(cursed);
        assertTrue(game.submit(new UseItemCommand(cursedSlot)).performed());
        assertFalse(game.submit(new UseItemCommand(cursedSlot)).performed());
        assertSame(cursed, game.player().wornArmor());
    }

    @Test
    void refactoringLiftsAWieldedCurseAndAllowsUnequipping() {
        Weapon weapon = new Weapon(Weapon.Kind.SHORT_SWORD, -1, false);
        int slot = add(weapon);
        assertTrue(game.submit(new UseItemCommand(slot)).performed());
        assertFalse(game.submit(new UseItemCommand(slot)).performed());
        assertTrue(use(new Scroll(Scroll.Kind.REFACTORING, 1)).message().contains("curse is lifted"));
        assertFalse(weapon.isCursed());
        assertEquals(0, weapon.upgrade());
        assertTrue(game.submit(new UseItemCommand(slot)).performed());
        assertNull(game.player().weapon());

        game.player().setWornArmor(null);
        assertTrue(use(new Scroll(Scroll.Kind.REFACTORING, 1)).message().contains("nothing to improve"));
    }

    @Test
    void debuggingCleansesUnequippedItemsAndIntrospectionIdentifiesUnknownGear() {
        Weapon weapon = new Weapon(Weapon.Kind.SPEAR, -2, false);
        Armor armor = new Armor(Armor.Kind.CHAIN_MAIL, -1, false);
        add(weapon);
        add(armor);
        assertTrue(use(new Scroll(Scroll.Kind.DEBUGGING, 1)).message().contains("curses are lifted"));
        assertEquals(0, weapon.upgrade());
        assertEquals(0, armor.upgrade());
        assertTrue(weapon.isKnown());
        assertTrue(armor.isKnown());
        assertTrue(use(new Scroll(Scroll.Kind.DEBUGGING, 1)).message().contains("nothing you carry"));

        Weapon unknown = new Weapon(Weapon.Kind.RAPIER, 1, false);
        add(unknown);
        assertTrue(use(new Scroll(Scroll.Kind.INTROSPECTION, 1)).performed());
        assertTrue(unknown.isKnown());
        assertTrue(use(new Scroll(Scroll.Kind.INTROSPECTION, 1)).message().contains("nothing new"));
    }

    @Test
    void blindnessPreventsReadingWithoutConsumingTheScrollOrATurn() {
        var player = game.player();
        player.applyEffect(EffectType.BLINDED, 5, 0);
        Scroll scroll = new Scroll(Scroll.Kind.DOCUMENTATION, 1);
        int slot = add(scroll);
        int turn = game.turn();

        assertFalse(game.submit(new UseItemCommand(slot)).performed());
        assertEquals(turn, game.turn());
        assertSame(scroll, player.inventory().get(slot));
        assertFalse(game.identification().isKnown(Scroll.Kind.DOCUMENTATION));

        player.effects().remove(EffectType.BLINDED);
        assertTrue(game.submit(new UseItemCommand(slot)).performed());
        assertTrue(game.floor().isExplored(new Position(4, 2)));
    }

    @Test
    void contextSwitchNeedsAnUnoccupiedDistantTile() {
        Position start = game.player().position();
        assertTrue(use(new Scroll(Scroll.Kind.CONTEXT_SWITCHING, 1)).message().contains("disoriented"));
        assertEquals(start, game.player().position());

        game = new GameSession(7L, new FixedFloorSource()
                .add("Hall", "#############", "#@..........#", "#############"), "Tester");
        assertTrue(use(new Scroll(Scroll.Kind.CONTEXT_SWITCHING, 1)).performed());
        assertTrue(game.player().position().distanceTo(start) > 5);
        assertTrue(game.floor().isPassable(game.player().position()));
    }

    @Test
    void codeReviewFrightensVisibleMonsters() {
        assertTrue(use(new Scroll(Scroll.Kind.CODE_REVIEW, 1)).message().contains("empty room"));
        var monster = new Monster(MonsterType.GIANT_RAT, new Position(3, 1), false);
        game.addMonster(monster);

        assertTrue(use(new Scroll(Scroll.Kind.CODE_REVIEW, 1)).message().contains("fleeing"));
        assertEquals(Monster.State.FLEEING, monster.state());
    }

    @ParameterizedTest
    @EnumSource(Food.Kind.class)
    void eatingConsumesAServingAndRestoresSatiety(Food.Kind kind) {
        var player = game.player();
        for (Food stocked : player.inventory().ofType(Food.class)) {
            if (stocked.kind() == kind) {
                player.inventory().remove(stocked, stocked.quantity());
            }
        }
        player.takeDamage(5);
        int health = player.hp();
        int satiety = player.satiety();
        Food food = new Food(kind, 2);
        assertTrue(use(food).performed());
        assertEquals(1, food.quantity());
        assertTrue(player.satiety() > satiety);
        assertEquals(health + kind.healing(), player.hp());
    }

    @Test
    void missingItemsKeysAndMissilesCannotBeUsedAsConsumables() {
        assertFalse(game.submit(new UseItemCommand(-1)).performed());
        assertFalse(use(new KeyItem(1)).performed());
        var missile = new ThrownWeapon(ThrownWeapon.Kind.DART, 2);
        int slot = add(missile);
        int quantity = missile.quantity();
        assertFalse(game.submit(new UseItemCommand(slot)).performed());
        assertEquals(quantity, missile.quantity());
        assertEquals(0, game.turn());
    }

    private int add(Item item) {
        var inventory = game.player().inventory();
        assertTrue(inventory.add(item));
        return inventory.indexOf(item);
    }

    private CommandResult use(Item item) {
        return game.submit(new UseItemCommand(add(item)));
    }
}
