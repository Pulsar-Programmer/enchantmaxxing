import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.menus.quick.QuickMenuDef;
import net.nosam08.enchantmaxxing.menus.quick.QuickMenuDef.Source;
import net.nosam08.enchantmaxxing.menus.quick.QuickMenuParser;

/** Quick-menu files (issue #83): layout, actions, and mistakes shown on the button instead of failing the menu. */
class QuickMenuParserTest {

    private static QuickMenuParser.Result parse(String text) {
        return QuickMenuParser.parse("player:test", JsonParser.parseString(text).getAsJsonObject(), Source.PLAYER);
    }

    @Test
    void fullMenuReadsEveryField() {
        var result = parse("""
            {
              "title": { "translate": "my.menu" },
              "icon": "minecraft:anvil",
              "skin": "nether",
              "columns": 3,
              "pin_to": ["ftt:maxing_bar"],
              "buttons": [
                { "label": "Max", "icon": "minecraft:diamond", "tooltip": "hi", "color": "#00FF00", "action": "ftt:maxing" },
                { "label": "Kit", "icon": "sprite:minecraft:icon/checkmark", "icon_only": true,
                  "action": { "type": "ftt:profile", "profile": "PvP" } }
              ]
            }
            """);
        QuickMenuDef menu = result.menu();
        assertEquals(List.of(), result.warnings());
        assertEquals(QuickMenuDef.Text.key("my.menu"), menu.title());
        assertEquals("minecraft:anvil", menu.icon());
        assertEquals("nether", menu.skin());
        assertEquals(3, menu.columns());
        assertEquals(List.of("ftt:maxing_bar"), menu.pinTo());
        assertEquals(Source.PLAYER, menu.source());

        var max = menu.buttons().get(0);
        assertEquals(QuickMenuDef.Text.literal("Max"), max.label());
        assertEquals("ftt:maxing", max.action());
        assertEquals(0xFF00FF00, max.color());
        assertNull(max.problem());

        var kit = menu.buttons().get(1);
        assertTrue(kit.iconOnly());
        assertEquals("ftt:profile", kit.action());
        assertEquals("PvP", kit.params().get("profile").getAsString());
        assertFalse(kit.params().has("type"), "the type is taken out of the params");
    }

    @Test
    void bareActionNamesMeanFtt() {
        assertEquals("ftt:command", QuickMenuParser.normalizeAction("command"));
        assertEquals("ftt:anvil_order", QuickMenuParser.normalizeAction(" anvil_order "));
        assertEquals("mymod:warp", QuickMenuParser.normalizeAction("mymod:warp"));
        var menu = parse("{ \"buttons\": [ { \"label\": \"Home\", \"action\": { \"type\": \"command\", \"command\": \"home\" } } ] }").menu();
        assertEquals("ftt:command", menu.buttons().get(0).action());
    }

    @Test
    void titleDefaultsToThePrettyFileName() {
        var menu = QuickMenuParser.parse("player:my_pvp-kit",
            JsonParser.parseString("{ \"buttons\": [ { \"label\": \"a\", \"action\": \"ftt:close\" } ] }").getAsJsonObject(),
            Source.PLAYER).menu();
        assertEquals("My Pvp Kit", menu.title().value());
        assertEquals(1, menu.columns());
    }

    @Test
    void brokenButtonsStayVisibleWithTheirProblem() {
        var menu = parse("""
            { "buttons": [
              { "label": "No action" },
              { "label": "No type", "action": { "profile": "x" } },
              { "action": "ftt:close" },
              { "label": "Bad color", "color": "blue", "action": "ftt:close" },
              { "label": "Lonely", "icon_only": true, "action": "ftt:close" },
              "just a string",
              { "label": "Fine", "action": "ftt:close" }
            ] }
            """).menu();
        var buttons = menu.buttons();
        assertEquals(7, buttons.size());
        assertTrue(buttons.get(0).problem().contains("action"));
        assertTrue(buttons.get(1).problem().contains("type"));
        assertTrue(buttons.get(2).problem().contains("label"));
        assertTrue(buttons.get(3).problem().contains("blue"));
        assertTrue(buttons.get(4).problem().contains("icon"));
        assertFalse(buttons.get(4).iconOnly());
        assertTrue(buttons.get(5).problem().contains("object"));
        assertNull(buttons.get(6).problem());
    }

    @Test
    void layoutMistakesAreFixedAndReported() {
        var result = parse("""
            { "columns": 40, "pin_to": ["ftt:maxing_bar", "ftt:nowhere"],
              "buttons": [ { "label": "a", "action": "ftt:close" } ] }
            """);
        assertEquals(QuickMenuParser.MAX_COLUMNS, result.menu().columns());
        assertEquals(List.of("ftt:maxing_bar"), result.menu().pinTo());
        assertEquals(2, result.warnings().size());
    }

    @Test
    void pinToAcceptsOneSlotAsAString() {
        var menu = parse("{ \"pin_to\": \"ftt:anvil_order\", \"buttons\": [ { \"label\": \"a\", \"action\": \"ftt:close\" } ] }").menu();
        assertEquals(List.of("ftt:anvil_order"), menu.pinTo());
    }

    @Test
    void tooManyButtonsAreCut() {
        JsonObject json = new JsonObject();
        var buttons = new com.google.gson.JsonArray();
        for (int i = 0; i < QuickMenuParser.MAX_BUTTONS + 10; i++) {
            JsonObject b = new JsonObject();
            b.addProperty("label", "b" + i);
            b.addProperty("action", "ftt:close");
            buttons.add(b);
        }
        json.add("buttons", buttons);
        var result = QuickMenuParser.parse("player:big", json, Source.PLAYER);
        assertEquals(QuickMenuParser.MAX_BUTTONS, result.menu().buttons().size());
        assertFalse(result.warnings().isEmpty());
    }

    @Test
    void aMenuWithoutButtonsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> parse("{ \"title\": \"Empty\" }"));
        assertThrows(IllegalArgumentException.class, () -> parse("{ \"buttons\": [] }"));
    }

    @Test
    void sourceIsKeptForThePermissionCheck() {
        var menu = QuickMenuParser.parse("server:pack",
            JsonParser.parseString("{ \"buttons\": [ { \"label\": \"a\", \"action\": \"command\" } ] }").getAsJsonObject(),
            Source.RESOURCE_PACK).menu();
        assertEquals(Source.RESOURCE_PACK, menu.source());
    }
}
