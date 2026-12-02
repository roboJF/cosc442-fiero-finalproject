package edu.towson.cosc442.halls7800.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.persist.RunRecord;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayToolTest {

    @Test
    void reportsAnInvalidActionInTheRunFile(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("run.txt");
        RunRecord record = new RunRecord(62L, Difficulty.FRESHMAN, "Ada", List.of("W", "SHOP:TYPO"));
        Files.writeString(file, record.toText());

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            assertEquals(1, ReplayTool.run(new String[] {file.toString()}, out));
        }

        assertTrue(output.toString(StandardCharsets.UTF_8).contains("Invalid action 2 ('SHOP:TYPO')"));
    }

    @Test
    void summarizesTheRequestedPrefixAndPrintsItsMapAndBoundedLog(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("saved.txt");
        var record = new RunRecord(62L, Difficulty.FRESHMAN, "Ada", List.of("W", "M:NORTH_EAST", "W"));
        Files.writeString(file, record.toText());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            assertEquals(0, ReplayTool.run(new String[] {file.toString(), "", "--steps=1", "--map", "--log=1"}, out));
        }

        String report = output.toString(StandardCharsets.UTF_8);
        assertTrue(report.contains("Adventurer: Ada"));
        assertTrue(report.contains("Actions replayed: 1 of 3"));
        assertTrue(report.contains("Turn: 1"));
        assertTrue(report.contains("Pack:"));
        assertTrue(report.lines().anyMatch(line -> line.contains("@") && line.contains("#")));
        assertEquals(1, report.lines().filter(line -> line.startsWith("  [turn ")).count());
        assertFalse(report.contains("Cause of death"));
    }

    @Test
    void unreadableOrMalformedFilesReturnAnError(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("missing.txt");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            assertEquals(1, ReplayTool.run(new String[] {file.toString()}, out));
            Files.writeString(file, "not a run record");
            assertEquals(1, ReplayTool.run(new String[] {file.toString()}, out));
        }
        assertEquals(2, output.toString(StandardCharsets.UTF_8).lines()
                .filter(line -> line.startsWith("Could not read run record")).count());
    }
}
