package net.nosam08.enchantmaxxing.profiles;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Saved enchant presets. These live in config/ftt/profiles relative to the working directory; the
 * Gradle test task runs in build/test-run, so nothing touches a real game folder.
 */
class ProfilesTest {
    private static final Path DIR = Path.of("config/ftt/profiles");

    @BeforeEach
    @AfterEach
    void clean() throws IOException {
        if (!Files.exists(DIR)) return;
        try (Stream<Path> walk = Files.walk(DIR)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }

    @Test
    void sanitize() {
        assertEquals("My Sword", Profiles.sanitize("  My Sword  "));
        assertEquals("a_b_c", Profiles.sanitize("a/b\\c"));
        assertEquals("v1.2-final_x", Profiles.sanitize("v1.2-final_x"));
        assertEquals("_", Profiles.sanitize("?"));
        assertEquals("", Profiles.sanitize(null));
        assertEquals("", Profiles.sanitize("   "));
    }

    @Test
    void listIsEmptyWithoutAFolder() {
        assertEquals(List.of(), Profiles.list());
    }

    @Test
    void saveLoadRoundTrip() {
        var entries = List.of(new Profiles.Entry("minecraft:sharpness", 5), new Profiles.Entry("minecraft:mending", 1));
        Profiles.save("Sword", entries);
        assertEquals(entries, Profiles.load("Sword"));
        assertTrue(Files.exists(DIR.resolve("Sword.json")));
    }

    @Test
    void loadOfMissingProfileIsEmpty() {
        assertEquals(List.of(), Profiles.load("nothing here"));
    }

    @Test
    void loadOfBrokenFileIsEmpty() throws IOException {
        Files.createDirectories(DIR);
        Files.writeString(DIR.resolve("broken.json"), "{ not json");
        assertEquals(List.of(), Profiles.load("broken"));
        Files.writeString(DIR.resolve("noarray.json"), "{}");
        assertEquals(List.of(), Profiles.load("noarray"));
    }

    @Test
    void listIsAlphabeticalIgnoringCaseAndOnlyJson() throws IOException {
        Profiles.save("bow", List.of());
        Profiles.save("Axe", List.of());
        Profiles.save("crossbow", List.of());
        Files.writeString(DIR.resolve("notes.txt"), "ignore me");
        assertEquals(List.of("Axe", "bow", "crossbow"), Profiles.list());
    }

    @Test
    void namesAreSanitizedOnDisk() {
        Profiles.save("a/b", List.of(new Profiles.Entry("minecraft:unbreaking", 3)));
        assertEquals(List.of("a_b"), Profiles.list());
        // Loading by the original name finds the same file.
        assertEquals(List.of(new Profiles.Entry("minecraft:unbreaking", 3)), Profiles.load("a/b"));
    }

    @Test
    void saveOverwrites() {
        Profiles.save("p", List.of(new Profiles.Entry("minecraft:sharpness", 4)));
        Profiles.save("p", List.of(new Profiles.Entry("minecraft:sharpness", 5)));
        assertEquals(List.of(new Profiles.Entry("minecraft:sharpness", 5)), Profiles.load("p"));
    }

    @Test
    void deleteRemovesTheFileAndIgnoresMissingOnes() {
        Profiles.save("gone", List.of());
        Profiles.delete("gone");
        assertEquals(List.of(), Profiles.list());
        Profiles.delete("gone");
    }
}
