package net.nosam08.enchantmaxxing;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.config.CurseOrderOptions;

/**
 * Checks worth running before every release (issue #107): the shipped metadata, resources and
 * changelog agree with each other and with gradle.properties. The publish workflow runs
 * "./gradlew build", which runs these with the rest of the tests.
 */
class ReleaseChecksTest {

    private static Path projectDir() {
        var dir = System.getProperty("ftt.projectDir");
        assertNotNull(dir, "run through Gradle so ftt.projectDir is set");
        return Path.of(dir);
    }

    /** This mod's processed resources (build/resources/main), so other mods' files on the classpath can't shadow them. */
    private static Path resource(String path) {
        var dir = System.getProperty("ftt.resourcesDir");
        assertNotNull(dir, "run through Gradle so ftt.resourcesDir is set");
        return Path.of(dir).resolve(path.startsWith("/") ? path.substring(1) : path);
    }

    private static JsonObject resourceJson(String path) throws IOException {
        var file = resource(path);
        assertTrue(Files.isRegularFile(file), path + " is in the built resources");
        try (var in = Files.newInputStream(file)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** fabric.mod.json allows either "value" strings or {"value": ...} / {"config": ...} objects. */
    private static String stringOrField(com.google.gson.JsonElement e, String field) {
        return e.isJsonObject() ? e.getAsJsonObject().get(field).getAsString() : e.getAsString();
    }

    private static boolean classExists(String binaryName) {
        return ReleaseChecksTest.class.getClassLoader().getResource(binaryName.replace('.', '/') + ".class") != null;
    }

    @Test
    void fabricModJsonMatchesGradleProperties() throws IOException {
        var mod = resourceJson("/fabric.mod.json");
        assertEquals("enchantify", mod.get("id").getAsString());
        assertEquals(System.getProperty("ftt.modVersion"), mod.get("version").getAsString(),
            "version placeholder was expanded from gradle.properties");

        var mc = System.getProperty("ftt.minecraftVersion");
        var range = mod.getAsJsonObject("depends").get("minecraft").getAsString();
        assertTrue(range.startsWith(">=" + mc), "fabric.mod.json minecraft range " + range + " starts at " + mc);
        assertTrue(System.getProperty("ftt.modVersion").endsWith("+" + mc),
            "mod_version carries the Minecraft version");

        for (var dep : mod.getAsJsonObject("depends").entrySet()) {
            assertFalse(dep.getValue().getAsString().contains("${"), dep.getKey() + " placeholder not expanded");
        }
    }

    @Test
    void entrypointsMixinsAndAccessWidenerExist() throws IOException {
        var mod = resourceJson("/fabric.mod.json");
        for (var group : mod.getAsJsonObject("entrypoints").entrySet()) {
            for (var e : group.getValue().getAsJsonArray()) {
                var cls = stringOrField(e, "value");
                assertTrue(classExists(cls), "entrypoint " + cls);
            }
        }

        for (var m : mod.getAsJsonArray("mixins")) {
            var config = resourceJson("/" + stringOrField(m, "config"));
            var pkg = config.get("package").getAsString();
            for (var side : List.of("mixins", "client", "server")) {
                if (!config.has(side)) continue;
                for (var cls : config.getAsJsonArray(side)) {
                    assertTrue(classExists(pkg + "." + cls.getAsString()), "mixin " + cls.getAsString());
                }
            }
        }

        var aw = mod.get("accessWidener").getAsString();
        {
            assertTrue(Files.isRegularFile(resource(aw)), aw);
            var header = Files.readString(resource(aw)).lines().findFirst().orElse("");
            assertTrue(header.matches("accessWidener\\s+v\\d\\s+\\w+"), "access widener header: " + header);
        }

        var icon = mod.get("icon").getAsString();
        assertTrue(Files.isRegularFile(resource(icon)), "icon " + icon);
    }

    @Test
    void everyTranslationKeyUsedInCodeIsInTheLangFile() throws IOException {
        var lang = resourceJson("/assets/enchantmaxxing/lang/en_us.json");

        var used = new TreeSet<String>();
        var literal = Pattern.compile("\"((?:key|option|category|title)\\.enchantify\\.[A-Za-z0-9_.]+)\"");
        try (Stream<Path> files = Files.walk(projectDir().resolve("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                var m = literal.matcher(Files.readString(p));
                while (m.find()) used.add(m.group(1));
            }
        }
        for (var o : CurseOrderOptions.values()) used.add(o.toString());
        // KeyMapping.Category(enchantify:main) shows "key.category.enchantify.main".
        used.add("key.category.enchantify.main");

        var missing = new ArrayList<String>();
        for (var key : used) if (!lang.has(key)) missing.add(key);
        assertEquals(List.of(), missing, "keys missing from en_us.json");
        assertTrue(used.size() > 5, "scan found the keys: " + used);
    }

    @Test
    void changelogStartsWithThisVersion() throws IOException {
        var version = System.getProperty("ftt.modVersion");
        // Same rule the publish workflow uses to cut the release notes.
        var header = Pattern.compile("^[0-9]+\\.[0-9]+\\.[0-9]+\\+");
        var first = Files.readAllLines(projectDir().resolve("CHANGELOG.md")).stream()
            .filter(l -> header.matcher(l).find())
            .findFirst()
            .orElse(null);
        assertNotNull(first, "CHANGELOG.md has a version header");
        assertEquals(version, first.trim(), "newest CHANGELOG.md entry is the version being built");
    }
}
