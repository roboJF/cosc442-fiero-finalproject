package edu.towson.cosc442.halls7800.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import edu.towson.cosc442.halls7800.progression.Experience;
import edu.towson.cosc442.halls7800.util.RandomStream;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InputMapperTest {

    @Test
    void typedStairShortcutsUseTheSameKeysAsPageUpAndPageDown() {
        assertEquals(KeyCode.PAGE_UP, InputMapper.keyForTypedShortcut("<"));
        assertEquals(KeyCode.PAGE_DOWN, InputMapper.keyForTypedShortcut(">"));
        assertEquals("S:U", InputMapper.fromKey(InputMapper.keyForTypedShortcut("<")).encode());
        assertEquals("S:D", InputMapper.fromKey(InputMapper.keyForTypedShortcut(">")).encode());
    }

    @Test
    void examineAndPerkSelectionTakePriorityOverNormalInputOnStairs() {
        GameSession game = GameFactory.newGame(4L);
        game.player().setPosition(game.floor().exit());
        assertEquals(InputMapper.Mode.PLAY, InputMapper.mode(game, false, false));
        assertEquals(InputMapper.Mode.EXAMINE, InputMapper.mode(game, true, false));

        game.player().gainExperience(Experience.thresholdFor(3), game.rng(RandomStream.EFFECTS));

        assertFalse(game.player().perkChoices().isEmpty());
        assertEquals(InputMapper.Mode.PERK, InputMapper.mode(game, false, false));
        assertEquals(InputMapper.Mode.PERK, InputMapper.mode(game, true, false));
    }

    @ParameterizedTest
    @CsvSource({
        "UP,M:NORTH", "W,M:NORTH", "KP_UP,M:NORTH", "NUMPAD8,M:NORTH",
        "DOWN,M:SOUTH", "A,M:WEST", "NUMPAD6,M:EAST",
        "Q,M:NORTH_WEST", "E,M:NORTH_EAST", "Z,M:SOUTH_WEST", "C,M:SOUTH_EAST",
        "NUMPAD5,W", "SPACE,W", "X,X:*", "G,G", "F,F"
    })
    void movementAndActionKeysProduceTheDocumentedCommand(KeyCode key, String command) {
        assertEquals(command, InputMapper.fromKey(key).encode());
    }

    @Test
    void modalControlsDoNotBecomeMovementCommands() {
        assertNull(InputMapper.fromKey(KeyCode.TAB));
        assertNull(InputMapper.directionFor(KeyCode.PAGE_DOWN));
        assertEquals(KeyCode.F1, InputMapper.keyForTypedShortcut("?"));
        assertNull(InputMapper.keyForTypedShortcut("r"));
    }

    @Test
    void theShopTakesPriorityOverItemSelectionAndFinishedRunsTakePriorityOverTheShop() {
        GameSession game = GameFactory.newGame(4L);
        assertEquals(InputMapper.Mode.ITEM, InputMapper.mode(game, false, true));
        game.openShop();
        assertEquals(InputMapper.Mode.SHOP, InputMapper.mode(game, false, true));
        game.endGame(GamePhase.DEAD, "Run ended");
        assertEquals(InputMapper.Mode.FINISHED, InputMapper.mode(game, true, true));
    }
}
