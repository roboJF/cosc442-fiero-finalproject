package edu.towson.cosc442.halls7800.ui.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.GameFactory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.prefs.AbstractPreferences;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MidiMusicToggleTest {

    private AudioPlayer audio;
    private Sequencer sequencer;

    @BeforeEach
    void openSequencerWithoutConnectingToAnAudioDevice() throws Exception {
        sequencer = MidiSystem.getSequencer(false);
        sequencer.open();
        audio = new AudioPlayer(new InMemoryPreferences(), sequencer);
    }

    @AfterEach
    void closeSequencer() {
        if (audio != null) {
            audio.close();
        } else if (sequencer != null) {
            sequencer.close();
        }
    }

    @ParameterizedTest
    @EnumSource(names = {"KRIS_ATRIUM", "KRIS"})
    void unmutingTheSameTuneResumesKrisMusic(Tune tune) {
        audio.playMusic(tune);
        long middleOfTrack = seekToMiddle();

        audio.toggleMusic();
        long mutedAt = sequencer.getTickPosition();
        assertTrue(mutedAt >= middleOfTrack);
        assertFalse(sequencer.isRunning());
        audio.playMusic(tune);

        audio.toggleMusic();
        assertTrue(sequencer.isRunning());
        assertTrue(sequencer.getTickPosition() >= mutedAt);
    }

    @Test
    void switchingAwayFromKrisMusicStartsItFreshWhenSelectedAgain() {
        audio.playMusic(Tune.KRIS);
        long middleOfTrack = seekToMiddle();

        audio.playMusic(null);
        audio.playMusic(Tune.KRIS);

        assertTrue(sequencer.isRunning());
        assertTrue(sequencer.getTickPosition() < middleOfTrack);
    }

    @Test
    void changingTunesWhileMutedDiscardsTheOldKrisPosition() {
        audio.playMusic(Tune.KRIS);
        long middleOfTrack = seekToMiddle();
        audio.toggleMusic();

        audio.playMusic(Tune.TITLE);
        audio.playMusic(Tune.KRIS);
        assertFalse(sequencer.isRunning());
        audio.toggleMusic();

        assertTrue(sequencer.isRunning());
        assertTrue(sequencer.getTickPosition() < middleOfTrack);
    }

    @Test
    void krisPlaysMyCastleTownInTheAtriumAndFieldOfHopesAndDreamsBelow()
            throws IOException, InvalidMidiDataException {
        var game = GameFactory.newGame(42L, "Kris");
        audio.playSessionMusic(game, true);
        assertPlaying(Tune.KRIS_ATRIUM);
        seekToMiddle();

        game.changeFloor(1);
        audio.playSessionMusic(game, true);
        assertPlaying(Tune.KRIS);
        assertTrue(sequencer.getTickPosition() < sequencer.getTickLength() / 2);
        seekToMiddle();

        game.changeFloor(0);
        audio.playSessionMusic(game, true);
        assertPlaying(Tune.KRIS_ATRIUM);
        assertTrue(sequencer.getTickPosition() < sequencer.getTickLength() / 2);
    }

    @Test
    void onlyCastleTownGetsALouderPlaybackSequence() throws IOException, InvalidMidiDataException {
        var castleTown = Objects.requireNonNull(Tune.class.getResource(Tune.KRIS_ATRIUM.midiResource()));
        var originalVelocities = noteVelocities(MidiSystem.getSequence(castleTown));
        var boostedVelocities = originalVelocities.stream()
                .map(velocity -> velocity == 0 ? 0 : Math.min(127, velocity + 108))
                .toList();

        audio.playMusic(Tune.KRIS_ATRIUM);
        assertEquals(boostedVelocities, noteVelocities(sequencer.getSequence()));

        var field = Objects.requireNonNull(Tune.class.getResource(Tune.KRIS.midiResource()));
        audio.playMusic(Tune.KRIS);
        assertEquals(noteVelocities(MidiSystem.getSequence(field)), noteVelocities(sequencer.getSequence()));
    }

    @Test
    void movingBetweenDungeonFloorsKeepsFieldOfHopesAndDreamsPlaying() {
        var game = GameFactory.newGame(42L, "Kris");
        game.changeFloor(1);
        audio.playSessionMusic(game, true);
        long middleOfTrack = seekToMiddle();

        audio.playSessionMusic(game, true);
        assertTrue(sequencer.getTickPosition() >= middleOfTrack);

        game.changeFloor(2);
        audio.playSessionMusic(game, true);
        assertTrue(sequencer.isRunning());
        assertTrue(sequencer.getTickPosition() >= middleOfTrack);
    }

    @Test
    void changingTracksWhileMutedStartsTheNewTrackWhenUnmuted()
            throws IOException, InvalidMidiDataException {
        var game = GameFactory.newGame(42L, "Kris");
        audio.playSessionMusic(game, true);
        seekToMiddle();
        audio.toggleMusic();

        game.changeFloor(1);
        audio.playSessionMusic(game, true);
        assertFalse(sequencer.isRunning());
        audio.toggleMusic();
        assertPlaying(Tune.KRIS);
        assertTrue(sequencer.getTickPosition() < sequencer.getTickLength() / 2);
    }

    @Test
    void movingBetweenDungeonFloorsWhileMutedKeepsThePausePosition() {
        var game = GameFactory.newGame(42L, "Kris");
        game.changeFloor(1);
        audio.playSessionMusic(game, true);
        seekToMiddle();
        audio.toggleMusic();
        long mutedAt = sequencer.getTickPosition();

        game.changeFloor(2);
        audio.playSessionMusic(game, true);
        assertFalse(sequencer.isRunning());
        audio.toggleMusic();

        assertTrue(sequencer.isRunning());
        assertTrue(sequencer.getTickPosition() >= mutedAt);
    }

    private long seekToMiddle() {
        long middle = sequencer.getTickLength() / 2;
        assertTrue(middle > 0);
        sequencer.setTickPosition(middle);
        return middle;
    }

    private void assertPlaying(Tune tune) throws IOException, InvalidMidiDataException {
        var resource = Objects.requireNonNull(Tune.class.getResource(tune.midiResource()));
        assertEquals(MidiSystem.getSequence(resource).getTickLength(), sequencer.getTickLength());
        assertEquals(Sequencer.LOOP_CONTINUOUSLY, sequencer.getLoopCount());
        assertTrue(sequencer.isRunning());
    }

    private static List<Integer> noteVelocities(Sequence sequence) {
        List<Integer> velocities = new ArrayList<>();
        for (var track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (track.get(i).getMessage() instanceof ShortMessage note
                        && note.getCommand() == ShortMessage.NOTE_ON) {
                    velocities.add(note.getData2());
                }
            }
        }
        return velocities;
    }

    private static final class InMemoryPreferences extends AbstractPreferences {
        private final Map<String, String> values = new HashMap<>();

        InMemoryPreferences() {
            super(null, "");
        }

        @Override
        protected void putSpi(String key, String value) {
            values.put(key, value);
        }

        @Override
        protected String getSpi(String key) {
            return values.get(key);
        }

        @Override
        protected void removeSpi(String key) {
            values.remove(key);
        }

        @Override
        protected void removeNodeSpi() {
            values.clear();
        }

        @Override
        protected String[] keysSpi() {
            return values.keySet().toArray(String[]::new);
        }

        @Override
        protected String[] childrenNamesSpi() {
            return new String[0];
        }

        @Override
        protected AbstractPreferences childSpi(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        protected void syncSpi() {
        }

        @Override
        protected void flushSpi() {
        }
    }
}
