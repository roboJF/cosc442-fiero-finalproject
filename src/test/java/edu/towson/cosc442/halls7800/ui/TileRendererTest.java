package edu.towson.cosc442.halls7800.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.ui.TileRenderer.PlayerPalette;
import org.junit.jupiter.api.Test;

class TileRendererTest {

    @Test
    void krisUsesTheDarkWorldPaletteThroughoutTheDungeon() {
        assertEquals(PlayerPalette.KRIS_ATRIUM, PlayerPalette.forPlayer(true, 0));
        assertEquals(PlayerPalette.KRIS_DARK_WORLD, PlayerPalette.forPlayer(true, 1));
        assertEquals(PlayerPalette.KRIS_DARK_WORLD, PlayerPalette.forPlayer(true, 10));
    }

    @Test
    void otherPlayersKeepTheStandardPaletteAtEveryDepth() {
        assertEquals(PlayerPalette.STANDARD, PlayerPalette.forPlayer(false, 0));
        assertEquals(PlayerPalette.STANDARD, PlayerPalette.forPlayer(false, 1));
    }
}
