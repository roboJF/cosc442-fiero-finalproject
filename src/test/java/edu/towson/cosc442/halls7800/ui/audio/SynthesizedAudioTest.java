package edu.towson.cosc442.halls7800.ui.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SynthesizedAudioTest {
    @Test
    void scoreNotationPreservesPitchRestsAndEighthNoteLengths() {
        String notation = "C#5:2 R:1 | G4:3";
        assertEquals(List.of(new Tune.Note(73, 2), new Tune.Note(-1, 1), new Tune.Note(67, 3)),
                Tune.parse(notation));
        assertEquals(6, Tune.lengthOf(notation));
        assertTrue(Tune.parse("  ").isEmpty());
        assertEquals(440.0, Synth.frequency(69), 0.001);
        assertEquals(880.0, Synth.frequency(81), 0.001);
    }

    @ParameterizedTest
    @CsvSource({"TITLE,116,64", "CLOCKWORK,92,64", "EMBER,72,64", "DEFEAT,84,16"})
    void synthesizedTunesHaveTheCorrectDurationAndGainControl(Tune tune, int bpm, int eighthNotes) {
        byte[] music = tune.render(0.4);
        int frames = eighthNotes * (int) (Synth.RATE * 30.0 / bpm);
        int tail = tune == Tune.DEFEAT ? (int) (Synth.RATE * 0.4) : 0;
        assertEquals(2 * (frames + tail), music.length);
        assertTrue(hasSampleAbove(music, 100));
        assertFalse(hasSampleAbove(music, 32_000));
        assertArrayEquals(new byte[music.length], tune.render(0.0));
    }

    @Test
    void pcmClipsLoudSamplesAndEncodesSignedLittleEndianValues() {
        byte[] pcm = Synth.toPcm(new float[] {-2f, -0.25f, 0f, 0.25f, 2f}, 1.0);
        var samples = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        assertEquals(-32_000, samples.get());
        assertEquals(-8_000, samples.get());
        assertEquals(0, samples.get());
        assertEquals(8_000, samples.get());
        assertEquals(32_000, samples.get());
    }

    @Test
    void synthesizedSoundEffectsAreShortAndCanBeMuted() {
        byte[] sound = Sound.FOOD.render(0.5);
        assertEquals(2 * (2 * (int) (Synth.RATE * 0.04) + (int) (Synth.RATE * 0.03)
                + (int) (Synth.RATE * 0.02)), sound.length);
        assertTrue(hasSampleAbove(sound, 100));
        assertArrayEquals(new byte[sound.length], Sound.FOOD.render(0.0));
        var samples = ByteBuffer.wrap(sound).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        for (int i = (int) (Synth.RATE * 0.04); i < (int) (Synth.RATE * 0.07); i++) {
            assertEquals(0, samples.get(i));
        }
    }

    @Test
    void krisMidiIsPackagedAndCanBeDecodedWithoutAnAudioDevice() throws IOException, InvalidMidiDataException {
        var resource = Tune.class.getResourceAsStream(Tune.KRIS.midiResource());
        assertNotNull(resource);
        try (var input = new BufferedInputStream(resource)) {
            var sequence = MidiSystem.getSequence(input);
            assertTrue(sequence.getTickLength() > 0);
            assertTrue(sequence.getTracks().length > 0);
        }
        assertTrue(Tune.KRIS.loops());
    }

    @Test
    void soundtrackChangesWithTheDungeonRegionAndRunOutcome() {
        var floors = new FixedFloorSource();
        for (int i = 0; i <= 10; i++) {
            floors.add("Hall", "#####", "#<.>#", "#####");
        }
        var game = new GameSession(39L, floors, "Ada");
        assertEquals(Tune.ATRIUM, Tune.forSession(game));
        game.changeFloor(1);
        assertEquals(Tune.UNDERCROFT, Tune.forSession(game));
        game.changeFloor(4);
        assertEquals(Tune.CLOCKWORK, Tune.forSession(game));
        game.changeFloor(7);
        assertEquals(Tune.EMBER, Tune.forSession(game));
        game.changeFloor(10);
        assertEquals(Tune.SANCTUM, Tune.forSession(game));
        game.endGame(GamePhase.VICTORY, "Won");
        assertEquals(Tune.VICTORY, Tune.forSession(game));
        assertFalse(Tune.VICTORY.loops());

        GameSession tutorial = GameFactory.newTutorial("Learner");
        assertEquals(Tune.TUTORIAL, Tune.forSession(tutorial));
        tutorial.playerKilled("defeated");
        assertEquals(Tune.DEFEAT, Tune.forSession(tutorial));
        assertFalse(Tune.DEFEAT.loops());
    }

    private static boolean hasSampleAbove(byte[] audio, int magnitude) {
        var samples = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        while (samples.hasRemaining()) {
            if (Math.abs((int) samples.get()) > magnitude) {
                return true;
            }
        }
        return false;
    }
}
