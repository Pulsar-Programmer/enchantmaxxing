import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.menus.skin.MenuSkin;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkinParser;
import net.nosam08.enchantmaxxing.menus.skin.SkinColors;

/** Menu skins (issue #83): colors, partial files, "extends", "recolor", and the skins that ship with FTT. */
class MenuSkinParserTest {

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void colorsReadEveryWrittenForm() {
        assertEquals(0xFFFF8800, SkinColors.parse("#FF8800").argb());
        assertFalse(SkinColors.parse("#FF8800").hasAlpha());
        assertEquals(0x80FF8800, SkinColors.parse("#80FF8800").argb());
        assertTrue(SkinColors.parse("#80FF8800").hasAlpha());
        assertEquals(0xFFFF8800, SkinColors.parse("0xff8800").argb());
        assertEquals(0xFFFF8800, SkinColors.parse("#F80").argb());
        assertEquals("#FF8800", SkinColors.format(0xFFFF8800));
        assertEquals("#80FF8800", SkinColors.format(0x80FF8800));
    }

    @Test
    void badColorsSayWhatIsWrong() {
        var e = assertThrows(IllegalArgumentException.class, () -> SkinColors.parse("orange"));
        assertTrue(e.getMessage().contains("orange"));
        assertThrows(IllegalArgumentException.class, () -> SkinColors.parse("#12345"));
    }

    @Test
    void emptyFileIsTheClassicLookUnderANewName() {
        MenuSkin skin = MenuSkinParser.parse("pack:plain", json("{}"), MenuSkin.CLASSIC);
        assertEquals("pack:plain", skin.id());
        assertEquals("plain", skin.name());
        assertEquals(MenuSkin.CLASSIC.panel(), skin.panel());
        assertEquals(MenuSkin.CLASSIC.button(), skin.button());
        assertEquals(MenuSkin.CLASSIC.backdropTop(), skin.backdropTop());
    }

    @Test
    void fileOnlyChangesWhatItLists() {
        MenuSkin skin = MenuSkinParser.parse("pack:x", json("""
            { "name": "X", "panel": { "fill": "#112233" }, "button": { "style": "flat", "fill": "#445566" } }
            """), MenuSkin.CLASSIC);
        assertEquals("X", skin.name());
        assertEquals(0xFF112233, skin.panel().fill());
        assertEquals(MenuSkin.CLASSIC.panel().rim(), skin.panel().rim());
        assertTrue(skin.button().flat());
        assertEquals(0xFF445566, skin.button().fill());
        assertEquals(MenuSkin.CLASSIC.button().sprite(), skin.button().sprite());
    }

    @Test
    void backdropColorSetsBothEnds() {
        MenuSkin skin = MenuSkinParser.parse("pack:x", json("{ \"backdrop\": { \"color\": \"#80000000\" } }"), MenuSkin.CLASSIC);
        assertEquals(0x80000000, skin.backdropTop());
        assertEquals(0x80000000, skin.backdropBottom());
    }

    @Test
    void recolorSwapsColorsAndKeepsSeeThroughness() {
        MenuSkin skin = MenuSkinParser.parse("pack:x", json("""
            { "recolor": { "#40FF40": "#00AAFF", "#FF0000": "#80FFFF00" } }
            """), MenuSkin.CLASSIC);
        assertEquals(0xFF00AAFF, skin.recolor(0xFF40FF40));
        assertEquals(0x4000AAFF, skin.recolor(0x4040FF40), "a 6-digit replacement keeps the original alpha");
        assertEquals(0x80FFFF00, skin.recolor(0xFFFF0000), "an 8-digit replacement sets its own alpha");
        assertEquals(0xFF123456, skin.recolor(0xFF123456), "colors not listed stay");
    }

    @Test
    void whiteFollowsTheTextColorUnlessRecolored() {
        MenuSkin dark = MenuSkinParser.parse("pack:x", json("{ \"text\": \"#3A2810\" }"), MenuSkin.CLASSIC);
        assertEquals(0xFF3A2810, dark.recolor(0xFFFFFFFF));
        MenuSkin both = MenuSkinParser.parse("pack:y", json("{ \"text\": \"#3A2810\", \"recolor\": { \"#FFFFFF\": \"#00FF00\" } }"), MenuSkin.CLASSIC);
        assertEquals(0xFF00FF00, both.recolor(0xFFFFFFFF));
        assertEquals(0xFFFFFFFF, MenuSkin.CLASSIC.recolor(0xFFFFFFFF));
    }

    @Test
    void mistakesNameTheField() {
        var e = assertThrows(IllegalArgumentException.class,
            () -> MenuSkinParser.parse("pack:x", json("{ \"panel\": { \"rim\": \"black\" } }"), MenuSkin.CLASSIC));
        assertTrue(e.getMessage().startsWith("panel.rim"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class,
            () -> MenuSkinParser.parse("pack:x", json("{ \"button\": { \"style\": \"round\" } }"), MenuSkin.CLASSIC));
        assertTrue(e.getMessage().contains("button.style"), e.getMessage());
    }

    @Test
    void extendsBuildsOnTheParentInAnyOrder() {
        Map<String, JsonObject> files = new LinkedHashMap<>();
        files.put("pack:child", json("{ \"extends\": \"pack:parent\", \"text\": \"#00FF00\" }"));
        files.put("pack:parent", json("{ \"panel\": { \"fill\": \"#111111\" } }"));
        List<String> errors = new ArrayList<>();
        var skins = MenuSkinParser.parseAll(files, Map.of(MenuSkin.CLASSIC.id(), MenuSkin.CLASSIC), (id, p) -> errors.add(id));
        assertEquals(List.of(), errors);
        assertEquals(0xFF111111, skins.get("pack:child").panel().fill());
        assertEquals(0xFF00FF00, skins.get("pack:child").text());
        assertEquals(MenuSkin.CLASSIC.text(), skins.get("pack:parent").text());
    }

    @Test
    void extendsWithoutNamespaceMeansFtt() {
        Map<String, JsonObject> files = new LinkedHashMap<>();
        files.put("pack:mine", json("{ \"extends\": \"nether\" }"));
        files.put("enchantmaxxing:nether", json("{ \"panel\": { \"fill\": \"#3A1212\" } }"));
        var skins = MenuSkinParser.parseAll(files, Map.of(), (id, p) -> fail(id + ": " + p));
        assertEquals(0xFF3A1212, skins.get("pack:mine").panel().fill());
    }

    @Test
    void brokenFilesAreSkippedAndTheRestLoad() {
        Map<String, JsonObject> files = new LinkedHashMap<>();
        files.put("pack:a", json("{ \"extends\": \"pack:b\" }"));
        files.put("pack:b", json("{ \"extends\": \"pack:a\" }"));
        files.put("pack:orphan", json("{ \"extends\": \"pack:missing\" }"));
        files.put("pack:bad", json("{ \"text\": \"nope\" }"));
        files.put("pack:fine", json("{ \"name\": \"Fine\" }"));
        Map<String, String> errors = new LinkedHashMap<>();
        var skins = MenuSkinParser.parseAll(files, Map.of(), errors::put);
        assertEquals(List.of("pack:fine"), List.copyOf(skins.keySet()));
        assertTrue(errors.values().stream().anyMatch(e -> e.contains("loop")), errors.toString());
        assertTrue(errors.get("pack:orphan").contains("pack:missing"));
        assertTrue(errors.get("pack:bad").startsWith("text"));
        assertEquals(1, errors.values().stream().filter(e -> e.contains("loop")).count(), "a loop is reported once");
    }

    @Test
    void classicFileMatchesTheBuiltInClassic() throws IOException {
        JsonObject classic = json(Files.readString(skinsDir().resolve("classic.json")));
        MenuSkin parsed = MenuSkinParser.parse(MenuSkin.CLASSIC.id(), classic, MenuSkin.CLASSIC);
        assertEquals(MenuSkin.CLASSIC, parsed);
    }

    @Test
    void everyShippedSkinLoads() throws IOException {
        Map<String, JsonObject> files = new LinkedHashMap<>();
        try (Stream<Path> paths = Files.list(skinsDir())) {
            for (Path p : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = p.getFileName().toString().replace(".json", "");
                files.put("enchantmaxxing:" + name, json(Files.readString(p)));
            }
        }
        assertTrue(files.size() >= 5, "classic plus at least four others ship");
        Map<String, String> errors = new LinkedHashMap<>();
        var skins = MenuSkinParser.parseAll(files, Map.of(MenuSkin.CLASSIC.id(), MenuSkin.CLASSIC), errors::put);
        assertEquals(Map.of(), errors);
        assertEquals(files.keySet(), skins.keySet());
        for (MenuSkin skin : skins.values()) {
            // Text has to be readable on the panel it sits on.
            assertNotEquals(skin.panel().fill() & 0xFFFFFF, skin.text() & 0xFFFFFF, skin.id());
            assertNotEquals(skin.button().fill() & 0xFFFFFF, skin.button().textColor() & 0xFFFFFF, skin.id());
        }
    }

    /** The mod's resources: the build's copy when Gradle runs the tests, the source folder otherwise. */
    static Path skinsDir() {
        String resources = System.getProperty("ftt.resourcesDir", "src/main/resources");
        return Path.of(resources, "assets", "enchantmaxxing", "ftt_skins");
    }
}
